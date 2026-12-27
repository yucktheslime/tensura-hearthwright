"""Draws the two skill icons of the Shadow Slime.

    python3 tools/shadow/make_textures.py
"""
import math
import pathlib
import random

from PIL import Image

OUT = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/tensura_hearthwright'
rnd = random.Random(7)
INK, BLACK, DARK, MID, SHINE = (12, 9, 18), (22, 17, 32), (33, 26, 48), (50, 39, 72), (92, 74, 128)
VIOLET, BRIGHT, WHITE = (139, 61, 240), (196, 132, 255), (240, 222, 255)


def icon(eminence):
    """32x32 skill icons: a grey nobody with a violet spark behind the eyes, and the same slime with ring and blade of light."""
    im = Image.new('RGBA', (32, 32))
    for y in range(32):
        for x in range(32):
            r = math.hypot(x - 15.5, y - 15.5)
            if r < 15.5:
                k = (15.5 - r) / 15.5
                a, b = ((16, 9, 28), (58, 26, 104)) if eminence else ((26, 28, 34), (52, 56, 66))
                im.putpixel((x, y), tuple(round(a[i] + (b[i] - a[i]) * k) for i in range(3)) + (255,))
            if 14.2 < r < 15.7:
                im.putpixel((x, y), (VIOLET if eminence else (92, 98, 112)) + (255,))
    if eminence:
        for d in range(720):
            a = math.radians(d / 2)
            x, y = round(15.5 + 11.6 * math.cos(a)), round(17 + 4.4 * math.sin(a))
            if math.sin(a) < .2:
                im.putpixel((x, y), BRIGHT + (255,))
        for y in range(2, 14):
            im.putpixel((15, y), WHITE + (255,)); im.putpixel((16, y), BRIGHT + (255,))
    body, light = ((24, 18, 36), (66, 50, 96)) if eminence else ((120, 126, 140), (168, 174, 188))
    for y in range(12, 26):
        half = 8.6 * math.sqrt(max(0, 1 - ((y - 25) / 13) ** 2)) + (1 if y > 21 else 0)
        for x in range(32):
            if abs(x - 15.5) <= half:
                rim = abs(x - 15.5) > half - 1.3 or y == 25
                im.putpixel((x, y), (INK if rim and eminence else (78, 84, 98) if rim else light if y < 16 and x < 15 else body) + (255,))
    eyes = (BRIGHT, WHITE) if eminence else ((32, 34, 42), (32, 34, 42))
    for ex in (11, 18):
        for y in (19, 20, 21):
            for x in (ex, ex + 1):
                im.putpixel((x, y), eyes[0 if y != 20 else 1] + (255,))
    if eminence:
        for d in range(720):
            a = math.radians(d / 2)
            x, y = round(15.5 + 11.6 * math.cos(a)), round(17 + 4.4 * math.sin(a))
            if math.sin(a) >= .2:
                im.putpixel((x, y), VIOLET + (255,))
    else:
        im.putpixel((19, 20), VIOLET + (255,))
    return im


def save(im, path):
    f = OUT / path
    f.parent.mkdir(parents=True, exist_ok=True)
    im.save(f)
    print(f.relative_to(OUT), im.size)


if __name__ == '__main__':
    save(icon(False), 'textures/skill/background_character.png')
    save(icon(True), 'textures/skill/shadow_eminence.png')
