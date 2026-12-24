import numpy as np

from chordsmith import features
from chordsmith.recognition import RecognitionParams, auto_self_transition, auto_temperature, recognize, viterbi
from chordsmith.theory import estimate_key

from .synth_utils import EXPECTED_FOUR_CHORDS, SR, synthesized_progression


def test_viterbi_ignores_a_short_tempting_glitch():
    # State 0 is right for the first and last pulses; the middle pulse briefly
    # prefers state 1 but not enough to pay for two transitions.
    scores = np.array([[5.0, 0.0], [0.0, 1.5], [5.0, 0.0]])
    path = viterbi(scores, p_self=0.9)
    assert list(path) == [0, 0, 0]


def test_automatic_regimes_follow_pulse_length():
    fast = np.arange(0.0, 10.0, 0.325)
    slow = np.arange(0.0, 10.0, 0.84)
    assert auto_temperature(fast) == 24.0 and auto_self_transition(fast) == 0.85
    assert auto_temperature(slow) == 30.0 and auto_self_transition(slow) == 0.40
    assert auto_temperature(np.array([0.0, 0.5])) == 24.0


def test_viterbi_single_state_and_empty():
    assert list(viterbi(np.zeros((3, 1)), 0.8)) == [0, 0, 0]
    assert list(viterbi(np.zeros((0, 4)), 0.8)) == []


def test_synthetic_progression_is_recognised_with_fixed_pulse_grid():
    y = synthesized_progression(each_sec=2.0, clicks=False)
    duration = len(y) / SR
    chroma = features.energy_chroma(y)
    edges = np.arange(0.0, duration + 1e-6, 0.5)
    rms_db = features.pulse_rms_db(y, SR, edges)
    key = estimate_key(chroma.chroma)
    assert key.name == "C major"

    segments = recognize(chroma, edges, rms_db, key, RecognitionParams())
    sounding = [s for s in segments if s.chord != "N.C."]
    assert len(sounding) == 4
    assert [s.chord for s in sounding] == EXPECTED_FOUR_CHORDS
    for seg, expected in zip(sounding, EXPECTED_FOUR_CHORDS):
        midpoint = (seg.start + seg.end) / 2
        actual = next(s.chord for s in segments if s.start <= midpoint < s.end)
        assert actual == expected
        assert seg.start == 0.0 or seg.start > 0.0
        assert seg.duration > 1.5
        assert seg.confidence is not None and 0.2 < seg.confidence <= 1.0


def test_quiet_intro_and_outro_become_no_chord_segments():
    y = synthesized_progression(each_sec=2.0, clicks=False)
    silence = np.zeros(SR, dtype=np.float32)  # one second of silence on both sides
    padded = np.concatenate([silence, y, silence])
    duration = len(padded) / SR
    chroma = features.energy_chroma(padded)
    edges = np.arange(0.0, duration + 1e-6, 0.5)
    rms_db = features.pulse_rms_db(padded, SR, edges)
    key = estimate_key(chroma.chroma)
    segments = recognize(chroma, edges, rms_db, key, RecognitionParams())
    assert segments[0].chord == "N.C." and segments[0].confidence is None
    assert segments[-1].chord == "N.C."
    assert segments[0].start == 0.0 and abs(segments[-1].end - duration) < 1e-3
    assert [s.chord for s in segments if s.chord != "N.C."] == EXPECTED_FOUR_CHORDS
    # Quiet-only gating must not turn the intro into a chord.
    assert segments[0].end >= 0.9


def test_pulse_grid_covers_the_whole_file():
    y = synthesized_progression(each_sec=1.0, clicks=True)
    duration = len(y) / SR
    grid = features.extract_pulse_grid(y, SR, duration)
    assert grid.edges[0] == 0.0
    assert abs(grid.edges[-1] - duration) < 1e-3
    assert np.all(np.diff(grid.edges) > 0)
    assert grid.tempo_bpm > 0
    assert len(features.pulse_rms_db(y, SR, grid.edges)) == grid.count
