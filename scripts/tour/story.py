"""Frame sources for WebView content, setup, and transitions between native captures."""

from functools import lru_cache
from math import cos, radians, sin

from PIL import Image, ImageDraw, ImageEnhance, ImageFont

from scenes import INK, BG, CARD, MINT, ACCENT, MUTED, ROOT, device, font, label, phone, rect, shot


def ease(t):
    t = min(1, max(0, t))
    return t * t * (3 - 2 * t)


def dim(im):
    return ImageEnhance.Brightness(im).enhance(0.25)


def button(im, box, title):
    x, y, right, bottom = box
    rect(im, box, (bottom - y) // 2, ACCENT)
    label(im, (x + right) // 2, (y + bottom) // 2 - 2, title, 30, BG, "mm")


@lru_cache(2)
def maze_block(expanded):
    maze = [
        "+----------+---------+------------------+---------+--------+",
        "| A . . .  |         |     . . . . .    |         |        |",
        "|       .  |   +--+  |     .       .    +----+    |   +----+",
        "+----+  .  |   |  |  +--+  .  +--+ . . . . . |    |   |    |",
        "|    |  .  |   |  |     |  .  |  |         . |    |   |    |",
        "|    |  .  +---+  +---+ |  .  |  +----+    . +----+   |    |",
        "|    |  . . . . . . . . .  .  |       |    . . . . . . . B |",
        "+----+------------------------+-------+--------------------+",
    ]
    full_width = max(font(40, "Mono-Bold").getlength(row) for row in maze)
    size = 40 if expanded else int(1104 / full_width * 40)
    width = max(1104, round(full_width)) if expanded else 1104
    block = Image.new("RGB", (width, 8 * size + 8), BG)
    for i, line in enumerate(maze):
        label(block, 0, size // 2 + i * size, line, size, MINT, style="Mono-Bold")
    return block


@lru_cache(2)
def faq(expanded=False):
    """TXT fixture. Use one reader size for prose and fit only the preformatted block."""
    page = Image.new("RGB", (1200, 1530), BG)

    def prose(y, lines):
        for i, line in enumerate(lines):
            label(page, 46, y + i * 55, line, 40, INK, style="Mono-Regular")

    label(page, 46, 66, "02  LOST PROPERTY", 46, ACCENT, style="Mono-Bold")
    prose(
        167,
        [
            "Missiles missing? Try Lost Property.",
            "Take the west lift to the last stop.",
            "Check under the bench for a crate of",
            "Mega Ultra Missiles.",
        ],
    )
    prose(471, ["Head back through the service maze.", "Follow the dots from A to B."])
    block = maze_block(expanded)
    page.paste(block.crop((0, 0, 1104, block.height)), (46, 629))
    prose(
        983,
        [
            "Blast the panel beside the blue door.",
            "Then enter the code from the station.",
            "No code? Check your screenshots.",
        ],
    )
    label(page, 46, 1258, "03  THE BLUE DOOR", 46, ACCENT, style="Mono-Bold")
    prose(1362, ["Keep the receipt. The missiles come", "with a very short warranty."])
    return page


def depot():
    im = shot("guides1").copy()
    im.paste(BG, (0, 144, 1200, 814))
    label(im, 46, 210, "01  THE DEPOT", 46, ACCENT, style="Mono-Bold")
    for i, line in enumerate(
        [
            "Welcome to the Flooded Line!",
            "Next train in approximately 900 years.",
            "",
            "Blue door locked? Take the west lift",
            "to Lost Property. Somebody left a",
            "crate of missiles under a bench.",
        ]
    ):
        label(im, 46, 311 + i * 55, line, 40, INK, style="Mono-Regular")
    return im


def read_faq(offset, expanded=False):
    im = shot("guides5").copy()
    im.paste(faq(expanded).crop((0, offset, 1200, offset + 670)), (0, 144))
    return im


def pan_maze(elapsed):
    start_left, start_right, sweep = 0.35, 2.40, 0.95
    offset = ease((elapsed - start_left) / sweep) - ease((elapsed - start_right) / sweep)
    if offset == 0 and not (start_left <= elapsed < start_left + sweep):
        return fixed("maze_expanded")
    block = maze_block(True)
    scroll = round((block.width - 1104) * offset)
    im = fixed("maze_expanded").copy()
    im.paste(block.crop((scroll, 0, scroll + 1104, block.height)), (46, 153))
    for start in (start_left, start_right):
        phase = (elapsed - start) / sweep
        if 0 <= phase <= 1:
            x = round(920 - (block.width - 1104) * offset)
            alpha = round(255 * min(1, phase * 7, (1 - phase) * 7))
            draw = ImageDraw.Draw(im, "RGBA")
            draw.ellipse((x - 30, 250, x + 30, 310), (189, 159, 255, alpha // 4),
                         (222, 204, 255, alpha), 5)
    return im


def templates():
    im = shot("browser0").copy()
    d = ImageDraw.Draw(im)
    d.rectangle((0, 149, 1199, 798), BG)
    label(im, 48, 204, "Quick search templates", 38)
    label(im, 48, 263, "Tap a template to search online for this game.", 28, MUTED, style="Regular")
    for i, title in enumerate(
        (
            "Upgrades",
            "Story / Lore",
            "Tips & Tricks",
            "Best Build",
            "Achievements",
            "Cheat Sheet",
            "100% Completion",
            "Resource Farming",
            "Boss Guide",
            "Puzzles",
        )
    ):
        x, y = 46 + i % 2 * 562, 313 + i // 2 * 92
        rect(im, (x, y, x + 545, y + 78), 16, "#161520", "#383540", 2)
        label(im, x + 23, y + 39, title, 29)
        rect(im, (x + 484, y + 26, x + 509, y + 51), 4, None, MUTED, 3)
        d.line((x + 495, y + 40, x + 514, y + 21), BG, 10)
        d.line((x + 495, y + 40, x + 514, y + 21), MUTED, 5)
    return im


def create(count):
    im = dim(shot("history0"))
    rect(im, (145, 204, 1055, 743), 42, "#211f2c")
    label(im, 202, 276, "Create New", 40)
    label(im, 968, 276, "×", 46)
    rect(im, (204, 375, 996, 501), 12, None, ACCENT)
    rect(im, (231, 352, 421, 394), 0, "#211f2c")
    label(im, 240, 371, "Game Name", 28, ACCENT)
    label(im, 239, 438, "Metro-Droid"[:count], 36, style="Regular")
    label(
        im,
        205,
        547,
        "You can enter any game name, even if it isn’t listed.",
        27,
        MUTED,
        style="Regular",
    )
    button(im, (776, 604, 995, 692), "Create")
    return im


def permission(capture):
    im = dim(shot("images3" if capture else "guides1"))
    rect(im, (110, 180, 1090, 780), 44, "#201e2b")
    label(im, 178, 265, "Game Twin screenshots" if capture else "Overlay Mode", 43)
    lines = (
        [
            "Game Twin uses Android Accessibility to",
            "capture the other screen. Enable Game Twin",
            "screenshots in Accessibility settings, then",
            "return and try again.",
        ]
        if capture
        else [
            "Display Game Twin on top of all apps, with",
            "your guide, images and achievements one tap",
            "away. Fold it down to a small handle whenever",
            "you want the whole screen back.",
        ]
    )
    for i, line in enumerate(lines):
        label(im, 178, 366 + i * 53, line, 34, style="Regular")
    button(
        im,
        (483 if capture else 754, 633, 1015, 719),
        "Open Accessibility settings" if capture else "Continue",
    )
    return im


def projection():
    im = dim(shot("images3"))
    rect(im, (110, 190, 1090, 770), 44, "#201e2b")
    draw = ImageDraw.Draw(im)
    title = str(ROOT / "app/src/main/assets/fonts/jetbrains_mono.ttf")
    draw.text((178, 290), "Android screen sharing", INK, ImageFont.truetype(title, 43), anchor="lm")
    label(im, 178, 399, "Single-screen devices and debug builds", 33, ACCENT)
    label(im, 178, 488, "Choose what to share in Android’s prompt.", 35, style="Regular")
    label(im, 178, 551, "Game Twin saves the capture with your game.", 35, style="Regular")
    return im


def selection_menu(im, words, x, y, online, style="Mono-Regular"):
    width = round(font(40, style).getlength(words))
    rect(im, (x, y - 25, x + width, y + 24), 2, "#493867")
    label(im, x, y, words, 40, INK, style=style)
    draw = ImageDraw.Draw(im)
    for handle_x in (x, x + width):
        draw.ellipse((handle_x - 8, y + 19, handle_x + 8, y + 35), ACCENT)
    rect(im, (45, y - 119, 927, y - 46), 21, "#33303f")
    middle = ((216, "Find in Page"), (442, "YouTube")) if online else (
        (216, "Save Marker"), (442, "Find in Page")
    )
    for left, item in ((70, "Copy"), *middle):
        label(im, left, y - 84, item, 28, INK)
    for dot_y in range(y - 92, y - 75, 8):
        draw.ellipse((869, dot_y, 874, dot_y + 5), INK)
    if online:
        rect(im, (582, y - 265, 927, y - 126), 18, "#33303f")
        label(im, 611, y - 230, "Search online", 28, ACCENT)
        label(im, 611, y - 163, "Select All", 28)
    return im


def live_text():
    im = shot("guideSearch3").copy()
    label(im, 56, 690, "missile locations", 40, INK, style="Mono-Regular")
    return im


def browser_links():
    im = shot("videoBookmark2").copy()
    rect(im, (47, 168, 1153, 534), 26, "#161520")
    label(im, 75, 217, "Quick search templates", 35)
    for i, title in enumerate(("Achievements", "100% Completion", "Puzzles", "Boss Guide")):
        x, y = 75 + i % 2 * 540, 270 + i // 2 * 97
        rect(im, (x, y, x + 510, y + 78), 14, CARD)
        label(im, x + 19, y + 39, title, 30)
    label(im, 75, 572, "Links", 36)
    rect(im, (75, 617, 670, 692), 14, "#1c1926", "#514763", 2)
    draw = ImageDraw.Draw(im)
    draw.ellipse((92, 643, 117, 668), outline=ACCENT, width=2)
    draw.line((93, 655, 116, 655), ACCENT, 2)
    label(im, 133, 653, "Flooded Line video walkthrough", 27)
    label(im, 642, 653, "×", 31, MUTED, "mm")
    return im


@lru_cache(40)
def sample_wheel(angle):
    im = shot("guideSearch3").copy()
    im.paste(BG, (0, 0, 1200, 820))
    label(im, 44, 58, "‹", 44)
    label(im, 108, 57, "Code wheel", 33)
    label(im, 600, 166, "ILLUSTRATED SAMPLE", 26, ACCENT, "mm", "Mono-Bold")
    draw = ImageDraw.Draw(im)
    center = (600, 493)
    for radius, color in ((263, "#36304d"), (178, "#231d35"), (87, "#151321")):
        x, y = center
        draw.ellipse((x - radius, y - radius, x + radius, y + radius), color, ACCENT, 3)
    for i in range(12):
        fixed = radians(30 * i - 90)
        moving = fixed + radians(angle)
        label(im, 600 + 217 * cos(fixed), 493 + 217 * sin(fixed), chr(65 + i), 33, INK, "mm", "Mono-Bold")
        label(im, 600 + 132 * cos(moving), 493 + 132 * sin(moving), str((i * 13 + 19) % 97), 29, MINT, "mm", "Mono-Bold")
    draw.polygon(((587, 322), (613, 322), (600, 350)), MINT)
    rect(im, (959, 573, 1169, 795), 27, CARD)
    draw.arc((995, 596, 1033, 632), 223, 534, INK, 4)
    draw.polygon(((994, 603), (994, 617), (1008, 617)), INK)
    draw.arc((1095, 596, 1133, 632), 6, 317, INK, 4)
    draw.polygon(((1134, 603), (1134, 617), (1120, 617)), INK)
    draw.line(((1002, 694), (1014, 682), (1026, 694)), INK, 4)
    draw.line(((1102, 682), (1114, 694), (1126, 682)), INK, 4)
    draw.rounded_rectangle((1049, 743, 1079, 767), 3, outline=INK, width=3)
    return im


def tip():
    im = dim(shot("achievements6"))
    rect(im, (60, 313, 1140, 959), 38, "#1b1926")
    rect(im, (540, 332, 660, 340), 4, MUTED)
    label(im, 120, 415, "Plasma power", 42)
    label(im, 120, 483, "Charge the plasma rifle.", 32, MUTED)
    label(im, 120, 628, "PlatformNine", 32, ACCENT)
    label(im, 120, 700, "Hold Fire until the third light turns blue.", 38, style="Regular")
    label(im, 120, 763, "Release just before you jump.", 38, style="Regular")
    return im


def achievements(menu):
    im = shot("achievements0").copy()
    content = im.crop((0, 351, 1200, 734))
    im.paste(BG, (0, 60, 1200, 790))
    label(im, 54, 132, "Metro-Droid", 39)
    for y in (112, 128, 144):
        ImageDraw.Draw(im).ellipse((1142, y - 5, 1152, y + 5), INK)
    label(im, 54, 206, "RetroAchievements", 27, MUTED)
    for x, w, title in [
        (50, 218, "Default"),
        (286, 235, "Original"),
        (540, 240, "Missable"),
        (800, 170, "Locked"),
    ]:
        active = title == "Missable"
        rect(im, (x, 267, x + w, 343), 20, ACCENT if active else BG, "#696473", 2)
        label(im, x + w // 2, 305, title, 30, BG if active else INK, "mm")
    im.paste(content, (0, 365))
    if menu:
        im = dim(im)
        rect(im, (690, 162, 1170, 724), 17, CARD)
        for i, title in enumerate(
            ("Profile", "View on RA", "Achievement guide", "Copy to checklist", "Unlink game")
        ):
            label(im, 741, 224 + i * 108, title, 31, ACCENT if i == 3 else INK, style="Regular")
    return im


@lru_cache(1)
def unlocked():
    im = device("recall").copy()
    rect(im, (380, 147, 820, 330), 10, "#110e23", MINT, 4)
    label(im, 600, 202, "7319   •   ACCEPTED", 30, MINT, "mm", "Mono-Bold")
    label(im, 600, 265, "GATE OPEN", 51, INK, "mm", "Mono-Bold")
    return im


@lru_cache(2)
def webmap(offset):
    im = shot("browser0").copy()
    page = Image.new("RGB", (1200, 1460), BG)
    page.paste(shot("doc0"))
    page.paste(shot("doc2"), (0, 700))
    im.paste(page.crop((0, offset, 1200, offset + 648)), (0, 151))
    return im


@lru_cache(8)
def fixed(scene):
    if scene in ("missable", "copylist"):
        return achievements(scene == "copylist")
    if scene == "unlocked":
        return unlocked()
    if scene == "webmap":
        return webmap(755)
    if scene in ("intro", "code", "recall", "led0", "led1", "led2"):
        return device(scene)
    if scene == "phone":
        return phone()
    if scene in ("permission", "access"):
        return permission(scene == "access")
    if scene == "projection":
        return projection()
    if scene == "templates":
        return templates()
    if scene == "tip":
        return tip()
    if scene == "guides1":
        return depot()
    if scene == "faq":
        return read_faq(0)
    if scene == "maze_fit":
        return read_faq(620)
    if scene == "maze_expanded":
        return read_faq(620, expanded=True)
    if scene == "marker_selection":
        return selection_menu(shot("guideSearch7").copy(), "Mega Ultra Missiles", 60, 473, False, "Regular")
    if scene == "marker_destination":
        im = shot("guideSearch7").copy()
        ImageDraw.Draw(im, "RGBA").rectangle((57, 446, 438, 498), fill=(189, 159, 255, 108))
        return im
    if scene == "saved_video":
        return browser_links()
    if scene == "live_text":
        return live_text()
    if scene == "online_selection":
        return selection_menu(live_text(), "missile locations", 56, 690, True)
    if scene == "page_match":
        im = shot("guideSearch0").copy()
        ImageDraw.Draw(im, "RGBA").rectangle((452, 377, 601, 415), fill=(189, 159, 255, 105))
        return im
    if scene == "wheel_front":
        return sample_wheel(0)
    return shot(scene)


def frame_at(scene, elapsed, seconds, chapter_elapsed):
    if scene in ("map", "open", "close"):
        fraction = ease(elapsed / 0.47)
        amount = {"map": 0, "open": fraction, "close": 1 - fraction}[scene]
        # Advancing sparks keep the upper display active during the lesson.
        motion = round((chapter_elapsed + elapsed) * 12)
        return device("overlay", amount, motion)
    if scene == "create":
        return typed(round(11 * ease(elapsed / 1.35)))
    if scene == "webscroll":
        return webmap(round(755 * ease((elapsed - 0.24) / 1.44)))
    if scene == "scroll":
        return scrolled(round(620 * ease((elapsed - 0.24) / 1.43)))
    if scene == "maze_pan":
        return pan_maze(elapsed)
    if scene == "wheel_spin":
        return sample_wheel(round(30 * ease(elapsed / 0.75)))
    if scene == "typing":
        return shot("notes" + str(1 + round(13 * ease(elapsed / 2.5))))
    if scene == "bigger":
        return shot("notes" + str(15 + round(15 * ease(elapsed / 1.25))))
    if scene == "search":
        return shot("browser" + str(1 + (elapsed > 0.5) + (elapsed > 1.1)))
    if scene == "replay":
        return shot("journey" + str(1 + round(59 * min(1, elapsed / seconds))))
    return fixed(scene)


typed = lru_cache(2)(create)
scrolled = lru_cache(2)(read_faq)
