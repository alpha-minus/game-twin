"""Build both tours from Compose controls, artwork and scripted transitions."""
from functools import lru_cache
from pathlib import Path
import math
import runpy
import subprocess
import sys
import textwrap

from PIL import Image, ImageDraw, ImageFont
from scenes import font
from story import story

HERE = Path(__file__).resolve().parent
RAW = HERE.parents[1] / 'tutorials/v1'
CAPTURES = HERE.parents[1] / 'app/build/tutorials'
CACHE = Path(sys.argv[1]).resolve()
CACHE.mkdir(exist_ok=True, parents=True)

FPS = 12
WIDTH, HEIGHT = 960, 864
VIEW = 720
CRIMSON = '#dc143c'


@lru_cache(None)
def subtitle(text):
    """Match Obsidian, the default monospace type and Crimson focus color."""
    band = Image.new('RGB', (WIDTH, HEIGHT - VIEW), 'black')
    draw = ImageDraw.Draw(band)
    for size in (32, 30, 28):
        font = ImageFont.truetype('NotoSansMono-Regular.ttf', size)
        lines = textwrap.wrap(text, int(884 / font.getlength('M')), break_on_hyphens=False)
        if len(lines) <= 2:
            break
    assert len(lines) <= 2, text
    # A small pixel cursor marks the instruction without covering the app.
    for i, length in enumerate((1, 2, 3, 4, 3, 2, 1)):
        y = 55 + i * 5
        draw.rectangle((20, y, 19 + length * 5, y + 4), fill=CRIMSON)
    for i, line in enumerate(lines):
        draw.text((54, 72 + 42 * (i - (len(lines) - 1) / 2)), line,
                  font=font, anchor='lm', fill='white')
    return band


def tap(draw, point, t):
    if not 0 <= t < 1:
        return
    x, y = point
    radius = round(43 - 12 * math.sin(math.pi * t))
    for extra, color, width in ((3, 'black', 10), (2, 'white', 7), (0, CRIMSON, 4)):
        r = radius + extra
        draw.ellipse((x-r, y-r, x+r, y+r), outline=color, width=width)


@lru_cache(None)
def preview(name, at):
    data = subprocess.check_output([
        'ffmpeg', '-v', 'error', '-ss', str(at), '-i', str(RAW / f'preview_{name}.mp4'),
        '-vf', 'crop=960:768:0:96,scale=900:720,pad=960:720:30:0',
        '-frames:v', '1', '-pix_fmt', 'rgb24', '-f', 'rawvideo', '-'])
    return Image.frombytes('RGB', (960, 720), data)


def preview_segment(media, start, stop, count):
    """Strip the preview caption and fit its action to the new reading time."""
    rate = count / (stop - start)
    filters = (f'crop=960:768:0:96,scale=900:720,pad=960:720:30:0,'
               f'trim=duration={stop-start},setpts=PTS-STARTPTS,fps={rate},tpad=stop_mode=clone:stop={count}')
    command = ['ffmpeg', '-v', 'error', '-ss', str(start), '-i',
               str(RAW / f'preview_{media}.mp4'), '-vf', filters,
               '-frames:v', str(count), '-pix_fmt', 'rgb24', '-f', 'rawvideo', '-']
    with subprocess.Popen(command, stdout=subprocess.PIPE) as decoder:
        for _ in range(count):
            yield Image.frombytes('RGB', (WIDTH, VIEW), decoder.stdout.read(WIDTH * VIEW * 3))
    assert decoder.returncode == 0


def viewport(media, offset, count):
    for i in range(count):
        if i == 0 or media in ('scroll', 'saving', 'unfold', 'fold', 'dualOpen', 'dualClose', 'dualShot'):
            t = min(1, max(0, (i / FPS - .1) / (.45 if media in ('fold', 'unfold', 'dualOpen', 'dualClose', 'dualShot') else 2.4)))
            shot = story(media, CAPTURES, CACHE, preview, t*t*(3-2*t))
        yield shot


def render(name, steps):
    rows = [row.split('\t') for row in steps.splitlines()]
    for row in rows:
        if len(row) == 3:
            row.append('')
    total = sum(round(float(row[0]) * FPS) for row in rows)
    assert 120 * FPS < total <= 600 * FPS
    chapters = []
    lengths = runpy.run_path(str(HERE.parent / 'render-previews.py'))['lengths']
    output = CACHE / f'tour_{name}.mp4'
    command = ['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24',
               '-s', '960x864', '-r', str(FPS), '-i', '-', '-c:v', 'libx264',
               '-profile:v', 'baseline', '-threads', '3', '-pix_fmt', 'yuv420p',
               '-crf', '20', '-g', '36', '-movflags', '+faststart', str(output)]
    frame = Image.new('RGB', (WIDTH, HEIGHT))
    draw = ImageDraw.Draw(frame)
    elapsed = 0
    with subprocess.Popen(command, stdin=subprocess.PIPE) as encoder:
        for index, (seconds, media, offset, *fields) in enumerate(rows):
            count = round(float(seconds) * FPS)
            points = [tuple(map(int, p.split(','))) for p in fields[1:]]
            if media in ('title', 'end'):
                if media == 'title':
                    chapters.append((elapsed // FPS, fields[0]))
                card = Image.new('RGB', (WIDTH, VIEW), '#101014')
                pen = ImageDraw.Draw(card)
                pen.text((74, 284), 'GAME TWIN' if media == 'end' else f'{name.replace("_", " ").upper()}   /   {len(chapters):02}', '#ff5273', font(26))
                pen.text((70, 342), fields[0], 'white', font(48))
                pen.rectangle((74, 434, 166, 440), fill=CRIMSON)
                shots = [card] * count
            elif media in ('display','accent','ledOff','ledOn','lights'):
                from lighting import lighting
                shots = (lighting(media, float(offset) + i / FPS, preview) for i in range(count))
            elif name == 'full_features':
                following = rows[index+1] if index+1 < len(rows) else None
                stop = float(following[2]) if following and following[1] == media else lengths[media]
                if media == 'images':
                    stop = min(stop, 7)  # End after the screenshot, before the map tutorial.
                shots = preview_segment(media, float(offset), stop, count)
            else:
                shots = viewport(media, float(offset), count)
            for i, shot in enumerate(shots):
                frame.paste(shot)
                frame.paste(subtitle(fields[0]) if fields[0] and media not in ('title', 'end') else 'black',
                            (0, VIEW, WIDTH, HEIGHT))
                draw.rectangle((0, VIEW, WIDTH, VIEW+3), fill='#272727')
                draw.rectangle((0, VIEW, WIDTH*(elapsed+1)//total, VIEW+3), fill=CRIMSON)
                for n, point in enumerate(points):
                    start = (n + 1) * count / len(points) - 1.6 * FPS
                    tap(draw, point, (i - start) / (1.3 * FPS))
                encoder.stdin.write(frame.tobytes())
                elapsed += 1
    assert encoder.returncode == 0
    actual = subprocess.check_output(['ffprobe', '-v', 'error', '-show_entries',
                                      'stream=nb_frames', '-of', 'csv=p=0', str(output)])
    assert int(actual) == total
    (RAW / output.name).write_bytes(output.read_bytes())
    assets = HERE.parents[1] / 'app/src/main/assets'
    (assets / f'tour_{name}.tsv').write_text(''.join(
        f'{second}\t{title}\n' for second, title in chapters))
    print(name, total / FPS, flush=True)


name = sys.argv[2] if len(sys.argv) > 2 else 'essentials'
if name == 'essentials':
    runpy.run_path(str(HERE.parent / 'render-previews.py'))['fixtures'](CACHE)
script = {'essentials': 'steps.tsv', 'full_features': 'full_features.tsv'}[name]
steps = (HERE / script).read_text().strip()
for row in steps.splitlines():
    if len(row.split('\t')) > 3:
        subtitle(row.split('\t')[3])
render(name, steps)
