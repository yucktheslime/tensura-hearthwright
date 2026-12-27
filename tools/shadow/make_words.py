"""Draws the words that stand on the screen before an Atomic: I / AM broken and angry, THE ALL-RANGE calm and spaced like a lecture, atomic only a breath.
Lettering drawn from the free fonts Crimson Text and Cardo (SIL Open Font License).

    python3 tools/shadow/make_words.py
"""
import pathlib
import subprocess

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/tensura_hearthwright/textures/gui/shadow/words.png'
Z = 3
def font(name, size):
    path = subprocess.run(['fc-match', '-f', '%{file}', name], capture_output=True, text=True).stdout; return ImageFont.truetype(path, size)

def word(w, h, text, f, space=0., tall=1., cuts=()):
    """White on black, in the middle of its field; space between the letters as part of their size, cuts: (height left, height right, shift)."""
    im = Image.new('L', (w * Z, h * Z)); widths = [f.getlength(c) for c in text]; gap = space * f.size; total = sum(widths) + gap * (len(text) - 1); x = (w * Z - total) / 2; a, d = f.getmetrics(); line = Image.new('L', (w * Z, a + d)); p = ImageDraw.Draw(line)
    for c, l in zip(text, widths): p.text((x, 0), c, font=f, fill=255); x += l + gap
    box = line.getbbox(); line = line.crop((0, box[1], w * Z, box[3])); line = line.resize((w * Z, int(line.height * tall)), Image.LANCZOS); im.paste(line, (0, (h * Z - line.height) // 2)); q = np.asarray(im, float) / 255
    for left, right, shift in cuts: # broken: everything under the cut is pushed aside, and a gap is left
        ys = np.mgrid[0:h * Z, 0:w * Z][0]; edge = np.linspace(left * h * Z, right * h * Z, w * Z)[None, :]; under = ys > edge; moved = np.roll(q, int(shift * Z), 1); q = np.where(under, moved, q) * (np.abs(ys - edge) > 1.6 * Z)
    return q

def light(q, w, h, glow, wide):
    """Core in white, violet light around it."""
    im = Image.fromarray((q * 255).astype(np.uint8)); core = np.asarray(im.resize((w, h), Image.BOX), float) / 255; soft = sum(k * np.asarray(im.resize((w, h), Image.BOX).filter(ImageFilter.GaussianBlur(r)), float) / 255 for r, k in ((wide * .35, .9), (wide, 1.3)))
    a = np.clip(core + glow * soft, 0, 1); k = np.clip(core / np.maximum(a, 1e-6), 0, 1)[..., None]; rgb = np.array([150, 58, 255.]) * (1 - k) + np.array([252, 244, 255.]) * k; return Image.fromarray(np.dstack([rgb, a * 255]).round().astype(np.uint8), 'RGBA')

sheet = Image.new('RGBA', (1024, 576))
hard = font('Crimson Text:bold', 250 * Z)
sheet.paste(light(word(256, 256, 'I', hard, 0, 1.18, ((.40, .30, 9), (.70, .76, -7))), 256, 256, .75, 16), (0, 0))
sheet.paste(light(word(768, 256, 'AM', hard, .10, 1.18, ((.33, .47, 12), (.80, .60, -10))), 768, 256, .75, 16), (256, 0))
sheet.paste(light(word(1024, 128, 'THE ALL-RANGE', font('Cardo:regular', 62 * Z), .30), 1024, 128, .55, 9), (0, 256))
sheet.paste(light(word(1024, 192, 'atomic', font('Cardo:italic', 96 * Z), .34), 1024, 192, .80, 13), (0, 384))
OUT.parent.mkdir(parents=True, exist_ok=True); sheet.save(OUT); print(OUT.name, sheet.size)
