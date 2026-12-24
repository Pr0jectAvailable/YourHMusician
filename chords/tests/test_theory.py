import numpy as np
import pytest

from chordsmith.theory import (
    ChordClass,
    Key,
    NOTE_NAMES,
    build_chord_classes,
    chord_templates,
    completes_as,
    display_label,
    estimate_key,
)


def test_template_vocabulary_and_normalisation():
    classes = build_chord_classes(("maj", "min", "5"))
    assert len(classes) == 36
    assert {c.label for c in classes} >= {"C", "Em", "D", "E5", "D5"}
    templates = np.asarray(chord_templates(classes))
    assert templates.shape == (36, 12)
    np.testing.assert_allclose(np.linalg.norm(templates, axis=1), 1.0, atol=1e-6)
    for chord, template in zip(classes, templates):
        expected_bins = 3 if chord.quality in ("maj", "min") else 2
        assert int(np.count_nonzero(template > 0)) == expected_bins


def test_key_estimation_major_and_minor_profiles():
    major_c = np.roll([6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88], 0)
    assert estimate_key(major_c[:, None]).name == "C major"
    minor_a = np.roll([6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17], 9)
    key = estimate_key(minor_a[:, None])
    assert (key.tonic, key.mode) == (9, "minor")
    assert key.name == "A minor"


def test_power_chords_are_completed_from_the_key():
    classes = {c.label: c for c in build_chord_classes(("maj", "min", "5"))}

    # E minor: E5 -> Em (minor third G is diatonic), D5 -> D (major third F#).
    e_minor = Key(tonic=4, mode="minor", confidence=0.8)
    assert display_label(classes["E5"], e_minor) == "Em"
    assert display_label(classes["D5"], e_minor) == "D"
    assert display_label(classes["A5"], e_minor) == "Am"
    assert display_label(classes["Em"], e_minor) == "Em"
    assert display_label(classes["D"], e_minor) == "D"

    # C major: C5 -> C, D5 -> Dm, E5 -> Em, G5 -> G.
    c_major = Key(tonic=0, mode="major", confidence=0.8)
    assert display_label(classes["C5"], c_major) == "C"
    assert display_label(classes["D5"], c_major) == "Dm"
    assert display_label(classes["E5"], c_major) == "Em"
    assert display_label(classes["G5"], c_major) == "G"


def test_flat_keys_are_spelled_with_flats():
    # D minor has one flat: the subtonic is Bb, not A#.
    d_minor = Key(tonic=2, mode="minor", confidence=0.8)
    assert d_minor.name == "D minor" and d_minor.to_dict()["tonic"] == "D"
    flat_classes = {c.label: c for c in build_chord_classes(("maj", "min", "5"), use_flats=True)}
    assert {"Dm", "Bb", "Gm", "F", "C", "Am", "Bb5"} <= set(flat_classes)
    assert display_label(flat_classes["Bb5"], d_minor) == "Bb"
    assert display_label(flat_classes["Dm"], d_minor) == "Dm"
    # Even classes built with default sharp labels are displayed key-aware.
    sharp_classes = {c.label: c for c in build_chord_classes(("maj", "min", "5"))}
    assert display_label(sharp_classes["A#5"], d_minor) == "Bb"
    # Sharp-side keys keep sharps.
    e_minor = Key(tonic=4, mode="minor", confidence=0.8)
    assert display_label(sharp_classes["F#5"], e_minor).startswith("F#")
    assert Key(tonic=10, mode="major", confidence=0.8).name == "Bb major"


def test_ambiguous_power_chord_prefers_the_third_that_is_present():
    # In C major both thirds of C# (E and F) fit the scale, so the chroma
    # decides: E in the bass -> C# minor, F in the bass -> Db/C# major.
    key = Key(tonic=0, mode="major", confidence=0.5)
    evidence = np.zeros(12)
    evidence[4] = 0.9  # E = minor third above C#
    assert completes_as(key, 1, evidence) == "min"
    evidence[:] = 0.0
    evidence[5] = 0.9  # F = major third above C#
    assert completes_as(key, 1, evidence) == "maj"
    assert NOTE_NAMES[4] == "E"


def test_chord_class_is_immutable_value():
    chord = ChordClass(index=1, root=4, quality="min", label="Em")
    with pytest.raises(Exception):
        chord.label = "E"  # type: ignore[misc]
