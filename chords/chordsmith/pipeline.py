"""High-level analysis pipeline: file in, chord timeline out."""
from __future__ import annotations

import hashlib
import re
import time
from dataclasses import dataclass, field
from datetime import datetime, timezone
from pathlib import Path

import librosa
import numpy as np
import soundfile as sf

from . import features
from .recognition import ChordSegment, RecognitionParams, recognize
from .stems import StemSeparationError, StemSet, separate_stems
from .theory import Key, estimate_key

SUPPORTED_HINT = "Поддерживаются форматы, которые читают librosa/soundfile (mp3, wav, flac, ogg, m4a…)."

_TRANSLIT = {
    "а": "a", "б": "b", "в": "v", "г": "g", "д": "d", "е": "e", "ё": "yo", "ж": "zh", "з": "z",
    "и": "i", "й": "y", "к": "k", "л": "l", "м": "m", "н": "n", "о": "o", "п": "p", "р": "r",
    "с": "s", "т": "t", "у": "u", "ф": "f", "х": "h", "ц": "ts", "ч": "ch", "ш": "sh", "щ": "sch",
    "ъ": "", "ы": "y", "ь": "", "э": "e", "ю": "yu", "я": "ya",
}


def slugify(text: str) -> str:
    lowered = text.lower()
    latin = "".join(_TRANSLIT.get(ch, ch) for ch in lowered)
    slug = re.sub(r"[^a-z0-9]+", "-", latin).strip("-")
    return slug or "track-" + hashlib.sha1(text.encode("utf-8")).hexdigest()[:8]


def split_track_name(stem: str) -> tuple[str | None, str]:
    """'Artist - Title' -> ('Artist', 'Title'); otherwise just a title."""
    cleaned = re.sub(r"^\d{1,3}[\s._-]+", "", stem).replace("_", " ").strip()
    cleaned = re.sub(r"\s+", " ", cleaned)
    if " - " in cleaned:
        artist, title = cleaned.split(" - ", 1)
        return artist.strip() or None, title.strip() or cleaned
    return None, cleaned or stem


@dataclass
class AnalysisOptions:
    engine: str = "demucs"  # "demucs" (heavy, better isolation) or "mix" (fast fallback)
    model: str = "htdemucs"
    device: str = "cpu"
    shifts: int = 1
    jobs: int = 1
    allow_fallback: bool = True
    params: RecognitionParams = field(default_factory=RecognitionParams)


@dataclass
class TrackAnalysis:
    input_path: Path
    title: str
    artist: str | None
    slug: str
    duration: float
    key: Key
    tempo_bpm: float
    beats: list[float]
    chords: list[ChordSegment]
    engine_used: str
    stem_model: str | None
    stems: StemSet | None
    elapsed_sec: float
    audio_info: dict

    def to_dict(self) -> dict:
        chord_dicts = [seg.to_dict() for seg in self.chords]
        sounding = [seg for seg in self.chords if seg.chord != "N.C."]
        durations: dict[str, float] = {}
        for seg in sounding:
            durations[seg.chord] = durations.get(seg.chord, 0.0) + seg.duration
        total_sounding = sum(durations.values()) or 1.0
        confidences = [seg.confidence for seg in sounding if seg.confidence is not None]
        return {
            "schema_version": 1,
            "generated_at": datetime.now(timezone.utc).replace(microsecond=0).isoformat(),
            "track": {
                "title": self.title,
                "artist": self.artist,
                "source_file": self.input_path.name,
                "duration_sec": round(self.duration, 3),
                "audio": self.audio_info,
            },
            "analysis": {
                "engine": self.engine_used,
                "stem_model": self.stem_model,
                "elapsed_sec": round(self.elapsed_sec, 2),
                "tempo_bpm": round(self.tempo_bpm, 2),
                "disclaimer": "Аккорды распознаны автоматически и могут содержать ошибки.",
            },
            "key": self.key.to_dict(),
            "beats": [round(b, 3) for b in self.beats],
            "chords": chord_dicts,
            "summary": {
                "segments": len(chord_dicts),
                "sounding_segments": len(sounding),
                "unique_chords": sorted(durations, key=durations.get, reverse=True),
                "chord_time_share": {k: round(v / total_sounding, 3) for k, v in sorted(durations.items(), key=lambda kv: -kv[1])},
                "mean_confidence": round(float(np.mean(confidences)), 3) if confidences else None,
            },
        }


def analyze_file(
    input_path: str | Path,
    cache_dir: str | Path,
    options: AnalysisOptions | None = None,
    log=print,
) -> TrackAnalysis:
    options = options or AnalysisOptions()
    input_path = Path(input_path).resolve()
    cache_dir = Path(cache_dir).resolve()
    if not input_path.is_file():
        raise FileNotFoundError(f"Аудиофайл не найден: {input_path}")
    started = time.time()
    log(f"▶ {input_path.name}")

    log("   декодирую аудио и считаю доли…")
    full_y = features.load_mono(str(input_path))
    duration = len(full_y) / features.SR
    grid = features.extract_pulse_grid(full_y, features.SR, duration)
    rms_db = features.pulse_rms_db(full_y, features.SR, grid.edges)
    log(f"   темп ≈ {grid.tempo_bpm:.1f} уд/мин, импульсов: {grid.count}, длительность {_fmt_duration(duration)}")

    stems: StemSet | None = None
    engine_used = options.engine
    harmonic_chroma = None
    if options.engine == "demucs":
        try:
            stems = separate_stems(
                input_path,
                cache_dir=cache_dir,
                model=options.model,
                device=options.device,
                shifts=options.shifts,
                jobs=options.jobs,
                log=log,
            )
            log("   считаю энергетическую хромограмму гармонических инструментов…")
            other_y = features.load_mono(str(stems.other))
            harmonic_chroma = features.energy_chroma(other_y)
            engine_used = f"demucs:{stems.model}/other + key-aware HMM"
        except StemSeparationError as exc:
            if not options.allow_fallback:
                raise
            log(f"   ⚠ разделение недоступно ({exc}). Откатываюсь на быстрый режим по полному миксу.")
            stems = None
            engine_used = "mix-fallback"
    if harmonic_chroma is None:
        if engine_used == "demucs":
            engine_used = "mix"
        log("   выделяю гармоническую составляющую полного микса…")
        harmonic_y = librosa.effects.harmonic(full_y, margin=2.0)
        harmonic_chroma = features.energy_chroma(harmonic_y)

    log("   оцениваю тональность и распознаю аккорды…")
    key = estimate_key(harmonic_chroma.chroma)
    chords = recognize(harmonic_chroma, grid.edges, rms_db, key, options.params)

    artist, title = split_track_name(input_path.stem)
    info = sf.info(str(input_path))
    audio_info = {
        "format": info.format,
        "subtype": info.subtype,
        "sample_rate": info.samplerate,
        "channels": info.channels,
    }
    elapsed = time.time() - started
    log(f"   готово: {key.name}, аккордовых сегментов {sum(1 for c in chords if c.chord != 'N.C.')}, время анализа {elapsed:.1f} с")
    return TrackAnalysis(
        input_path=input_path,
        title=title,
        artist=artist,
        slug=slugify(input_path.stem),
        duration=duration,
        key=key,
        tempo_bpm=grid.tempo_bpm,
        beats=[float(b) for b in grid.tracked_beats],
        chords=chords,
        engine_used=engine_used,
        stem_model=stems.model if stems else None,
        stems=stems,
        elapsed_sec=elapsed,
        audio_info=audio_info,
    )


def _fmt_duration(seconds: float) -> str:
    total = int(round(seconds))
    return f"{total // 60}:{total % 60:02d}"
