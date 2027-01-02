"""Generate the local documents and illustrations for TutorialCaptureTest."""

from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageOps
from functools import lru_cache
import sys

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
    atlas = map_art()
    atlas.save(directory / "doc2.png")
    for i, (x, y) in enumerate([(0, 80), (480, 100), (95, 220), (520, 285), (340, 70)], 1):
        atlas.crop((x, y, x + 625, y + 390)).save(directory / f"map{i}.png")
    im = Image.new("RGB", (1200, 700), "#161719")
    d = ImageDraw.Draw(im)
    txt(60, 73, "SECTOR 07   /   FLOODED LINE", 32, G)
    txt(60, 162, "The blue door", 54)
    for i, words in enumerate(
        [
            "Backtrack to Lost Property.",
            "Grab the Mega Ultra Missiles under the bench.",
            "Blast the panel and enter the station code.",
            "",
            "Yes, the door still needs a password.",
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
    for i, s in enumerate(["Charge to fire.", "Use it on drones.", "Save your missiles."]):
        txt(686, 340 + i * 62, s, 36, B, False)
    im.save(directory / "doc1.png")
    im = art.resize((1200, 900))
    d = ImageDraw.Draw(im)
    rect(190, 262, 820, 332, "#0b0921", 6, "#b790ff")
    rect(202, 274, 796, 308, "#130e2f", 4, "#6d57be")
    txt(600, 345, "FLOODED LINE   /   ACCESS CODE", 38, C, a="mm")
    txt(600, 463, "7   3   1   9", 114, G, a="mm")
    im.save(directory / "doc4.png")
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

    im = Image.new("RGB", (1200, 700), "#161719")
    d = ImageDraw.Draw(im)
    txt(56, 55, "Flooded Line video walkthrough", 42)
    im.paste(ImageOps.fit(art, (1088, 460)), (56, 105))
    dot(600, 335, 65, B, W)
    poly([(582, 302), (582, 368), (637, 335)], W)
    rect(56, 500, 1088, 65, B, 0)
    line([(86, 518), (1114, 518)], M, 3)
    dot(86, 518, 6, C)
    txt(87, 543, "0:00 / 1:24", 24, W, False)
    im.save(directory / "doc5.png")

    im = Image.new("RGB", (1200, 700), "#161719")
    d = ImageDraw.Draw(im)
    txt(60, 73, "SECTOR 07   /   FLOODED LINE", 32, G)
    txt(60, 162, "Lost Property", 54)
    txt(60, 262, "Take the west lift to its last stop.", 40, W, False)
    txt(60, 329, "Mega Ultra Missiles", 40, W, False)
    txt(60, 396, "The crate is under the bench.", 40, W, False)
    im.save(directory / "doc6.png")


if __name__ == "__main__":
    fixtures(Path(sys.argv[1]))
