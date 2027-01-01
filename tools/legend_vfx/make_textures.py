"""Draws the pixel-art sheet for the 44 legendary power effects.
   python3 tools/legend_vfx/make_textures.py
     -> textures/vfx/legend_pixels.png                      every piece once per palette
     -> client/weapon/LegendVfxCells.java                   where each piece sits (generated, do not edit)

The rules come from watching Tensura's own effects (hard pixels, four or five flat tones, no soft glow, torn edges, slanted brush
strokes). Every shape and color here is made by this file. Nothing is read from Tensura or any other mod.

A piece is a picture of tones: 0 clear, 1 darkest edge, 2 dark, 3 body, 4 light, 5 white-hot. The palettes turn tones into colors."""
import math, os
import cv2
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.join(HERE, '..', '..')
PNG = os.path.join(ROOT, 'src/main/resources/assets/tensura_hearthwright/textures/vfx/legend_pixels.png')
JAVA = os.path.join(ROOT, 'src/main/java/dev/yucktheslime/tensurahearthwright/client/weapon/LegendVfxCells.java')

PALETTES = {  # darkest, dark, body, light, hottest
    'FIRE':    ('3A0A12', 'C22418', 'FF6A12', 'FFB62A', 'FFF2A8'),
    'HELL':    ('05051A', '161A4C', '4350B8', '9AACFF', 'F2F7FF'),
    'BLOOD':   ('1A0208', '64061A', 'BE0E28', 'F63E50', 'FFC8C0'),
    'VOID':    ('08020F', '2C0A54', '7420CC', 'BE62FF', 'F8E0FF'),
    'GOLD':    ('5E3006', 'C07412', 'F4B02A', 'FFE07A', 'FFFDEC'),
    'THUNDER': ('523000', 'CC8208', 'FFC81C', 'FFEE80', 'FFFFFF'),
    'STORM':   ('07235A', '1666D6', '30B2FF', '9CE8FF', 'FFFFFF'),
    'WATER':   ('0A2A74', '1C60C8', '46A6EE', 'A2E2FA', 'F0FFFF'),
    'ICE':     ('2A58A0', '5C98D8', '9ACFF2', 'D2F3FD', 'FFFFFF'),
    'WIND':    ('0B4644', '1E8C7A', '3EC8A0', '9EF2CA', 'F6FFE6'),
    'PLAGUE':  ('142E08', '2F6E10', '5EBA1C', 'AAF040', 'F4FFC4'),
    'EARTH':   ('2A180E', '5C3E26', '946A42', 'C89E6A', 'F2E0B4'),
    'SOUL':    ('052E2C', '0E7868', '26C8A4', '8EF8DC', 'F6FFFC'),
    'SILVER':  ('2E384E', '687A9A', 'A6BAD2', 'DCE8F4', 'FFFFFF'),
    'PINK':    ('3A0628', 'A0145E', 'F03E98', 'FFA0CE', 'FFF2FA'),
    'SHADOW':  ('000004', '090913', '18182A', '3A2C5C', '7E6CB0'),
}
CELLS = {}   # name -> (tones, alpha)


# ------------------------------------------------------------------ helpers
def grid(w, h):
    y, x = np.mgrid[0:h, 0:w].astype(np.float64)
    return (x + .5) / w, (y + .5) / h
def noise(u, v, nx, ny, seed):
    """Smooth noise that repeats when u or v grows by 1."""
    g = np.random.default_rng(seed).random((ny, nx)); x = u * nx; y = v * ny
    i = np.floor(x).astype(int); j = np.floor(y).astype(int); a = x - i; b = y - j
    a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b)
    p = lambda di, dj: g[(j + dj) % ny, (i + di) % nx]
    return (p(0, 0) * (1 - a) + p(1, 0) * a) * (1 - b) + (p(0, 1) * (1 - a) + p(1, 1) * a) * b
def rank(n):
    r = np.empty(n.size); r[np.argsort(n, axis=None, kind='stable')] = np.arange(n.size) / n.size
    return r.reshape(n.shape)
def tones(r, cuts):
    t = np.ones(r.shape, int)
    for k, c in enumerate(cuts): t[r >= c] = k + 2
    return t
def tidy(t, wrapx=True, wrapy=True):
    """Removes lonely pixels, so that every tone sits in clean patches."""
    for _ in range(2):
        q = np.pad(t, 1, mode='wrap'); q[0, :] = q[0, :] if wrapy else q[1, :]; q[-1, :] = q[-1, :] if wrapy else q[-2, :]
        if not wrapx: q[:, 0] = q[:, 1]; q[:, -1] = q[:, -2]
        n = np.stack([q[:-2, 1:-1], q[2:, 1:-1], q[1:-1, :-2], q[1:-1, 2:]])
        lonely = (n != t).all(0); t = np.where(lonely, np.sort(n, axis=0)[2], t)
    return t
def rim(t, tone=1, wrapx=True):
    """Gives a torn shape a darker edge where it meets nothing."""
    q = np.pad(t, 1, mode='wrap' if wrapx else 'constant'); q[0, :] = q[1, :]; q[-1, :] = q[-2, :]
    e = np.stack([q[:-2, 1:-1], q[2:, 1:-1], q[1:-1, :-2], q[1:-1, 2:]]).min(0) == 0
    return np.where((t > 0) & e, np.minimum(t, tone), t)
def put(name, t, alpha=None):
    t = np.asarray(t, int); a = np.where(t > 0, 255, 0) if alpha is None else np.where(t > 0, alpha, 0)
    CELLS[name] = (t, a.astype(np.uint8))
def ascii_art(name, rows):
    w = max(len(r) for r in rows); t = np.zeros((len(rows), w), int)
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c in '12345': t[y, x] = int(c)
    put(name, t)
def segs(shape, points, layers):
    """Pixel lines: layers of (tone, thickness), widest first."""
    t = np.zeros(shape, np.uint8)
    for tone, th in layers:
        for p in points:
            for (x0, y0), (x1, y1) in zip(p, p[1:]): cv2.line(t, (int(round(x0)), int(round(y0))), (int(round(x1)), int(round(y1))), int(tone), th)
    return t.astype(int)


# ------------------------------------------------------------------ skins that wrap around a ball, a tube or a ring
def skins():
    U, V = grid(32, 32)
    for k in range(2):  # closed skin: slanted strokes of five tones
        n = .62 * noise(U + V, V, 2, 6, 11 + k) + .38 * noise(U + V, V, 4, 12, 21 + k)
        put('SKIN%d' % k, tidy(tones(rank(n), (.10, .32, .62, .88))))
    for k in range(2):  # torn skin: the same strokes with long gaps
        n = .6 * noise(U + V, V, 2, 6, 31 + k) + .4 * noise(U + V, V, 4, 11, 41 + k); g = rank(.75 * noise(U + V, V, 2, 6, 51 + k) + .25 * noise(U + V, V, 5, 12, 61 + k))
        t = tones(rank(n), (.06, .26, .58, .86)); t[g < .46] = 0; put('TORN%d' % k, rim(tidy(t), 2))
    for k in range(2):  # a few wind lines
        r = np.random.default_rng(71 + k); t = np.zeros((32, 32), int)
        for y in range(2, 32, 5):
            x = r.integers(0, 32); l = r.integers(9, 23); d = r.integers(0, 2)
            for i in range(l):
                yy = (y + (i * (1 if d else -1)) // 9) % 32; e = min(i, l - 1 - i); t[yy, (x + i) % 32] = 5 if e > 4 else 4 if e > 1 else 3
                if e > 5 and k == 0: t[(yy + 1) % 32, (x + i) % 32] = 4
        put('WISP%d' % k, t)
    # light running up and down
    n = .6 * noise(U, V, 8, 1, 81) + .4 * noise(U, V, 13, 2, 82); t = tones(rank(n), (.04, .16, .42, .74)); put('LIGHT', tidy(t))
    g = rank(noise(U, V, 9, 1, 83) + .35 * noise(U, V, 9, 4, 84)); t2 = np.where(g < .42, 0, t); put('LIGHT_TORN', rim(tidy(t2), 3))
    r = np.random.default_rng(85); t = np.zeros((32, 32), int)  # single rays, mostly gaps
    for x in (1, 6, 10, 15, 21, 24, 29):
        y = r.integers(0, 32); l = r.integers(15, 30)
        for i in range(l):
            e = min(i, l - 1 - i); t[(y + i) % 32, x] = 5 if e > 5 else 4 if e > 2 else 3
            if e > 3 and x % 3 == 0: t[(y + i) % 32, (x + 1) % 32] = 4 if e > 7 else 3
    put('RAYS', t)
    # stone and crystal
    n = .5 * noise(U, V, 5, 5, 91) + .5 * noise(U, V, 11, 11, 92); n = np.repeat(np.repeat(n[::2, ::2], 2, 0), 2, 1); put('STONE', tones(rank(n), (.14, .48, .82, .985)))
    s = U * 5 + 1.6 * noise(U, V, 3, 2, 93) + V * 1.0; f = s % 1; b = noise(U * 0 + np.floor(s % 5) / 5, V * 0 + .5, 5, 1, 94)
    t = tones(np.clip(.25 + .55 * b + .35 * (V - .5) * -1, 0, 1), (-1, .30, .52, .8)); t[f < .13] = 5; t[(f > .13) & (f < .26)] = np.maximum(2, t[(f > .13) & (f < .26)] - 1); put('CRYSTAL', tidy(t))
    # loose squares, as when space comes apart
    r = np.random.default_rng(101); t = np.zeros((32, 32), int)
    for i in range(74):
        x, y = r.integers(0, 32, 2); q = r.choice([2, 2, 3, 3, 4, 5]); c = r.choice([1, 2, 2, 3, 3, 4, 5], p=[.12, .2, .18, .2, .14, .1, .06])
        for a in range(q):
            for b in range(q): t[(y + b) % 32, (x + a) % 32] = c
    put('SQUARES', t)
    # cube faces
    u, v = grid(16, 16); n = rank(.6 * noise(u, v, 3, 3, 111) + .4 * noise(u, v, 6, 6, 112)); d = np.maximum(np.abs(u - .5), np.abs(v - .5)) * 2
    t = np.where(d > .86, 3, np.where(d > .6, 4, 5)); t = np.where((n < .3) & (t > 3), t - 1, t); put('CORE', tidy(t))
    t = np.where(d > .86, 3, np.where(d > .7, 2, 1)); t = np.where((n > .9) & (d > .5), 2, t); put('CORE_DARK', t)


def fire():
    U, V = grid(32, 32); h = 1 - V  # 0 bottom, 1 top
    for k in range(4):  # wall of flames; the four pictures loop
        n = .55 * noise(U, V + k / 4, 4, 2, 121) + .45 * noise(U + .13, V + k / 4, 8, 4, 122); e = n * 1.15 + (1 - h) * .95 - .72
        t = np.zeros((32, 32), int)
        for tone, c in ((2, .0), (3, .085), (4, .25), (5, .47)): t[e > c] = tone
        put('FLAMES%d' % k, tidy(t, True, False))
    for k in range(4):  # one flame
        sway = .10 * np.sin(2 * np.pi * (h * .9 - k / 4)) * h; w = .40 * np.power(np.clip(1 - h, 0, 1), .62) * np.clip(h * 7 + .35, 0, 1)
        n = noise(U, V + k / 4, 5, 3, 131); d = np.abs(U - .5 - sway) / np.maximum(w, 1e-3) + (n - .5) * .75 * (.35 + h)
        t = np.zeros((32, 32), int)
        for tone, c in ((2, 1.0), (3, .82), (4, .58), (5, .33)): t[(d < c) & (h < .97)] = tone
        cool = (h > .62) & (t == 5); t[cool] = 4
        put('FLAME%d' % k, tidy(t, False, False))
    u, v = grid(16, 16)
    for k, r0 in enumerate((.30, .27, .20, .12)):  # smoke puff that gets smaller: a few round lumps, lit from above
        q = np.random.default_rng(135 + k); lumps = [(.5, .5, r0)] + [(.5 + math.cos(a) * r0 * .72, .5 + math.sin(a) * r0 * .62, r0 * q.uniform(.55, .8)) for a in q.uniform(0, .9) + np.arange(5) * 2 * math.pi / 5]
        d = np.min([np.hypot(u - x0, v - y0) - r1 for x0, y0, r1 in lumps], axis=0); l = (v - .5) / r0 + (u - .5) / r0 * .35
        t = np.where(d < 0, np.where(l < -.55, 4, np.where(l < .35, 3, 2)), 0); put('PUFF%d' % k, rim(tidy(t, False, False), 2, False) if k < 3 else t)


def strips():
    U, V = grid(32, 16); y = (V - .5) * 16
    for k in range(3):  # torn ring, seen from the side
        h = 2.2 + 5.4 * noise(U, V * 0 + .5, 3, 1, 141 + k) * noise(U, V * 0 + .5, 7, 1, 151 + k) ** .5; c = 1.6 * (noise(U, V * 0 + .5, 4, 1, 161 + k) - .5) * 2; d = np.abs(y - c) / np.maximum(h, .1)
        t = np.where(d < .30, 5, np.where(d < .55, 4, np.where(d < .8, 3, np.where(d < 1.05, 2, 0)))); g = noise(U, V, 6, 5, 171 + k); t[(g < .2) & (d > .3)] = 0
        put('BAND%d' % k, tidy(t, True, False))
    r = np.random.default_rng(181)
    for k in range(4):  # lightning, joins at both ends
        xs = [0, 5, 10, 16, 21, 27, 32]; ys = [8] + [8 + s * r.integers(2, 6) for s in (1, -1, 1, -1, 1)] + [8]
        if k % 2: ys = [8] + [16 - q for q in ys[1:-1]] + [8]
        main = list(zip(xs, ys)); forks = []
        for i in r.choice([1, 2, 3, 4, 5], 2, replace=False): forks.append([main[i], (main[i][0] + r.integers(2, 6), np.clip(main[i][1] + (4 if main[i][1] > 8 else -4), 0, 15))])
        a = segs((16, 40), [main], ((2, 5),)); b = segs((16, 40), [main] + forks, ((3, 3),)); c = segs((16, 40), [main], ((4, 2), (5, 1)))
        t = np.where(c > 0, c, np.where(b > 0, b, a))[:, :32]; put('BOLT%d' % k, t)
    for k in range(2):  # flowing strand
        c = 1.9 * np.sin(2 * np.pi * (U + k * .5)); h = 3.6 + 1.5 * np.sin(4 * np.pi * U + 1 + k); d = (y - c) / h; g = noise(U, V, 5, 4, 191 + k)
        t = np.where(np.abs(d) < .28, 5, np.where(np.abs(d) < .55, 4, np.where(np.abs(d) < .82, 3, np.where(np.abs(d) < 1.05, 2, 0)))); t[(np.abs(d) > .62) & (g < .33)] = 0
        put('STRAND%d' % k, tidy(t, True, False))
    # sword cut: outside edge on top, torn inside edge at the bottom. The dark one has a black body and a bright edge.
    U, V = grid(64, 16); y = V * 16; r = np.random.default_rng(201); col = np.repeat(r.integers(7, 16, 32), 2)[None, :] + 0 * V; fade = np.repeat(r.integers(0, 3, 32), 2)[None, :]
    t = np.where(y < 1, 2, np.where(y < 2, 3, np.where(y < 6.5 + fade, 5, np.where(y < 9 + fade, 4, 3)))); t[y > col] = 0; put('CUT', t.astype(int))
    t = np.where(y < 1, 4, np.where(y < 2, 5, np.where(y < 3, 3, np.where(y < 9 + fade, 1, 2)))); t[y > col] = 0; put('CUT_DARK', t.astype(int))
    # wave with foam on top
    for k in range(2):
        U, V = grid(32, 16); top = 3.4 + 2.6 * np.sin(2 * np.pi * (U * 2 + k * .25)) + 1.6 * np.sin(2 * np.pi * (U * 3 - k * .5)); d = V * 16 - top; g = noise(U + k * .3, V, 4, 3, 211)
        t = np.where(d < 0, 0, np.where(d < 1.4, 5, np.where(d < 3.2, 4, np.where(d + g * 5 < 9, 3, 2)))); t[(d > 6) & (g < .36)] = 0; put('CREST%d' % k, tidy(t, True, False))
    # fangs, root at the bottom
    t = np.zeros((16, 32), int)
    for x0, w, h in ((0, 12, 16), (12, 8, 11), (20, 12, 14)):
        for yy in range(16):
            f = (yy - (16 - h) + 1) / h
            if f <= 0: continue
            half = w / 2 * f ** .8
            for x in range(w):
                q = (x + .5 - w / 2) / max(half, .3)
                if abs(q) <= 1: t[yy, (x0 + x) % 32] = 1 if abs(q) > 1 - 1.1 / max(half, .6) and half > 1.2 else 5 if q < .1 else 4 if q < .55 else 3
    put('FANGS', t)
    ascii_art('CHAIN', ['................', '..2222222.......', '.244444442......', '24433333442.2222', '243.....34244444', '24433333442.2222', '.244444442......', '..2222222.......'])
    r = np.random.default_rng(221); t = np.zeros((16, 64), int); t[0] = 4; t[1] = 2; t[14] = 2; t[15] = 4
    for k in range(8):  # invented signs
        x = k * 8 + 1; pts = [(0, 4), (5, 4), (0, 8), (5, 8), (0, 11), (5, 11), (2, 6), (3, 9)]; cur = r.integers(0, 8); im = np.zeros((16, 8), np.uint8)
        cv2.line(im, pts[k % 2], pts[4 + k % 2], 1, 1)
        for _ in range(3): nx = (cur + r.integers(1, 7)) % 8; cv2.line(im, pts[cur], pts[nx], 1, 1); cur = nx
        t[:, x:x + 7] = np.where(im[:, :7] > 0, 5, t[:, x:x + 7])
    put('RUNES', t)


def sprites():
    ascii_art('STAR', ['...4....', '...4....', '..454...', '4455544.', '..454...', '...4....', '...4....', '........'])
    ascii_art('SPARK', ['........', '..3443..', '.345543.', '.455554.', '.455554.', '.345543.', '..3443..', '........'])
    ascii_art('BIT', ['........', '.333333.', '.344443.', '.345543.', '.345543.', '.344443.', '.333333.', '........'])
    ascii_art('DROP', ['...3....', '...3....', '..343...', '..343...', '.34543..', '.35543..', '.34433..', '..333...'])
    ascii_art('SHARD', ['...5....', '..54....', '..543...', '.5443...', '.5443...', '..433...', '..43....', '...3....'])
    ascii_art('PETAL', ['..33....', '.34433..', '3455443.', '3555443.', '.355443.', '..34433.', '...3333.', '.....33.'])
    ascii_art('BUBBLE', ['..3333..', '.35..43.', '35.....3', '3......3', '3......3', '3.....43', '.34..43.', '..3333..'])
    ascii_art('FLAKE', ['...5....', '.4.5.4..', '..454...', '5555555.', '..454...', '.4.5.4..', '...5....', '........'])
    ascii_art('SCALE', ['.222222.', '23444432', '24555432', '24554432', '24544432', '.234432.', '..2332..', '...22...'])
    # one plate of a barrier: see-through middle, hard bright edges
    U, V = grid(32, 32); x = np.abs(U - .5) * 32; yy = np.abs(V - .5) * 32; d = np.maximum(x / 13.9, (yy * .5 + x * .866) / 15.2); d = np.maximum(yy / 15.6 * .985, np.maximum(x / 14.0, (x * .5 + yy * .866) / 14.0))
    d = np.maximum(x / 13.6, (x * .5 + yy * .866) / 13.6); t = np.where(d > 1.08, 0, np.where(d > .98, 2, np.where(d > .86, 5, np.where(d > .74, 3, np.where((d > .62) & ((np.floor(U * 32) + np.floor(V * 32)) % 3 < 2), 5, np.where(d < .16, 5, np.where(d < .24, 4, 3)))))))
    a = np.where((d < .62) & (d > .24) | (d > .74) & (d <= .86), 120, 255); put('PLATE', t, a)
    # tower shield
    t = np.zeros((32, 32), int)
    for yq in range(32):
        half = 11.5 if yq < 20 else 11.5 * math.sqrt(max(0, 1 - ((yq - 20) / 12.2) ** 2)); half = min(half, 8.5 + yq * 1.2) if yq < 4 else half
        for xq in range(32):
            q = abs(xq + .5 - 16)
            if q <= half: e = min(half - q, yq + .8, 31.6 - yq); t[yq, xq] = 1 if e < 1 else 4 if e < 3 else 2 if e < 4 else 3
    t[(np.abs(np.arange(32)[None, :] + .5 - 16) < 2) & (t == 3)] = 5; t[11:14] = np.where(t[11:14] == 3, 5, t[11:14]); put('SHIELD', t)
    # great sword, point down
    t = np.zeros((64, 24), int)
    for yq in range(64):
        for xq in range(24):
            q = xq + .5 - 12; a = abs(q)
            if yq < 4: t[yq, xq] = 0 if a > 2.6 else 4 if a < 1.6 else 2
            elif yq < 13: t[yq, xq] = 0 if a > 1.6 else 2 if (yq // 2) % 2 else 3
            elif yq < 17: t[yq, xq] = 0 if a > 10 - (yq == 13) - (yq == 16) else 5 if yq == 14 else 2 if yq == 16 else 4 if a < 9 else 2
            else:
                half = 5.5 if yq < 52 else 5.5 * (64 - yq) / 12
                if a <= half: t[yq, xq] = 1 if a > half - 1 and yq > 18 else 3 if a < 1 and yq < 50 else 5 if q < 0 else 4
    put('SWORD', t)
    # feather, tip on top
    t = np.zeros((32, 12), int)
    for yq in range(32):
        half = 5.6 * math.sin(math.pi * min(1, (yq + 2) / 33) ** .8) if yq < 28 else 0
        for xq in range(12):
            q = xq + .5 - 6; a = abs(q); notch = (yq + int(a)) % 9 == 4 and a > 2.2
            if a < .6: t[yq, xq] = 5 if yq > 2 else 4
            elif a < half and not notch: t[yq, xq] = 5 if q < 0 and a < 2.4 else 4 if q < 0 or a < 2.6 else 3
    put('FEATHER', rim(t, 2, False))
    # war banner
    t = np.zeros((48, 32), int)
    for yq in range(48):
        for xq in range(32):
            end = 47 - 9 * abs(((xq + .5) / 16) % 1 - .5) * 2
            if yq < 3: t[yq, xq] = 5 if yq == 1 else 4
            elif 2 <= xq < 30 and yq < end: f = (xq - 2 + (yq // 7)) % 9; t[yq, xq] = 2 if xq in (2, 29) or yq > end - 2 else 3 if f < 6 else 2
    for dy in range(-8, 9):
        for dx in range(-8, 9):
            if abs(dx) + abs(dy) <= 8 and (abs(dx) + abs(dy) > 5 or abs(dx) + abs(dy) < 3): t[20 + dy, 16 + dx] = 5 if abs(dx) + abs(dy) < 8 else 4
    put('BANNER', t)
    ascii_art('SKULL', ['...1111111111...', '..144444444441..', '.14555555554441.', '1455555555554441', '1455555555554431', '1451115551115431', '1451115551115431', '1451115451115431', '1445554145554431', '.14554111455431.', '..144444444431..', '...1514151541...', '...1514151541...', '...1444444431...', '....11111111....', '................'])
    ascii_art('HOURGLASS', ['1111111111111111', '1444444444444431', '1111111111111111', '.13.........31..', '.134444444431...', '.1.3444444.31...', '..1.34444.31....', '...1.344.31.....', '....1.5.31......', '...1..5...1.....', '..1...5....1....', '.1...555....1...', '.13455555431....', '1111111111111111', '1444444444444431', '1111111111111111'])
    ascii_art('EYE', ['................', '................', '.....111111.....', '...1155555511...', '..15554444555 1.'.replace(' ', ''), '.1555431134555 1'.replace(' ', ''), '155543155134555 '.replace(' ', '1'), '1555431111345551', '1555431111345551', '.15554311345551.', '..155544445551..', '...1155555511...', '.....111111.....', '................', '................', '................'])
    ascii_art('CROWN', ['................', '...1....1....1..', '..151..151..151.', '..141..141..141.', '1.141.14441.1411', '51144144544114 5'.replace(' ', '1'), '1544444454444451', '1544454454454441', '1434444444444341', '1433443443443341', '1433333333333341', '.11111111111111.', '.14444444444441.', '.11111111111111.', '................', '................'])
    ascii_art('ANKH', ['.....111111.....', '....15555551....', '...1551111551...', '...151....151...', '...151....151...', '...1551..1551...', '....15511551....', '.11111555511111.', '.15555555555551.', '.11111555511111.', '.....155551.....', '......1551......', '......1551......', '......1551......', '.....155551.....', '.....111111.....'])
    ascii_art('HEART', ['................', '..1111....1111..', '.155541..144441.', '15554441144444 1'.replace(' ', '3'), '1554444444444431', '1544444444444331', '1444444444444331', '.14444444444331.', '..144444444331..', '...1444444331...', '....14444331....', '.....144331.....', '......1431......', '.......11.......', '................', '................'])


def discs():
    U, V = grid(64, 64); x = U * 2 - 1; y = V * 2 - 1; r = np.hypot(x, y); a = np.arctan2(y, x)
    # cracks in the ground
    q = np.random.default_rng(231); im = [np.zeros((64, 64), np.uint8) for _ in range(2)]
    def crack(px, py, an, l, d):
        for _ in range(3):
            an += q.normal(0, .42); nx, ny = px + math.cos(an) * l / 3, py + math.sin(an) * l / 3
            cv2.line(im[0], (int(px), int(py)), (int(nx), int(ny)), 1, 3 if d > 1 else 2); cv2.line(im[1], (int(px), int(py)), (int(nx), int(ny)), 1, 1); px, py = nx, ny
            if d > 0 and q.random() < .6: crack(px, py, an + q.choice([-1, 1]) * q.uniform(.5, 1.1), l * .5, d - 1)
    for i in range(8): crack(32, 32, i / 8 * 2 * math.pi + q.normal(0, .15), 27, 2)
    t = np.where(im[1] > 0, 5, np.where(im[0] > 0, 3, 0)); t = np.where((r > .55) & (t == 5), 4, t); t = np.where(r > .97, 0, t); put('CRACK', t)
    # turning blades
    s = ((a / (2 * np.pi) * 8 + 2.2 * np.sqrt(r)) % 2); big = s < 1; f = np.abs((s % 1) - .5) * 2; w = np.where(big, .82, .62) * np.clip(np.sin(np.pi * np.clip(r, 0, 1) ** .8), 0, 1) ** .6
    t = np.where((f < w) & (r < .97) & (r > .07), np.where(big, np.where(f < w * .38, 5, np.where(f < w * .72, 4, 3)), np.where(f < w * .6, 2, 1)), 0); t = np.where(r < .12, 1, t); put('SWIRL', tidy(t, False, False))
    # pool of dark, its edge goes in steps
    e = .86 + .10 * noise(a / (2 * np.pi) + .5, r * 0 + .5, 9, 1, 241); t = np.where(r < e, 1, 0); al = np.where(r < e * .80, 255, np.where(r < e * .88, 190, np.where(r < e * .94, 125, 64))); put('POOL', t, al)
    # sun
    s = np.abs(((a / (2 * np.pi) * 12) % 1) - .5) * 2; ray = np.where((np.floor(a / (2 * np.pi) * 12) % 2) == 0, .97, .78); d = (r - .46) / (ray - .46)
    t = np.where(r < .30, 5, np.where(r < .40, 4, np.where(r < .44, 2, np.where((d > 0) & (s < .8 * (1 - d)), np.where(s < .36 * (1 - d), 5, np.where(s < .62 * (1 - d), 4, 3)), 0)))); put('SUN', t)
    # our own magic circle in three layers, for when Tensura's are not there
    s = (a / (2 * np.pi) * 24 + r * 6) % 1; t = np.where((r > .80) & (r < .84), 5, np.where((r > .84) & (r < .98 - .2 * s) & (s < .62), np.where(s < .3, 4, 3), np.where((r > .74) & (r < .78), 3, 0))); put('RING_OUT', t)
    t = np.zeros((64, 64), int); t[(r > .66) & (r < .70)] = 5; t[(r > .47) & (r < .505)] = 4; k = np.floor(a / (2 * np.pi) * 28).astype(int) % 28; g = np.random.default_rng(251).random((28, 6)); jr = np.clip(((r - .515) / .14 * 6).astype(int), 0, 5); t[(r > .515) & (r < .655) & (g[k, jr] < .55)] = 4; put('RING_MID', t)
    t = np.zeros((64, 64), int); t[(r > .92) & (r < .965)] = 4
    for n in range(2):
        for i in range(3):
            q0 = n * math.pi + i * 2 * math.pi / 3 - math.pi / 2; d = x * math.cos(q0) + y * math.sin(q0); t[(np.abs(d - .455) < .034) & (r < .93)] = 5
    t[(r > .26) & (r < .32)] = 4; t[r < .12] = 5; put('RING_IN', t)
    # big snowflake
    U, V = grid(32, 32); t = np.zeros((32, 32), np.uint8)
    for i in range(6):
        q0 = i * math.pi / 3 + math.pi / 6; c, s0 = math.cos(q0), math.sin(q0); cv2.line(t, (16, 16), (int(16 + c * 14.5), int(16 + s0 * 14.5)), 4, 2)
        for d0, l in ((6.5, 4), (10.5, 3.4)):
            for sg in (-1, 1): cv2.line(t, (int(16 + c * d0), int(16 + s0 * d0)), (int(16 + c * d0 + math.cos(q0 + sg * 1.0) * l), int(16 + s0 * d0 + math.sin(q0 + sg * 1.0) * l)), 4, 1)
    for i in range(6): q0 = i * math.pi / 3 + math.pi / 6; cv2.line(t, (16, 16), (int(16 + math.cos(q0) * 11), int(16 + math.sin(q0) * 11)), 5, 1)
    put('SNOW', rim(t.astype(int), 3, False))


# ------------------------------------------------------------------ sheet
def build():
    skins(); fire(); strips(); sprites(); discs()
    BW, cols = 512, 2; order = sorted(CELLS, key=lambda n: (-CELLS[n][0].shape[0], -CELLS[n][0].shape[1], n)); rects = {}; shelves = []; used = 0
    for n in order:  # shelves, one clear pixel around every piece so that a neighbour can never show
        h, w = CELLS[n][0].shape
        for s in shelves:
            if s[1] >= h + 2 and s[2] + w + 2 <= BW: rects[n] = (s[2] + 1, s[0] + 1, w, h); s[2] += w + 2; break
        else: shelves.append([used, h + 2, w + 2]); rects[n] = (1, used + 1, w, h); used += h + 2
    BH = (used + 7) // 8 * 8; rows = (len(PALETTES) + cols - 1) // cols; W, H = BW * cols, BH * rows; out = np.zeros((H, W, 4), np.uint8)
    for k, (_, p) in enumerate(PALETTES.items()):
        lut = np.array([[0, 0, 0]] + [[int(c[i:i + 2], 16) for i in (4, 2, 0)] for c in p], np.uint8); ox, oy = k % cols * BW, k // cols * BH
        for n, (x, y, w, h) in rects.items(): t, a = CELLS[n]; out[oy + y:oy + y + h, ox + x:ox + x + w, :3] = lut[t]; out[oy + y:oy + y + h, ox + x:ox + x + w, 3] = a
    os.makedirs(os.path.dirname(PNG), exist_ok=True); cv2.imwrite(PNG, out, [cv2.IMWRITE_PNG_COMPRESSION, 9]); names = list(CELLS)
    j = ['package dev.yucktheslime.tensurahearthwright.client.weapon;', '', '/** Generated by tools/legend_vfx/make_textures.py. Where each piece and palette sits in legend_pixels.png. */', 'final class LegendVfxCells {', '    private LegendVfxCells() {}', '',
         '    static final int W = %d, H = %d, BLOCK_W = %d, BLOCK_H = %d, COLS = %d;' % (W, H, BW, BH, cols), '    // palettes']
    j += ['    static final int ' + ', '.join('%s = %d' % (n, i) for i, n in enumerate(PALETTES)) + ';', '    // pieces']
    for i in range(0, len(names), 10): j.append('    static final int ' + ', '.join('%s = %d' % (n, i + k) for k, n in enumerate(names[i:i + 10])) + ';')
    j += ['    /** x, y, width, height of every piece inside its palette block. */', '    static final short[] RECT = {']
    for i in range(0, len(names), 8): j.append('        ' + ' '.join('%d,%d,%d,%d,' % rects[n] for n in names[i:i + 8]))
    j += ['    };', '}', '']; open(JAVA, 'w').write('\n'.join(j))
    print('%d pieces, %d palettes, sheet %dx%d, %d KB' % (len(names), len(PALETTES), W, H, os.path.getsize(PNG) // 1024)); return rects


if __name__ == '__main__': build()
