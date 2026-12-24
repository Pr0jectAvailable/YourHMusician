import json
import re
from pathlib import Path

import pytest

from chordsmith.export import write_json
from chordsmith.htmlgen import render_html, write_track_page
from chordsmith.pipeline import AnalysisOptions, analyze_file, slugify, split_track_name

from .synth_utils import write_progression_wav


@pytest.fixture(scope="module")
def synthetic_analysis(tmp_path_factory):
    work = tmp_path_factory.mktemp("synth")
    audio = write_progression_wav(work / "Synth Artist - Four Chords.wav", each_sec=3.0, clicks=True)
    return analyze_file(
        audio,
        cache_dir=work / "cache",
        options=AnalysisOptions(engine="mix", allow_fallback=True),
        log=lambda *args, **kwargs: None,
    )


def test_slugify_and_name_parsing():
    assert slugify("Doors - Break on through") == "doors-break-on-through"
    assert slugify("Кино - Звезда по имени Солнце") == "kino-zvezda-po-imeni-solntse"
    assert slugify("!!!") .startswith("track-")
    assert split_track_name("Doors - Break on through") == ("Doors", "Break on through")
    assert split_track_name("03_Artist_Name_-_Song_Title") == ("Artist Name", "Song Title")
    assert split_track_name("Просто название") == (None, "Просто название")


def test_fast_pipeline_end_to_end_on_synthetic_recording(synthetic_analysis):
    analysis = synthetic_analysis
    assert analysis.artist == "Synth Artist"
    assert analysis.title == "Four Chords"
    assert analysis.key.name == "C major"
    assert analysis.engine_used == "mix"
    assert analysis.stems is None
    assert analysis.duration == pytest.approx(12.0, abs=0.1)
    assert len(analysis.chords) >= 4
    sounding = [s for s in analysis.chords if s.chord != "N.C."]
    # Each chord lasts ~3 seconds and the progression order is preserved.
    midpoints = [analysis.chords[0].start + 1.5, analysis.chords[0].start + 4.5,
                 analysis.chords[0].start + 7.5, analysis.chords[0].start + 10.5]
    detected = []
    for t in midpoints:
        seg = next(s for s in analysis.chords if s.start <= t < s.end or (s is analysis.chords[-1] and t >= s.start))
        detected.append(seg.chord)
    assert detected == ["C", "G", "Am", "F"]
    assert {s.chord for s in sounding} <= {"C", "G", "Am", "F", "N.C."}


def test_json_and_html_outputs(synthetic_analysis, tmp_path):
    out = tmp_path / "out"
    json_path = write_json(synthetic_analysis, out)
    page_path = write_track_page(synthetic_analysis, out)
    assert json_path == out / "synth-artist-four-chords.json"
    assert page_path == out / "synth-artist-four-chords" / "index.html"
    assert (out / "synth-artist-four-chords" / "audio.wav").is_file()

    data = json.loads(json_path.read_text(encoding="utf-8"))
    assert data["schema_version"] == 1
    assert data["track"]["title"] == "Four Chords"
    assert data["track"]["artist"] == "Synth Artist"
    assert data["key"]["name"] == "C major"
    assert data["analysis"]["disclaimer"]
    assert len(data["chords"]) == len(synthetic_analysis.chords)
    for chord in data["chords"]:
        assert {"start", "end", "chord", "confidence"} <= set(chord)
        assert chord["end"] >= chord["start"]
        if chord["chord"] != "N.C.":
            assert 0.0 < chord["confidence"] <= 1.0
    assert "beats" in data and len(data["beats"]) > 10

    html_text = page_path.read_text(encoding="utf-8")
    assert "__PAGE_TITLE__" not in html_text and "__FONTS_CSS__" not in html_text and "__ANALYSIS_JSON__" not in html_text
    assert "data:font/woff2;base64," in html_text
    assert 'src="audio.wav"' in html_text
    assert "Аккорды распознаны автоматически" in html_text
    assert "http://" not in html_text and "https://" not in html_text  # fully offline page
    # Two playback layers with a separate volume control for each.
    for control_id in ("music-volume", "music-volume-value", "guitar-volume", "guitar-volume-value", "guitar-sub"):
        assert f'id="{control_id}"' in html_text
    assert "Музыка" in html_text and "Эмуляция гитары" in html_text
    assert "window.chordsPlayer" in html_text and "Karplus" in html_text
    match = re.search(r'<script id="analysis-data" type="application/json">(.*?)</script>', html_text, re.S)
    assert match, "embedded analysis JSON is missing"
    embedded = json.loads(match.group(1).replace("<\\/", "</"))
    assert embedded["chords"] == data["chords"]
    assert embedded["track"]["source_file"] == "Synth Artist - Four Chords.wav"

    # render_html is pure and returns the same document for the same inputs.
    assert render_html(synthetic_analysis, "audio.wav") == html_text


def test_missing_input_file_is_reported(tmp_path):
    from chordsmith.recognition import RecognitionParams

    with pytest.raises(FileNotFoundError):
        analyze_file(tmp_path / "nope.mp3", cache_dir=tmp_path / "cache", options=AnalysisOptions(engine="mix"))
    params = RecognitionParams()
    assert params.qualities == ("maj", "min", "5")
    assert params.temperature is None and params.self_transition is None  # automatic regimes
