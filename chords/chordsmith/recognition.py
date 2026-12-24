"""Chord sequence decoding with a key-aware Viterbi smoother."""
from __future__ import annotations

from dataclasses import dataclass

import numpy as np

from .features import ChromaFeatures, pulse_chroma
from .theory import ChordClass, Key, build_chord_classes, chord_templates, display_label, prefers_flats


@dataclass
class RecognitionParams:
    # "5" (power chords) lets the decoder describe recordings without thirds;
    # the final symbol is completed to a diatonic triad afterwards.
    qualities: tuple[str, ...] = ("maj", "min", "5")
    # None = automatic (see auto_temperature / auto_self_transition below):
    # slower pulse trains have longer analysis windows and often change chord
    # on every pulse, so they get sharper emissions and lighter smoothing.
    temperature: float | None = None
    self_transition: float | None = None
    reference_pulse_sec: float = 0.325  # continuation is scaled with pulse length
    quality_bonus: float = 3.0
    root_penalty: float = 0.0
    energy_gate_db: float = 20.0


@dataclass
class ChordSegment:
    start: float
    end: float
    chord: str  # "Em", "D", "N.C." ...
    confidence: float | None  # None for N.C. (not a sounding chord)
    raw: str | None = None  # winning template before power-chord completion

    @property
    def duration(self) -> float:
        return max(0.0, self.end - self.start)

    def to_dict(self) -> dict:
        return {
            "start": round(float(self.start), 3),
            "end": round(float(self.end), 3),
            "chord": self.chord,
            "confidence": None if self.confidence is None else round(float(self.confidence), 3),
        }


def viterbi(emissions: np.ndarray, p_self: float) -> np.ndarray:
    """Most likely state path with a uniform switch prior.

    Args:
        emissions: (T, K) log-domain-like scores (any constant scaling works).
        p_self: probability of staying in the same state for one pulse.
    """
    t_count, k_count = emissions.shape
    if t_count == 0:
        return np.empty(0, dtype=np.int32)
    if k_count == 1:
        return np.zeros(t_count, dtype=np.int32)
    log_stay = np.log(p_self)
    log_switch = np.log((1.0 - p_self) / (k_count - 1))

    states = np.arange(k_count)
    prev = emissions[0].astype(np.float64).copy()
    prev -= prev.max()
    back = np.zeros((t_count, k_count), dtype=np.int32)
    back[0] = states
    for t in range(1, t_count):
        best_prev = float(prev.max())
        best_state = int(prev.argmax())
        stay = prev + log_stay
        switch = best_prev + log_switch
        do_switch = switch > stay
        cur = np.where(do_switch, switch, stay) + emissions[t]
        back[t] = np.where(do_switch, best_state, states)
        prev = cur - float(cur.max())
    path = np.empty(t_count, dtype=np.int32)
    path[-1] = int(prev.argmax())
    for t in range(t_count - 1, 0, -1):
        path[t - 1] = back[t, path[t]]
    return path


def _softmax(scores: np.ndarray) -> np.ndarray:
    shifted = scores - scores.max(axis=1, keepdims=True)
    exp = np.exp(shifted)
    return exp / exp.sum(axis=1, keepdims=True)


def auto_temperature(edges: np.ndarray) -> float:
    """Pick emission sharpness from the pulse length.

    At ~0.8 s pulses each chroma vector already averages a long window, and a
    score temperature tuned for fast ~0.3 s pulses over-smooths quick chord
    changes.  The cut-off sits between these two regimes.
    """
    if len(edges) < 3:
        return 24.0
    median_dt = float(np.median(np.diff(edges)))
    return 30.0 if median_dt > 0.55 else 24.0


def auto_self_transition(edges: np.ndarray) -> float:
    """Base continuation probability before pulse-length exposure scaling.

    Slow pulses (scores, 6/8, ballads) frequently change harmony on every
    pulse; strong Viterbi stickiness would merge several different chords into
    one. Fast pulses keep the smoother setting tuned on rock/pop recordings.
    """
    if len(edges) < 3:
        return 0.85
    median_dt = float(np.median(np.diff(edges)))
    return 0.40 if median_dt > 0.55 else 0.85


def _active_mask(rms_db: np.ndarray, gate_db: float) -> np.ndarray:
    """Quiet-only gating: keeps intros that are quiet but still musical.

    The relative gate sits a number of dB below the loud part of the track.
    A hard absolute floor prevents a nearly silent file from being treated as
    a continuous chord.
    """
    loudness = float(np.percentile(rms_db, 95))
    gate = max(loudness - gate_db, -60.0)
    return rms_db >= gate


def recognize(
    harmonic_chroma: ChromaFeatures,
    edges: np.ndarray,
    rms_db: np.ndarray,
    key: Key,
    params: RecognitionParams | None = None,
) -> list[ChordSegment]:
    """Recognise chords on the pulse grid.

    ``harmonic_chroma`` (usually the Demucs "other" stem) drives emissions.
    ``rms_db`` comes from the original full mix and gates silent intro/outro
    pulses so that lead-in noise does not get a chord name.
    """
    params = params or RecognitionParams()
    classes: list[ChordClass] = build_chord_classes(params.qualities, use_flats=prefers_flats(key))
    templates = np.asarray(chord_templates(classes), dtype=np.float64)
    n_pulses = len(edges) - 1
    pulse_vectors = pulse_chroma(harmonic_chroma, edges)  # (P, 12), raw energy
    active = _active_mask(rms_db, params.energy_gate_db)

    temperature = params.temperature if params.temperature is not None else auto_temperature(edges)
    base_self = params.self_transition if params.self_transition is not None else auto_self_transition(edges)
    scaled_templates = templates * temperature
    penalties = _quality_penalties(classes, key, params) + _root_penalties(classes, key, params)

    segments: list[ChordSegment] = []
    pulse = 0
    while pulse < n_pulses:
        run_end = pulse + 1
        while run_end < n_pulses and active[run_end] == active[pulse]:
            run_end += 1

        if not active[pulse]:
            segments.append(
                ChordSegment(float(edges[pulse]), float(edges[run_end]), "N.C.", None, None)
            )
            pulse = run_end
            continue

        raw = pulse_vectors[pulse:run_end]
        norms = np.linalg.norm(raw, axis=1, keepdims=True)
        features = raw / np.maximum(norms, 1e-12)
        scores = features @ scaled_templates.T
        scores = scores + penalties[None, :]
        # Keep the expected chord duration roughly constant in seconds:
        # shorter pulses are stickier, long pulses allow quicker changes.
        mean_dt = (float(edges[run_end]) - float(edges[pulse])) / max(1, run_end - pulse)
        exposure = min(2.0, mean_dt / params.reference_pulse_sec)
        p_self = float(np.clip(base_self ** exposure, 0.02, 0.995))
        path = viterbi(scores, p_self)
        probabilities = _softmax(scores)

        # Group consecutive pulses that display as the same chord.
        run_start = pulse
        chosen_display = None
        chosen_raw = None
        confidences: list[float] = []
        for offset in range(run_end - pulse):
            chord = classes[int(path[offset])]
            third_evidence = raw[offset] / (float(raw[offset].max()) + 1e-12)
            label = display_label(chord, key, third_evidence)
            confidence = float(probabilities[offset, int(path[offset])])
            if chosen_display is None:
                chosen_display, chosen_raw = label, chord.label
                confidences = [confidence]
                run_start = pulse + offset
                continue
            if label != chosen_display:
                segments.append(
                    ChordSegment(
                        float(edges[run_start]),
                        float(edges[pulse + offset]),
                        chosen_display,
                        float(np.mean(confidences)),
                        chosen_raw,
                    )
                )
                chosen_display, chosen_raw = label, chord.label
                confidences = [confidence]
                run_start = pulse + offset
            else:
                if chosen_raw != chord.label:
                    # Same displayed triad, different template inside; keep raw
                    # of the first pulse but merge the sounding chord.
                    pass
                confidences.append(confidence)
        if chosen_display is not None:
            segments.append(
                ChordSegment(
                    float(edges[run_start]),
                    float(edges[run_end]),
                    chosen_display,
                    float(np.mean(confidences)),
                    chosen_raw,
                )
            )
        pulse = run_end

    return _merge_display_neighbours(segments)


def _quality_penalties(classes: list[ChordClass], key: Key, params: RecognitionParams) -> np.ndarray:
    penalties = np.zeros(len(classes), dtype=np.float64)
    if params.quality_bonus == 0:
        return penalties
    scale = key.scale
    for chord in classes:
        if chord.quality == "maj" and (chord.root + 4) % 12 not in scale:
            penalties[chord.index] -= params.quality_bonus
        elif chord.quality == "min" and (chord.root + 3) % 12 not in scale:
            penalties[chord.index] -= params.quality_bonus
    return penalties


def _root_penalties(classes: list[ChordClass], key: Key, params: RecognitionParams) -> np.ndarray:
    penalties = np.zeros(len(classes), dtype=np.float64)
    if params.root_penalty == 0:
        return penalties
    scale = key.scale
    for chord in classes:
        if chord.root not in scale:
            penalties[chord.index] -= params.root_penalty
    return penalties


def _merge_display_neighbours(segments: list[ChordSegment]) -> list[ChordSegment]:
    merged: list[ChordSegment] = []
    for seg in segments:
        if merged and merged[-1].chord == seg.chord:
            prev = merged[-1]
            weight_prev = prev.duration if prev.confidence is not None else 0.0
            weight_seg = seg.duration if seg.confidence is not None else 0.0
            if prev.confidence is not None and seg.confidence is not None and weight_prev + weight_seg > 0:
                conf = (prev.confidence * weight_prev + seg.confidence * weight_seg) / (weight_prev + weight_seg)
            else:
                conf = prev.confidence
            merged[-1] = ChordSegment(prev.start, seg.end, prev.chord, conf, prev.raw)
        else:
            merged.append(seg)
    return merged
