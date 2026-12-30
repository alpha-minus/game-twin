"""Guide Display settings and a three-game adaptive lighting demonstration."""
from colorsys import hsv_to_rgb
from functools import lru_cache

from PIL import Image, ImageDraw, ImageEnhance, ImageFilter

from details import device, text
from scenes import cover, GAMES

ACCENTS = ((46, 171, 255), (255, 54, 35), (185, 87, 255))


@lru_cache(None)
def library(index):
    im = device(True).copy()
    banner = cover(index, (694, 276)).filter(ImageFilter.GaussianBlur(14))
    im.paste(ImageEnhance.Brightness(banner).enhance(.52), (133,33))
    im.paste(cover(index,(201,268)),(380,37))
    im.paste('#090910',(283,366,678,688))
    pen = ImageDraw.Draw(im)
    for i, x in enumerate((351,480,609)):
        w = 115 if i == index else 93
        h = round(w * 4 / 3)
        art = cover(i,(w,h))
        if i != index:
            art = ImageEnhance.Brightness(art).enhance(.48)
        else:
            pen.rounded_rectangle((x-w//2-5,498-h//2-5,x+w//2+5,498+h//2+5),
                                  8, outline=ACCENTS[index],width=4)
        im.paste(art,(x-w//2,498-h//2))
    text(im,480,625,GAMES[index],30,ACCENTS[index],'mm')
    return im


@lru_cache(None)
def glow(index, step):
    im = library(index).copy()
    pen = ImageDraw.Draw(im)
    color = tuple(round(a+(b-a)*step/12) for a,b in zip(ACCENTS[index-1],ACCENTS[index]))
    for x,y in ((194,427),(766,543)):
        for r in range(50,34,-1):
            intensity = max(.04,1-abs(r-41)/8)**2
            shade = tuple(round(15+v*.93*intensity) for v in color)
            pen.ellipse((x-r,y-r,x+r,y+r),outline=shade,width=2)
        pen.ellipse((x-40,y-40,x+40,y+40),outline=tuple(100+v//2 for v in color),width=2)
    return im


@lru_cache(None)
def settings(media,preview):
    im=preview('guides',3.3).copy()
    pen=ImageDraw.Draw(im)
    pen.ellipse((792,62,828,98),'white')
    for x,y in [(800,78),(807,70),(818,73),(823,82)]:
        pen.ellipse((x-2,y-2,x+2,y+2),'black')
    pen.ellipse((810,84,830,100),'black')
    if media=='display':
        return im
    im=ImageEnhance.Brightness(im).enhance(.38)
    pen=ImageDraw.Draw(im)
    pen.rounded_rectangle((35,155,925,780),32,'#09090b')
    pen.rounded_rectangle((445,178,515,184),3,'#69686f')
    accent='#ed1744' if media=='accent' else ACCENTS[2]
    def slider(y,end):
        pen.rounded_rectangle((110,y-4,839,y+4),4,'#424047')
        pen.rounded_rectangle((110,y-4,end,y+4),4,accent)
        pen.ellipse((end-12,y-12,end+12,y+12),accent)
    def toggle(y,on):
        pen.rounded_rectangle((771,y-24,854,y+24),24,accent if on else '#47464b')
        x=831 if on else 794
        pen.ellipse((x-17,y-17,x+17,y+17),'white')
    if media=='accent':
        text(im,85,231,'Text size')
        text(im,85,280,'100%')
        text(im,780,280,'Reset',21,accent)
        slider(323,433)
        text(im,85,380,'Theme')
        for i,c in enumerate(('#111116','#ebdfcc','#352635','#163b41','#362315','#182e50','#333c4d')):
            x=114+i*92
            pen.rounded_rectangle((x-32,411,x+32,475),13,c,accent if i==0 else '#55535a',3)
            text(im,x,443,'A',30,'black' if i==1 else 'white','mm')
        text(im,85,523,'Accent color')
        for i,c in enumerate(('#ed1744','#ffa043','#ebcc42','#63cb79','#43cccc','#5aa6ff','#a37df6','#f882bb')):
            x=206+92*i
            pen.ellipse((x-29,559,x+29,617),c)
        for a in range(360):
            c=tuple(round(v*255) for v in hsv_to_rgb(a/360,.9,.95))
            pen.pieslice((83,557,145,619),a,a+2,c)
        pen.polygon([(114,566),(119,582),(135,588),(119,593),(114,610),(109,593),(93,588),(109,582)],'white')
        text(im,85,668,'Font')
    else:
        text(im,85,239,'Reader Mode',26)
        toggle(239,False)
        text(im,85,313,'LED',22,'#cccbd1')
        text(im,85,361,'Joystick LED must be turned on in device settings.',21,'#cccbd1')
        text(im,85,395,'Supported on devices like AYN Odin and AYN Thor.',21,'#cccbd1')
        text(im,85,481,'LED follows accent color',26)
        toggle(481,media=='ledOn')
        if media=='ledOn':
            for y,copy,value,end in [(550,'Brightness','100%',838),(636,'Saturation','0%',111)]:
                text(im,85,y,copy)
                text(im,850,y,value,22,'white','rm')
                slider(y+39,end)
    return im


def lighting(media,t,preview):
    if media!='lights':
        return settings(media,preview)
    index=int(t>=4)+int(t>=9)
    step=12 if not index else max(0,min(12,round((t-(4 if index==1 else 9)-.3)*13)))
    return glow(index,step)
