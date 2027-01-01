"""Build the eleven silent lessons from Compose captures and shared storyboards."""

import argparse
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path
import subprocess

from PIL import Image, ImageDraw, ImageFont

from scenes import HERE, CAPTURES, backdrop
from story import frame_at

FPS = 24
ACCENT = "#c9afff"


@dataclass
class Cue:
    seconds: int
    scene: str
    caption: str
    gesture: str
    focus: str
    chapter: str


def load():
    lessons = {}
    for raw in (HERE / "lessons.tsv").read_text().splitlines():
        if not raw or raw.startswith("#"):
            continue
        if raw.startswith("["):
            lesson = raw[1:-1]
            cues = lessons[lesson] = []
            chapter = ""
        elif raw.startswith("@"):
            chapter = raw[1:]
        else:
            fields = raw.split("\t")
            if not 3 <= len(fields) <= 5:
                raise ValueError(f"Bad cue in {lesson}: {raw}")
            duration, scene, caption, gesture, focus = (fields + ["", ""])[:5]
            assert chapter and caption and int(duration) >= 1
            cues.append(Cue(int(duration), scene, caption, gesture, focus, chapter))
    return lessons


@lru_cache(None)
def font(size):
    return ImageFont.truetype("NotoSans-Bold.ttf", size)


def caption(cue, index, preview):
    band = Image.new("RGB", (960, 144), "#13111f")
    d = ImageDraw.Draw(band)
    d.line((0, 0, 960, 0), "#514267", 2)
    if preview:
        d.rounded_rectangle((36, 24, 45, 46), 4, ACCENT)
        x = 61
    else:
        d.rounded_rectangle((35, 18, 88, 52), 9, "#392c55")
        d.text((61, 34), f"{index:02}", ACCENT, font(21), "mm")
        x = 104
    d.text((x, 34), cue.chapter.upper(), ACCENT, font(23), "lm")
    size = 38
    while font(size).getlength(cue.caption) > 890:
        size -= 1
    assert size >= 29, (cue.caption, size)
    d.text((34, 91), cue.caption, "#faf8ff", font(size), "lm")
    return band


def smooth(t):
    t = min(1, max(0, t))
    return t * t * (3 - 2 * t)


def focus(cue):
    if not cue.focus:
        return (0, 0, 1)
    x, y, scale = map(float, cue.focus.split(","))
    # Normalized crop origin in the 1200 x 960 Compose coordinate system.
    width, height = 1200 / scale, 960 / scale
    return (
        min(1200 - width, max(0, x - width / 2)),
        min(960 - height, max(0, y - height / 2)),
        scale,
    )


def tap(frame, gesture, seconds, crop):
    hold = gesture.startswith("hold:")
    duration = 1.48 if hold else 0.90
    if not gesture or seconds > duration:
        return
    x, y = map(int, gesture.removeprefix("hold:").split(","))
    left, top, scale = crop
    x, y = round((x - left) * 0.75 * scale) + 30, round((y - top) * 0.75 * scale)
    assert 20 <= x <= 940 and 12 <= y < 710, (gesture, crop)
    t = 1 - seconds / duration
    r = round(38 + 18 * (1 - smooth(t * 3)) + 12 * smooth((t - 0.83) * 6))
    a = min(1, 6 * t, 7 * (1 - t))
    pen = ImageDraw.Draw(frame, "RGBA")
    bounds = (x - r, y - r, x + r, y + r)
    pen.ellipse(bounds, (180, 145, 255, int(35 * a)), (13, 9, 22, int(185 * a)), 9)
    pen.ellipse(
        (x - r + 2, y - r + 2, x + r - 2, y + r - 2), outline=(222, 204, 255, int(a * 255)), width=5
    )
    if hold:
        pen.arc(bounds, -90, -90 + 360 * min(1, t * 1.2), (255, 202, 105, int(a * 255)), 8)


def frames(cues, preview, sheet):
    chapter = None
    number = 0
    last = None
    for cue in cues:
        new = chapter != cue.chapter
        if new:
            number += 1
            chapter = cue.chapter
        band = caption(cue, number, preview)
        target = focus(cue)
        continuous = last and (last.scene == cue.scene or cue.scene in ("open", "close"))
        start = focus(last) if continuous and not new else (0, 0, 1)
        count = cue.seconds * FPS
        cached_key = cached = None
        for i in [count - 10] if sheet else range(count):
            elapsed = i / FPS
            t = smooth(elapsed / 0.54)
            crop = tuple(a + (b - a) * t for a, b in zip(start, target))
            source = frame_at(cue.scene, elapsed, cue.seconds)
            key = (source, crop)
            if cached_key is None or cached_key[0] is not source or cached_key[1] != crop:
                left, top, scale = crop
                box = (left, top, min(1200.0, left + 1200 / scale), min(960.0, top + 960 / scale))
                shot = source.resize((900, 720), Image.Resampling.BICUBIC, box=box)
                cached = Image.new("RGB", (960, 864))
                cached.paste(backdrop(), (0, 0))
                cached.paste(shot, (30, 0))
                cached.paste(band, (0, 720))
                cached_key = key
            interacting = (cue.gesture and cue.seconds - elapsed <= 1.5) or (
                cue.scene == "bigger" and elapsed < 1.35
            )
            frame = cached.copy() if interacting else cached
            if cue.scene == "bigger" and elapsed < 1.35:
                offset = 150 + round(150 * smooth(elapsed / 1.25))
                for x in (600 - offset, 600 + offset):
                    tap(frame, f"{x},550", 0.85 - elapsed * 0.6, crop)
            tap(frame, cue.gesture, cue.seconds - elapsed, crop)
            yield frame
        last = cue


def encode(name, cues, output, sheet):
    preview = name.startswith("preview_")
    elapsed = 0
    chapters = {}
    for cue in cues:
        chapters.setdefault(cue.chapter, elapsed)
        elapsed += cue.seconds
    print(name, elapsed, "seconds", flush=True)
    if name == "tour_essentials":
        from essentials import frames as promo_frames

        stream = promo_frames(cues, sheet)
    else:
        stream = frames(cues, preview, sheet)
    if sheet:
        contact = Image.new("RGB", (4 * 360, 324 * ((len(cues) + 3) // 4)))
        for i, frame in enumerate(stream):
            contact.paste(frame.resize((360, 324)), (i % 4 * 360, i // 4 * 324))
        contact.save(output / (name + ".jpg"), quality=93)
        return
    path = output / (name + ".mp4")
    command = [
        "ffmpeg",
        "-v",
        "error",
        "-y",
        "-f",
        "rawvideo",
        "-pix_fmt",
        "rgb24",
        "-s",
        "960x864",
        "-r",
        str(FPS),
        "-i",
        "-",
        "-c:v",
        "libx264",
        "-threads",
        "2",
        "-preset",
        "veryfast",
        "-pix_fmt",
        "yuv420p",
        "-crf",
        "18",
        "-g",
        str(4 * FPS),
        "-force_key_frames",
        ",".join(map(str, chapters.values())),
        "-movflags",
        "+faststart",
        str(path),
    ]
    with subprocess.Popen(command, stdin=subprocess.PIPE) as encoder:
        previous = None
        for frame in stream:
            if frame is not previous:
                data = frame.tobytes()
                previous = frame
            encoder.stdin.write(data)
    if encoder.returncode or path.stat().st_size > 32_000_000:
        raise RuntimeError(f"Encoding failed or clip exceeds TutorialStore limit: {name}")
    if not preview:
        (output / (name + ".tsv")).write_text(
            "".join(f"{at}\t{title}\n" for title, at in chapters.items())
        )


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    parser.add_argument("names", nargs="*")
    parser.add_argument("--sheet", action="store_true")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        ["inkscape", str(HERE / "handheld.svg"), "-o", str(CAPTURES / "thor.png")], check=True
    )
    lessons = load()
    for name in args.names or lessons:
        encode(name, lessons[name], args.output, args.sheet)
