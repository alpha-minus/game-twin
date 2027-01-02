"""Check the staged tutorial release against the timeline, APK index and duration labels."""

from hashlib import sha256
import json
import subprocess
from xml.etree import ElementTree

from render import FPS, load
from scenes import ROOT

ASSETS = ROOT / "app/src/main/assets"
VIDEO = ROOT / "tutorials/v1"


def verify(name, cues, entry, labels, readme):
    path = VIDEO / f"{name}.mp4"
    probe = json.loads(
        subprocess.check_output(
            ["ffprobe", "-v", "error", "-show_streams", "-show_format", "-of", "json", str(path)]
        )
    )
    (stream,) = probe["streams"]
    assert stream["codec_name"] == "h264" and stream["pix_fmt"] == "yuv420p", name
    assert (stream["width"], stream["height"]) == (960, 864), name
    assert stream["avg_frame_rate"] == f"{FPS}/1", name
    starts = {}
    seconds = 0
    for cue in cues:
        starts.setdefault(cue.chapter, seconds)
        seconds += cue.seconds
    assert int(stream["nb_frames"]) == seconds * FPS, name
    assert abs(float(probe["format"]["duration"]) - seconds) < 0.01, name
    duration = f"{seconds // 60}:{seconds % 60:02}"
    assert (
        f"{duration}](tutorials/v1/{name}.mp4)" in readme
        or f"{duration})](tutorials/v1/{name}.mp4)" in readme
    ), name
    assert entry["bytes"] == path.stat().st_size <= 32_000_000, name
    assert entry["sha256"] == sha256(path.read_bytes()).hexdigest(), name
    revision, media_path = entry["path"].split("/", 1)
    assert media_path == str(path.relative_to(ROOT)), name
    assert (
        subprocess.check_output(["git", "show", f"{revision}:{media_path}"], cwd=ROOT)
        == path.read_bytes()
    ), name
    if name.startswith("preview_"):
        series = "metro-droid-v5" if name == "preview_guides" else "metro-droid-v4"
        assert entry["series"] == series, name
    else:
        chapters = ASSETS / f"{name}.tsv"
        assert entry["chapters"] == sha256(chapters.read_bytes()).hexdigest(), name
        assert chapters.read_text() == "".join(
            f"{at}\t{title}\n" for title, at in starts.items()
        ), name
        assert labels[name].endswith(" · " + duration), name
        packets = json.loads(
            subprocess.check_output(
                [
                    "ffprobe",
                    "-v",
                    "error",
                    "-show_packets",
                    "-show_entries",
                    "packet=pts_time,flags",
                    "-of",
                    "json",
                    str(path),
                ]
            )
        )["packets"]
        keys = {float(p["pts_time"]) for p in packets if "K" in p["flags"]}
        assert set(starts.values()) <= keys, name
    print(name, duration, path.stat().st_size, "bytes")


if __name__ == "__main__":
    labels = {
        s.attrib["name"]: s.text
        for s in ElementTree.parse(ROOT / "app/src/main/res/values/strings.xml").findall("string")
    }
    index = json.loads((ASSETS / "tutorials-v1.json").read_text())
    lessons = load()
    assert len(lessons) == 11 and lessons.keys() == index.keys()
    for name, cues in lessons.items():
        verify(name, cues, index[name], labels, (ROOT / "README.md").read_text())
