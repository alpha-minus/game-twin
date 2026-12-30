"""Metro-Droid walkthrough, composited from app controls and original game art."""
from pathlib import Path
from functools import lru_cache
from PIL import Image, ImageDraw, ImageEnhance
from scenes import font

HERE = Path(__file__).parent
ACCENT = '#ed1744'


@lru_cache(None)
def asset(path, size):
    return Image.open(path).convert('RGB').resize(size, Image.Resampling.LANCZOS)


def label(frame, xy, text, size=22, color='white', anchor='lm'):
    ImageDraw.Draw(frame).text(xy, text, color, font(size), anchor=anchor)


def check(frame, x, y):
    ImageDraw.Draw(frame).line([(x-20,y), (x-6,y+14), (x+21,y-17)], ACCENT, 8, joint='curve')


def story(media, captures, cache, preview, t):
    def shot(name):
        return asset(captures / (name + '.png'), (960, 720)).copy()

    def header(frame, title='Metro-Droid'):
        frame.paste('black', (0, 0, 960, 48))
        label(frame, (48, 25), title, 22, '#ff4464')
        frame.paste(shot('guides0').crop((868, 0, 908, 47)), (823, 0))
        pen = ImageDraw.Draw(frame)
        pen.rounded_rectangle((895, 12, 929, 38), 3, outline='white', width=3)
        pen.rectangle((912, 25, 924, 34), 'white')
        return frame

    if media in ('history0.png', 'history1.png'):
        return shot(media[:-4])
    if media == 'history2.png':
        frame = shot('history2')
        frame.paste(frame.getpixel((630,310)), (193, 296, 630, 333))
        label(frame, (198, 313), 'Metro-Droid')
        return frame
    if media == 'first':
        frame = shot('library0')
        frame.paste('black', (30, 101, 960, 600))
        ImageDraw.Draw(frame).rounded_rectangle((54,120,314,466), 12, ACCENT)
        frame.paste(asset(HERE / 'covers/metro-droid.png', (248,334)), (60,126))
        label(frame, (184,486), 'Metro-Droid', 20, '#ff4464', 'mm')
        return frame

    art = asset(cache / 'doc2.png', (1200,760))
    guide = header(shot('guides0'))
    guide.paste('black', (0, 445, 960, 600))
    for y, title in [(295, 'Blue lock walkthrough'), (385, 'Metro-Droid field manual')]:
        guide.paste('black', (60,y-23,700,y+15))
        label(guide, (72,y), title)
    if media == 'saved':
        return guide
    guide.paste(guide.crop((0,355,960,445)), (0,265))
    guide.paste('black', (0,355,960,445))
    if media in ('found', 'manual'):
        if media == 'found':
            ImageDraw.Draw(guide).rounded_rectangle((52,268,905,349), 12, outline=ACCENT, width=4)
        return guide
    if media == 'suggest':
        menu = shot('guides4')
        guide.paste(menu.crop((316,60,743,720)), (316,60))
        guide.paste(menu.getpixel((687,194)), (400,205,723,266))
        label(guide, (409,220), 'Go to Metro-Droid', 21, '#ff4464')
        label(guide, (409,250), 'walkthrough', 21)
        return guide

    frame = header(shot('browser0'))
    doc = asset(cache / 'doc0.png', (900,505))
    frame.paste(doc, (30,110))
    if media == 'browser0.png':
        return frame
    if media == 'downloads0.png':
        frame = ImageEnhance.Brightness(frame).enhance(.35)
        frame.paste(shot('downloads0').crop((0,205,960,720)), (0,205))
        return frame
    if media == 'reading' or media == 'permission':
        frame.paste(guide.crop((0,617,960,720)), (0,617))
        frame.paste('black', (0,48,960,110))
        label(frame, (48,78), 'Blue lock walkthrough')
        if media == 'permission':
            frame = ImageEnhance.Brightness(frame).enhance(.3)
            ImageDraw.Draw(frame).rounded_rectangle((88,135,872,575), 36, '#17151e')
            label(frame, (134,196), 'Overlay Mode', 35)
            for i, line in enumerate(('Display Game Twin on top of all apps, with your',
                    'guide, images and achievements one tap away.',
                    'Fold it down to a small handle whenever you',
                    'want the whole screen back.', '',
                    'Android needs your permission to draw over',
                    'other apps.')):
                label(frame, (134,254+32*i), line, 22, '#dad8de')
            label(frame, (492,524), 'Not now')
            label(frame, (676,524), 'Continue')
        return frame
    if media == 'saving':
        frame.paste('#272727', (30,106,930,110))
        if t:
            frame.paste(ACCENT, (30,106,30+int(900*t),110))
        return frame
    if media in ('map', 'scroll', 'options'):
        page = Image.new('RGB', (900,1024), '#16171b')
        page.paste(doc)
        page.paste(art.resize((780,494)), (60,516))
        y = int(505*t) if media == 'scroll' else 505
        frame.paste(page.crop((0,y,900,y+505)), (30,110))
        if media == 'options':
            frame = ImageEnhance.Brightness(frame).enhance(.43)
            frame.paste(shot('downloads2').crop((99,150,861,570)), (99,150))
        return frame

    viewer = header(preview('images',7).copy(), 'Sector 7  /  Flooded Line')
    viewer.paste('#101526', (30,108,930,618))
    viewer.paste(art.resize((806,510)), (77,108))
    if media == 'album':
        guide.paste('black', (0,260,960,590))
        guide.paste('black', (330,83,550,152))
        label(guide, (360,117), 'Browse Image')
        guide.paste(art.resize((278,176)), (66,270))
        label(guide, (66,470), 'Flooded Line')
        guide.paste(viewer.crop((0,617,960,720)), (0,617))
        return guide
    if media == 'opened':
        return viewer
    if media == 'picker':
        frame = ImageEnhance.Brightness(viewer).enhance(.43)
        dialog = preview('images',11.1)
        frame.paste(dialog.crop((189,218,771,502)), (189,218))
        frame.paste('black', (236,305,730,392))
        for x, dest in zip((298,420,541,662), (271,376,480,584)):
            frame.paste(dialog.crop((x-35,310,x+35,386)), (dest-35,310))
        check(frame,689,346)
        return frame
    ImageDraw.Draw(viewer).ellipse((621,308,685,372), '#171321')
    check(viewer,653,340)
    if media == 'marked':
        return viewer
    if media in ('off','on'):
        frame = preview('sleep',1.7).copy()
        pen = ImageDraw.Draw(frame)
        for y in ([560,672] if media == 'off' else [672]):
            pen.rounded_rectangle((674,y-29,755,y+29), 29, '#363439', '#929095', 3)
            pen.ellipse((683,y-17,717,y+17), '#aaa8ac')
        return frame
    if media == 'enabled':
        bar = shot('downloads2').crop((0,617,960,720))
        bar = ImageEnhance.Brightness(bar).enhance(2.25)
        viewer.paste('black', (0,617,960,720))
        for x, dest in zip((87,367),(96,558)):
            viewer.paste(bar.crop((x-46,0,x+46,103)), (dest-46,617))
        # Keep the active Image button and the neighboring tabs from the viewer.
        for x, dest in [(480,404),(327,250),(641,700),(801,844)]:
            viewer.paste(preview('images',7).crop((x-48,618,x+48,720)), (dest-48,618))
        return viewer

    assert media in ('panel','folded','fold','unfold'), media
    game = asset(HERE / 'metro-droid.png', (960,720)).copy()
    fraction = {'panel':1,'folded':0,'fold':1-t,'unfold':t}[media]
    if fraction:
        panel = shot('overlay0')
        panel.paste('black', (0,0,166,76))
        label(panel, (23,39), 'Metro-Droid', 20)
        panel.paste('#161719', (0,77,960,636))
        panel.paste(doc, (30,99))
        panel.paste('black', (308,639,424,718))
        panel.paste('black', (233,639,307,718))
        for x,dest in [(327,281),(480,376)]:
            panel.paste(guide.crop((x-42,623,x+42,716)).resize((80,76)), (dest-40,640))
        game.paste(panel.resize((800,600)), (int(60+900*(1-fraction)),60))
    pen = ImageDraw.Draw(game)
    pen.ellipse((875,319,957,401), '#16131b', '#fc4566', 3)
    mask = Image.new('L', (70,70))
    ImageDraw.Draw(mask).ellipse((0,0,69,69), fill=255)
    game.paste(shot('library0').crop((46,12,116,82)), (881,325), mask)
    return game
