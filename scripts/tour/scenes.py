"""The stage, the two displays and sample game objects. All positions are in capture pixels."""

from functools import lru_cache
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageEnhance, ImageOps

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
CAPTURES = ROOT / "app/build/tutorials"
INK = "#f5f4fa"
ACCENT = "#bd9fff"
BG = "#0b0b10"
MUTED = "#b7b2c9"
CARD = "#252331"
MINT = "#78f6cb"


@lru_cache(40)
def font(size, style="Bold"):
    return (
        ImageFont.truetype(f"NotoSans{style}.ttf", size)
        if style.startswith("Mono")
        else ImageFont.truetype(f"NotoSans-{style}.ttf", size)
    )


def label(im, x, y, copy, size=34, color=INK, align="lm", style="Bold"):
    ImageDraw.Draw(im).text((x, y), copy, color, font(size, style), anchor=align)


def rect(im, coords, radius=18, fill=CARD, stroke=None, width=3):
    ImageDraw.Draw(im).rounded_rectangle(coords, radius, fill, stroke, width)


def caption_band(im, topic, caption):
    rect(im, (0, 717, 960, 864), 0, "#13111f")
    rect(im, (35, 748, 43, 770), 4, ACCENT)
    label(im, 59, 758, topic, 23, ACCENT)
    size = min(36, int(887 * 36 / font(36).getlength(caption)))
    if size < 29:
        raise ValueError(f"Shorten caption for handheld playback: {caption}")
    label(im, 34, 810, caption, size)


@lru_cache(28)
def shot(name):
    with Image.open(CAPTURES / f"{name}.png") as im:
        return im.convert("RGB")


@lru_cache(2)
def backdrop(size=(960, 720)):
    art = ImageOps.fit(shot("cover0"), (240, 192)).filter(ImageFilter.GaussianBlur(24))
    art = ImageEnhance.Brightness(art).enhance(0.52)
    return Image.blend(art, Image.new("RGB", art.size, "#100d21"), 0.38).resize(size)


@lru_cache(4)
def screen(index):
    panel = Image.new("RGB", (1152, 648), "#090918")
    if index < 0:
        panel.paste(ImageOps.fit(shot("doc4" if index == -2 else "shot"), panel.size))
    else:
        banner = ImageOps.fit(shot(f"cover{index}"), panel.size).filter(
            ImageFilter.GaussianBlur(32)
        )
        panel.paste(ImageEnhance.Brightness(banner).enhance(0.65))
        panel.paste(ImageOps.fit(shot(f"cover{index}"), (456, 608)), (348, 20))
    return panel


@lru_cache(5)
def shell(led=None):
    device = Image.open(CAPTURES / "promo.png").convert("RGBA")
    if led:
        for x, y in ((160, 980), (1120, 1236)):
            draw = ImageDraw.Draw(device)
            for radius in range(92, 69, -1):
                intensity = max(0.2, 1 - abs(radius - 84) / 14)
                color = tuple(int(c * intensity) for c in led)
                draw.ellipse(
                    (x - radius, y - radius, x + radius, y + radius), outline=color, width=3
                )
            draw.ellipse(
                (x - 86, y - 86, x + 86, y + 86), outline=tuple(110 + v // 2 for v in led), width=4
            )
    return device


@lru_cache(1)
def handle():
    path = ROOT / "app/src/main/res/drawable-xxxhdpi/app_emblem_default.png"
    icon = Image.open(path).convert("RGBA").resize((76, 76))
    return icon


@lru_cache(1)
def transit():
    """The game itself owns this panel when a two-display game is running."""
    im = Image.new("RGB", (656, 572), "#140e21")
    d = ImageDraw.Draw(im)
    rect(im, (14, 14, 641, 557), 5, None, "#874863", 4)
    rect(im, (24, 26, 631, 97), 0, "#492543")
    label(im, 49, 60, "LINE 07    TRANSIT MAP", 36, "#ffcb71", style="Mono-Bold")
    for x in range(32, 635, 28):
        d.line((x, 112, x, 470), "#2b1d39", 2)
    for y in range(112, 475, 28):
        d.line((31, y, 626, y), "#2b1d39", 2)
    for route, color in [
        ([(60, 170), (170, 170), (170, 245), (368, 245), (368, 350), (558, 350)], "#ffb85b"),
        ([(90, 406), (244, 406), (244, 350), (368, 350), (368, 170), (550, 170)], "#fa6059"),
        ([(92, 245), (92, 350), (244, 350), (244, 170), (298, 170)], "#ae85ff"),
    ]:
        d.line(route, color, 13)
        for x, y in route:
            rect(im, (x - 12, y - 12, x + 12, y + 12), 4, "#1b142b", color, 5)
    label(im, 53, 138, "DEPOT", 24, INK, style="Mono-Bold")
    label(im, 404, 217, "LOST PROPERTY", 24, INK, style="Mono-Bold")
    label(im, 398, 402, "BLUE GATE", 24, INK, style="Mono-Bold")
    d.polygon([(534, 294), (582, 294), (558, 327)], "#feee92")
    label(im, 46, 514, "HP 89        MISSILES 015", 30, "#ffd570", style="Mono-Bold")
    return im


@lru_cache(1)
def field_note():
    im = Image.new("RGB", (656, 572), BG)
    label(im, 35, 64, "02  LOST PROPERTY", 38, ACCENT, style="Mono-Bold")
    im.paste(shot("map1").resize((584, 214)), (36, 118))
    for i, line in enumerate(
        ("Take the west lift.", "Check under the bench", "for Mega Ultra Missiles.")
    ):
        label(im, 38, 383 + i * 60, line, 36, INK, style="Mono-Regular")
    return im


def overlay(panel, amount, motion):
    game = transit().copy()
    x = 95 + min(motion, 230)
    ImageDraw.Draw(game).ellipse((x - 8, 342, x + 8, 358), "#ffe56a")
    if amount:
        game.paste(panel.resize(game.size), (int(656 * (1 - amount)), 0))
    rect(game, (571, 410, 655, 494), 42, BG, ACCENT, 4)
    game.paste(handle(), (575, 414), handle())
    return game


@lru_cache(8)
def device(mode, amount=0, motion=0):
    im = backdrop((1200, 960)).copy()
    led = None
    index = -1
    if mode.startswith("led"):
        index = int(mode[-1])
        led = ((192, 100, 255), (54, 181, 255), (255, 76, 45))[index]
        panel = Image.new("RGB", (656, 572), BG)
        for j in range(3):
            x = 119 + 209 * j
            w = 195 if j == index else 164
            h = round(w * 4 / 3)
            cover = ImageOps.fit(shot(f"cover{j}"), (w, h))
            if j == index:
                rect(
                    panel,
                    (x - w // 2 - 6, 259 - h // 2 - 6, x + w // 2 + 6, 259 + h // 2 + 6),
                    10,
                    led,
                )
            else:
                cover = ImageEnhance.Brightness(cover).enhance(0.58)
            panel.paste(cover, (x - w // 2, 259 - h // 2))
        label(panel, 328, 457, ("Metro-Droid", "Astral Vow", "Duskkeep")[index], 42, led, "mm")
    elif mode == "overlay":
        panel = overlay(field_note(), amount, motion)
    elif mode == "code":
        index = -2
        panel = shot("images3")
    elif mode == "recall":
        panel = shot("images1")
    else:
        panel = shot("browser0")
    body = shell(led).copy()
    body.paste(screen(index), (64, 40))
    if mode == "overlay":
        draw = ImageDraw.Draw(body)
        for j in range(12):
            x = 170 + j * 83
            y = 604 - (j * 79 + motion * 4) % 491
            draw.ellipse((x - 2, y - 2, x + 2, y + 2), "#ffe682")
    body.paste(panel.resize((656, 572)), (312, 820))
    body = body.resize((808, 914), Image.Resampling.LANCZOS)
    im.paste(body, (196, 23), body)
    return im


@lru_cache(1)
def phone():
    im = backdrop((1200, 960)).copy()
    # A phone used alongside a single-screen handheld.
    body = Image.open(HERE / "single.png").convert("RGB").resize((780, 520))
    body.paste(shot("shot").resize((356, 267)), (212, 120))
    mask = Image.new("L", body.size)
    ImageDraw.Draw(mask).rounded_rectangle((4, 85, 776, 432), 102, 255)
    im.paste(body, (16, 229), mask)
    rect(im, (765, 60, 1157, 900), 58, "#04030a", "#a8a0b7", 5)
    rect(im, (777, 72, 1145, 888), 49, BG)
    im.paste(shot("phone0").resize((360, 760)), (781, 111))
    rect(im, (909, 872, 1013, 878), 3, INK)
    return im
