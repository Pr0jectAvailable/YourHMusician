"""Signal features: energy-weighted chroma, beat grid, pulse aggregation."""
from __future__ import annotations

from dataclasses import dataclass

import librosa
import numpy as np

# Analysis sample rate.  Playback still uses the original file, so this
# lower rate only affects feature extraction speed, not the audio we hear.
SR = 22050
HOP = 2048
BINS_PER_OCTAVE = 36
N_OCTAVES = 7
FMIN_NOTE = "C1"


@dataclass
class ChromaFeatures:
    chroma: np.ndarray  # shape (12, frames), energy weighted, unnormalised
    sr: int
    hop: int

    @property
    def fps(self) -> float:
        return self.sr / self.hop

    @property
    def n_frames(self) -> int:
        return int(self.chroma.shape[1])


def load_mono(path: str, sr: int = SR) -> np.ndarray:
    y, _ = librosa.load(path, sr=sr, mono=True)
    return y.astype(np.float32)


def energy_chroma(y: np.ndarray, sr: int = SR, hop: int = HOP) -> ChromaFeatures:
    """CQT chroma with squared magnitudes.

    librosa's ready-made ``chroma_cqt`` normalises every CQT bin before summing.
    Quiet filter-skirt bins then weigh as much as the peak, and a note's
    vibrato leaks into neighbouring semitones (on our test recording D# lit up
    next to E).  Squaring magnitudes before folding bins into pitch classes
    suppresses those skirts and leaves clean root/fifth evidence.
    """
    fmin = float(librosa.note_to_hz(FMIN_NOTE))
    n_bins = N_OCTAVES * BINS_PER_OCTAVE
    magnitudes = np.abs(
        librosa.cqt(
            y,
            sr=sr,
            hop_length=hop,
            fmin=fmin,
            n_bins=n_bins,
            bins_per_octave=BINS_PER_OCTAVE,
        )
    )
    power = magnitudes.astype(np.float32) ** 2
    freqs = librosa.cqt_frequencies(n_bins, fmin=fmin, bins_per_octave=BINS_PER_OCTAVE)
    pitch_classes = np.round(librosa.hz_to_midi(freqs)).astype(int) % 12
    chroma = np.zeros((12, power.shape[1]), dtype=np.float32)
    for pc in range(12):
        chroma[pc] = power[pitch_classes == pc].sum(axis=0)
    return ChromaFeatures(chroma=chroma, sr=sr, hop=hop)


@dataclass
class PulseGrid:
    edges: np.ndarray  # P+1 boundaries in seconds, from 0 to duration
    pulse_times: np.ndarray  # P midpoints, handy for debugging
    tempo_bpm: float
    tracked_beats: np.ndarray  # only the beats actually found by the tracker

    @property
    def count(self) -> int:
        return len(self.edges) - 1


def extract_pulse_grid(y: np.ndarray, sr: int, duration: float) -> PulseGrid:
    """Beat grid at the tracked pulse rate, extended to cover the whole file.

    librosa returns pulses in frames.  With ``trim=False`` it keeps the final
    chords of a fade-out; we then extrapolate the steady pulse to the end of
    the file so trailing silence is still represented on the timeline.
    """
    tempo, beat_frames = librosa.beat.beat_track(y=y, sr=sr, hop_length=512, trim=False)
    tempo_bpm = float(np.atleast_1d(tempo)[0])
    if tempo_bpm <= 0 or len(beat_frames) < 2:
        # Fallback for speech, drones or very short clips: a plain 0.4 s grid.
        tempo_bpm = 150.0
        beat_times = np.arange(0.4, duration, 0.4)
    else:
        beat_times = librosa.frames_to_time(beat_frames, sr=sr, hop_length=512)
        beat_times = beat_times[(beat_times > 0.05) & (beat_times < duration - 0.02)]

    if len(beat_times) < 2:
        beat_times = np.arange(0.4, duration, 0.4)

    intervals = np.diff(beat_times)
    # Tracker can occasionally emit a double pulse at a boundary; median is robust.
    median_interval = float(np.median(intervals[intervals > 0.08])) if np.any(intervals > 0.08) else 60.0 / tempo_bpm
    edges = [0.0] + [float(t) for t in beat_times]
    while edges[-1] < duration - 1e-4:
        edges.append(min(duration, edges[-1] + median_interval))
    if edges[-1] < duration - 1e-6:
        edges.append(duration)
    edges_arr = np.asarray(edges, dtype=np.float64)
    # Remove any degenerate pulses introduced by rounding.
    keep = np.r_[True, np.diff(edges_arr) > 1e-3]
    edges_arr = edges_arr[keep]
    if edges_arr[-1] < duration - 1e-4:
        edges_arr = np.append(edges_arr, duration)
    return PulseGrid(
        edges=edges_arr,
        pulse_times=(edges_arr[:-1] + edges_arr[1:]) / 2.0,
        tempo_bpm=tempo_bpm,
        tracked_beats=np.asarray(beat_times, dtype=np.float64),
    )


def pulse_chroma(chroma: ChromaFeatures, edges: np.ndarray) -> np.ndarray:
    """Average chroma between consecutive pulse boundaries -> (P, 12)."""
    fps = chroma.fps
    frame_times = np.arange(chroma.n_frames, dtype=np.float64) / fps
    starts = np.searchsorted(frame_times, edges[:-1], side="left")
    ends = np.searchsorted(frame_times, edges[1:], side="left")
    out = np.zeros((len(edges) - 1, 12), dtype=np.float64)
    for p in range(len(edges) - 1):
        a = int(np.clip(starts[p], 0, chroma.n_frames - 1))
        b = int(np.clip(max(ends[p], a + 1), 1, chroma.n_frames))
        out[p] = chroma.chroma[:, a:b].mean(axis=1)
    return out


def pulse_rms_db(y: np.ndarray, sr: int, edges: np.ndarray) -> np.ndarray:
    """RMS level (dBFS) of the full mix in every pulse window."""
    levels = np.empty(len(edges) - 1, dtype=np.float64)
    for p in range(len(edges) - 1):
        a = int(np.clip(edges[p] * sr, 0, len(y) - 1))
        b = int(np.clip(edges[p + 1] * sr, a + 1, len(y)))
        segment = y[a:b]
        rms = float(np.sqrt(np.mean(np.square(segment, dtype=np.float64)))) if len(segment) else 0.0
        levels[p] = 20.0 * np.log10(rms + 1e-9)
    return levels


def audio_duration(path: str) -> float:
    import soundfile as sf

    return float(sf.info(path).duration)
