"""Original handheld and library scenes for the advanced tour."""
from functools import lru_cache
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageOps

GAMES = ('Astral Vow', 'Duskkeep', 'Metro-Droid')
COLORS = ((55, 169, 255), (255, 54, 46), (32, 235, 208))


@lru_cache(None)
def cover(index, size):
    name = ('astral-vow', 'duskkeep', 'metro-droid')[index]
    return ImageOps.fit(Image.open(Path(__file__).parent / 'covers' / (name + ('.png' if index == 2 else '.jpg'))), size)


@lru_cache(None)
def font(size):
    return ImageFont.truetype('NotoSansMono-Regular.ttf', size)


def scene(media, t):
    frame = Image.new('RGB', (960, 720), '#090c16')
    draw = ImageDraw.Draw(frame)

    def label(x, y, text, size=24, color='white', anchor='mm'):
        draw.text((x, y), text, color, font(size), anchor=anchor)

    if media == 'sync':
        draw.rounded_rectangle((110, 30, 850, 690), 48, '#19151f')
        label(180, 130, 'Changes from AYN Thor', 43, anchor='lm')
        for i, line in enumerate(('New: Astral Vow', 'Updated: Duskkeep', '',
                                  'Duskkeep changed on both devices.',
                                  'Keeping the newer version from',
                                  'AYN Thor.')):
            label(180, 235 + 46*i, line, 30, '#c5c2cd', 'lm')
        label(520, 610, 'Not now', 32)
        label(720, 610, 'Sync', 32)
        return frame

    if media == 'launcher':
        label(68, 66, 'Library', 36, anchor='lm')
        for i, game in enumerate(GAMES):
            x = 215 + 265*i
            frame.paste(cover(i, (220, 290)), (x-110, 120))
            label(x, 444, game, 21)
        label(70, 525, 'All apps  ' + ('+' if t < 1.5 else '−'), 28, anchor='lm')
        if t >= 1.5:
            for i, app in enumerate(('Files', 'Clock', 'Settings')):
                x = 215 + 265*i
                draw.ellipse((x-34, 562, x+34, 630), COLORS[i])
                label(x, 596, app[0], 32, 'black')
                label(x, 661, app)
        if 1 < t < 1.6 or 3.4 < t < 4.5:
            x, y = (230, 525) if t < 2 else (215, 596)
            draw.ellipse((x-45, y-45, x+45, y+45), outline='white', width=4)
        return frame

    index = int(t >= 4) + int(t >= 9.5)
    blend = min(1, max(0, (t - (0, 4.3, 9.8)[index]) / .8)) if index else 1
    led = tuple(round(a + (b-a)*blend) for a, b in zip(COLORS[index-1], COLORS[index]))
    for top, bottom in ((14, 371), (380, 704)):
        draw.rounded_rectangle((100, top, 860, bottom), 38, '#252936', '#595e70', 3)
    draw.rounded_rectangle((130, 365, 830, 386), 10, '#414658')
    frame.paste(cover(index, (588, 330)), (186, 30))
    draw.rectangle((186, 274, 773, 359), '#0c101c')
    label(480, 315, GAMES[index], 40, COLORS[index])
    draw.rounded_rectangle((290, 402, 670, 678), 14, '#080910')
    frame.paste(cover(index, (146, 196)), (407, 419))
    label(480, 646, GAMES[index], 22, COLORS[index])
    for x, y in ((195, 466), (765, 610)):
        for r in range(77, 52, -1):
            strength = ((78-r)/26)**2
            color = tuple(int(a*(1-strength)+b*strength) for a,b in zip((37,41,54), led))
            draw.ellipse((x-r, y-r, x+r, y+r), color)
        for r, color in ((53, led), (46, '#080a11'), (37, '#505461'), (33, '#232632')):
            draw.ellipse((x-r, y-r, x+r, y+r), color)
    for w,h in ((55,18), (18,55)):
        draw.rounded_rectangle((195-w,605-h,195+w,605+h), 6, '#090b12')
    for x,y,key in ((765,426,'X'), (806,467,'A'), (724,467,'Y'), (765,508,'B')):
        draw.ellipse((x-19,y-19,x+19,y+19), '#080a11', '#596071')
        label(x,y,key,18)
    return frame
