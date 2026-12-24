"""Optional Demucs source separation with an on-disk stem cache."""
from __future__ import annotations

import hashlib
import os
import re
import shutil
import subprocess
import sys
import time
from dataclasses import dataclass
from pathlib import Path

STEMS = ("drums", "bass", "other", "vocals")


class StemSeparationError(RuntimeError):
    pass


@dataclass
class StemSet:
    directory: Path
    other: Path
    bass: Path | None
    model: str
    cached: bool

    def as_dict(self) -> dict:
        return {
            "model": self.model,
            "cached": self.cached,
            "directory": str(self.directory),
            "files": {p.stem: p.name for p in self.directory.glob("*.wav")},
        }


def content_fingerprint(path: Path) -> str:
    """Short content hash so a replaced file with the same name is not stale."""
    digest = hashlib.sha1()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()[:10]


def track_cache_key(input_path: Path) -> str:
    safe = re.sub(r"[^\w .-]+", "_", input_path.stem, flags=re.UNICODE).strip(" .") or "track"
    return f"{safe}-{content_fingerprint(input_path)}"


def stems_directory(cache_dir: Path, model: str, track_key: str) -> Path:
    return cache_dir / "stems" / model / track_key


def separate_stems(
    input_path: Path,
    cache_dir: Path,
    model: str = "htdemucs",
    device: str = "cpu",
    shifts: int = 1,
    jobs: int = 1,
    segment: int = 7,
    log=print,
) -> StemSet:
    """Return Demucs stems for *input_path*, reusing a previous run if present."""
    input_path = input_path.resolve()
    track_key = track_cache_key(input_path)
    directory = stems_directory(cache_dir, model, track_key)
    if (directory / "other.wav").is_file() and (directory / "other.wav").stat().st_size > 1024:
        log("   стемы найдены в кэше — повторное разделение не нужно")
        return StemSet(directory, directory / "other.wav", _existing(directory / "bass.wav"), model, True)

    try:
        import demucs  # noqa: F401
    except Exception as exc:  # pragma: no cover - depends on optional packages
        raise StemSeparationError(
            "Demucs не установлен. Установите зависимости из requirements.txt "
            "или запустите с --no-separate (анализ по полному миксу)."
        ) from exc

    cache_dir.mkdir(parents=True, exist_ok=True)
    command = [
        sys.executable,
        "-m",
        "demucs",
        "-n",
        model,
        "--out",
        str(cache_dir / "stems"),
        "--shifts",
        str(shifts),
        "-j",
        str(jobs),
        "--segment",
        str(segment),
        "--device",
        device,
        str(input_path),
    ]
    env = dict(os.environ)
    env.setdefault("PYTHONIOENCODING", "utf-8")
    log(f"   Demucs ({model}, {device}): выделяю вокал, ударные, бас и остальные инструменты…")
    started = time.time()
    try:
        proc = subprocess.run(
            command,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding="utf-8",
            errors="replace",
            env=env,
            timeout=3600,
        )
    except subprocess.TimeoutExpired as exc:
        raise StemSeparationError("Demucs не завершился за час.") from exc
    if proc.returncode != 0:
        tail = "\n".join((proc.stdout or "").strip().splitlines()[-25:])
        raise StemSeparationError(f"Demucs завершился с ошибкой (код {proc.returncode}):\n{tail}")

    # Demucs names its output folder after the input stem.  Move it under the
    # content-addressed key so edits/replacements of the source never reuse
    # stale stems (and two different files with one name do not collide).
    raw_directory = cache_dir / "stems" / model / input_path.stem
    if raw_directory != directory and raw_directory.is_dir():
        if directory.exists():
            shutil.rmtree(directory)
        raw_directory.replace(directory)

    other = directory / "other.wav"
    if not other.is_file():
        raise StemSeparationError(f"Demucs не создал ожидаемый файл {other}")
    log(f"   разделение заняло {time.time() - started:.0f} с")
    return StemSet(directory, other, _existing(directory / "bass.wav"), model, False)


def _existing(path: Path) -> Path | None:
    return path if path.is_file() and path.stat().st_size > 1024 else None
