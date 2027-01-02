"""Draws the written speech of Almighty Atomic: textures/gui/shadow/speech.png, 1024 x 512, one line under the other. Needs Pillow and the free
fonts Crimson Text and Cardo (SIL Open Font License).

    python3 tools/shadow/make_speech.py
"""
import pathlib
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

FONTS = pathlib.Path('/usr/share/fonts/truetype/google-fonts/ofl')
OUT = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/tensura_hearthwright/textures/gui/shadow/speech.png'
W, H, S = 1024, 512, 4
LINES = ['Everything that shines was only ever borrowed.', 'I have come to take it back.', 'Look up. You will see this once.']


def glow(mask, rgb, soft, strong):
    halo = Image.new('L', mask.size)
    for r, k in soft: halo = ImageChops.lighter(halo, mask.filter(ImageFilter.GaussianBlur(r)).point(lambda v, k=k: min(255, int(v * k * strong))))
    out = Image.new('RGBA', mask.size, rgb + (0,)); out.putalpha(halo)
    return Image.alpha_composite(out, Image.composite(Image.new('RGBA', mask.size, (251, 244, 255, 255)), Image.new('RGBA', mask.size, (251, 244, 255, 0)), mask))


def line(text, font, size, wide, high, space):
    f = ImageFont.truetype(str(FONTS / font), size * S); mask = Image.new('L', (wide * S, high * S)); d = ImageDraw.Draw(mask)
    full = sum(f.getlength(c) + space * S for c in text) - space * S; x = (wide * S - full) / 2; assert x > 20 * S, (text, x)
    for c in text: d.text((x, high * S / 2), c, font=f, fill=255, anchor='lm'); x += f.getlength(c) + space * S
    return mask.resize((wide, high), Image.LANCZOS)


sheet = Image.new('RGBA', (W, H))
for i, t in enumerate(LINES): sheet.paste(glow(line(t, 'crimsontext/CrimsonText-Italic.ttf', 46, W, 96, 1), (128, 60, 255), ((3, 1.6), (9, 1.5)), .9), (0, i * 96))
sheet.paste(glow(line('THE ALMIGHTY', 'cardo/Cardo-Bold.ttf', 104, W, 224, 9), (140, 44, 255), ((4, 1.8), (12, 1.7), (24, 1.4)), 1), (0, 288))
sheet.save(OUT, optimize=True); print(OUT.stat().st_size // 1024, 'KB')
