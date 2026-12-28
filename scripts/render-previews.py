"""Create local sample content and encode the Game Twin Compose captures."""

from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
from functools import lru_cache
import math
import random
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


def scenic():
    global d
    bg = Image.new("RGB", (200, 112), "#13142b")
    d = ImageDraw.Draw(bg)
    rng = random.Random(44)
    for i in range(110):
        x = rng.randrange(200)
        y = rng.randrange(90)
        d.point((x, y), rng.choice([W, C, "#636084"]))
    dot(123, 36, 23, "#8473ce")
    dot(129, 31, 20, "#353468")
    for x in range(0, 200, 9):
        y = rng.randrange(48, 80)
        rect(x, y, 8, 90, "#2b2b53", 0)
        for j in range(3):
            rect(x + 1, y + 3 + j * 5, 2, 1, "#8064ac", 0)
    for x in [9, 40, 152, 181]:
        rect(x, 0, 9, 92, "#20213f", 0)
        rect(x, 0, 2, 88, "#514975", 0)
        for y in range(0, 87, 20):
            rect(x, y, 10, 3, "#81659b", 0)
    for x in range(0, 200, 18):
        rect(x, 88, 16, 24, "#383967", 0)
        rect(x, 88, 16, 2, C, 0)
        rect(x + 2, 94, 12, 10, "#14192c", 0)
        line([(x + 3, 102), (x + 11, 96)], "#353660", 2)
    rect(143, 66, 56, 21, "#253650", 0)
    for x in range(146, 200, 6):
        rect(x, 68, 2, 17, "#6874a3", 0)
    rect(143, 63, 56, 3, G, 0)
    rect(149, 51, 43, 9, B, 0)
    for x in [155, 168, 181]:
        line([(x, 53), (x + 4, 56), (x, 58)], G, 2)
    # Sue has a square glass helmet, twin aerials and a jetpack.
    for x in (74, 87):
        rect(x, 48, 1, 7, M, 0)
        rect(x - 1, 47, 3, 2, G, 0)
        rect(x, 79, 4, 8, "#73679c", 0)
        rect(x, 85, 7, 2, C, 0)
    rect(65, 64, 7, 14, R, 1)
    rect(67, 78, 3, 4, G, 1)
    rect(72, 66, 19, 14, "#ee5787", 2)
    rect(73, 72, 17, 3, "#ad3673", 0)
    rect(71, 53, 22, 15, C, 3)
    rect(76, 56, 16, 10, B, 2)
    for x in (81, 88):
        rect(x, 59, 1, 4, W, 0)
    rect(88, 70, 8, 6, "#fff4c4", 1)
    return bg.resize((800, 448), Image.Resampling.NEAREST)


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
        (80, 146, "Dock A"),
        (473, 294, "Vents"),
        (737, 140, "Patent Office"),
        (500, 520, "Lift"),
    ]:
        txt(x, y, s, 27 if s == "Patent Office" else 32)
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
    art = scenic()
    for i, (name, subtitle, color) in enumerate(
        [
            ("CEASE", "& DESCEND", "#39235c"),
            ("THE LAST", "VENT", "#134951"),
            ("CIRCUIT", "COURT", "#9c394a"),
        ]
    ):
        im = Image.new("RGB", (420, 560), color)
        d = ImageDraw.Draw(im)
        if i == 0:
            im.paste(art.crop((190, 0, 610, 400)), (0, 0))
        else:
            for j in range(7):
                x = j * 22
                rect(
                    15 + x,
                    8 + x,
                    390 - 2 * x,
                    359 - 2 * x,
                    None,
                    12,
                    C if i == 1 else G,
                )
            im.paste(
                Image.open(directory / f"b{3-i}.png").resize((140, 140)), (140, 126)
            )
        txt(210, 431, name, 57, W, True, "mm")
        txt(210, 504, subtitle, 49, G, True, "mm")
        im.save(directory / f"cover{i}.png")
    art.save(directory / "shot.png")
    map_art().save(directory / "doc2.png")
    im = Image.new("RGB", (1200, 700), "#161719")
    d = ImageDraw.Draw(im)
    txt(60, 73, "SECTOR 07   /   PATENT OFFICE", 32, G)
    txt(60, 162, "Vent shaft route", 54)
    for i, words in enumerate(
        [
            "Pick up the Fold Suit in the mailroom.",
            "Duck under the scanner, then head right.",
            "Press down twice to fold into a cube.",
            "",
            "The sphere was taken.",
        ]
    ):
        txt(60, 262 + i * 67, words, 40, W, False)
    im.save(directory / "doc0.png")
    im = Image.new("RGB", (1200, 700), "#f8edd6")
    d = ImageDraw.Draw(im)
    txt(45, 76, "SUE P. NOVA    /    FIELD MANUAL", 32, "#96355b")
    txt(1150, 76, "07", 32, B, True, "rm")
    line([(45, 130), (1150, 130)], B, 3)
    im.paste(art.resize((600, 336), Image.Resampling.NEAREST), (45, 192))
    txt(686, 234, "The Fold Suit", 49, B)
    for i, s in enumerate(
        ["Compact. Stackable.", "Fits in most vents.", "Doesn’t roll downhill."]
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
    txt(86 + font(46, True).getlength(query), 187, "Cease & Descend", 46, G)
    txt(56, 356, "All 12 missile upgrades", 52, C)
    txt(56, 448, "Sector 7  /  Patent Office", 36)
    txt(56, 518, "Look behind the filing cabinet marked “Top Secret”.", 38, W, False)
    im.save(directory / "doc3.png")


# Each cue starts on a frame from TutorialCaptureTest. Coordinates refer to
# the captured 1200x960 viewport. The ring contracts just before the cut.
clips = {
    "guides": [
        (0, "images0", "Tap Guide", (385, 877)),
        (1.3, "guides0", "Choose a saved text guide", (405, 408)),
        (3.0, "guides1", "Tap the folder to switch guides", (48, 103)),
        (5.6, "guides0", "Select a PDF manual", (445, 538)),
        (7.2, "guides2", "Read the manual in your vault", None),
    ],
    "images": [
        (0, "images0", "Open Image on your second screen", None),
        (2, "images0", "Tap the camera to capture the other screen", (140, 103)),
        (4, "images1", "Press and hold a spot on your screenshot", (1008, 402)),
        (6.6, "images2", "Choose a marker", (359, 465)),
        (8.1, "images3", "Your vault keeps the screenshot and pin", None),
    ],
    "achievements": [
        (0, "guides3", "Tap Achieve", (468, 877)),
        (1.4, "achievements0", "Tap the search field", (309, 113)),
        (3.4, "achievements0", "Type a keyword to filter the list", None),
        (5.2, "achievements6", "Read the unlock requirement", None),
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
    images=10,
    achievements=8,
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
    width = round(660 + 540 * ease)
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
    view = read_frame(directory, asset)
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
    if target:
        x, y = target
        y += 120
        hold = feature == "images" and asset == "images1"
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
    path = Path(f"app/src/main/res/raw/preview_{feature}.mp4")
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
        sheet = Image.new("RGB", (1200, 8 * 364))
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
