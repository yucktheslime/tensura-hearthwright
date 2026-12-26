"""Draws every picture of the Shadow Slime: suit, glowing seams, blade and the two skill icons. All of it is our own design.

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


def box(x, y, w, h, d):
    """The six sides of a model box on its picture: name -> x, y, width, height."""
    return {'top': (x + d, y, w, d), 'bottom': (x + d + w, y, w, d), 'right': (x, y + d, d, h), 'front': (x + d, y + d, w, h),
            'left': (x + d + w, y + d, d, h), 'back': (x + 2 * d + w, y + d, w, h)}


def gel(im, area, lit=0):
    """Smooth black slime: darker towards the edges, a few wet lights."""
    x0, y0, w, h = area
    for y in range(h):
        for x in range(w):
            edge = min(x, y, w - 1 - x, h - 1 - y)
            c = BLACK if edge == 0 else DARK if edge == 1 or (x * 3 + y * 5) % 7 < 4 else MID
            if (x * 7 + y * 11 + lit) % 23 == 0 and edge > 0:
                c = SHINE
            im.putpixel((x0 + x, y0 + y), c + (255,))


def line(ims, points, glow=BRIGHT):
    suit, seams = ims
    for x, y in points:
        suit.putpixel((x, y), VIOLET + (255,))
        seams.putpixel((x, y), glow + (255,))


def suit():
    im, seams = Image.new('RGBA', (64, 64)), Image.new('RGBA', (64, 64), (0, 0, 0, 255))
    ims = im, seams
    # crown band: head box 8x2x8 at 0,0
    for side in box(0, 0, 8, 2, 8).values():
        gel(im, side, 3)
    for a in ('right', 'front', 'left', 'back'):
        x, y, w, h = box(0, 0, 8, 2, 8)[a]
        line(ims, [(x + i, y + 1) for i in range(w)])
    # drops that stand up, large and small, and the heart
    for x, y, w, h in ((32, 0, 2, 4), (38, 0, 1, 3)):
        for s in box(x, y, w, h, 1).values():
            gel(im, s, 1)
        f = box(x, y, w, h, 1)['front']
        line(ims, [(f[0], f[1])], WHITE)
    for s in box(44, 0, 3, 3, 1).values():
        gel(im, s, 2)
    f = box(44, 0, 3, 3, 1)['front']
    line(ims, [(f[0] + 1, f[1]), (f[0], f[1] + 1), (f[0] + 1, f[1] + 1), (f[0] + 2, f[1] + 1), (f[0] + 1, f[1] + 2)], WHITE)
    # body 8x12x4 at 16,16
    b = box(16, 16, 8, 12, 4)
    for s in b.values():
        gel(im, s)
    x, y, w, h = b['front']
    half = [(0, 1), (1, 2), (2, 3), (3, 4), (3, 5), (2, 6), (3, 7), (0, 8), (1, 9), (3, 9), (3, 10), (2, 11)]  # collarbones, a drop on the chest, ribs
    line(ims, [(x + i, y + j) for i, j in half] + [(x + 7 - i, y + j) for i, j in half])
    x, y, w, h = b['back']
    line(ims, [(x + 3 + (i // 3) % 2, y + i) for i in range(12)] + [(x + 1, y + 2 + i) for i in range(4)] + [(x + 6, y + 2 + i) for i in range(4)])
    for a in ('right', 'left'):
        x, y, w, h = b[a]
        line(ims, [(x + 1 + i % 2, y + 3 + i) for i in range(6)])
    # arms 4x12x4 at 40,16 and legs at 0,16
    for ox in (40, 0):
        p = box(ox, 16, 4, 12, 4)
        for s in p.values():
            gel(im, s, ox)
        for a in ('front', 'back', 'right', 'left'):
            x, y, w, h = p[a]
            line(ims, [(x + (1 if (i // 2) % 2 else 2), y + (4 if ox else 2) + i) for i in range(6 if ox else 9)] + ([(x + i, y + 10) for i in range(4)] if ox else [(x + i, y + 8) for i in range(4)]))
    # collar, shoulder plates
    for (ox, oy, w, h, d) in ((0, 32, 9, 2, 5), (0, 40, 5, 3, 5)):
        p = box(ox, oy, w, h, d)
        for s in p.values():
            gel(im, s, oy)
        for a in ('front', 'back', 'right', 'left'):
            x, y, ww, hh = p[a]
            line(ims, [(x + i, y + hh - 1) for i in range(ww)])
    # ribbons: broad piece 3x8x1 at 32,32, tip 2x9x1 at 42,32; they run out in drops
    for (ox, oy, w, h) in ((32, 32, 3, 8), (42, 32, 2, 9)):
        p = box(ox, oy, w, h, 1)
        for name, s in p.items():
            gel(im, s, 5)
        for a in ('front', 'back'):
            x, y, ww, hh = p[a]
            line(ims, [(x + (i // 2) % ww, y + i) for i in range(hh)])
    f = box(42, 32, 2, 9, 1)
    for a in ('front', 'back', 'left', 'right'):
        x, y, ww, hh = f[a]
        for i in range(ww):
            if (i + (a == 'back')) % 2:
                for k in (1, 2):
                    im.putpixel((x + i, y + hh - k), (0, 0, 0, 0))
                    seams.putpixel((x + i, y + hh - k), (0, 0, 0, 255))
    # the ring behind the back: 16x16 at 0,48, front and back side by side; three arcs, not a closed circle
    for ox in (0, 16):
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5
                r, a = math.hypot(dx, dy), math.degrees(math.atan2(dy, dx)) % 120
                if 6.4 < r < 7.7 and a < 92 or 4.6 < r < 5.4 and 30 < a < 70:
                    line(ims, [(ox + x, 48 + y)], VIOLET if r < 6 else BRIGHT)
    return im, seams


def blade():
    """32x32, point at the upper right like every sword: a black tongue of slime with a violet edge that drips, and an eye of slime as guard."""
    im = Image.new('RGBA', (32, 32))
    def put(x, y, c, a=255):
        if 0 <= x < 32 and 0 <= y < 32:
            im.putpixel((x, y), c + (a,))
    for i in range(58):
        t = i / 57
        cx, cy = 10.5 + 19 * t, 21.5 - 19 * t
        bend = 1.1 * math.sin(t * math.pi * 1.5)
        cx, cy = cx + bend * .7, cy + bend * .7
        w = 2.5 * (1 - t ** 3) + .35 * math.sin(t * 19)
        for k in range(-7, 8):
            d = k / 2.2
            if abs(d) > w + .5:
                continue
            x, y = round(cx + d * .707), round(cy + d * .707)
            c = BRIGHT if d < -w + .75 else VIOLET if d < -w + 1.25 else INK if d > w - .6 else SHINE if abs(d - .2) < .3 and i % 9 < 4 else DARK if d > 0 else MID
            put(x, y, c)
    for x, y in ((30, 1), (29, 1), (30, 2)):
        put(x, y, WHITE)
    for x, y, n in ((15, 21, 2), (20, 15, 3), (25, 10, 2)):  # drops from the lower edge
        for k in range(n):
            put(x + 1, y + k, INK if k < n - 1 else VIOLET)
    for y in range(32):  # guard: a flat drop with an eye
        for x in range(32):
            u, v = (x - 9.5) * .707 + (y - 22.5) * .707, (x - 9.5) * .707 - (y - 22.5) * .707
            e = (u / 5.2) ** 2 + (v / 2.1) ** 2
            if e < 1:
                put(x, y, INK if e > .72 else DARK if e > .3 else MID)
    for x, y, c in ((9, 22, BRIGHT), (10, 22, WHITE), (9, 23, VIOLET), (10, 23, BRIGHT)):
        put(x, y, c)
    for i in range(6):  # grip
        for k in (0, 1):
            put(7 - i + k, 25 + i, MID if i % 2 else INK)
            put(7 - i + k, 24 + i, INK if i % 2 else DARK)
    for x, y in ((1, 30), (2, 30), (1, 29), (2, 29), (0, 30), (1, 31)):
        put(x, y, VIOLET)
    put(1, 30, BRIGHT)
    return im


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
    a, b = suit()
    save(a, 'textures/entity/shadow/suit.png')
    save(b, 'textures/entity/shadow/suit_glow.png')
    save(blade(), 'textures/item/shadow_slime_blade.png')
    save(icon(False), 'textures/skill/background_character.png')
    save(icon(True), 'textures/skill/shadow_eminence.png')
