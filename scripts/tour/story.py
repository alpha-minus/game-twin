"""Metro-Droid walkthrough, composited from app controls and original game art."""
from pathlib import Path
from functools import lru_cache
from PIL import Image, ImageDraw, ImageEnhance
import math
from scenes import font
from details import access, download, handheld, reactor, vgmenu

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
        frame = asset(captures / (name + '.png'), (960, 720)).copy()
        # Align the navigation in the earlier captures with the vault and overlay bars.
        if name in ('guides0','browser0','downloads2','overlay0'):
            x,y = {'overlay0':(185,667),'downloads2':(86,653)}.get(name,(167,653))
            pen = ImageDraw.Draw(frame)
            pen.rectangle((x-15,y-14,x+15,y+15),'black')
            pen.polygon([(x-13,y),(x,y-11),(x+13,y),(x+9,y),(x+9,y+10),
                         (x+3,y+10),(x+3,y+2),(x-3,y+2),(x-3,y+10),(x-9,y+10),(x-9,y)],
                        '#777777' if name == 'downloads2' else 'white')
        return frame

    def header(frame, title='Metro-Droid'):
        frame.paste('black', (0, 0, 960, 48))
        label(frame, (48, 25), title, 22, '#ff4464')
        frame.paste(shot('guides0').crop((868, 0, 908, 47)), (823, 0))
        pen = ImageDraw.Draw(frame)
        pen.rounded_rectangle((895, 12, 929, 38), 3, outline='white', width=3)
        pen.rectangle((912, 25, 924, 34), 'white')
        return frame

    if media == 'history0.png':
        return shot('history0')
    if media == 'history1.png':
        frame = shot('history1')
        pen = ImageDraw.Draw(frame)
        pen.rectangle((92,425,866,526),frame.getpixel((104,430)))
        label(frame,(133,476),'Continue without access',21)
        pen.rounded_rectangle((459,437,859,515),39,'white')
        label(frame,(549,476),'Open Android settings',22,'black')
        gear = []
        for j in range(32):
            a = math.tau*j/32
            r = 19 if j%4 in (0,1) else 15
            gear.append((508+math.cos(a)*r,476+math.sin(a)*r))
        pen.polygon(gear,'black')
        pen.ellipse((502,470,514,482),'white')
        return frame
    if media in ('history2.png','access','allowed'):
        return access(media)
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
        sheet = shot('downloads0')
        frame.paste(sheet.crop((0,205,960,570)), (0,122))
        frame.paste(sheet.crop((0,582,960,720)),(0,582))
        # The guide-set row now has a separate chapter chooser.
        frame.paste(sheet.getpixel((52,570)),(30,487,930,582))
        label(frame,(645,532),'Choose chapters',23,ACCENT)
        return frame
    if media in ('saving','guideDone'):
        return download(frame,media,t)
    if media == 'reading':
        frame.paste(guide.crop((0,617,960,720)), (0,617))
        frame.paste('black', (0,48,960,110))
        frame.paste(preview('guides',3.3).crop((43,52,87,104)),(43,52))
        label(frame, (106,78), 'Blue lock walkthrough')
        return frame
    if media in ('map', 'scroll', 'options','imageDone','imageSaving'):
        page = Image.new('RGB', (900,1024), '#16171b')
        page.paste(doc)
        page.paste(art.resize((780,494)), (60,516))
        y = int(505*t) if media == 'scroll' else 505
        frame.paste(page.crop((0,y,900,y+505)), (30,110))
        if media in ('imageDone','imageSaving'):
            return download(frame,media,t)
        if media == 'options':
            frame = ImageEnhance.Brightness(frame).enhance(.43)
            frame.paste(shot('downloads2').crop((99,150,861,570)), (99,150))
        return frame

    viewer = header(preview('images',7).copy(), 'Sector 7  /  Flooded Line')
    viewer.paste('#101526', (30,108,930,618))
    viewer.paste(art.resize((806,510)), (77,108))
    if media in ('vg','selected'):
        picker=shot('downloads1')
        picker.paste('black',(95,0,585,103))
        label(picker,(111,42),'VGMaps for Metro-Droid',25)
        picker.paste('black',(0,166,480,529))
        picker.paste(reactor().resize((280,174)),(42,196))
        label(picker,(44,405),'Reactor Loop',22)
        pen=ImageDraw.Draw(picker)
        pen.rectangle((282,205,315,238),'white' if media=='selected' else 'black',outline='white',width=3)
        if media=='selected':
            pen.line([(288,221),(296,229),(309,213)],'black',4)
        else:
            picker.paste('black',(696,0,960,99))
            pen.rounded_rectangle((722,15,937,75),30,'#29282d')
            label(picker,(829,45),'Download (0)',20,'#9b9ba0','mm')
        return picker
    if media in ('album','browseMaps','vgDone','twoMaps'):
        guide.paste('black', (0,260,960,590))
        guide.paste('black', (330,83,550,152))
        label(guide, (360,117), 'Browse Image')
        guide.paste(art.resize((278,176)), (66,270))
        label(guide, (66,470), 'Flooded Line')
        guide.paste(viewer.crop((0,617,960,720)), (0,617))
        if media=='browseMaps':
            return vgmenu(guide)
        if media in ('vgDone','twoMaps'):
            guide.paste(reactor().resize((278,176)),(391,270))
            label(guide,(391,470),'Reactor Loop')
        return download(guide,media,t) if media=='vgDone' else guide
    if media == 'opened':
        return viewer
    if media == 'picker':
        frame = ImageEnhance.Brightness(viewer).enhance(.43)
        dialog = preview('images',11.1)
        frame.paste(dialog.crop((189,218,771,502)), (189,218))
        return frame
    ImageDraw.Draw(viewer).ellipse((621,308,685,372), '#171321')
    check(viewer,653,340)
    if media == 'marked':
        return viewer
    header(viewer, 'Metro-Droid  /  Reactor Loop')
    viewer.paste(reactor().resize((806,510)),(77,108))
    if media=='reactor':
        return viewer
    if media=='permission':
        viewer = story('enabled',captures,cache,preview,0)
        frame = ImageEnhance.Brightness(viewer).enhance(.3)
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

    dual = media.startswith('dual')
    game = asset(HERE / 'metro-droid.png', (960,720)).copy()
    fraction = {'panel':1,'folded':0,'fold':1-t,'unfold':t,
                'dualOpen':t,'dualShot':1,'dualMap':1,'dualClosed':0,'dualClose':1-t}[media]
    panel = shot('overlay0')
    panel.paste('black', (0,0,166,76))
    label(panel, (23,39), 'Metro-Droid', 20)
    if dual:
        panel.paste('black',(0,77,960,637))
        if media in ('dualShot','dualMap','dualClose'):
            panel.paste(game.resize((744,558)),(108,78))
            if media=='dualShot' and t < 1:
                panel=Image.blend(panel,Image.new('RGB',panel.size,'white'),.68*(1-t))
        else:
            panel.paste(reactor(),(30,77))
        pen=ImageDraw.Draw(panel)
        pen.ellipse((842,537,936,631),'#110f17')
        pen.rounded_rectangle((855,563,923,607),7,ACCENT)
        pen.rectangle((872,555,906,567),ACCENT)
        pen.ellipse((876,572,902,598),'#110f17')
    else:
        panel.paste('#161719',(0,77,960,637))
        panel.paste(doc,(30,99))
        panel.paste('black',(232,640,420,718))
        for x,dest in [(327,281),(480,376)]:
            panel.paste(guide.crop((x-42,623,x+42,716)).resize((80,76)),(dest-40,640))
    return handheld(game,panel,fraction,dual)
