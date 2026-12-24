"""JSON output for later integration with the main application."""
from __future__ import annotations

import json
from pathlib import Path

from .pipeline import TrackAnalysis


def write_json(analysis: TrackAnalysis, output_root: str | Path) -> Path:
    output_root = Path(output_root).resolve()
    output_root.mkdir(parents=True, exist_ok=True)
    target = output_root / f"{analysis.slug}.json"
    tmp = target.with_suffix(".json.tmp")
    tmp.write_text(json.dumps(analysis.to_dict(), ensure_ascii=False, indent=2), encoding="utf-8")
    tmp.replace(target)
    return target
