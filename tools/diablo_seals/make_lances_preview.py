"""Preview-only art for the lance sequence: white hexagram seal and purple hex eye-shard.
Not wired into the mod. Usage: python3 make_lances_preview.py OUT_DIR SEAL_REF SHARD_REF [STILLS_DIR]"""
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

def seal():
    rng = random.Random(7)
    m = Image.new("L", (S, S), 0); d = ImageDraw.Draw(m)
    ring(d, 960, 30); ring(d, 925, 10); ring(d, 800, 16); ring(d, 775, 8)
    for i in range(72):
        rune(d, 862, i * 2 * math.pi / 72, 90, rng)
    R = 770
    hexagram(d, R, 34)
    hexagram(d, R - 70, 10)
    poly(d, [P(R, -math.pi / 2 + i * math.pi / 3) for i in range(6)], 14)
    for i in range(6):
        a = -math.pi / 2 + math.pi / 6 + i * math.pi / 3
        x, y = P(560, a)
        d.ellipse([x - 34, y - 34, x + 34, y + 34], outline=255, width=9)
        d.line([P(600, a), P(665, a)], fill=255, width=9)
        for j in range(4):
            b = a - .16 + j * .1
            rune(d, 735, b, 40, rng, 5)
    for i in range(12):
        a = i * math.pi / 6
        x, y = P(330, a)
        d.ellipse([x - 30, y - 30, x + 30, y + 30], outline=255, width=8)
        d.ellipse([x - 9, y - 9, x + 9, y + 9], fill=255)
    ring(d, 280, 14); ring(d, 255, 6)
    hexagram(d, 250, 12)
    ring(d, 120, 8)
    d.ellipse([C - 55, C - 55, C + 55, C + 55], fill=255)
    for i in range(16):
        a = i * math.pi / 8
        d.line([P(60, a), P(110 if i % 2 else 85, a)], fill=255, width=6)
    glow = m.filter(ImageFilter.GaussianBlur(26))
    halo = m.filter(ImageFilter.GaussianBlur(70))
    core = Image.new("L", (S, S), 0); ImageDraw.Draw(core).ellipse([C - 150, C - 150, C + 150, C + 150], fill=200)
    core = core.filter(ImageFilter.GaussianBlur(60))
    alpha = ImageChops.lighter(m, ImageChops.lighter(glow.point(lambda v: min(255, int(v * 1.6))), halo.point(lambda v: int(v * .9))))
    alpha = ImageChops.lighter(alpha, core)
    img = Image.new("RGBA", (S, S), (255, 255, 255, 0))
    tint = Image.new("RGB", (S, S), (215, 230, 255))
    rgb = Image.composite(Image.new("RGB", (S, S), (255, 255, 255)), tint, m)
    img = rgb.convert("RGBA"); img.putalpha(alpha)
    return img.resize((1024, 1024), Image.LANCZOS)

def shard():
    rng = random.Random(3)
    pts = [P(900, -math.pi / 2 + i * math.pi / 3) for i in range(6)]
    fill = Image.new("L", (S, S), 0); ImageDraw.Draw(fill).polygon(pts, fill=150)
    m = Image.new("L", (S, S), 0); d = ImageDraw.Draw(m)
    poly(d, pts, 40)
    poly(d, [P(700, -math.pi / 2 + i * math.pi / 3) for i in range(6)], 16)
    for i in range(6):
        a0 = -math.pi / 2 + i * math.pi / 3
        d.line([P(700, a0), P(900, a0)], fill=255, width=14)
        for j in range(5):
            rune(d, 700, a0 + (j + .5) * math.pi / 15, 70, rng, 9)
    ring(d, 520, 12)
    # eye
    top = [(C + 440 * t, C - 230 * (1 - t * t)) for t in [i / 20 - 1 for i in range(41)]]
    bot = [(C + 440 * t, C + 230 * (1 - t * t)) for t in [1 - i / 20 for i in range(41)]]
    poly(d, top + bot[1:-1], 26)
    d.ellipse([C - 170, C - 170, C + 170, C + 170], outline=255, width=22)
    d.ellipse([C - 45, C - 140, C + 45, C + 140], fill=255)
    glow = m.filter(ImageFilter.GaussianBlur(30))
    base = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    purple = Image.new("RGBA", (S, S), (120, 50, 255, 0)); purple.putalpha(ImageChops.lighter(fill, glow.point(lambda v: min(255, v * 2))))
    base.alpha_composite(purple)
    white = Image.new("RGBA", (S, S), (255, 255, 255, 0)); white.putalpha(m)
    base.alpha_composite(white)
    return base.resize((512, 512), Image.LANCZOS)

def font(n):
    for f in ["/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"]:
        if os.path.exists(f): return ImageFont.truetype(f, n)
    return ImageFont.load_default()

def ref(path, w, h):
    im = Image.open(path).convert("RGB")
    W, H = im.size
    im = im.crop((int(W * .09), 0, int(W * .91), H))
    im.thumbnail((w, h))
    return im

def main():
    out, sref, href = sys.argv[1:4]
    stills = sys.argv[4] if len(sys.argv) > 4 else None
    dd = os.path.join(out, "lances_draft"); os.makedirs(dd, exist_ok=True)
    s, h = seal(), shard()
    s.save(os.path.join(dd, "annihilation_hexagram_seal_draft.png"))
    h.save(os.path.join(dd, "shield_break_hex_eye_shard_draft.png"))
    W, H = 1800, 1420 if stills else 1180
    canvas = Image.new("RGB", (W, H), (10, 12, 24)); d = ImageDraw.Draw(canvas)
    d.text((30, 18), "Lances / Annihilation Sphere - preview art only (not wired into the mod)", fill=(240, 240, 255), font=font(30))
    for row, (label, rp, art) in enumerate([("White hexagram seal", sref, s), ("Shield-break hex eye-shard", href, h)]):
        y = 80 + row * 550
        d.text((30, y), label + "  -  reference", fill=(200, 200, 220), font=font(22))
        d.text((930, y), "draft art", fill=(200, 200, 220), font=font(22))
        canvas.paste(ref(rp, 860, 500), (30, y + 35))
        if row == 0:
            a = art.resize((500, 500), Image.LANCZOS); canvas.paste(a, (1100, y + 35), a)
        else:
            a = art.resize((380, 380), Image.LANCZOS); canvas.paste(a, (950, y + 90), a)
            rng = random.Random(11)
            for i in range(14):
                k = rng.randint(60, 130)
                b = art.resize((k, k), Image.LANCZOS).rotate(rng.uniform(0, 360), expand=True)
                canvas.paste(b, (rng.randint(1350, 1640), rng.randint(y + 40, y + 400)), b)
    if stills:
        names = ["lance_034s", "lance_038s", "lance_044s", "lance_073s", "lance_077s", "lance_104s", "lance_107s"]
        y = 1190
        d.text((30, y), "Reference beats: gold dust, darkness lance, charge, clash, pierce, sphere, white flash", fill=(200, 200, 220), font=font(20))
        for i, n in enumerate(names):
            im = ref(os.path.join(stills, n + ".jpg"), 240, 240)
            canvas.paste(im, (30 + i * 252, y + 40))
    canvas.save(os.path.join(out, "lances_preview.png"))

main()
