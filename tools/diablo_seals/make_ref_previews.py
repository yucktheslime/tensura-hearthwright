"""Preview-only seal art for Cross Blizzard and the Gravity Abyss family. Not wired into the mod.
Usage: python3 make_ref_previews.py OUT_DIR REF_DIR"""
import math, sys, os, random
from PIL import Image, ImageDraw, ImageFilter, ImageChops, ImageFont

S = 2048
C = S / 2

def P(r, a):
    return (C + r * math.cos(a), C + r * math.sin(a))

def ring(d, r, w):
    d.ellipse([C - r, C - r, C + r, C + r], outline=255, width=int(w))

def poly(d, pts, w):
    d.line(pts + [pts[0], pts[1]], fill=255, width=int(w), joint="curve")

def hexagram(d, r, w, rot=-math.pi / 2):
    for k in range(2):
        poly(d, [P(r, rot + k * math.pi / 3 + i * 2 * math.pi / 3) for i in range(3)], w)

def rune(d, r, a, size, rng, w=8):
    ca, sa = math.cos(a), math.sin(a)
    def q(u, v):
        x, y = P(r + v * size, a)
        return (x - sa * u * size, y + ca * u * size)
    d.line([q(0, -.5), q(0, .5)], fill=255, width=w)
    for _ in range(rng.randint(2, 3)):
        v = rng.uniform(-.45, .45); s = rng.choice([-1, 1])
        d.line([q(0, v), q(s * .32, v + rng.uniform(-.3, .3))], fill=255, width=w)


def colorize(m, core, glowc):
    glow = m.filter(ImageFilter.GaussianBlur(24))
    halo = m.filter(ImageFilter.GaussianBlur(70))
    alpha = ImageChops.lighter(m, ImageChops.lighter(glow.point(lambda v: min(255, int(v * 1.7))), halo.point(lambda v: int(v * .9))))
    rgb = Image.composite(Image.new("RGB", (S, S), core), Image.new("RGB", (S, S), glowc), m)
    img = rgb.convert("RGBA"); img.putalpha(alpha)
    return img.resize((1024, 1024), Image.LANCZOS)

def eye(d, r):
    top = [(C + r * (t / 20 * 2 - 1), C - r * .55 * math.sin(math.pi * t / 20)) for t in range(21)]
    bot = [(x, 2 * C - y) for x, y in top]
    d.line(top, fill=255, width=18); d.line(bot, fill=255, width=18)
    k = r * .36
    d.ellipse([C - k, C - k, C + k, C + k], outline=255, width=14)
    d.ellipse([C - k * .25, C - k * .8, C + k * .25, C + k * .8], fill=255)

def band(d, rng, r0, r1, n):
    ring(d, r1, 26); ring(d, r1 - 30, 8); ring(d, r0, 14)
    for i in range(n):
        rune(d, (r0 + r1) / 2 - 12, i * 2 * math.pi / n, (r1 - r0) * .6, rng)

def blizzard():
    rng = random.Random(21); m = Image.new("L", (S, S), 0); d = ImageDraw.Draw(m)
    band(d, rng, 820, 960, 64)
    hexagram(d, 800, 30); hexagram(d, 730, 10)
    for i in range(6):
        a = -math.pi / 2 + i * math.pi / 3
        d.line([P(0, a), P(420, a)], fill=255, width=16)
        for q in (180, 280, 360):
            x, y = P(q, a)
            for s in (-1, 1):
                b = a + s * .8
                d.line([(x, y), (x + 90 * math.cos(b), y + 90 * math.sin(b))], fill=255, width=10)
    ring(d, 450, 12)
    return colorize(m, (255, 255, 255), (90, 190, 255))

def sky():
    rng = random.Random(5); m = Image.new("L", (S, S), 0); d = ImageDraw.Draw(m)
    band(d, rng, 800, 960, 72)
    for i in range(12):
        a0 = i * math.pi / 6
        pts = [P(800 - 420 * (t / 20), a0 + 1.3 * (t / 20)) for t in range(21)]
        d.line(pts, fill=255, width=14)
    ring(d, 380, 20)
    return colorize(m, (255, 190, 250), (230, 40, 210))

def arrow():
    rng = random.Random(9); m = Image.new("L", (S, S), 0); d = ImageDraw.Draw(m)
    band(d, rng, 800, 960, 64)
    poly(d, [P(790, -math.pi / 2 + i * 4 * math.pi / 5) for i in range(5)], 28)
    ring(d, 300, 14)
    eye(d, 230)
    return colorize(m, (235, 190, 255), (160, 60, 255))

def abyss():
    rng = random.Random(13); m = Image.new("L", (S, S), 0); d = ImageDraw.Draw(m)
    band(d, rng, 820, 970, 80)
    band(d, rng, 680, 790, 56)
    hexagram(d, 670, 30); hexagram(d, 600, 10)
    for i in range(6):
        x, y = P(520, -math.pi / 2 + math.pi / 6 + i * math.pi / 3)
        d.ellipse([x - 40, y - 40, x + 40, y + 40], outline=255, width=10)
    ring(d, 330, 14)
    eye(d, 250)
    return colorize(m, (230, 200, 255), (140, 50, 255))

def font(n):
    return ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", n)

def ref(path, w, h):
    im = Image.open(path).convert("RGB"); W, H = im.size
    im = im.crop((int(W * .09), 0, int(W * .91), H)); im.thumbnail((w, h)); return im

def sheet(path, title, rows):
    canvas = Image.new("RGB", (1500, 90 + 480 * len(rows)), (10, 12, 24)); d = ImageDraw.Draw(canvas)
    d.text((30, 20), title, fill=(240, 240, 255), font=font(28))
    for i, (label, rp, art) in enumerate(rows):
        y = 80 + i * 480
        d.text((30, y), label + "  -  reference", fill=(200, 200, 220), font=font(20))
        d.text((900, y), "draft art", fill=(200, 200, 220), font=font(20))
        canvas.paste(ref(rp, 820, 430), (30, y + 32))
        a = art.resize((430, 430), Image.LANCZOS); canvas.paste(a, (960, y + 32), a)
    canvas.save(path)

def main():
    out, refs = sys.argv[1:3]
    dd = os.path.join(out, "ref_drafts"); os.makedirs(dd, exist_ok=True)
    b, s, a, g = blizzard(), sky(), arrow(), abyss()
    for n, im in [("cross_blizzard_seal_draft", b), ("dark_arc_seek_sky_ring_draft", s), ("black_hole_arrow_pentagram_draft", a), ("gravity_abyss_hexagram_draft", g)]:
        im.save(os.path.join(dd, n + ".png"))
    sheet(os.path.join(out, "cross_blizzard_preview.png"), "Cross Blizzard - preview art only (not wired into the mod)",
          [("White hexagram with ice-blue glow", os.path.join(refs, "cb_stills/cb_17s.jpg"), b)])
    sheet(os.path.join(out, "gravity_preview.png"), "Gravity Abyss family - preview art only (not wired into the mod)", [
        ("Dark Arc Seek sky ring", os.path.join(refs, "ga_stills/ga_105s.jpg"), s),
        ("Black Hole Arrow pentagram", os.path.join(refs, "ga_stills/ga_130s.jpg"), a),
        ("Gravity Abyss rear hexagram", os.path.join(refs, "ga_stills/ga_138s.jpg"), g)])

main()
