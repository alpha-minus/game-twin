"""Create local sample content and encode the Game Twin Compose captures."""

from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
from functools import lru_cache
import math
import subprocess

C = "#79eed0"
G = "#ffca76"
W = "#f6f7ff"
M = "#adbbcc"
B = "#101522"
P = "#202a3d"
R = "#ff8d83"


@lru_cache(None)
def font(size, b):
    return ImageFont.truetype("NotoSans-" + ("Bold" if b else "Regular") + ".ttf", size)


def txt(x, y, s, size=30, c=W, b=True, a="lm"):
    d.text((x, y), s, font=font(size, b), fill=c, anchor=a)


def rect(x, y, w, h, c=P, r=16, outline=None):
    d.rounded_rectangle((x, y, x + w, y + h), r, c, outline, 3)


def dot(x, y, r, c, edge=None):
    d.ellipse((x - r, y - r, x + r, y + r), c, edge, 4)


def poly(points, c):
    d.polygon(points, c)


def line(points, c, w=4):
    d.line(points, c, w, joint="curve")


def map_art():
    global d
    bg = Image.new("RGB", (1200, 760), "#101526")
    d = ImageDraw.Draw(bg)
    for x in range(0, 1200, 40):
        line([(x, 0), (x, 760)], "#212940", 2)
    for y in range(0, 760, 40):
        line([(0, y), (1200, y)], "#212940", 2)
    zones = [
        (
            "#3a978e",
            C,
            [
                (2, 5, 7, 2),
                (4, 7, 2, 6),
                (1, 12, 3, 2),
                (6, 10, 6, 2),
                (9, 3, 2, 7),
                (11, 4, 3, 2),
            ],
        ),
        (
            "#7354ad",
            "#bc9bff",
            [
                (12, 9, 2, 6),
                (8, 15, 8, 2),
                (16, 12, 3, 4),
                (14, 10, 4, 2),
                (14, 3, 4, 2),
                (16, 5, 2, 5),
            ],
        ),
        (
            "#ac5b49",
            "#ffac73",
            [
                (18, 6, 5, 2),
                (20, 8, 3, 6),
                (19, 14, 7, 2),
                (23, 3, 2, 6),
                (25, 7, 4, 2),
                (26, 9, 2, 5),
            ],
        ),
    ]
    for fill, edge, rooms in zones:
        for x, y, w, h in rooms:
            rect(x * 40 + 2, y * 40 + 2, w * 40 - 5, h * 40 - 5, fill, 5, edge)
            for i in range(1, w):
                line(
                    [
                        (x * 40 + i * 40, y * 40 + 5),
                        (x * 40 + i * 40, y * 40 + h * 40 - 5),
                    ],
                    B,
                    1,
                )
    for x, y, s in [
        (80, 146, "Depot"),
        (473, 294, "Vents"),
        (737, 140, "Flooded Line"),
        (500, 520, "Lift"),
    ]:
        txt(x, y, s, 27 if s == "Flooded Line" else 32)

    # Printed pickups belong to the saved map. The player adds a separate pin.
    def pickup(x, y, symbol, color):
        rect(x - 24, y - 24, 48, 48, B, 8, color)
        txt(x, y - 1, symbol, 30, color, a="mm")

    for x, y in ((200, 237), (635, 438), (860, 440)):
        pickup(x, y, "M", G)
    for x, y in ((103, 519), (570, 636), (1080, 320)):
        pickup(x, y, "E", C)
    pickup(761, 696, "M", G)
    txt(799, 696, "Missile", 28)
    pickup(944, 696, "E", C)
    txt(982, 696, "Energy", 28)
    return bg


def fixtures(directory):
    global im, d
    directory.mkdir(parents=True, exist_ok=True)
    for i, base in enumerate(["#6545bb", "#ba465c", "#287369", "#245eab"]):
        icon = Image.new("RGB", (96, 96), base)
        d = ImageDraw.Draw(icon)
        rect(4, 4, 87, 87, None, 16, W)
        if i == 0:
            poly([(18, 31), (49, 13), (79, 31), (49, 51)], C)
            poly([(18, 37), (46, 56), (46, 81), (18, 64)], W)
            poly([(52, 56), (79, 37), (79, 64), (52, 81)], G)
        elif i == 1:
            rect(25, 18, 47, 60, W, 3)
            for y in [32, 43, 54]:
                line([(34, y), (61, y)], B, 4)
            dot(64, 68, 13, G)
        elif i == 2:
            for x in range(24, 78, 14):
                line([(x, 21), (x, 75)], C, 7)
        else:
            dot(48, 48, 30, G)
            dot(55, 39, 23, base)
            dot(68, 31, 8, W)
        icon.save(directory / f"b{i}.png")
    assets = Path(__file__).parent / "tour"
    with Image.open(assets / "metro-droid.png") as screenshot:
        art = screenshot.convert("RGB")
    for i, title in enumerate(("metro-droid", "astral-vow", "duskkeep")):
        with Image.open(assets / "covers" / (title + (".png" if i == 0 else ".jpg"))) as cover:
            cover.save(directory / f"cover{i}.png")
    art.save(directory / "shot.png")
    map_art().save(directory / "doc2.png")
    im = Image.new("RGB", (1200, 700), "#161719")
    d = ImageDraw.Draw(im)
    txt(60, 73, "SECTOR 07   /   FLOODED LINE", 32, G)
    txt(60, 162, "Blue lock route", 54)
    for i, words in enumerate(
        [
            "Jump across the acid to the upper ledge.",
            "Aim at the blue lock on the right.",
            "Fire one missile to open the door.",
            "",
            "Save your energy for the next tunnel.",
        ]
    ):
        txt(60, 262 + i * 67, words, 40, W, False)
    im.save(directory / "doc0.png")
    im = Image.new("RGB", (1200, 700), "#f8edd6")
    d = ImageDraw.Draw(im)
    txt(45, 76, "METRO-DROID    /    FIELD MANUAL", 32, "#96355b")
    txt(1150, 76, "07", 32, B, True, "rm")
    line([(45, 130), (1150, 130)], B, 3)
    im.paste(art.resize((600, 336), Image.Resampling.NEAREST), (45, 192))
    txt(686, 234, "Plasma rifle", 49, B)
    for i, s in enumerate(
        ["Charge to fire.", "Use it on drones.", "Save your missiles."]
    ):
        txt(686, 340 + i * 62, s, 36, B, False)
    im.save(directory / "doc1.png")
    art.save(directory / "doc4.png")
    im = Image.new("RGB", (1200, 700), "#161719")
    d = ImageDraw.Draw(im)
    txt(56, 76, "SEARCH RESULTS", 30, M)
    rect(48, 134, 1104, 110, P, 32)
    query = "missile locations "
    txt(86, 187, query, 46)
    txt(86 + font(46, True).getlength(query), 187, "Metro-Droid", 46, G)
    txt(56, 356, "All 12 missile upgrades", 52, C)
    txt(56, 448, "Sector 7  /  Flooded Line", 36)
    txt(56, 518, "Check the tunnel under the flooded station.", 38, W, False)
    im.save(directory / "doc3.png")


# Each cue starts on a frame from TutorialCaptureTest. Coordinates refer to
# the captured 1200x960 viewport. The ring contracts just before the cut.
clips = {
    "guides": [
        (0, "images0", "Tap Guide", (385, 877)),
        (1.3, "guides0", "Choose a saved text guide", (405, 408)),
        (3.0, "guides1", "Tap Back to switch guides", (48, 103)),
        (5.6, "guides0", "Select a PDF manual", (445, 538)),
        (7.2, "guides2", "Read the manual in your vault", None),
    ],
    "images": [
        (0, "images0", "Open Image on your second screen", None),
        (2, "images0", "Tap the camera to save a visual note", (140, 103)),
        (4, "images1", "Keep a clue to revisit later", None),
        (7, "images0", "Open a saved map in Image", None),
        (8.5, "images0", "Hold a missile upgrade (M) to mark it", (860, 504)),
        (11, "images2", "Choose a pin", (359, 465)),
        (12.5, "images3", "Return here for the upgrade", None),
    ],
    "achievements": [
        (0, "guides3", "Tap Achieve", (468, 877)),
        (1.4, "achievements0", "Tap the search field", (309, 113)),
        (3.4, "achievements0", "Type a keyword to filter the list", None),
        (5.2, "achievements6", "Read the unlock requirement", None),
        (7.5, "achievements6", "Tap the speech bubble to show comments", (1119, 258)),
        (10, "comments", "Look for tips from other players", None),
    ],
    "notes": [
        (0, "notes0", "Tap to write a note for this game", (600, 420)),
        (1.2, "notes1", "Notes save as you type", None),
        (4.0, "notes14", "Spread two fingers to enlarge the text", None),
        (6.6, "notes30", "Pinch in to make the text smaller", None),
        (9.3, "notes47", "Keep the same size in the overlay", None),
    ],
    "checklists": [
        (0, "images4", "Tap Checklist", (600, 877)),
        (1.4, "checklists0", "Check off a completed task", (152, 483)),
        (3.1, "checklists1", "Mark the next task complete", (152, 604)),
        (4.8, "checklists2", "Finish the last task", (152, 725)),
        (6.6, "checklists3", "The progress ring updates as you go", None),
    ],
    "browser": [
        (0, "images0", "Tap Browser", (815, 877)),
        (1.3, "browser0", "Open search", (48, 105)),
        (2.6, "browser1", "Type only what you need", None),
        (3.1, "browser2", "Type only what you need", None),
        (3.6, "browser3", "Type only what you need", None),
        (4.7, "browser3", "Press Go to search", None),
        (6, "browser4", "Game Twin adds the game name for you", None),
    ],
    "ai": [
        (0, "images4", "Tap AI", (864, 877)),
        (1.3, "ai0", "Attach a screenshot of the puzzle", (64, 749)),
        (3, "ai1", "Ask a question and tap Send", (1137, 747)),
        (5, "ai2", "The image stays with your question", None),
        (6.5, "ai3", "Read the hint in your vault", None),
    ],
    "journey": [
        (0, "library0", "Open Journey from the library", (1022, 63)),
        (1.8, "journey0", "Choose a time span and tap Load", (600, 703)),
        (4, "journey1", "Replay unlocks over time", None),
        (6.6, "journey60", "Compare your progress with a rival", None),
    ],
    "sleep": [
        (0, "sleep3", "Open Tools", (1118, 877)),
        (1.3, "tools0", "Scroll down to Sleep", None),
        (2.3, "tools1", "Turn on Sleep for all vaults", (913, 865)),
        (3.8, "tools2", "Close the Tools menu", None),
        (4.8, "sleep0", "Tap Sleep to darken the screen", (995, 877)),
        (6.6, "sleep1", "Tap anywhere to wake", (600, 485)),
        (8.4, "sleep2", "Resume on the same guide", None),
    ],
}
lengths = dict(
    guides=10,
    images=14,
    notes=12,
    achievements=14,
    checklists=9,
    browser=9,
    ai=9,
    journey=10,
    sleep=10,
)
fps = 24


@lru_cache(maxsize=10)
def read_frame(directory, name):
    with Image.open(directory / (name + ".png")) as raw:
        assert raw.size == (1200, 960), name
        return raw.convert("RGB")


def dual_screen(directory, view, time):
    # Start with both displays visible, then bring the lower display to full size.
    progress = min(1, max(0, (time - 1.8) / 0.65))
    ease = progress * progress * (3 - 2 * progress)
    width = round(590 + 610 * ease)
    left = (1200 - width) // 2
    top = 960 - round(width * 0.8)
    panel = Image.new("RGB", (1200, 960), B)
    draw = ImageDraw.Draw(panel)
    for y, label, color in [(top - 212, "GAME", G), (top + 264, "GAME TWIN", C)]:
        draw.text((left - 38, y), label, font=font(30, True), anchor="rm", fill=color)
    with Image.open(directory / "shot.png") as game:
        height = round(width * game.height / game.width)
        panel.paste(game.resize((width, height), Image.Resampling.NEAREST), (left, top - height - 23))
    panel.paste(view.resize((width, 960 - top), Image.Resampling.LANCZOS), (left, top))
    return panel


@lru_cache(None)
def comment_sheet(directory):
    """Illustrative RetroAchievements discussion for the fictional game."""
    base = read_frame(directory, "achievements6")
    sheet = Image.blend(base, Image.new("RGB", base.size), .6)
    pen = ImageDraw.Draw(sheet)
    accent = "#ff556d"
    bg = "#15141a"
    pen.rounded_rectangle((34, 138, 1166, 1000), 42, bg)
    sheet.paste(base.crop((37, 187, 184, 333)).resize((124, 124)), (85, 188))
    def label(x, y, copy, size=30, color="white", anchor="lm"):
        pen.text((x, y), copy, color, ImageFont.truetype("NotoSansMono-Regular.ttf", size), anchor=anchor)
    label(241, 205, "Plasma power", 34, accent)
    label(241, 255, "Charge the plasma rifle.")
    label(241, 300, "10 points (0 RetroPoints)", 24, M)
    for i, caption in enumerate(("Open on RetroAchievements", "Search on YouTube")):
        y = 388 + i * 104
        pen.rounded_rectangle((78, y-41, 1122, y+41), 41, bg if i else accent, accent, 2)
        label(600, y, caption, 29, accent if i else bg, "mm")
    label(85, 595, "Comments", 32)
    label(85, 667, "RailRunner", 27, accent)
    label(283, 667, "2d ago", 24, M)
    label(85, 718, "Hold Fire until the third light turns blue.")
    label(85, 762, "Release it before you leave the platform.")
    label(85, 838, "TunnelScout", 27, accent)
    label(301, 838, "1d ago", 24, M)
    label(85, 889, "That worked for me at the first station.")
    return sheet


def render(directory, feature, time):
    cues = clips[feature]
    idx = max(i for i, step in enumerate(cues) if step[0] <= time)
    start, asset, caption, target = cues[idx]
    duration = lengths[feature]
    stop = cues[idx + 1][0] if idx + 1 < len(cues) else duration
    if feature == "journey" and time >= 4:
        asset = f"journey{min(120,1+int((time-4)*24))}"
    if feature == "achievements" and 3.4 <= time < 5.2:
        asset = f"achievements{min(6,int((time-3.4)*5))}"
    # Each step comes from a two-pointer event in the Compose capture.
    fingers = None
    if feature == "notes" and idx == 1:
        asset = f"notes{min(14, 1 + int((time - start) * 5.5))}"
    if feature == "notes" and idx in (2, 3) and time - start >= 0.35:
        step = min(15, int((time - start - 0.35) * 10))
        asset = f"notes{(15 if idx == 2 else 31) + step}"
        if step < 15:
            fingers = 150 + 10 * step if idx == 2 else 300 - 7.5 * step
    view = comment_sheet(directory) if asset == "comments" else read_frame(directory, asset)
    if feature == "images" and time < 2.45:
        view = dual_screen(directory, view, time)
    if feature == "images" and 4 <= time < 4.24:
        view = Image.blend(view, Image.new("RGB", view.size, W), 0.65 * (1 - (time - 4) / 0.24))
    if feature == "sleep" and idx in (5, 6) and time - start < 0.42:
        view = Image.blend(
            read_frame(directory, cues[idx - 1][1]), view, (time - start) / 0.42
        )
    # Keep the whole viewport in frame. A touch cue must not hide where
    # a control sits in relation to the rest of the navigation.
    frame = Image.new("RGB", (1200, 1080), "#1e2029")
    frame.paste(view, (0, 120))
    overlay = ImageDraw.Draw(frame, "RGBA")
    label = {"ai": "AI ASSISTANT"}.get(feature, feature.upper())
    overlay.text(
        (40, 29),
        "GAME TWIN    /    " + label,
        font=font(26, True),
        anchor="lm",
        fill="#ff899d",
    )
    assert font(46, True).getlength(caption) < 1120, caption
    overlay.text((40, 78), caption, font=font(46, True), anchor="lm", fill=W)
    overlay.line((0, 117, 1200 * time / duration, 117), fill="#ff486c", width=6)
    if fingers is not None:
        for x in (600 - fingers, 600 + fingers):
            overlay.ellipse((x - 34, 636, x + 34, 704), fill=(255, 202, 118, 55), outline=G, width=5)
            overlay.ellipse((x - 10, 660, x + 10, 680), fill=W)
    if target:
        x, y = target
        y += 120
        hold = feature == "images" and asset == "images0" and start >= 7
        length = 1.55 if hold else 1.0
        t = max(0, min(1, (time - stop + length) / length))
        if t:
            alpha = min(1, t * 5)
            radius = round(51 + 16 * math.cos(t * math.pi))

            def bounds(r):
                return x - r, y - r, x + r, y + r

            if t < 0.62:
                overlay.ellipse(
                    bounds(radius + round(t * 38)),
                    outline=(255, 214, 105, int(150 * alpha * (1 - t / 0.62))),
                    width=4,
                )
            overlay.ellipse(
                bounds(radius + 3), outline=(0, 0, 0, int(alpha * 190)), width=11
            )
            overlay.ellipse(
                bounds(radius),
                fill=(255, 200, 94, int(alpha * 45)),
                outline=(255, 214, 105, int(alpha * 255)),
                width=6,
            )
            if hold:
                overlay.arc(
                    bounds(radius + 12), -90, 360 * t - 90, fill="white", width=6
                )
            if t > 0.79 or hold:
                overlay.ellipse(bounds(14), fill=(255, 255, 255, int(alpha * 190)))
    return frame


def encode(directory, feature):
    path = Path(f"tutorials/v1/preview_{feature}.mp4")
    command = [
        "ffmpeg",
        "-loglevel",
        "error",
        "-y",
        "-f",
        "rawvideo",
        "-pix_fmt",
        "rgb24",
        "-s",
        "1200x1080",
        "-r",
        str(fps),
        "-i",
        "-",
        "-an",
        "-vf",
        "scale=960:864:flags=lanczos",
        "-c:v",
        "libx264",
        "-threads",
        "2",
        "-crf",
        "16",
        "-profile:v",
        "baseline",
        "-pix_fmt",
        "yuv420p",
        "-movflags",
        "+faststart",
        str(path),
    ]
    with subprocess.Popen(command, stdin=subprocess.PIPE) as process:
        for i in range(fps * lengths[feature]):
            process.stdin.write(render(directory, feature, i / fps).tobytes())
        process.stdin.close()
        if process.wait():
            raise RuntimeError(feature)


if __name__ == "__main__":
    import argparse

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--encode", action="store_true")
    parser.add_argument("--sheet", action="store_true")
    args = parser.parse_args()
    if args.sheet:
        sheet = Image.new("RGB", (1200, len(clips) * 364))
        for row, k in enumerate(clips):
            for col, t in enumerate(
                [clips[k][1][0] - 0.27, clips[k][2][0] - 0.28, lengths[k] - 0.52]
            ):
                sheet.paste(
                    render(args.directory, k, t).resize(
                        (400, 360), Image.Resampling.LANCZOS
                    ),
                    (col * 400, row * 364),
                )
        sheet.save(args.directory / "review.jpg", quality=95)
    elif args.encode:
        for feature in clips:
            encode(args.directory, feature)
    else:
        fixtures(args.directory)
