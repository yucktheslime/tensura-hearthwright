#!/usr/bin/env python3
"""Draft v2 Cross Reverie seals. Each one is remixed from its matching Forbidden Seal PNG:
the reference geometry is traced, thickened and re-inked, then framed with demon-work
(outer rune band, fangs, layered rings, core sigil). Reference files are never modified.
White Nova is redrawn identical at 1024. Dark Press is left untouched."""
import argparse, math, os, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
SRC = os.path.join(ROOT, 'src/main/resources/assets/tensura_hearthwright/textures/vfx/cross_reverie')
OUT = 1024
SS = 2
N = OUT * SS
C = N / 2

# name: (motif scale, frame style, repeats, glow hue fallback)
SPECS = {
    'gravity_abyss':       (0.74, 'vortex', 5),
    'annihilation_sphere': (0.74, 'ring', 8),
    'apocalypse_abyss':    (0.74, 'ring', 4),
    'absolute_zero':       (0.76, 'frost', 6),
    'infinity_detonation': (0.74, 'ring', 8),
    'shining_lance':       (0.78, 'lance', 4),
    'naraku':              (0.74, 'shield', 3),
    'black_hole_arrow':    (0.74, 'arrow', 3),
    'darkness_lance':      (0.78, 'lance', 4),
    'flare_burst':         (0.72, 'flame', 10),
    'magic_reflection':    (0.76, 'ward', 4),
    'flight_magic':        (0.78, 'wings', 4),
    'dark_arc_seek':       (0.78, 'orbits', 3),
}
ORDER = ['white_nova', 'gravity_abyss', 'annihilation_sphere', 'apocalypse_abyss', 'absolute_zero',
         'infinity_detonation', 'shining_lance', 'dark_press', 'naraku', 'black_hole_arrow',
         'darkness_lance', 'flare_burst', 'magic_reflection', 'flight_magic', 'dark_arc_seek']

def load(n):
    return Image.open(os.path.join(SRC, n + '.png')).convert('RGBA')

def palette(img):
    a = np.asarray(img).astype(np.float32)
    rgb, al = a[..., :3], a[..., 3]
    lum = rgb.max(-1)
    rim = rgb[(al > 235) & (lum > 235)]
    glow = rgb[(al > 20) & (al < 70)]
    r = np.percentile(rim, 60, axis=0) if len(rim) else np.array([255, 255, 255.])
    g = np.median(glow, axis=0) if len(glow) else r * 0.6
    # spectral rim: keep the reference hue but let more of the spell's own color through
    g = g / max(g.max(), 1) * 255
    r = np.clip(r * 0.93 + g * 0.12, 0, 255)
    g = g / max(g.max(), 1) * 255
    return r, g

def trace(img):
    """Recover the dark ink centerline band of the reference strokes."""
    a = np.asarray(img).astype(np.float32)
    lum = a[..., :3].max(-1)
    m = np.clip((a[..., 3] - 200) / 50, 0, 1) * np.clip((150 - lum) / 90, 0, 1)
    im = Image.fromarray((m * 255).astype(np.uint8))
    # stroke width is the dark band; return it
    return im

def blur(m, r):
    return np.asarray(Image.fromarray(np.clip(m * 255, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r))).astype(np.float32) / 255

def grow(m, px):
    """Dilate a mask by roughly px pixels."""
    m2 = (m > 0.4).astype(np.float32)
    img = Image.fromarray((m2 * 255).astype(np.uint8))
    # repeated small blurs approximate a distance field cheaply
    k = max(1.0, px)
    b = np.asarray(img.filter(ImageFilter.GaussianBlur(k / 1.6))).astype(np.float32) / 255
    return np.maximum(m, np.clip((b - 0.035) * 14, 0, 1))

def erode(m, px):
    b = blur(m, px * 0.9)
    return np.clip((b - 0.88) * 8 + 1, 0, 1)

def ink(mask, rim, glow):
    """Dark core, spectral rim, soft halo."""
    outer = grow(mask, 4.8 * SS)
    sharp = np.clip((blur(mask, 0.6 * SS) - 0.35) * 3, 0, 1)
    ring = np.clip(outer - sharp, 0, 1)
    halo = blur(outer, 10 * SS)
    halo2 = blur(outer, 3.5 * SS)
    # rim brightness peaks next to the core
    near = grow(mask, 3.0 * SS)
    rgb = np.zeros((N, N, 3), np.float32)
    alpha = np.zeros((N, N), np.float32)

    def over(col, a):
        nonlocal rgb, alpha
        a = np.clip(a, 0, 1)
        na = a + alpha * (1 - a)
        w = np.where(na > 1e-5, a / np.maximum(na, 1e-5), 0)[..., None]
        rgb = rgb * (1 - w) + col * w
        alpha = na
    over(np.broadcast_to(glow, (N, N, 3)), np.clip(halo * 1.1, 0, 0.5))
    over(np.broadcast_to(glow * 0.7 + rim * 0.3, (N, N, 3)), np.clip(halo2 * 1.1, 0, 0.7))
    rimcol = (glow * 0.2 + rim * 0.8) * (1 - near[..., None]) + np.minimum(rim * 1.1 + 10, 255) * near[..., None]
    over(rimcol, outer)
    # core: near black with a faint spectral vein in the middle of heavy strokes
    vein = erode(mask, 4.5 * SS)
    corecol = glow * 0.06 + 4
    corec = corecol * (1 - vein[..., None] * 0.55) + (glow * 0.55) * (vein[..., None] * 0.55)
    over(corec, sharp)
    out = np.dstack([rgb, alpha * 255]).clip(0, 255).astype(np.uint8)
    im = Image.fromarray(out, 'RGBA')
    return im.convert('RGBa').resize((OUT, OUT), Image.LANCZOS).convert('RGBA')

class Pen:
    def __init__(self):
        self.im = Image.new('L', (N, N), 0)
        self.d = ImageDraw.Draw(self.im)
    def p(self, r, a):
        return (C + r * C * math.cos(a), C + r * C * math.sin(a))
    def line(self, pts, w=9, fill=255):
        w = max(1, int(w * SS))
        self.d.line(pts, fill=fill, width=w, joint='curve')
        h = w / 2
        for x, y in (pts[0], pts[-1]):
            self.d.ellipse((x - h, y - h, x + h, y + h), fill=fill)
    def poly(self, pts, fill=255):
        self.d.polygon(pts, fill=fill)
    def arc(self, r, a0, a1, w=9):
        n = max(8, int(abs(a1 - a0) * r * 120))
        self.line([self.p(r, a0 + (a1 - a0) * i / n) for i in range(n + 1)], w)
    def circle(self, r, w=9):
        R = r * C
        self.d.ellipse((C - R, C - R, C + R, C + R), outline=255, width=int(w * SS))
    def fang(self, r0, r1, a, w=0.05, bend=0.0):
        w = w * 1.6
        """Tapered curved thorn from r0 to r1."""
        L, R = [], []
        n = 10
        for i in range(n + 1):
            t = i / n
            rr = r0 + (r1 - r0) * t
            aa = a + bend * t * t
            hw = w * (1 - t) ** 0.9 / max(rr, 0.05)
            L.append(self.p(rr, aa - hw)); R.append(self.p(rr, aa + hw))
        self.poly(L + R[::-1])
    def rune(self, r, a, size, k, w=5):
        cx, cy = self.p(r, a)
        ca, sa = math.cos(a), math.sin(a)
        s = size * C
        def q(u, v):  # u tangential, v radial outward
            return (cx + v * s * ca - u * s * sa, cy + v * s * sa + u * s * ca)
        G = RUNES[k % len(RUNES)]
        for seg in G:
            self.line([q(u, v) for u, v in seg], w)
    def band(self, r0, r1, count, start=0, end=math.tau, seed=0, w=5, rails=True):
        if rails:
            self.arc(r0, start, end, 8); self.arc(r1, start, end, 10)
        rnd = random.Random(seed)
        for i in range(count):
            a = start + (end - start) * (i + 0.5) / count
            self.rune((r0 + r1) / 2, a, (r1 - r0) * 0.24, rnd.randrange(99), 3)
    def shape_path(self, pts, w=9):
        self.line(pts + [pts[0]], w)
    def ngon(self, r, n, rot=0):
        return [self.p(r, rot + i * math.tau / n) for i in range(n)]
    def star(self, r, n, step, rot=-math.pi / 2, w=8):
        pts = self.ngon(r, n, rot); i = 0; path = [pts[0]]
        for _ in range(n):
            i = (i + step) % n; path.append(pts[i])
        self.line(path, w)
    def node(self, r, a, s=0.018):
        x, y = self.p(r, a); q = s * C
        self.poly([(x + q * math.cos(a), y + q * math.sin(a)), (x - q * 0.6 * math.sin(a), y + q * 0.6 * math.cos(a)),
                   (x - q * math.cos(a), y - q * math.sin(a)), (x + q * 0.6 * math.sin(a), y - q * 0.6 * math.cos(a))])
    def arr(self):
        return np.asarray(self.im).astype(np.float32) / 255

RUNES = [
    [[(0, -1), (0, 1)], [(0, 0.6), (0.7, 1)], [(0, 0), (0.7, 0.4)]],
    [[(-0.6, -1), (0, 1), (0.6, -1)], [(-0.3, -0.1), (0.3, -0.1)]],
    [[(-0.6, -1), (-0.6, 1), (0.6, -1), (0.6, 1)]],
    [[(0, -1), (0, 1)], [(-0.6, 0.5), (0, 1), (0.6, 0.5)]],
    [[(-0.5, -1), (0.5, 1)], [(0.5, -1), (-0.5, 1)]],
    [[(0, 1), (0.6, 0.3), (0, -0.4), (-0.6, 0.3), (0, 1)], [(0, -0.4), (0, -1)]],
    [[(-0.5, 1), (0.5, 0.2), (-0.5, -0.2), (0.5, -1)]],
    [[(-0.5, -1), (-0.5, 1), (0.5, 0.5), (-0.5, 0), (0.5, -0.5), (-0.5, -1)]],
    [[(-0.6, 1), (0, 0.2), (0.6, 1)], [(0, 0.2), (0, -1)]],
    [[(-0.6, 0.8), (0.6, 0.8)], [(0, 0.8), (0, -1)], [(-0.5, -0.4), (0.5, -0.4)]],
]

def segments(pen, r0, r1, n, rot, fill=0.7, seed=0, w=4.5):
    for i in range(n):
        c = rot + i * math.tau / n
        span = math.tau / n * fill
        pen.band(r0, r1, max(2, int(span * 7)), c - span / 2, c + span / 2, seed + i, w)

def frame(name, style, n, pen):
    up = -math.pi / 2
    if style == 'vortex':
        for i in range(n):
            a = up + i * math.tau / n
            pen.band(0.81, 0.90, 5, a + 0.1, a + math.tau / n - 0.18, 10 + i)
            pen.fang(0.86, 0.99, a + math.tau / n - 0.1, 0.04, 0.16)
        pen.circle(0.78, 6)
        for i in range(15):
            pen.fang(0.78, 0.73, up + i * math.tau / 20, 0.012, 0.06)
    elif style == 'ring':
        pen.circle(0.775, 6)
        segments(pen, 0.80, 0.89, n, up + math.pi / n, 0.70, len(name))
        for i in range(n):
            a = up + i * math.tau / n
            pen.fang(0.78, 0.99, a, 0.045)
            for sd in (-1, 1): pen.fang(0.84, 0.94, a + sd * 0.05, 0.018, sd * 0.06)
            pen.fang(0.775, 0.73, a + math.pi / n, 0.014)
        for i in range(n * 2):
            a = up + i * math.tau / (n * 2) + math.pi / (n * 2)
            pen.fang(0.89, 0.95, a, 0.014)
    elif style == 'frost':
        segments(pen, 0.80, 0.89, 6, up + math.pi / 6, 0.62, 31)
        for i in range(6):
            a = up + math.pi / 2 + i * math.tau / 6
            pen.fang(0.80, 0.99, a, 0.03)
            for s in (-1, 1):
                b = pen.p(0.88, a)
                pen.poly([pen.p(0.86, a), pen.p(0.95, a + s * 0.12), pen.p(0.90, a)])
                pen.poly([pen.p(0.84, a), pen.p(0.92, a + s * 0.17), pen.p(0.87, a)])
    elif style == 'lance':
        # twin brackets on the sides and a barbed spearhead accent
        for s in (-1, 1):
            c = 0 if s > 0 else math.pi
            pen.band(0.80, 0.895, 5, c - 0.7, c + 0.7, 40 + s)
            for k in (-1, 0, 1):
                pen.fang(0.895, 0.99, c + k * 0.55, 0.03, 0.0)
            pen.arc(0.775, c - 0.8, c + 0.8, 6)
        pen.arc(0.90, up - 0.55, up - 0.18, 8); pen.arc(0.90, up + 0.18, up + 0.55, 8)
        pen.arc(0.90, -up - 0.55, -up - 0.18, 8); pen.arc(0.90, -up + 0.18, -up + 0.55, 8)
        pen.fang(0.86, 0.995, up, 0.045)
        pen.fang(0.86, 0.995, -up, 0.045)
        for s in (-1, 1):
            pen.fang(0.88, 0.97, up + s * 0.12, 0.02, s * 0.1)
            pen.fang(0.88, 0.97, -up + s * 0.12, 0.02, -s * 0.1)
    elif style == 'shield':
        # outer shield echo, traced from the reference outline
        def sh(k):
            pts = [(-0.5, -0.72), (0.5, -0.72), (0.86, -0.5), (0.6, 0.52), (0, 0.9), (-0.6, 0.52), (-0.86, -0.5)]
            return [(C + x * k * C, C + y * k * C) for x, y in pts]
        o1, o2 = sh(1.04), sh(0.93)
        pen.shape_path(o1, 8); pen.shape_path(o2, 5)
        rnd = random.Random(5)
        for i in range(len(o1)):
            A, B = o1[i], o1[(i + 1) % len(o1)]; D, E = o2[i], o2[(i + 1) % len(o1)]
            ln = math.dist(A, B); cnt = max(1, int(ln / (C * 0.09)))
            for j in range(1, cnt):
                t = j / cnt
                x = (A[0] + (B[0] - A[0]) * t + D[0] + (E[0] - D[0]) * t) / 2
                y = (A[1] + (B[1] - A[1]) * t + D[1] + (E[1] - D[1]) * t) / 2
                ang = math.atan2(B[1] - A[1], B[0] - A[0]) - math.pi / 2
                s = C * 0.024
                ca, sa = math.cos(ang), math.sin(ang)
                for seg in RUNES[rnd.randrange(len(RUNES))]:
                    pen.line([(x + v * s * ca - u * s * sa, y + v * s * sa + u * s * ca) for u, v in seg], 4.5)
            if i in (2, 6):
                px, py = A
                dx = (px - C) / C
                pen.poly([(px, py - C * 0.03), (px + math.copysign(C * 0.07, dx), py - C * 0.10), (px, py + C * 0.03)])
        for s in (-1, 1):
            x0 = C + s * 0.3 * C; y0 = C - 0.745 * C
            pen.poly([(x0 - C * 0.05, y0), (x0 + s * C * 0.09, y0 - C * 0.19), (x0 + C * 0.05, y0)])
            pen.poly([(C + s * 0.22 * C, C + 0.80 * C), (C + s * 0.40 * C, C + 0.93 * C), (C + s * 0.34 * C, C + 0.72 * C)])
        pen.poly([(C - C * 0.045, C - 0.74 * C), (C, C - 0.93 * C), (C + C * 0.045, C - 0.74 * C)])
    elif style == 'arrow':
        for i in range(n):
            a = up + math.pi / n + i * math.tau / n
            span = 1.25
            pen.band(0.80, 0.895, 6, a - span / 2, a + span / 2, 60 + i)
            pen.fang(0.85, 0.99, a + span / 2 + 0.06, 0.04, 0.12)
            pen.arc(0.775, a - span / 2 - 0.1, a + span / 2 + 0.1, 5)
        pen.fang(0.83, 0.995, up, 0.06)
        pen.fang(0.83, 0.995, -up, 0.06)
    elif style == 'flame':
        for i in range(n):
            a = up + i * math.tau / n
            b = a + math.pi / n
            pen.fang(0.76, 0.985, b - 0.06, 0.04, 0.14)
            pen.band(0.81, 0.90, 2, a - 0.17, a + 0.17, 70 + i, 4)
    elif style == 'ward':
        for i in range(4):
            a = up + math.pi / 4 + i * math.pi / 2
            pen.band(0.81, 0.90, 4, a - 0.40, a + 0.40, 80 + i)
            pen.fang(0.90, 0.99, a, 0.03)
            k = up + i * math.pi / 2
            pen.fang(0.82, 0.99, k, 0.04)
            pen.arc(0.815, k - 0.2, k + 0.2, 6)
            for s in (-1, 1):
                pen.fang(0.83, 0.93, k + s * 0.13, 0.018, s * 0.06)
    elif style == 'wings':
        pen.band(0.82, 0.91, 6, -up - 0.7, -up + 0.7, 90)
        pen.band(0.82, 0.91, 4, up - 0.42, up + 0.42, 91)
        for s in (-1, 1):
            c = 0 if s > 0 else math.pi
            pen.band(0.86, 0.935, 3, c + s * 0.15 - 0.32, c + s * 0.15 + 0.32, 92 + s)
            for k in range(3):
                pen.fang(0.90, 0.99, -up + s * (0.85 + k * 0.18), 0.02, s * 0.08)
            pen.fang(0.88, 0.99, up + s * 0.5, 0.025, s * 0.06)
    elif style == 'orbits':
        for i in range(n):
            a = -0.3 + i * math.tau / n
            pen.band(0.81, 0.90, 5, a, a + 1.1, 100 + i)
            pen.fang(0.86, 0.99, a + 1.12, 0.04, 0.12)
            pen.arc(0.785, a + 0.1, a + 1.0, 5)
            pen.node(0.855, a + 1.55, 0.035)

def core(name, style, n, pen):
    up = -math.pi / 2
    # small inner demon sigil only where the reference center is open, decided by caller
    pen.circle(0.075, 5)
    pen.star(0.06, 5, 2, up, 4)

def build(name):
    ref = load(name)
    scale, style, n = SPECS[name]
    rim, glow = palette(ref)
    size = int(N * scale)
    m = trace(ref).resize((size, size), Image.BICUBIC)
    full = Image.new('L', (N, N), 0)
    full.paste(m, ((N - size) // 2, (N - size) // 2))
    mot = np.asarray(full).astype(np.float32) / 255
    mot = np.clip((mot - 0.3) * 2, 0, 1)
    # thicken the traced ink
    density = mot.mean()
    mot = grow(mot, (3.0 if density < 0.045 else 2.0) * SS)
    # layered echo: a faint inner hairline ring hugging the motif's rim is added by the frame
    pen = Pen()
    frame(name, style, n, pen)
    fr = pen.arr()
    # carved clearance: wherever the motif crosses the frame, the motif wins with a gap
    clear = grow(mot, 9 * SS)
    fr = fr * (1 - clear)
    # layered inner accent: a few glyph marks tucked into truly empty pockets
    inner = Pen()
    if style in ('ring', 'frost', 'vortex', 'arrow', 'flame'):
        for i in range(n * 2):
            inner.rune(0.66 if style != 'flame' else 0.55, i * math.tau / (n * 2) + math.pi / (n * 2), 0.022, i * 3 + len(name), 4)
        if style in ('frost', 'ring'):
            inner.circle(0.20, 4)
        if style in ('vortex', 'arrow'):
            inner.star(0.11, 7, 3, -math.pi / 2, 3.5)
    elif style == 'lance':
        for sd in (-1, 1):
            c = 0 if sd > 0 else math.pi
            for k in range(3):
                inner.rune(0.70, c - 0.45 + k * 0.45, 0.03, k + sd + 4, 4.5)
    inn = inner.arr() * (1 - grow(mot, 16 * SS))
    mask = np.maximum(np.maximum(mot, fr), inn)
    # keep inside the canvas
    yy, xx = np.ogrid[:N, :N]
    if style not in ('shield', 'wings'):
        mask = mask * (np.hypot(xx - C, yy - C) < C * 0.995)
    edge = 12 * SS
    mask[:edge] = 0; mask[-edge:] = 0; mask[:, :edge] = 0; mask[:, -edge:] = 0
    return ink(mask, rim, glow)

def identical(name):
    return load(name).convert('RGBa').resize((OUT, OUT), Image.LANCZOS).convert('RGBA')

def sheet(outdir, path):
    cell, label, cols = 330, 52, 3
    pairw = cell * 2 + 20
    rows = math.ceil(len(ORDER) / cols)
    W = pairw * cols
    im = Image.new('RGB', (W, rows * (cell + label) + 10), (16, 14, 22))
    d = ImageDraw.Draw(im)
    try:
        f = ImageFont.load_default(18)
    except Exception:
        f = ImageFont.load_default()
    for i, n in enumerate(ORDER):
        x = (i % cols) * pairw + 6; y = (i // cols) * (cell + label) + 4
        v2 = os.path.join(outdir, n + '_v2.png')
        note = ' (unchanged)' if n == 'dark_press' else ' (identical redraw)' if n == 'white_nova' else ''
        d.text((x + 6, y + 6), n, fill=(240, 236, 255), font=f)
        d.text((x + 6, y + 28), 'reference', fill=(140, 136, 160), font=f)
        d.text((x + cell + 8, y + 28), 'v2 draft' + note, fill=(255, 150, 170), font=f)
        a = load(n).resize((cell, cell), Image.LANCZOS)
        b = (Image.open(v2) if os.path.exists(v2) else load(n)).convert('RGBA').resize((cell, cell), Image.LANCZOS)
        im.paste(a, (x, y + label), a); im.paste(b, (x + cell, y + label), b)
        d.rectangle((x - 2, y, x + cell * 2 + 2, y + cell + label - 2), outline=(50, 46, 64))
    scale = 2048 / W
    im = im.resize((2048, int(im.height * scale)), Image.LANCZOS)
    im.save(path)

if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', required=True)
    ap.add_argument('--sheet')
    ap.add_argument('--only', nargs='*')
    o = ap.parse_args()
    os.makedirs(o.out, exist_ok=True)
    for n in (o.only or ORDER):
        if n == 'dark_press':
            continue
        img = identical(n) if n == 'white_nova' else build(n)
        img.save(os.path.join(o.out, n + '_v2.png'), optimize=True)
        print(n, flush=True)
    if o.sheet:
        sheet(o.out, o.sheet)
