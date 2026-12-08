"""Builds art-preview/gif/<clip>.gif, art-preview/verav_reel.gif and art-preview/all_clips.png
from the PNG frames written by render.mjs. Run from the project root: python3 tools/artgen/previews.py"""
import os, re
from PIL import Image, ImageDraw

os.chdir('art-preview')
clips = {}
for line in open('../tools/artgen/soot-rig.js'):
    m = re.match(r"\s+(\w+): \{ fps: (\d+), frames: (\d+)", line)
    if m:
        clips[m.group(1)] = (int(m.group(2)), int(m.group(3)))
os.makedirs('gif', exist_ok=True)
reel, durs = [], []
for name, (fps, n) in clips.items():
    fr = [Image.open(f'frames/{name}_{i:02d}.png').convert('RGB').resize((256, 256), Image.LANCZOS).quantize(64) for i in range(n)]
    fr[0].save(f'gif/{name}.gif', save_all=True, append_images=fr[1:], duration=int(1000 / fps), loop=0)
    for _ in range(2):
        reel += fr
        durs += [int(1000 / fps)] * n
reel[0].save('verav_reel.gif', save_all=True, append_images=reel[1:], duration=durs, loop=0)
cols = 6
rows = (len(clips) + cols - 1) // cols
sheet = Image.new('RGB', (cols * 200, rows * 220), (18, 17, 16))
d = ImageDraw.Draw(sheet)
for k, (name, (fps, n)) in enumerate(clips.items()):
    im = Image.open(f'frames/{name}_{n // 3:02d}.png').convert('RGB').resize((200, 200))
    x, y = (k % cols) * 200, (k // cols) * 220
    sheet.paste(im, (x, y))
    d.text((x + 8, y + 202), name, fill=(150, 145, 136))
sheet.save('all_clips.png')
print(f'{len(clips)} clips previewed')
