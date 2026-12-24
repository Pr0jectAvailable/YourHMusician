"""Static HTML page generation (Quiet Studio palette, no external assets)."""
from __future__ import annotations

import base64
import html
import json
import shutil
from pathlib import Path

from .pipeline import TrackAnalysis

BASE_DIR = Path(__file__).resolve().parent.parent
TEMPLATE_PATH = BASE_DIR / "templates" / "track.html"
FONTS_DIR = BASE_DIR / "assets" / "fonts"

# Fonts are the same open-licensed Literata / Manrope WOFF2 files used by the
# UI prototype (SIL Open Font License).  They are embedded as data URIs so a
# generated page has no external dependencies at all.
_FONT_SPECS = [
    ("Literata", "literata-cyrillic-wght-normal.woff2",
     "U+0301, U+0400-045F, U+0490-0491, U+04B0-04B1, U+2116"),
    ("Literata", "literata-latin-wght-normal.woff2",
     "U+0000-00FF, U+0131, U+0152-0153, U+02BB-02BC, U+02C6, U+02DA, U+02DC, U+0304, U+0308, U+0329, U+2000-206F, U+20AC, U+2122, U+2191, U+2193, U+2212, U+2215, U+FEFF, U+FFFD"),
    ("Manrope", "manrope-cyrillic-wght-normal.woff2",
     "U+0301, U+0400-045F, U+0490-0491, U+04B0-04B1, U+2116"),
    ("Manrope", "manrope-latin-wght-normal.woff2",
     "U+0000-00FF, U+0131, U+0152-0153, U+02BB-02BC, U+02C6, U+02DA, U+02DC, U+0304, U+0308, U+0329, U+2000-206F, U+20AC, U+2122, U+2191, U+2193, U+2212, U+2215, U+FEFF, U+FFFD"),
]


def _font_css() -> str:
    rules = []
    for family, filename, unicode_range in _FONT_SPECS:
        path = FONTS_DIR / filename
        if not path.is_file():
            raise FileNotFoundError(f"Не найден шрифт {path}")
        encoded = base64.b64encode(path.read_bytes()).decode("ascii")
        weight = "200 900" if family == "Literata" else "200 800"
        rules.append(
            "@font-face{"
            f'font-family:"{family}";'
            f'src:url("data:font/woff2;base64,{encoded}") format("woff2");'
            f"font-weight:{weight};font-style:normal;font-display:swap;unicode-range:{unicode_range};"
            "}"
        )
    return "\n".join(rules)


def render_html(analysis: TrackAnalysis, audio_filename: str) -> str:
    template = TEMPLATE_PATH.read_text(encoding="utf-8")
    data = analysis.to_dict()
    payload = json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace("</", "<\\/")
    page_title = f"{analysis.title} — аккорды · YourHMusician"
    if analysis.artist:
        page_title = f"{analysis.title} — {analysis.artist}: аккорды · YourHMusician"
    title_attr = html.escape(page_title, quote=False)
    title_js = json.dumps(page_title, ensure_ascii=False).replace("<", "\\u003c")
    return (
        template.replace("__FONTS_CSS__", _font_css())
        .replace("__PAGE_TITLE__", title_attr)
        .replace("__PAGE_TITLE_JS__", title_js)
        .replace("__AUDIO_SRC__", html.escape(audio_filename, quote=True))
        .replace("__ANALYSIS_JSON__", payload)
    )


def write_track_page(analysis: TrackAnalysis, output_root: str | Path) -> Path:
    """Write ``<output_root>/<slug>/index.html`` and copy the audio beside it."""
    output_dir = Path(output_root).resolve() / analysis.slug
    output_dir.mkdir(parents=True, exist_ok=True)
    suffix = analysis.input_path.suffix.lower() or ".mp3"
    audio_name = f"audio{suffix}"
    target_audio = output_dir / audio_name
    source = analysis.input_path.resolve()
    if not target_audio.exists() or target_audio.stat().st_size != source.stat().st_size:
        shutil.copy2(source, target_audio)
    page = render_html(analysis, audio_name)
    page_path = output_dir / "index.html"
    page_path.write_text(page, encoding="utf-8")
    return page_path
