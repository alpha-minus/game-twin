"""Permission screens, download states and handheld examples for Essentials."""
from functools import lru_cache
from pathlib import Path
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter
from scenes import font

RES = Path(__file__).resolve().parents[2] / 'app/src/main/res/drawable-nodpi'
RED = '#ff4565'
MUTED = '#c4c0ca'


def text(im, x, y, copy, size=22, color='white', anchor='lm'):
    ImageDraw.Draw(im).text((x,y), copy, color, font(size), anchor=anchor)


def access(media):
    im = Image.new('RGB',(960,720),'#141318')
    d = ImageDraw.Draw(im)
    if media != 'history2.png':
        d.line([(70,55),(52,72),(70,89)],'white',4)
        d.line([(52,72),(92,72)],'white',4)
        text(im,132,72,'All files access',36)
        text(im,68,186,'Game Twin',32)
        d.rounded_rectangle((40,238,920,362),36,'#28262e')
        text(im,68,300,'Allow access to manage all files',26)
        enabled = media == 'allowed'
        d.rounded_rectangle((771,271,881,329),30,'#d0bcff' if enabled else '#59565f')
        x = 850 if enabled else 802
        d.ellipse((x-20,280,x+20,320),'#382650' if enabled else '#dedce6')
        return im
    im.paste('black',(0,0,960,720))
    d.rounded_rectangle((76,18,884,702),38,'#17151e')
    text(im,121,73,'Auto Detect is ready',33)
    text(im,121,128,'Launch a game from a connected source.',22,MUTED)
    d.rounded_rectangle((116,163,844,252),18,'#2a2831')
    text(im,147,189,'Last played',18,MUTED)
    text(im,147,224,'Metro-Droid',24)
    text(im,121,288,'Sources')
    d.rounded_rectangle((116,315,844,600),18,'#23212a')
    for i,name in enumerate(('ES-DE','Cocoon','RetroArch','NeoStation')):
        y=351+i*71
        if i:
            d.line((133,y-36,827,y-36),'#403d48',2)
        d.ellipse((142,y-9,160,y+9),'#85dbab' if not i else '#928d98')
        text(im,184,y-12,name,21)
        text(im,184,y+13,'Unavailable' if i else 'Connected',17,MUTED if i else '#85dbab')
        text(im,818,y,('Choose' if i else 'Change')+' folder ›',20,'white','rm')
    d.rounded_rectangle((719,614,845,672),31,'white')
    text(im,782,642,'Done',23,'black','mm')
    return im


def download(im, media, t):
    if media == 'saving':
        im=ImageEnhance.Brightness(im.filter(ImageFilter.GaussianBlur(14))).enhance(.35)
        d=ImageDraw.Draw(im)
        d.ellipse((378,191,582,395),outline='#39353d',width=12)
        d.arc((378,191,582,395),t*840,t*840+244,RED,12)
        text(im,480,451,'Saving guide…',25,'white','mm')
        text(im,480,525,'Cancel',22,RED,'mm')
        return im
    d=ImageDraw.Draw(im)
    d.rounded_rectangle((72,447,888,563),20,'#211f28')
    if media=='imageSaving':
        text(im,112,506,'Downloading image…')
        text(im,744,506,'Cancel',22,RED)
        return im
    if media=='imageDone':
        text(im,105,487,'Image saved',23)
        text(im,105,527,'Flooded Line',20,MUTED)
    elif media=='vgDone':
        text(im,105,505,'Done: 1 saved',24,RED)
        d.rounded_rectangle((751,471,858,539),34,outline=MUTED,width=2)
        text(im,805,505,'OK',22,RED,'mm')
        return im
    else:
        text(im,105,505,'Saved: Blue lock walkthrough',23)
    d.rounded_rectangle((601,471,745,539),34,outline=MUTED,width=2)
    text(im,673,505,'Open',23,RED,'mm')
    text(im,810,505,'Close',22,MUTED,'mm')
    return im


@lru_cache(None)
def reactor():
    im=Image.new('RGB',(900,560),'#0a1422')
    d=ImageDraw.Draw(im)
    for x in range(0,901,25):
        d.line((x,0,x,560),'#172437')
    for y in range(0,561,25):
        d.line((0,y,900,y),'#172437')
    for color,points in [
        ('#f2b555',[(65,299),(190,299),(190,123),(407,123)]),
        ('#ec749d',[(407,123),(693,123),(693,412),(407,412),(407,123)]),
        ('#55dace',[(407,412),(194,412),(194,496),(70,496)]),
        ('#9484ff',[(693,300),(825,300),(825,490)])]:
        d.line(points,color,54,joint='curve')
        for x,y in points:
            d.rounded_rectangle((x-32,y-32,x+32,y+32),6,'#162439',color,4)
    for x,y,copy in [(60,232,'Intake'),(151,57,'Lift'),(425,57,'Reactor Loop'),(482,273,'Core'),(726,229,'Exit'),(252,498,'Coolant')]:
        text(im,x,y,copy,26)
    for x,y,c in [(407,123,'E'),(693,412,'M'),(194,496,'M'),(825,300,'E')]:
        text(im,x,y,c,29,'#ffe293','mm')
    return im


def vgmenu(im):
    d=ImageDraw.Draw(im)
    d.rounded_rectangle((316,152,866,492),14,'#17151f')
    d.rounded_rectangle((322,159,860,269),12,'#321823')
    for i,(name,desc) in enumerate([('VGMaps','Browse vgmaps.com maps for Metro-Droid'),
            ('Neoseeker','Search maps and charts'),('Google','Search full map image')]):
        y=195+109*i
        text(im,356,y,name,24)
        text(im,356,y+38,desc,20,MUTED)
    return im


def handheld(game, panel, fraction, dual):
    im=Image.new('RGB',(960,720),'#0c0d13')
    d=ImageDraw.Draw(im)
    if dual:
        d.rounded_rectangle((229,7,731,334),33,'#292b35','#535664',3)
        im.paste(game.resize((400,300)),(280,20))
        d.rounded_rectangle((241,327,719,349),10,'#4b4d57')
        bounds=(150,347,810,698)
        x,y,w,h=274,360,412,310
        # The game's lower screen is a live equipment display.
        screen=Image.new('RGB',(412,310),'#080713')
        pen=ImageDraw.Draw(screen)
        pen.rectangle((9,9,402,301),outline='#7144a6',width=3)
        text(screen,30,44,'METRO-DROID',23,'#f99340')
        text(screen,30,91,'SYSTEMS   /   LINE 07',17,'#b495fc')
        for j,(item,val) in enumerate([('ENERGY','89'),('MISSILES','015'),('PLASMA','READY')]):
            text(screen,32,144+j*56,item,20)
            text(screen,370,144+j*56,val,21,'#73ffe2','rm')
    else:
        bounds=(8,84,952,636)
        x,y,w,h=141,106,678,508
        screen=game.resize((w,h))
    d.rounded_rectangle(bounds,46,'#272933','#535664',3)
    for side in (-1,1):
        cx=480+side*(w//2+63)
        cy=y+h//2
        for r,c in [(43,'#0e1119'),(36,'#565a68'),(31,'#323642')]:
            d.ellipse((cx-r,cy-66-r,cx+r,cy-66+r),c)
        if side==-1:
            d.rounded_rectangle((cx-38,cy+48,cx+38,cy+74),5,'#0c0e14')
            d.rounded_rectangle((cx-13,cy+23,cx+13,cy+99),5,'#0c0e14')
        else:
            for dx,dy,k in [(0,-27,'X'),(27,0,'A'),(-27,0,'Y'),(0,27,'B')]:
                d.ellipse((cx+dx-16,cy+dy+45,cx+dx+16,cy+dy+77),'#0c0e14')
                text(im,cx+dx,cy+dy+61,k,15,'white','mm')
    if fraction:
        screen.paste(panel.resize((w,h)),(round(w*(1-fraction)),0))
    im.paste(screen,(x,y))
    r=21 if dual else 32
    cx,cy=x+w-r,y+h//2
    d.ellipse((cx-r,cy-r,cx+r,cy+r),'#0b0217','#4ce08a',2)
    with Image.open(RES/'emblem_adventure.png') as icon:
        icon=icon.convert('RGBA').resize((2*r-4,2*r-4))
        im.paste(icon,(cx-r+2,cy-r+2),icon)
    return im
