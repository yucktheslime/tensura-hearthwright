"""Draws the three skill icons of the Shadow Slime and the one of its effect.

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


def body():
    """32x32: the same slime with its wings open and a blade that grows out of it."""
    im = Image.new('RGBA', (32, 32))
    for y in range(32):
        for x in range(32):
            r = math.hypot(x - 15.5, y - 15.5)
            if r < 15.5:
                k = (15.5 - r) / 15.5
                im.putpixel((x, y), tuple(round(a + (b - a) * k) for a, b in zip((16, 9, 28), (70, 34, 120))) + (255,))
            if 14.2 < r < 15.7:
                im.putpixel((x, y), VIOLET + (255,))
    def inside(x, y): return math.hypot(x - 15.5, y - 15.5) < 14.2
    for side in (-1, 1):  # wings: three fingers each, skin between them
        tips = [(15.5 + side * 7, 4.5), (15.5 + side * 13, 9), (15.5 + side * 13.5, 16), (15.5 + side * 8, 21)]
        for a, b in zip(tips, tips[1:]):
            for i in range(41):
                for j in range(41):
                    q, k = i / 40, j / 40 * (1 - .22 * math.sin(math.pi * i / 40))
                    x, y = (15.5 + side * 3) + (a[0] + (b[0] - a[0]) * q - 15.5 - side * 3) * k, 17 + (a[1] + (b[1] - a[1]) * q - 17) * k
                    if inside(x, y): im.putpixel((round(x), round(y)), INK + (255,))
        for t in tips:
            for j in range(41):
                x, y = (15.5 + side * 3) + (t[0] - 15.5 - side * 3) * j / 40, 17 + (t[1] - 17) * j / 40
                if inside(x, y): im.putpixel((round(x), round(y)), (VIOLET if j < 30 else BRIGHT) + (255,))
    for y in range(15, 27):
        half = 6.6 * math.sqrt(max(0, 1 - ((y - 26) / 11) ** 2)) + (1 if y > 22 else 0)
        for x in range(32):
            if abs(x - 15.5) <= half:
                im.putpixel((x, y), (INK if abs(x - 15.5) > half - 1.2 or y == 26 else MID if y < 18 and x < 15 else BLACK) + (255,))
    for ex in (12, 18):
        for y in (20, 21, 22): im.putpixel((ex, y), (WHITE if y == 21 else BRIGHT) + (255,)); im.putpixel((ex + 1, y), BRIGHT + (255,))
    for y in range(2, 17):  # the blade
        im.putpixel((15, y), WHITE + (255,)); im.putpixel((16, y), BRIGHT + (255,))
        if y > 4: im.putpixel((14, y), INK + (255,)); im.putpixel((17, y), INK + (255,))
    return im


def effect():
    """18x18: a black slime with light under it and in its eyes."""
    im = Image.new('RGBA', (18, 18))
    for d in range(720):
        a = math.radians(d / 2); x, y = 8.5 + 8 * math.cos(a), 13.5 + 3 * math.sin(a)
        im.putpixel((round(x), round(y)), VIOLET + (255,))
    for y in range(3, 16):
        half = 6.4 * math.sqrt(max(0, 1 - ((y - 14) / 11.5) ** 2)) + (.8 if y > 12 else 0)
        for x in range(18):
            if abs(x - 8.5) <= half: im.putpixel((x, y), (VIOLET if abs(x - 8.5) > half - 1 or y == 3 else MID if y < 7 and x < 8 else INK) + (255,))
    for ex in (5, 11):
        for y in (9, 10, 11): im.putpixel((ex, y), (WHITE if y == 10 else BRIGHT) + (255,)); im.putpixel((ex + 1, y), (WHITE if y == 10 else BRIGHT) + (255,))
    for x, y in ((2, 5), (15, 3), (14, 8), (3, 1)): im.putpixel((x, y), BRIGHT + (255,))
    return im


def save(im, path):
    f = OUT / path
    f.parent.mkdir(parents=True, exist_ok=True)
    im.save(f)
    print(f.relative_to(OUT), im.size)


if __name__ == '__main__':
    save(icon(False), 'textures/skill/background_character.png')
    save(icon(True), 'textures/skill/shadow_eminence.png')
    save(body(), 'textures/skill/shadow_body.png')
    save(effect(), 'textures/mob_effect/shadow_awakening.png')
