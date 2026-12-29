"""Render both offline tours from the bundled previews and cached release media."""
from pathlib import Path
import subprocess
import sys
import tempfile
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
RAW = HERE.parents[1] / 'app/src/main/res/raw'
CAPTURES = HERE.parents[1] / 'app/build/tutorials'
CACHE = Path(sys.argv[1]).resolve()
CACHE.mkdir(exist_ok=True, parents=True)
FPS = 12


def caption(path, part, title, body):
    card = Image.new("RGB", (960, 864), "#0e1016")
    draw = ImageDraw.Draw(card)
    bold = ImageFont.truetype("NotoSans-Bold.ttf", 46)
    small = ImageFont.truetype("NotoSans-Bold.ttf", 23)
    font = ImageFont.truetype("NotoSans-Regular.ttf", 35)
    draw.text((38, 18), 'GAME TWIN    /    ' + part.upper(), '#ff8895', small)
    draw.text((36, 54), title, 'white', bold)
    lines = ['']
    for word in body.split():
        trial = (lines[-1] + ' ' + word).strip()
        if font.getlength(trial) > 884:
            lines.append(word)
        else:
            lines[-1] = trial
    assert len(lines) <= 3, title
    draw.multiline_text((38, 680), '\n'.join(lines), '#f2f4ff', font, spacing=8)
    card.save(path)


def frames(row, part, card, sink):
    duration, media, *details = row.split('\t')
    source = (CACHE / media if media.isdigit() else
              CAPTURES / media if media.endswith('.png') else RAW / f'preview_{media}.mp4')
    args = ['ffmpeg', '-v', 'error', '-threads', '2', '-i', str(source)]
    # Force still decoding for JPEGs with embedded motion-photo metadata.
    if media == '24':
        args[5:5] = ['-f', 'image2', '-c:v', 'mjpeg']
    if details:
        offset, title, body, *taps = details
        caption(card, part, title, body)
        # Reuse the actual viewport below the preview's original instruction banner.
        crop = 'crop=960:768:0:96,' if source.suffix == '.mp4' else ''
        if media == '52':
            crop = 'scale=480:-2,hqdn3d=5:4:7:5,'
        trim = f'trim=start={offset},setpts=PTS-STARTPTS,' if int(offset) else ''
        freeze = 'trim=end_frame=1,' if source.suffix == '.mp4' and media not in ('guides', 'browser', 'images') else ''
        # Pulse around each target in order. Coordinates refer to the final 960 x 864 frame.
        ring = card.with_name('tap.png')
        if taps and not ring.exists():
            pointer = Image.new("RGBA", (76, 76))
            circle = ImageDraw.Draw(pointer)
            circle.ellipse((4, 4, 72, 72), outline='#15121a', width=8)
            circle.ellipse((6, 6, 70, 70), outline='#ffda65', width=4)
            pointer.save(ring)
        effects = ''
        for index, tap in enumerate(taps):
            x, y = map(int, tap.split(','))
            start = (index + 0.45) * int(duration) / len(taps)
            effects += (f"[stage{index}];[stage{index}][{index+2}:v]overlay={x-38}:{y-38}:"
                        f"enable='between(t,{start},{start+1.3})*lt(mod(t-{start},0.65),0.51)'")
        args += ['-i', str(card)] + ['-i', str(ring)] * len(taps) + ['-filter_complex',
                 f'[0:v]{trim}{freeze}{crop}scale=900:534:force_original_aspect_ratio=decrease,'
                 f'tpad=stop_mode=clone:stop_duration={duration},fps={FPS}[shot];'
                 f'[1:v]tpad=stop_mode=clone:stop_duration={duration},fps={FPS}[bg];'
                 '[bg][shot]overlay=(W-w)/2:128+(534-h)/2' + effects]
    else:
        args += ['-vf', f'fps={FPS}']
    subprocess.run(args + ['-frames:v', str(int(duration)*FPS), '-pix_fmt', 'yuv420p',
                           '-f', 'rawvideo', '-'], stdout=sink, check=True)


for line in (HERE / 'sources.txt').read_text().splitlines():
    key, url = line.split()
    if not (CACHE / key).exists():
        subprocess.run(['curl', '-fsSL', url, '-o', str(CACHE / key)], check=True)

parts = (HERE / 'steps.tsv').read_text().strip().split('\n\n')
for name, steps in zip(('essentials', 'advanced'), parts, strict=True):
    rows = steps.splitlines()
    seconds = sum(int(row.split()[0]) for row in rows)
    assert seconds < 60 if name == 'essentials' else seconds <= 240
    output = CACHE / f'tour_{name}.mp4'
    with tempfile.TemporaryDirectory() as tmp:
        with subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt',
                               'yuv420p', '-s', '960x864', '-r', str(FPS), '-i', '-',
                               '-c:v', 'libx264', '-profile:v', 'baseline', '-threads', '3',
                               '-crf', '23', '-g', '72', '-movflags', '+faststart', str(output)],
                              stdin=subprocess.PIPE) as encoder:
            for row in rows:
                frames(row, name, Path(tmp)/'title.png', encoder.stdin)
        assert encoder.returncode == 0
    actual = subprocess.check_output(['ffprobe', '-v', 'error', '-show_entries', 'stream=nb_frames',
                                      '-of', 'csv=p=0', str(output)])
    assert int(actual) == seconds * FPS, (name, actual, seconds)
    (RAW / output.name).write_bytes(output.read_bytes())
    print(name, seconds)
