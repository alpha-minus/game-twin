"""Extract a small, time-labelled visual reference from a finished tutorial."""

import argparse
import math
from pathlib import Path
import subprocess

from PIL import Image, ImageDraw, ImageFont

from scenes import ROOT, ACCENT, BG, CARD, INK

MASTER = ROOT / "tutorials/v1/tour_essentials.mp4"
# Pinned to the approved 1:47 cut. Update alongside intentional art direction changes.
SHOTS = [
    (0.5, "Two displays"),
    (3.7, "Detection"),
    (7.2, "Cover and badges"),
    (14.2, "Recommendation"),
    (28.8, "Overlay handle"),
    (40.6, "Search result"),
    (49.1, "Screenshot source"),
    (67.5, "AI with context"),
    (80, "Short toolbar"),
    (91, "Pixel type"),
    (99.5, "Device family"),
    (104, "Closing card"),
]


def board(video, shots, output):
    width, height, columns = 360, 324, min(3, len(shots))
    canvas = Image.new("RGB", (columns * 384, math.ceil(len(shots) / columns) * 389), BG)
    draw = ImageDraw.Draw(canvas)
    face = ImageFont.truetype(str(ROOT / "app/src/main/assets/fonts/jetbrains_mono.ttf"), 17)
    for i, (second, title) in enumerate(shots):
        cmd = [
            "ffmpeg",
            "-v",
            "error",
            "-ss",
            str(second),
            "-i",
            str(video),
            "-frames:v",
            "1",
            "-vf",
            f"scale={width}:{height}:flags=lanczos",
            "-pix_fmt",
            "rgb24",
            "-f",
            "rawvideo",
            "-",
        ]
        data = subprocess.check_output(cmd)
        if len(data) != width * height * 3:
            raise ValueError(f"No frame at {second}s in {video}")
        x, y = 12 + i % columns * 384, 12 + i // columns * 389
        canvas.paste(Image.frombytes("RGB", (width, height), data), (x, y))
        y += height
        draw.rectangle((x, y, x + width - 1, y + 40), fill=CARD)
        draw.text((x + 10, y + 20), f"{second:05.1f}s", ACCENT, face, "lm")
        draw.text((x + 95, y + 20), title, INK, face, "lm")
    output.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(output, quality=94, subsampling=0)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--video", type=Path, default=MASTER)
    parser.add_argument("--times", type=float, nargs="+", help="Seconds from the start")
    parser.add_argument("--output", type=Path, default=ROOT / "app/build/tour-media/reference.jpg")
    args = parser.parse_args()
    if args.video != MASTER and not args.times:
        parser.error("Provide --times when selecting a different video")
    if args.times and any(not math.isfinite(t) or t < 0 for t in args.times):
        parser.error("Times must be finite and nonnegative")
    board(args.video, [(t, "Review") for t in args.times] if args.times else SHOTS, args.output)
