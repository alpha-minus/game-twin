"""Shots for the Essentials promo. Capture pixels are 1200 by 960 before framing."""

import subprocess
from functools import lru_cache
from PIL import Image, ImageDraw, ImageFont, ImageOps
from scenes import (
    ROOT,
    HERE,
    CAPTURES,
    INK,
    ACCENT,
    BG,
    CARD,
    MINT,
    MUTED,
    backdrop,
    handle,
    label,
    font,
    rect,
    shot,
    transit,
)
from story import ease, tip
from render import tap, FPS

subprocess.run(
    ["inkscape", str(HERE / "promo-handheld.svg"), "-o", str(CAPTURES / "promo.png")], check=True
)
lib = shot("library0").copy()
base = lib.getpixel((11, 480))
lib.paste(base, (0, 144, 1200, 820))
body = Image.open(CAPTURES / "promo.png").convert("RGBA")
top = ImageOps.fit(shot("shot"), (1152, 648))
body.paste(top, (64, 40))
body = body.resize((785, 888), Image.Resampling.LANCZOS)
panel = Image.new("RGB", (656, 572), BG)
label(panel, 40, 58, "STATION GUIDE   /   03", 29, MINT, style="Mono-Bold")
label(panel, 40, 136, "Platform 3", 55)
panel.paste(transit().crop((20, 105, 635, 400)).resize((568, 220)), (40, 196))
label(panel, 40, 462, "Take the north lift.", 34)
label(panel, 40, 515, "Look above the stairs.", 34)


def band(im, h, s):
    rect(im, (0, 717, 960, 864), 0, "#13111f")
    rect(im, (35, 748, 43, 770), 4, ACCENT)
    label(im, 59, 758, h, 23, ACCENT)
    label(im, 34, 810, s, min(36, int(887 * 36 / font(36).getlength(s))))


def overlay_shot(t):
    t += 10
    im = Image.new("RGB", (960, 864))
    im.paste(backdrop())
    z = ease((t - 11.2) / 1.1) - ease((t - 18.7) / 1.1)
    a = ease((t - 13.35) / 0.42) - ease((t - 18.1) / 0.42)
    stage = backdrop((1200, 960)).copy()
    stage.paste(body, (207, 28), body)
    screen2 = transit().copy()
    d = ImageDraw.Draw(screen2)
    x = 95 + int(145 * ((t - 10) / 10))
    d.ellipse((x - 9, 341, x + 9, 359), "#ffe56a")
    if a:
        screen2.paste(panel, (round(656 * (1 - a)), 0))
    rect(screen2, (571, 410, 655, 494), 42, BG, ACCENT, 4)
    screen2.paste(handle(), (575, 414), handle())
    stage.paste(screen2.resize((402, 351)), (398, 531))
    d = ImageDraw.Draw(stage)
    for j in range(12):
        x = 380 + j * 38
        y = 400 - ((j * 79 + int(t * 35)) % 265)
        d.ellipse((x - 1, y - 2, x + 1, y + 1), "#ffe682")
    scale = 1 + 0.38 * z
    left = 600 - 600 / scale
    up = 960 - 960 / scale
    im.paste(
        stage.resize(
            (900, 720), Image.Resampling.BICUBIC, box=(left, up, left + 1200 / scale, 960)
        ),
        (30, 0),
    )
    for at in (13.35, 18.1):
        if 0 < at - t < 1:
            tap(im, "774,808", at - t, (left, up, scale))
    band(
        im,
        "OVERLAY MODE",
        "Both screens in use?"
        if t < 13.35
        else "Check your guide over the game’s map."
        if t < 17.3
        else "Tap again to bring the game back.",
    )
    return im


q = "I'm stuck here. What should I do next?"


def ai(n):
    v = shot("ai1" if n == 2 else "ai0").copy()
    rect(v, (810, 591, 1060, 655), 15, ACCENT)
    label(v, 935, 623, "✓ Auto-shot", 30, BG, "mm")
    if n == 2:
        v.paste(BG, (132, 711, 1074, 797))
        label(v, 150, 752, q, 31, INK, style="Mono-Regular")
    if n == 3:
        rect(v, (317, 86, 1168, 327), 26, CARD)
        v.paste(shot("shot").resize((174, 130)), (352, 104))
        label(v, 352, 274, q, 34, INK, style="Regular")
        rect(v, (33, 356, 903, 536), 24, "#1c1c23")
        label(v, 65, 412, "Try the lift on the left. Look above", 36, INK, style="Regular")
        label(v, 65, 472, "the stairs for an energy tank.", 36, INK, style="Regular")
    return v


def closing(t):
    im = Image.new("RGB", (960, 864))
    im.paste(backdrop())
    im.paste(body.resize((365, 413)), (21, 166), body.resize((365, 413)))
    im.paste(panel.resize((187, 163)), (110, 400))
    rect(im, (404, 201, 579, 578), 26, "#05050a", "#ccc8df", 3)
    im.paste(shot("guides0").resize((159, 127)), (412, 230))
    im.paste(shot("images3").resize((159, 127)), (412, 372))
    rect(im, (471, 559, 513, 563), 2, INK)
    b = Image.open(HERE / "single.png").convert("RGB").resize((360, 240))
    mask = Image.new("L", b.size)
    ImageDraw.Draw(mask).rounded_rectangle((3, 39, 357, 199), 50, 255)
    im.paste(b, (591, 285), mask)
    p = ImageOps.fit(shot("shot"), (214, 123))
    a = ease((t - 1.6) / 0.4) - ease((t - 4) / 0.4)
    p.paste(panel.resize((214, 123)), (round(214 * (1 - a)), 0))
    ic = handle().resize((26, 26))
    p.paste(ic, (187, 82), ic)
    im.paste(p, (664, 342))
    for x, s in [(205, "Dual screen"), (492, "Phone"), (773, "Single screen")]:
        label(im, x, 632, s, 25, INK, "mm")
    for at in (1.6, 4):
        if 0 < at - t < 0.9:
            tap(im, "1112,582", at - t, (0, 0, 1))
    band(im, "ANDROID 13+   /   SYNCTHING   ·   DRIVESYNC", "Sync your library across devices.")
    return im


F = str(ROOT) + "/app/src/main/assets/fonts/"


def mono(v, x, y, s, size, col=INK, face="jetbrains_mono", anchor="lm"):
    ImageDraw.Draw(v).text(
        (x, y), s, col, ImageFont.truetype(F + face + ".ttf", size), anchor=anchor
    )


def tabs(v, k):
    v = v.copy()
    v.paste(shot(k).crop((0, 820, 1200, 960)), (0, 820))
    return v


def row(v, idx):
    v = tabs(v, "guides3")
    for j in range(9):
        x = 67 + 133 * j
        if j == idx:
            rect(v, (x - 50, 832, x + 50, 900), 32, "#332c49")
        if j == 1 and idx != 1:
            v.paste(shot("achievements0").crop((135, 820, 265, 960)), (135, 820))
        if j == idx:
            src = ["", "guides3", "images3", "achievements0", "checklists1", "", "ai0", "", ""][idx]
            if idx == 2:
                v.paste(shot(src).crop((544, 838, 656, 936)), (x - 56, 838))
            elif src:
                v.paste(shot(src).crop((x - 64, 820, x + 64, 960)), (x - 64, 820))
    return v


before = lib.copy()
before.paste(shot("library0").crop((398, 145, 1199, 810)), (0, 145))
after = shot("library0")


def handheld(bottom, z, upper, gesture=None):
    # Interpolate both screen edges to fill the viewer with the active panel.
    im = Image.new("RGB", (960, 864))
    im.paste(backdrop())
    s = 1 + 1.985 * z
    left = 599 - 600 / s + 1 * (1 - z)
    u = min(960 - 960 / s, max(0, 226 + 480 - 226 * (1 - z) - 480 / s))
    stage = backdrop((1200, 960)).copy()
    stage.paste(body, (207, 28), body)
    stage.paste(upper, (246, 53))
    view = stage.resize(
        (900, 720),
        Image.Resampling.BICUBIC,
        box=(left, u, min(1200, left + 1200 / s), min(960, u + 960 / s)),
    )
    x = round((398 - left) * 0.75 * s)
    y = round((531 - u) * 0.75 * s)
    w = round(402 * 0.75 * s)
    h = round(351 * 0.75 * s)
    view.paste(bottom.resize((w, h)), (x, y))
    im.paste(view, (30, 0))
    if gesture:
        a, b, t = gesture
        if 0 < t < 0.9:
            tap(
                im,
                f"{round((x + w * a / 1200) / 0.75)},{round((y + h * b / 960) / 0.75)}",
                t,
                (0, 0, 1),
            )
    return im


game = top.resize((706, 397))
code = ImageOps.fit(shot("doc4"), game.size)


def intro(t):
    up = game.copy()
    d = ImageDraw.Draw(up)
    for j in range(18):
        x = (j * 129 + int(t * 13)) % 700
        y = 380 - (j * 77 + int(t * 39)) % 332
        d.ellipse((x, y, x + 2, y + 3), "#eed3fa")
    z = 0.39 * ease((t - 0.6) / 1.15) + 0.61 * ease((t - 3.1) / 2.8)
    v = (
        Image.blend(before, after, ease((t - 3) / 0.32))
        if t < 4.7
        else Image.blend(after, detail, ease((t - 4.7) / 0.55))
    )
    im = handheld(v, z, up, (800, 63, 3 - t) if t < 3 else None)
    band(
        im,
        "GAME TWIN   /   LIBRARY"
        if t < 3
        else "ES-DE   ·   Cocoon   ·   NeoStation   ·   RetroArch"
        if t < 6
        else "GUIDES",
        "Refresh to detect the game you’re playing."
        if t < 3
        else "Metro-Droid joins your library."
        if t < 6
        else "Find a guide in seconds.",
    )
    return im


def snap(t):
    z = 1 - ease(t / 1.05) + ease((t - 3.8) / 1.15)
    v = marked if t < 3.6 else captured
    im = handheld(v, z, code, (142, 105, 3.6 - t))
    if 3.6 <= t < 3.85:
        im = Image.blend(im, Image.new("RGB", im.size, "white"), 0.36 * (1 - (t - 3.6) / 0.25))
    band(
        im,
        "SCREENSHOTS",
        "Save a clue from the other screen." if t < 3.6 else "The screenshot stays with this game.",
    )
    return im


def faq(i):
    v = row(shot("guides5"), 1)
    bg, c, hi, f, size = [
        ("#0d0b14", INK, ACCENT, "jetbrains_mono", 37),
        ("#f6ecd7", "#352530", "#86422a", "courier_prime", 40),
        ("#0a2022", "#c6f7e3", "#71e2cb", "share_tech_mono", 42),
        ("#15102d", "#f6f2ff", "#ffba75", "press_start_2p", 26),
    ][i]
    v.paste(bg, (0, 144, 1200, 817))
    for j, s in enumerate(
        [
            "======================================",
            "  02. LOST PROPERTY      /  METRO-DROID",
            "======================================",
            "",
            "  Take the north lift to Platform 3.",
            "  Look above the stairs.",
            "",
            "  ITEM                 LOCATION",
            "  Energy tank          North exit",
        ]
    ):
        mono(v, 55, 192 + 64 * j, s, size, hi if j in (0, 1, 2, 7) else c, f)
    return v


def card2(title, lines):
    v = backdrop((1200, 960)).copy()
    ic = handle().resize((154, 154))
    v.paste(ic, (523, 100), ic)
    mono(v, 600, 370, title, 69, ACCENT, anchor="mm")
    for j, a in enumerate(lines):
        mono(v, 600, 520 + j * 93, a, 39, INK, anchor="mm")
    return v


def badge(i):
    c = ["#70f9e3", "#ffc36c", "#d8a4ff"][i]
    v = Image.new("RGB", (32, 32), "#110f22")
    d = ImageDraw.Draw(v)
    d.rounded_rectangle((1, 1, 30, 30), 4, "#27213b", c)
    d.polygon([(2, 23), (23, 2), (29, 2), (2, 29)], "#413157")
    for x, y in [(5, 7), (25, 23), (24, 5), (6, 25)]:
        d.point((x, y), INK)
    if i == 0:
        d.rounded_rectangle((8, 5, 23, 23), 4, c, "#11101f")
        d.rectangle((10, 9, 21, 15), "#120e26")
        d.rectangle((12, 10, 19, 12), "#5fb6da")
        d.rectangle((11, 18, 14, 20), "#fffaaa")
        d.rectangle((17, 18, 20, 20), "#fffaaa")
        for x in [11, 18]:
            d.line((x, 22, x - 3, 26), INK, 2)
        d.line((11, 24, 20, 24), INK)
    elif i == 1:
        d.polygon([(18, 4), (7, 18), (14, 18), (11, 28), (25, 12), (18, 12), (22, 4)], c)
        d.line((17, 8, 11, 16, 17, 16), INK, 2)
    else:
        d.arc((6, 5, 25, 24), 175, 365, c, 3)
        for x in [6, 23]:
            d.rectangle((x, 14, x + 2, 24), c)
        d.polygon([(12, 26), (15, 15), (19, 15), (21, 26)], "#ffa66e")
        d.line((16, 25, 17, 19), INK, 1)
    return v.resize((150, 150), Image.Resampling.NEAREST)


aw = shot("achievements0").copy()
for i in range(3):
    aw.paste(badge(i), (36, 184 + 188 * i))
before = before.copy()
after = after.copy()
for v in [before, after]:
    v.paste(base, (123, 21, 171, 103))
    v.paste(base, (298, 22, 472, 106))
    d = ImageDraw.Draw(v)
    for r in [12, 20, 28]:
        d.arc((155 - r, 81 - r, 155 + r, 81 + r), 221, 319, INK, 4)
    d.ellipse((152, 77, 158, 83), INK)
detail = backdrop((1200, 960)).copy()
detail.paste(shot("cover0").resize((570, 760)), (49, 100))
mono(detail, 674, 186, "Metro-Droid", 58, INK)
mono(detail, 674, 289, "RetroAchievements", 34, ACCENT)
mono(detail, 674, 364, "1 of 3 unlocked", 30)
rect(detail, (675, 414, 1137, 425), 5, "#43375c")
rect(detail, (675, 414, 829, 425), 5, ACCENT)
for i, s in enumerate(["First stop", "Plasma power", "Tunnel runner"]):
    y = 491 + 111 * i
    detail.paste(badge(i).resize((92, 92)), (675, y))
    mono(detail, 791, y + 28, s, 33)
    mono(detail, 791, y + 68, "Unlocked" if not i else "Locked", 24, MINT if not i else MUTED)


def minimal(v, notes=False):
    v = v.copy()
    v.paste(shot("guides0").crop((0, 820, 1200, 960)), (0, 820))
    src = shot("notes14") if notes else shot("guides0")
    if notes:
        v.paste(shot("notes14").crop((209, 825, 391, 957)), (269, 825))
        v.paste(src.crop((609, 825, 791, 957)), (509, 825))
    else:
        v.paste(BG, (511, 825, 689, 954))
        d = ImageDraw.Draw(v)
        d.line((582, 883, 609, 856), INK, 6)
        d.line((609, 856, 613, 860), INK, 6)
        d.line((613, 860, 586, 887), INK, 6)
        mono(v, 600, 925, "Notes", 23, INK, anchor="mm")
    return v


def typing(t):
    v = minimal(shot("notes0"), True)
    v.paste(BG, (0, 0, 1200, 816))
    mono(v, 30, 40, "Metro-Droid", 30, ACCENT)
    mono(v, 42, 158, "Station code   7319", 43)
    mono(v, 42, 249, "Check the north lift."[: int(21 * ease(t / 1.65))], 40)
    return v


web = shot("browser0").copy()
web.paste(BG, (0, 149, 1200, 802))
web.paste(panel.resize((810, 648)), (195, 151))
save = shot("downloads0").copy()
save.paste(web.crop((0, 0, 1200, 145)), (0, 0))
reader = shot("guides5").copy()
reader.paste(web.crop((0, 148, 1200, 808)), (0, 148))
reader.paste(BG, (0, 0, 714, 144))
mono(reader, 26, 34, "Metro-Droid walkthrough", 29, ACCENT)
mono(reader, 45, 104, "3 of 3    Platform 3", 29)
marked = shot("images3")
captured = shot("images1")


def search(t):
    v = shot("browser3").copy()
    v.paste(web.crop((0, 149, 1200, 808)), (0, 149))
    v.paste(BG, (135, 78, 965, 159))
    words = "full map"[: int(8 * ease(t / 1.35))]
    mono(v, 184, 120, words + "|", 34)
    return v


def results():
    v = shot("browser4").copy()
    v.paste("#141721", (0, 150, 1200, 808))
    rect(v, (48, 182, 1152, 281), 26, "#202a3d")
    label(v, 82, 229, "full map", 44)
    label(v, 82 + font(44).getlength("full map "), 229, "Metro-Droid", 44, "#ffca76")
    label(v, 62, 343, "Flooded Line   /   Station map", 36, MINT)
    v.paste(shot("doc2").resize((1090, 690)).crop((0, 0, 1090, 420)), (55, 382))
    return v


def toolbar(n):
    v = shot("tools1").copy()
    for y in (166, 288, 410, 778)[:n]:
        v.paste(v.crop((946, 865, 1060, 934)), (946, y - 34))
    return v


@lru_cache(5)
def still(name):
    if name.startswith("toggle"):
        return toolbar(int(name[-1]))
    if name.startswith("theme"):
        return minimal(faq(int(name[-1])))
    if name == "data":
        return card2(
            "Own your data",
            ["Downloads stay on your device.", "Move or back up your files anytime."],
        )
    if name == "end":
        return card2(
            "Game Twin",
            ["Free and open source", "No ads. No tracking.", "No subscription required."],
        )
    if name == "shortbar":
        return minimal(shot("guides0"))
    if name == "prompt":
        return ai(2)
    if name == "answer":
        return ai(3)
    if name == "hints":
        return tip()
    if name == "progress":
        return aw
    if name == "saved":
        return row(captured, 2)
    if name == "results":
        return results()
    if name == "mapmenu":
        v = shot("downloads2").copy()
        from PIL import ImageEnhance

        dark = ImageEnhance.Brightness(results()).enhance(0.25)
        v.paste(dark.crop((0, 0, 1200, 306)), (0, 0))
        return v
    if name in ("detail", "reader", "web", "save"):
        return {"detail": detail, "reader": reader, "web": web, "save": save}[name]
    return shot(name)


def frames(cues, sheet):
    animations = {"intro": intro, "overlay": overlay_shot, "capture": snap, "devices": closing}
    for cue in cues:
        count = cue.seconds * FPS
        for i in [count - 10] if sheet else range(count):
            name = cue.scene
            t = i / FPS
            if name in animations:
                yield animations[name](t)
                continue
            if not i or sheet or name in ("typing", "query"):
                v = typing(t) if name == "typing" else search(t) if name == "query" else still(name)
                im = Image.new("RGB", (960, 864))
                im.paste(backdrop())
                im.paste(v.resize((900, 720)), (30, 0))
                band(im, cue.chapter.upper(), cue.caption)
            frame = im.copy()
            if cue.gesture:
                tap(frame, cue.gesture, cue.seconds - t, (0, 0, 1))
            yield frame
