"""Draws the written speech of Almighty Atomic: textures/gui/shadow/galaxy.png, 1024 x 1024, one line under the other. Needs Pillow and the free
fonts Crimson Text and Cardo (SIL Open Font License).

    python3 tools/shadow/make_galaxy.py
"""
import pathlib
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

FONTS = pathlib.Path('/usr/share/fonts/truetype/google-fonts/ofl')
OUT = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/tensura_hearthwright/textures/gui/shadow/galaxy.png'
W, H, S = 1024, 1024, 4
# the user's own words
LINES = ['The universe holds many mysterious phenomena.', 'Black holes. Supernovas. Gamma-ray bursts.', 'And I wonder... what is the scariest of them all?', 'Well, of course... it\'s me.']


def broken(mask):
    """Cut through by two slanted blows, and the pieces have slipped."""
    w, h = mask.size; out = Image.new('L', mask.size); edges = [(-h, -h), (int(h * .36), int(h * .44)), (int(h * .62), int(h * .55)), (2 * h, 2 * h)]
    for i, (dx, dy) in enumerate(((-9, -5), (7, 0), (-6, 6))):
        piece = Image.new('L', mask.size); a, b = edges[i], edges[i + 1]; ImageDraw.Draw(piece).polygon([(0, a[0] + 5), (w, a[1] + 5), (w, b[1] - 5), (0, b[0] - 5)], fill=255); out = ImageChops.lighter(out, ImageChops.offset(ImageChops.multiply(mask, piece), dx, dy))
    return out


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
sheet.paste(glow(line('THE ALMIGHTY', 'cardo/Cardo-Regular.ttf', 84, W, 192, 12), (140, 60, 255), ((4, 1.6), (12, 1.5)), 1), (0, 384))
sheet.paste(glow(broken(line('ATOMIC', 'crimsontext/CrimsonText-Bold.ttf', 228, W, 384, 2)), (150, 40, 255), ((5, 1.9), (14, 1.8), (34, 1.7)), 1), (0, 576))
sheet.save(OUT, optimize=True); print(OUT.stat().st_size // 1024, 'KB')
