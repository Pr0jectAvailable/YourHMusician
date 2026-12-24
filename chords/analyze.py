#!/usr/bin/env python3
"""Convert audio files into chord timelines and a synced HTML player.

Examples (run from the ``chords`` directory):
    python analyze.py                              # every audio file in ../music
    python analyze.py "../music/Doors - Break on through.mp3"
    python analyze.py --fast                       # skip Demucs, analyse full mix
    python analyze.py --no-html --out-dir out      # JSON only
"""
from __future__ import annotations

import argparse
import sys
import time
import webbrowser
from pathlib import Path

HERE = Path(__file__).resolve().parent
if str(HERE) not in sys.path:
    sys.path.insert(0, str(HERE))

from chordsmith import __version__  # noqa: E402
from chordsmith.export import write_json  # noqa: E402
from chordsmith.htmlgen import write_track_page  # noqa: E402
from chordsmith.pipeline import AnalysisOptions, analyze_file, split_track_name  # noqa: E402
from chordsmith.recognition import RecognitionParams  # noqa: E402

AUDIO_EXTENSIONS = {".mp3", ".wav", ".flac", ".ogg", ".oga", ".m4a", ".aac", ".opus", ".aiff", ".aif"}
DEFAULT_MUSIC_DIR = HERE.parent / "music"
DEFAULT_OUT_DIR = HERE / "out"
DEFAULT_CACHE_DIR = HERE / ".cache"


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="analyze.py",
        description="YourHMusician · экспериментальный разбор аудио на аккорды с HTML-плеером.",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog=__doc__,
    )
    parser.add_argument("inputs", nargs="*", help="аудиофайлы или папки; по умолчанию ../music")
    parser.add_argument("--out-dir", default=str(DEFAULT_OUT_DIR), help="куда складывать out/<трек>.json и out/<трек>/index.html")
    parser.add_argument("--cache-dir", default=str(DEFAULT_CACHE_DIR), help="кэш стемов Demucs")
    parser.add_argument("--engine", choices=("demucs", "mix"), default="demucs",
                        help="demucs: разделение на инструменты + анализ 'other' (качественнее, тяжелее); mix: быстрый анализ полного микса")
    parser.add_argument("--fast", action="store_true", help="то же, что --engine mix")
    parser.add_argument("--model", default="htdemucs", help="модель Demucs (по умолчанию htdemucs)")
    parser.add_argument("--device", default="cpu", help="устройство для Demucs: cpu или cuda")
    parser.add_argument("--shifts", type=int, default=1, help="Demucs shifts (качество/время)")
    parser.add_argument("--jobs", type=int, default=1, help="число параллельных воркеров Demucs")
    parser.add_argument("--no-fallback", action="store_true", help="не откатываться на анализ полного микса, если Demucs не сработал")
    parser.add_argument("--no-html", action="store_true", help="не генерировать HTML-страницу")
    parser.add_argument("--no-json", action="store_true", help="не сохранять JSON")
    parser.add_argument("--open", action="store_true", help="открыть готовую страницу в браузере (для одного файла)")
    parser.add_argument("--gate-db", type=float, default=None, help="порог тишины в дБ ниже громких участков (по умолчанию 20)")
    parser.add_argument("--temperature", type=float, default=None, help="резкость выбора аккордов (по умолчанию авто: 24 для быстрых пульсов, 30 для медленных)")
    parser.add_argument("--stickiness", type=float, default=None, help="базовая вероятность удержать аккорд 0..1 (по умолчанию авто: 0.85 для быстрых пульсов, 0.40 для медленных)")
    parser.add_argument("--version", action="version", version=f"chordsmith {__version__}")
    return parser


def _short_title(artist: str | None, title: str) -> str:
    return f"{artist} — {title}" if artist else title


def main(argv: list[str] | None = None) -> int:
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(errors="replace")
        except Exception:
            pass
    args = build_parser().parse_args(argv)
    inputs = [Path(p) for p in args.inputs] or [DEFAULT_MUSIC_DIR]
    out_dir = Path(args.out_dir).resolve()
    cache_dir = Path(args.cache_dir).resolve()

    files: list[Path] = []
    for item in inputs:
        if not item.exists():
            print(f"⚠ не найдено: {item}", file=sys.stderr)
            continue
        if item.is_dir():
            found = sorted(p for p in item.iterdir() if p.is_file() and p.suffix.lower() in AUDIO_EXTENSIONS)
            files.extend(found)
        elif item.is_file():
            files.append(item)
        else:
            print(f"⚠ пропускаю (не файл и не папка): {item}", file=sys.stderr)
    # Stable de-duplication while keeping the order of discovery.
    seen: set[Path] = set()
    unique_files = []
    for file in files:
        resolved = file.resolve()
        if resolved not in seen:
            seen.add(resolved)
            unique_files.append(resolved)
    files = unique_files

    if not files:
        print("Нет аудиофайлов для обработки. Положите музыку в ../music или передайте файл аргументом.", file=sys.stderr)
        return 2

    params = RecognitionParams(temperature=args.temperature, self_transition=args.stickiness)
    if args.gate_db is not None:
        params.energy_gate_db = args.gate_db
    options = AnalysisOptions(
        engine="mix" if args.fast else args.engine,
        model=args.model,
        device=args.device,
        shifts=args.shifts,
        jobs=args.jobs,
        allow_fallback=not args.no_fallback,
        params=params,
    )

    print(f"YourHMusician · разбор аккордов {__version__}")
    print(f"Файлов: {len(files)} · движок: {options.engine} · результаты: {out_dir}\n")
    started = time.time()
    ok = 0
    failed = 0
    last_page: Path | None = None
    for index, file in enumerate(files, start=1):
        if len(files) > 1:
            print(f"[{index}/{len(files)}] {file.name}")
        try:
            analysis = analyze_file(file, cache_dir=cache_dir, options=options)
            json_path = None if args.no_json else write_json(analysis, out_dir)
            page_path = None if args.no_html else write_track_page(analysis, out_dir)
            last_page = page_path
            ok += 1
            summary = analysis.to_dict()["summary"]
            print(f"   {analysis.artist + ' — ' if analysis.artist else ''}{analysis.title}")
            print(f"   тональность: {analysis.key.name}; темп ≈ {analysis.tempo_bpm:.1f} BPM; аккорды: {', '.join(summary['unique_chords'])}")
            if json_path:
                print(f"   JSON:  {json_path}")
            if page_path:
                print(f"   HTML:  {page_path}")
            print()
        except Exception as exc:  # keep processing the remaining files
            failed += 1
            print(f"   ✖ не удалось обработать {file.name}: {exc}\n", file=sys.stderr)

    elapsed = time.time() - started
    print(f"Готово: {ok} из {len(files)} за {elapsed:.1f} с" + (f", ошибок: {failed}" if failed else ""))
    if args.open and ok == 1 and last_page is not None:
        webbrowser.open(last_page.as_uri())
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
