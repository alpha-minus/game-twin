"""Rebuild the offline tours with real Compose captures and preview footage."""
from functools import lru_cache
from pathlib import Path
import math
import runpy
import subprocess
import sys
import textwrap

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
RAW = HERE.parents[1] / 'app/src/main/res/raw'
CAPTURES = HERE.parents[1] / 'app/build/tutorials'
CACHE = Path(sys.argv[1]).resolve()
CACHE.mkdir(exist_ok=True, parents=True)
CUES = runpy.run_path(str(HERE.parent / 'render-previews.py'))['clips']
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


def viewport(media, offset, count):
    # The original clips have a 96px caption strip. Retain the app viewport
    # and reuse their timed instructions below it, like the new captures.
    video = not media.isdigit() and not media.endswith('.png')
    source = (RAW / f'preview_{media}.mp4' if video else
              CACHE / media if media.isdigit() else CAPTURES / media)
    still = not video and media not in ('52', '55')
    args = ['ffmpeg', '-v', 'error', '-threads', '1']
    if media == '24':
        args += ['-f', 'image2', '-c:v', 'mjpeg']
    args += ['-i', str(source), '-ss', str(offset)]
    filters = ['crop=960:768:0:96'] if video else []
    if media in ('52', '55'):
        filters += ['scale=480:-2', 'hqdn3d=5:4:7:5']
    filters += ['scale=960:720:force_original_aspect_ratio=decrease:flags=lanczos',
                'pad=960:720:(ow-iw)/2:(oh-ih)/2']
    if not still:
        filters += [f'fps={FPS}']
    args += ['-vf', ','.join(filters), '-frames:v', str(1 if still else count),
             '-pix_fmt', 'rgb24', '-f', 'rawvideo', '-']
    with subprocess.Popen(args, stdout=subprocess.PIPE) as decoder:
        for i in range(count):
            if not still or i == 0:
                data = decoder.stdout.read(WIDTH * VIEW * 3)
                assert len(data) == WIDTH * VIEW * 3, (media, i)
                shot = Image.frombytes('RGB', (WIDTH, VIEW), data)
            yield shot
    assert decoder.returncode == 0, media


def render(name, steps):
    rows = [row.split('\t') for row in steps.splitlines()]
    total = sum(round(float(row[0]) * FPS) for row in rows)
    assert total < 60 * FPS if name == 'essentials' else total <= 240 * FPS
    output = CACHE / f'tour_{name}.mp4'
    command = ['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24',
               '-s', '960x864', '-r', str(FPS), '-i', '-', '-c:v', 'libx264',
               '-profile:v', 'baseline', '-threads', '3', '-pix_fmt', 'yuv420p',
               '-crf', '20', '-g', '36', '-movflags', '+faststart', str(output)]
    frame = Image.new('RGB', (WIDTH, HEIGHT))
    draw = ImageDraw.Draw(frame)
    elapsed = 0
    with subprocess.Popen(command, stdin=subprocess.PIPE) as encoder:
        for seconds, media, offset, *fields in rows:
            count = round(float(seconds) * FPS)
            points = [tuple(map(int, p.split(','))) for p in fields[1:]]
            for i, shot in enumerate(viewport(media, float(offset), count)):
                frame.paste(shot)
                if fields:
                    text = fields[0]
                else:
                    text = next(c[2] for c in reversed(CUES[media])
                                if c[0] <= float(offset) + i / FPS)
                frame.paste(subtitle(text), (0, VIEW))
                draw.rectangle((0, VIEW, WIDTH, VIEW+3), fill='#272727')
                draw.rectangle((0, VIEW, WIDTH*(elapsed+1)//total, VIEW+3), fill=CRIMSON)
                for n, point in enumerate(points):
                    start = (n + 0.4) * count / len(points)
                    tap(draw, point, (i - start) / (1.3 * FPS))
                encoder.stdin.write(frame.tobytes())
                elapsed += 1
    assert encoder.returncode == 0
    actual = subprocess.check_output(['ffprobe', '-v', 'error', '-show_entries',
                                      'stream=nb_frames', '-of', 'csv=p=0', str(output)])
    assert int(actual) == total
    (RAW / output.name).write_bytes(output.read_bytes())
    print(name, total / FPS, flush=True)


for line in (HERE / 'sources.txt').read_text().splitlines():
    key, url = line.split()
    if not (CACHE / key).exists():
        subprocess.run(['curl', '-fsSL', url, '-o', str(CACHE / key)], check=True)

parts = (HERE / 'steps.tsv').read_text().strip().split('\n\n')
for name, steps in zip(('essentials', 'advanced'), parts, strict=True):
    render(name, steps)
