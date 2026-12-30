"""Compose intermediate states from the same 960 x 720 tutorial captures."""
from PIL import Image, ImageDraw, ImageEnhance
from scenes import font


def story(media, captures, art, t):
    def shot(name):
        return Image.open(captures / (name + '.png')).convert('RGB').resize((960, 720))

    if media == 'first':
        frame = shot('library0')
        frame.paste('black', (335, 100, 960, 600))
        return frame

    guide = shot('guides0')
    guide.paste('black', (0, 445, 960, 600))
    if media == 'saved':
        return guide
    guide.paste(guide.crop((0, 355, 960, 445)), (0, 265))
    guide.paste('black', (0, 355, 960, 445))
    if media == 'manual':
        return guide
    if media == 'suggest':
        menu = shot('guides4')
        menu.paste(guide.crop((0, 265, 315, 600)), (0, 265))
        menu.paste('black', (770, 265, 960, 600))
        return menu

    frame = shot('browser0')
    draw = ImageDraw.Draw(frame)
    if media == 'reading':
        frame.paste(guide.crop((0, 617, 960, 720)), (0, 617))
        draw.rectangle((0, 45, 960, 105), 'black')
        draw.text((48, 60), 'Vent shaft walkthrough', 'white', font(22))
    elif media == 'saving':
        draw.rectangle((30, 106, 930, 110), '#272727')
        draw.rectangle((30, 106, 30 + int(900 * t), 110), '#dc143c')
    elif media == 'album':
        frame = guide
        draw = ImageDraw.Draw(frame)
        draw.rectangle((0, 260, 960, 590), 'black')
        draw.rectangle((330, 83, 550, 152), 'black')
        draw.text((360, 101), 'Browse Image', 'white', font(22))
        frame.paste(art.resize((278, 176)), (66, 270))
        draw.text((66, 458), 'Patent Office', 'white', font(21))
        frame.paste(shot('browser0').crop((0, 618, 960, 720)), (0, 618))
        draw.rectangle((590, 625, 700, 713), 'black')
        draw.text((640, 660), '◎', 'white', font(28), anchor='mm')
        draw.text((640, 687), 'Browser', 'white', font(16), anchor='mm')
        draw.ellipse((455, 629, 505, 679), '#350510')
        draw.text((480, 654), '▣', '#dc143c', font(26), anchor='mm')
    else:
        page = Image.new('RGB', (900, 1024), '#16171b')
        page.paste(frame.crop((30, 110, 930, 615)))
        page.paste(art.resize((780, 494)), (60, 516))
        y = int(505 * t)
        frame.paste(page.crop((0, y, 900, y+505)), (30, 110))
        if media == 'options':
            frame = ImageEnhance.Brightness(frame).enhance(.43)
            frame.paste(shot('downloads2').crop((99, 150, 861, 570)), (99, 150))
    return frame
