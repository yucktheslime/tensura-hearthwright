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
# strength in the color, not in the transparency: the game throws away everything that is nearly clear, which would give each glow a hard edge
im = np.full((N, N, 4), 255, np.uint8); im[..., :3] = (a[..., None] * 255).round()
OUT.parent.mkdir(parents=True, exist_ok=True); Image.fromarray(im).save(OUT); print(OUT.name)
