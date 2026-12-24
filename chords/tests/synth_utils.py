"""Small deterministic synthetic recordings used by the tests."""
from __future__ import annotations

from pathlib import Path

import numpy as np
import soundfile as sf

SR = 22050

# (bass note, chord notes) in MIDI numbers: C major, G major, A minor, F major.
FOUR_CHORDS = [
    ([48, 52, 55], 36),
    ([55, 59, 62], 43),
    ([57, 60, 64], 45),
    ([53, 57, 60], 41),
]
EXPECTED_FOUR_CHORDS = ["C", "G", "Am", "F"]


def _midi_to_hz(midi: float) -> float:
    return 440.0 * 2.0 ** ((midi - 69.0) / 12.0)


def _tone(freq: float, duration: float, amp: float, sr: int) -> np.ndarray:
    t = np.arange(int(duration * sr)) / sr
    wave = np.zeros_like(t)
    for harmonic, gain in ((1, 1.0), (2, 0.45), (3, 0.22), (4, 0.12)):
        wave += gain * np.sin(2 * np.pi * freq * harmonic * t + 0.3 * harmonic)
    attack = np.minimum(1.0, t / 0.03)
    release = np.minimum(1.0, (duration - t) / 0.05)
    return amp * wave * attack * release


def synthesized_progression(each_sec: float = 3.0, sr: int = SR, clicks: bool = False) -> np.ndarray:
    """Mono float32 audio with four sustained chords and soft organ-like tones."""
    blocks = []
    for chord_notes, bass in FOUR_CHORDS:
        length = int(each_sec * sr)
        block = np.zeros(length, dtype=np.float64)
        for note in chord_notes:
            block += _tone(_midi_to_hz(note), each_sec, 0.22, sr)
        block += _tone(_midi_to_hz(bass), each_sec, 0.35, sr)
        blocks.append(block)
    audio = np.concatenate(blocks)
    if clicks:
        n_clicks = int(len(audio) / sr / 0.5)
        click_len = int(0.03 * sr)
        t = np.arange(click_len) / sr
        click = 0.3 * np.sin(2 * np.pi * 2000 * t) * np.exp(-t * 120)
        for k in range(n_clicks):
            start = int(k * 0.5 * sr)
            audio[start:start + click_len] += click
        audio /= max(1.0, float(np.abs(audio).max()) / 0.9)
    return audio.astype(np.float32)


def write_progression_wav(path: str | Path, each_sec: float = 3.0, clicks: bool = True, sr: int = SR) -> Path:
    path = Path(path)
    mono = synthesized_progression(each_sec=each_sec, sr=sr, clicks=clicks)
    stereo = np.stack([mono, mono], axis=1).astype(np.float32)
    sf.write(str(path), stereo, sr)
    return path
