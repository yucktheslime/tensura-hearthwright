"""Preview-only art for Apocalypse Abyss: a purple sky seal and a white 13-pillar ground seal.
Wired in by wire_seals.py. Usage: python3 make_apocalypse_preview.py OUT_DIR"""
import math, sys, os, random
from PIL import Image, ImageDraw, ImageFilter, ImageChops, ImageFont

S = 2048
C = S / 2

def P(r, a):
    return (C + r * math.cos(a), C + r * math.sin(a))

def ring(d, r, w):
    d.ellipse([C - r, C - r, C + r, C + r], outline=255, width=int(w))

def poly(d, pts, w, close=True):
    q = pts + ([pts[0]] if close else [])
    d.line(q, fill=255, width=int(w), joint="curve")

def ngon(d, n, r, w, rot=0, step=1):
    for i in range(n):
        a = rot + i * 2 * math.pi / n
        b = rot + (i + step) * 2 * math.pi / n
        d.line([P(r, a), P(r, b)], fill=255, width=int(w))

def rune(d, r, a, size, rng, w=7):
    # small angular glyph oriented radially
    ca, sa = math.cos(a), math.sin(a)
    def q(u, v):
        x, y = P(r + v * size, a)
        return (x - sa * u * size, y + ca * u * size)
    d.line([q(0, -.5), q(0, .5)], fill=255, width=w)
    for _ in range(2):
        v = rng.uniform(-.4, .4); s = rng.choice([-1, 1])
        d.line([q(0, v), q(s * .35, v + rng.uniform(-.3, .3))], fill=255, width=w)

def thorn(d, r, a, length, width):
    d.polygon([P(r, a - width), P(r + length, a), P(r, a + width)], fill=255)

def finish(mask, core, glow, dark):
    m = mask
    halo = m.filter(ImageFilter.GaussianBlur(14))
    wide = m.filter(ImageFilter.GaussianBlur(40))
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    img.paste(Image.new("RGBA", (S, S), dark + (255,)), (0, 0), wide.point(lambda v: min(255, int(v * 1.6))))
    img = Image.alpha_composite(img, Image.merge("RGBA", [Image.new("L", (S, S), c) for c in glow] + [halo.point(lambda v: min(255, int(v * 2)))]))
    img = Image.alpha_composite(img, Image.merge("RGBA", [Image.new("L", (S, S), c) for c in core] + [m]))
    return img.resize((1024, 1024), Image.LANCZOS)

def sky():
    rng = random.Random(13)
    m = Image.new("L", (S, S), 0); d = ImageDraw.Draw(m)
    ring(d, 900, 8); ring(d, 880, 14); ring(d, 800, 10)
    for i in range(64):
        rune(d, 840, i * 2 * math.pi / 64, 52, rng)
    for i in range(16):
        thorn(d, 900, i * 2 * math.pi / 16, 110 if i % 2 == 0 else 60, .025)
    rot = math.pi / 8
    ngon(d, 8, 790, 16, rot); ngon(d, 8, 750, 6, rot)
    for i in range(8):
        a = rot + i * math.pi / 4
        # petal/shield point
        tip = P(740, a); base = 170
        L = [P(base, a - .38), P(420, a - .30), P(600, a - .16), tip, P(600, a + .16), P(420, a + .30), P(base, a + .38)]
        poly(d, L, 12, False)
        d.line([P(base, a), tip], fill=255, width=8)
        for k in range(3):
            rr = 330 + k * 110
            poly(d, [P(rr - 50, a - .11), P(rr, a), P(rr - 50, a + .11)], 8, False)
        # demonic fang between petals
        b = a + math.pi / 8
        thorn(d, 520, b, 150, .05)
        poly(d, [P(300, b - .12), P(500, b), P(300, b + .12)], 6, False)
    ring(d, 170, 14); ring(d, 120, 6)
    d.ellipse([C - 34, C - 34, C + 34, C + 34], fill=255)
    return finish(m, (236, 200, 255), (170, 60, 255), (40, 0, 70))

def ground():
    rng = random.Random(31)
    m = Image.new("L", (S, S), 0); d = ImageDraw.Draw(m)
    ring(d, 900, 34); ring(d, 840, 8)
    rot = -math.pi / 2
    ngon(d, 13, 840, 10, rot, 5)
    ngon(d, 13, 840, 6, rot, 3)
    ring(d, 520, 10)
    ngon(d, 13, 520, 6, rot + math.pi / 13, 4)
    for i in range(13):
        a = rot + i * 2 * math.pi / 13
        x, y = P(900, a)
        d.ellipse([x - 48, y - 48, x + 48, y + 48], outline=255, width=12)
        d.ellipse([x - 16, y - 16, x + 16, y + 16], fill=255)
        thorn(d, 950, a, 60, .02)
        b = a + math.pi / 13
        rune(d, 760, b, 50, rng, 6)
        poly(d, [P(520, b - .08), P(430, b), P(520, b + .08)], 7, False)
    for r in (90, 150, 210):
        ring(d, r, 9)
    return finish(m, (255, 255, 255), (190, 205, 255), (20, 24, 50))

def main(out):
    os.makedirs(out, exist_ok=True)
    s, g = sky(), ground()
    s.save(os.path.join(out, "apocalypse_sky_seal_draft.png"))
    g.save(os.path.join(out, "apocalypse_ground_seal_draft.png"))
    ref = "/workspace/esau-videos-1229/apoc_stills/"
    sheet = Image.new("RGB", (1800, 1240), (14, 12, 20))
    dr = ImageDraw.Draw(sheet)
    try: f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 26)
    except Exception: f = ImageFont.load_default()
    rows = [("apoc_23s.jpg", s, "Sky seal draft (purple)"), ("apoc_30s.jpg", g, "13-pillar ground seal draft (white)")]
    for i, (r, art, label) in enumerate(rows):
        y = 20 + i * 610
        im = Image.open(ref + r).convert("RGB"); im.thumbnail((1100, 560))
        sheet.paste(im, (20, y + 40))
        dr.text((20, y), "Reference " + r, fill=(220, 220, 220), font=f)
        a = art.resize((560, 560), Image.LANCZOS)
        sheet.paste(a, (1200, y + 40), a)
        dr.text((1200, y), label, fill=(220, 220, 220), font=f)
    sheet.save(os.path.join(os.path.dirname(out.rstrip("/")), "apocalypse_preview.png"))

if __name__ == "__main__":
    main(sys.argv[1])
