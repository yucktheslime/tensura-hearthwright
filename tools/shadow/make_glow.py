"""Draws glow.png, the soft light the Shadow Slime's effects are built from: white light on black.

    python3 tools/shadow/make_glow.py
"""
import pathlib
import numpy as np
from PIL import Image

OUT = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/tensura_hearthwright/textures/vfx/glow.png'
N = 512
a = np.zeros((N, N))
y, x = np.mgrid[0:128, 0:128] / 127.0 * 2 - 1
r = np.hypot(x, y)
edge = np.clip(1 - r * r, 0, 1) ** 2  # runs out to nothing long before the rim of its square
a[0:128, 0:128] = np.clip(np.exp(-(r / .10) ** 2) + .55 * np.exp(-(r / .30) ** 2) + .16 * np.exp(-(r / .55) ** 2), 0, 1) * edge      # dot
v = np.clip(np.exp(-(y / .10) ** 2) + .34 * np.exp(-(y / .34) ** 2), 0, 1) * np.clip((1 - abs(y)) / .2, 0, 1)
a[0:128, 128:256] = v                                                                                                              # line
a[0:128, 256:384] = v * np.clip(1 - np.abs(x), 0, 1) ** 1.3                                                                          # streak
q = np.maximum(abs(x), abs(y))
a[0:128, 384:512] = np.clip(np.exp(-((r - .45) / .07) ** 2) + np.exp(-(r / .14) ** 2) + .25 * np.exp(-((r - .45) / .22) ** 2), 0, 1) * edge   # node
a[128:256, 0:128] = 1                                                                                                              # full
a[128:256, 128:256] = np.clip(1 - r, 0, 1) ** .8 * edge                                                                            # shade
# plasma: thin bright threads on a faint cloud, repeats in both directions
rng = np.random.default_rng(11)
def noise(freq):
    g = rng.random((freq, freq))
    t = np.arange(256) / 256 * freq
    i = t.astype(int); f = t - i; f = f * f * (3 - 2 * f)
    A = g[np.ix_(i % freq, i % freq)]; B = g[np.ix_(i % freq, (i + 1) % freq)]; C = g[np.ix_((i + 1) % freq, i % freq)]; D = g[np.ix_((i + 1) % freq, (i + 1) % freq)]
    fx, fy = f[None, :], f[:, None]
    return (A * (1 - fx) + B * fx) * (1 - fy) + (C * (1 - fx) + D * fx) * fy
n1 = .55 * noise(4) + .3 * noise(8) + .15 * noise(16)
n2 = .55 * noise(5) + .3 * noise(10) + .15 * noise(20)
threads = np.exp(-((n1 - .5) / .022) ** 2) + .7 * np.exp(-((n2 - .5) / .016) ** 2)
a[256:512, 0:256] = np.clip(.75 * threads + .22 * n1, 0, 1)
# panel: a circuit board that repeats in both directions, for walls of light
from PIL import ImageDraw, ImageFilter
import random
dice = random.Random(5); G = 26; Z = 4; cell = 256 / G
used = set(); big = Image.new('L', (256 * Z * 3, 256 * Z * 3)); d = ImageDraw.Draw(big)
def at(i, j): return ((i + .5) * cell + 256) * Z, ((j + .5) * cell + 256) * Z
def each(draw):
    for ox in (-256, 0, 256):
        for oy in (-256, 0, 256): draw(ox * Z, oy * Z)
STEP = [(1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1)]
for _ in range(900):
    i, j = dice.randrange(G), dice.randrange(G)
    if (i, j) in used: continue
    way, turn, run = [(i, j)], dice.randrange(4) * 2, 0; own = {(i, j)}
    for _ in range(dice.randrange(4, 22)):
        if run >= 2 and dice.random() < .38: turn = (turn + dice.choice((-1, 1))) % 8; run = 0
        dx, dy = STEP[turn]; n = (way[-1][0] + dx, way[-1][1] + dy); w = (n[0] % G, n[1] % G)
        if w in used or w in own or dx and dy and ((way[-1][0] + dx) % G, way[-1][1] % G) in used and (way[-1][0] % G, (way[-1][1] + dy) % G) in used: break
        way.append(n); own.add(w); run += 1
    if len(way) < 4: continue
    used |= own; wide = 9 if dice.random() < .3 else 6
    def draw(ox, oy):
        q = [(at(a_, b_)[0] + ox, at(a_, b_)[1] + oy) for a_, b_ in way]
        d.line(q, fill=255, width=wide, joint='curve')
        for x_, y_ in (q[0], q[-1]): d.ellipse((x_ - 11, y_ - 11, x_ + 11, y_ + 11), outline=255, width=6)
    each(draw)
fine = np.asarray(big.crop((256 * Z, 256 * Z, 512 * Z, 512 * Z)).resize((256, 256), Image.BOX), float) / 255
soft = np.asarray(big.resize((768, 768), Image.BOX).filter(ImageFilter.GaussianBlur(3.2)).crop((256, 256, 512, 512)), float) / 255
a[256:512, 256:512] = np.clip(fine + .9 * soft + .035, 0, 1)
# strength in the color, not in the transparency: the game throws away everything that is nearly clear, which would give each glow a hard edge
im = np.full((N, N, 4), 255, np.uint8); im[..., :3] = (a[..., None] * 255).round()
OUT.parent.mkdir(parents=True, exist_ok=True); Image.fromarray(im).save(OUT); print(OUT.name)
