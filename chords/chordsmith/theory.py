"""Chord vocabulary, key estimation and note spelling.

The recognizer works with 12 pitch classes.  Quality is described by the
template that won; power chords ("5") are later completed to a diatonic
triad for display, because a root + fifth carries no third.
"""
from __future__ import annotations

from dataclasses import dataclass

SHARP_NAMES = ["C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"]
FLAT_NAMES = ["C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"]
NOTE_NAMES = SHARP_NAMES  # default spelling for pitch classes / sharp-side keys

# Keys conventionally written with flats (circle-of-fifths signatures).
_FLAT_MAJOR_TONICS = {5, 10, 3, 8, 1, 6}  # F, Bb, Eb, Ab, Db, Gb
_FLAT_MINOR_TONICS = {2, 7, 0, 5, 10, 3, 8}  # D, G, C, F, Bb, Eb, Ab

# Intervals (semitones above the root) and a weight for each chord tone.
# The weight controls how much a weaker colour tone (the seventh) counts.
QUALITY_INTERVALS: dict[str, list[tuple[int, float]]] = {
    "maj": [(0, 1.0), (4, 1.0), (7, 1.0)],
    "min": [(0, 1.0), (3, 1.0), (7, 1.0)],
    "5": [(0, 1.0), (7, 0.8)],  # root dominates: a bare fifth alone must not win
    "7": [(0, 1.0), (4, 1.0), (7, 1.0), (10, 0.55)],
    "m7": [(0, 1.0), (3, 1.0), (7, 1.0), (10, 0.55)],
}

QUALITY_SUFFIX = {"maj": "", "min": "m", "5": "5", "7": "7", "m7": "m7"}

# Krumhansl-Kessler key profiles (C major / C minor rotated).
_MAJOR_PROFILE = [6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88]
_MINOR_PROFILE = [6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17]

MAJOR_SCALE = (0, 2, 4, 5, 7, 9, 11)
NATURAL_MINOR_SCALE = (0, 2, 3, 5, 7, 8, 10)


def prefers_flats(key: "Key") -> bool:
    """Spell Bb/Db/... instead of A#/C#/... for keys with a flat signature."""
    if key.mode == "major":
        return key.tonic in _FLAT_MAJOR_TONICS
    return key.tonic in _FLAT_MINOR_TONICS


def names_for_key(key: "Key") -> list[str]:
    return FLAT_NAMES if prefers_flats(key) else SHARP_NAMES


@dataclass(frozen=True)
class Key:
    tonic: int  # pitch class 0..11
    mode: str  # "major" or "minor"
    confidence: float  # correlation with the key profile, roughly 0..1

    @property
    def name(self) -> str:
        return f"{names_for_key(self)[self.tonic]} {self.mode}"

    @property
    def scale(self) -> set[int]:
        offsets = MAJOR_SCALE if self.mode == "major" else NATURAL_MINOR_SCALE
        return {(self.tonic + step) % 12 for step in offsets}

    def to_dict(self) -> dict:
        return {"name": self.name, "tonic": names_for_key(self)[self.tonic], "mode": self.mode, "confidence": round(self.confidence, 3)}


@dataclass(frozen=True)
class ChordClass:
    index: int
    root: int
    quality: str
    label: str  # e.g. "Em", "D", "E5"


def build_chord_classes(qualities: tuple[str, ...] = ("maj", "min", "5"), use_flats: bool = False) -> list[ChordClass]:
    names = FLAT_NAMES if use_flats else SHARP_NAMES
    classes: list[ChordClass] = []
    for root in range(12):
        for quality in qualities:
            label = names[root] + QUALITY_SUFFIX[quality]
            classes.append(ChordClass(len(classes), root, quality, label))
    return classes


def chord_templates(classes: list[ChordClass]) -> list[list[float]]:
    """Return L2-normalised templates in the same order as *classes*."""
    import numpy as np

    rows = []
    for chord in classes:
        vec = np.zeros(12, dtype=np.float32)
        for interval, weight in QUALITY_INTERVALS[chord.quality]:
            vec[(chord.root + interval) % 12] = weight
        rows.append(vec / (np.linalg.norm(vec) + 1e-12))
    return rows


def estimate_key(chroma_energy: "np.ndarray") -> Key:
    """Estimate a major/minor key from an energy-weighted chroma profile."""
    import numpy as np

    profile = np.asarray(chroma_energy, dtype=np.float64).mean(axis=1)
    profile = profile / (profile.sum() + 1e-12)
    best = (-2.0, 0, "major")
    for mode, template in (("major", _MAJOR_PROFILE), ("minor", _MINOR_PROFILE)):
        for tonic in range(12):
            shifted = np.roll(template, tonic)
            corr = float(np.corrcoef(profile, shifted)[0, 1])
            if corr > best[0]:
                best = (corr, tonic, mode)
    corr, tonic, mode = best
    return Key(tonic=tonic, mode=mode, confidence=max(0.0, corr))


def completes_as(key: Key, root: int, third_evidence: "np.ndarray | None" = None) -> str:
    """Pick the triad quality for a root+fifth sonority.

    A power chord does not contain a third, so its major/minor colour cannot
    be heard from chord tones alone.  We complete it with the third that
    belongs to the estimated key (the usual convention for chord charts of
    rock songs).  If both thirds fit the key, the stronger chroma peak wins.
    """
    scale = key.scale
    major_fits = (root + 4) % 12 in scale
    minor_fits = (root + 3) % 12 in scale
    if major_fits and not minor_fits:
        return "maj"
    if minor_fits and not major_fits:
        return "min"
    if third_evidence is not None:
        maj_energy = float(third_evidence[(root + 4) % 12])
        min_energy = float(third_evidence[(root + 3) % 12])
        if abs(maj_energy - min_energy) > 1e-6:
            return "maj" if maj_energy > min_energy else "min"
    # Truly ambiguous: in a minor key a bare tonic/dominant is usually minor.
    return "min" if key.mode == "minor" else "maj"


def display_label(chord: ChordClass, key: Key, third_evidence: "np.ndarray | None" = None) -> str:
    quality = completes_as(key, chord.root, third_evidence) if chord.quality == "5" else chord.quality
    return names_for_key(key)[chord.root] + QUALITY_SUFFIX[quality]
