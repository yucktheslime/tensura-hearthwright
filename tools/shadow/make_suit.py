"""The shadow suit: python3 tools/shadow/make_suit.py [view.png]. Writes the pictures and client/shadow/ShadowSuitModel.java from one list of boxes.

Black slime hardened to plates with thin gold rims and violet stones, over a long coat that is violet inside. The hood lies on the back."""
import math, pathlib, sys
import numpy as np
from PIL import Image
ROOT = pathlib.Path(__file__).resolve().parents[2]; RES = ROOT / 'src/main/resources/assets/tensura_hearthwright/textures/entity/shadow'
N, K = 128, 2
im = np.zeros((N * K, N * K, 4), np.uint8); glow = np.zeros((N * K, N * K, 4), np.uint8); glow[..., 3] = 255
rng = np.random.default_rng(9)
GOLD, GOLD2, VIO, HOT, INK = (150, 112, 56), (86, 62, 34), (112, 26, 190), (214, 130, 246), (13, 11, 18)
def sides(u, v, w, h, d): return {'up': (u + d, v, w, d), 'down': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}
def fill(a, base=(30, 26, 40), light=20):
    x, y, w, h = (int(q * K) for q in a)
    for j in range(h):
        for i in range(w):
            s = light * (1 - j / max(1, h - 1)) - 9 + rng.normal(0, 1.3) + (13 if (i + j // 3) % 9 == 2 and j < h * .7 else 0) - (8 if i in (0, w - 1) or j == h - 1 else 0)
            im[y + j, x + i] = [*(max(0, min(255, int(c + s))) for c in base), 255]
def dots(a, pts, c, shine=False):
    x, y, w, h = (int(q * K) for q in a)
    for i, j in pts:
        i, j = int(i), int(j)
        if 0 <= i < w and 0 <= j < h: im[y + j, x + i] = [*c, 255]; glow[y + j, x + i] = [*(c if shine else (0, 0, 0)), 255]
def rim(a, where='tblr'):
    w, h = int(a[2] * K), int(a[3] * K); p = []
    if 't' in where: p += [(i, 0) for i in range(w)]
    if 'b' in where: p += [(i, h - 1) for i in range(w)]
    if 'l' in where: p += [(0, j) for j in range(h)]
    if 'r' in where: p += [(w - 1, j) for j in range(h)]
    for q in p: dots(a, [q], GOLD if (q[0] + q[1]) % 5 else GOLD2)
def gem(a, cx, cy, r):
    for j in range(-r, r + 1):
        for i in range(-r, r + 1):
            if abs(i) + abs(j) <= r: dots(a, [(cx + i, cy + j)], GOLD if abs(i) + abs(j) == r and r > 1 else HOT if (i, j) == (0, 0) or (i == 0 and j == -1) else VIO, not (abs(i) + abs(j) == r and r > 1))
B = []  # part, name, box from, size, inflate, uv, pivot, rotation
def box(part, name, at, size, grow, uv, paint, pivot=(0, 0, 0), rot=(0, 0, 0), mirror=False):
    s = sides(*uv, *size)
    if paint: [fill(q) for q in s.values()]; paint(s)
    B.append((part, name, at, size, grow, uv, pivot, rot, mirror))
def body(s):
    f, b = s['front'], s['back']
    dots(f, [(7, j) for j in range(24)] + [(8, j) for j in range(24)], INK)
    for j in range(5, 22, 4): dots(f, [(6, j), (9, j)], GOLD)
    for k in range(6): dots(f, [(k, 11 + k // 2), (15 - k, 11 + k // 2), (k, 16 + k // 3), (15 - k, 16 + k // 3)], (58, 50, 76))
    for k in range(7): dots(b, [(7 - k, 2 + k), (8 + k, 2 + k)], GOLD); dots(b, [(7 - k, 4 + k), (8 + k, 4 + k)], VIO, True)
    dots(b, [(7 + (j // 3) % 2, j) for j in range(9, 20)], VIO, True); gem(b, 7, 7, 2)
def arm(s):
    for n in ('front', 'back', 'left', 'right'): dots(s[n], [(3, j) for j in range(8, 15)], (58, 50, 76)); dots(s[n], [(i, 14) for i in range(8)], GOLD2)
def leg(s):
    for n in ('front', 'back', 'left', 'right'): dots(s[n], [(2 + (j // 5) % 2, j) for j in range(2, 14)], (54, 46, 72))
def rims(where='tblr', g=None):
    def f(s):
        for n in ('front', 'back', 'left', 'right'): rim(s[n], where)
        if g: gem(s[g[0]], *g[1:])
    return f
def coat(s):
    for n in ('left', 'right'): fill(s[n], INK, 4)
    f = s['back']; rim(f, 'blr'); w, h = f[2] * K, f[3] * K  # outside
    for k in range(6): dots(f, [(w / 2 - 1 - k * .6, h - 4 - k), (w / 2 + k * .6, h - 4 - k)], VIO, True)
    dots(f, [(w // 2, j) for j in range(h - 15, h - 4)], VIO, True)
    fill(s['front'], (70, 22, 112), 30)  # lining
def front(s):
    for n in ('left', 'right'): fill(s[n], INK, 4)
    f = s['front']; rim(f, 'blr'); dots(f, [(2 + (j // 4) % 2, j) for j in range(8, f[3] * K - 3)], VIO, True); fill(s['back'], (70, 22, 112), 30)
box('body', 'shirt', (-4, 0, -2), (8, 12, 4), .32, (0, 0), body)
for p, x, m in (('right_arm', -3, False), ('left_arm', -1, True)): box(p, 'sleeve', (x, -2, -2), (4, 12, 4), .3, (24, 0), arm if not m else None, mirror=m)
for p, m in (('right_leg', False), ('left_leg', True)): box(p, 'trousers', (-2, 0, -2), (4, 12, 4), .28, (40, 0), leg if not m else None, mirror=m)
def collar(s):
    for n in ('front', 'back', 'left', 'right'): rim(s[n], 't')
    f = s['front']; x, y, w, h = (int(q * K) for q in f); im[y:y + h, x + 6:x + w - 6] = 0
    for n in ('up', 'down'): x, y, w, h = (int(q * K) for q in s[n]); im[y:y + h, x:x + w] = 0
box('body', 'collar', (-5, -2.6, -3), (10, 4, 6), 0, (56, 0), collar)
box('body', 'hood', (-4, -1.4, 0), (8, 5, 3), .1, (90, 0), rims('b'), (0, 0, 2.4), (.22, 0, 0))
box('body', 'chest', (-4, .6, -3.1), (8, 6, 1), .1, (58, 16), rims('b', ('front', 7, 5, 3)))
box('body', 'gem', (-1, 1.9, -3.8), (2, 3, 1), 0, (76, 16), lambda s: [dots(q, [(i, j)], VIO if n != 'front' or i in (0, 3) or j in (0, 5) else HOT if j < 3 else (160, 60, 220), True) for n, q in s.items() for i in range(4) for j in range(6)])
box('body', 'belt', (-4.5, 9.4, -2.5), (9, 2, 5), .15, (84, 16), rims('tb', ('front', 8, 1, 1)))
for p, k, m in (('right_arm', -1, False), ('left_arm', 1, True)):
    x = -4.3 if k < 0 else -1.7
    box(p, 'shoulder', (x, -3.4, -3), (6, 4, 6), .1, (0, 18), rims('b', ('right', 5, 4, 2)) if not m else None, rot=(0, 0, .16 * k), mirror=m)
    box(p, 'shoulder_low', (x + (.5 if k < 0 else .5), .4, -2.5), (5, 3, 5), .12, (26, 18), rims('') if not m else None, rot=(0, 0, .08 * k), mirror=m)
    box(p, 'gauntlet', (-3.5 if k < 0 else -1.5, 4.6, -2.5), (5, 4, 5), .08, (0, 30), rims('t', ('right', 4, 4, 2)) if not m else None, mirror=m)
for p, m in (('right_leg', False), ('left_leg', True)):
    box(p, 'knee', (-1.5, 3.4, -3), (3, 4, 1), .1, (22, 30), rims('b', ('front', 2, 3, 1)) if not m else None, mirror=m)
    box(p, 'boot', (-2.5, 8.2, -2.6), (5, 4, 5), 0, (32, 30), rims('t') if not m else None, mirror=m)
for i, (x, z, w, h, kind, uv, yaw) in enumerate(((-2.1, 2.6, 4, 14, coat, (54, 30), 0), (2.1, 2.6, 4, 14, None, (54, 30), 0), (-4.5, .8, 4, 13, coat, (66, 30), math.pi / 2), (4.5, .8, 4, 13, None, (66, 30), -math.pi / 2), (-3.6, -2.7, 3, 12, front, (78, 30), 0), (3.6, -2.7, 3, 12, None, (78, 30), 0))):
    if kind is None: s = None
    box('body', f'coat{i}', (-w / 2, 0, -.5), (w, h, 1), 0, uv, kind, (x, 10.6, z), (0, -yaw if i in (2, 3) else 0, 0), i % 2 == 1)
RES.mkdir(parents=True, exist_ok=True); Image.fromarray(im).save(RES / 'suit.png'); Image.fromarray(glow).save(RES / 'suit_glow.png')
f = lambda v: f'{round(v, 4)}f'
rows = []
for part, name, at, size, grow, uv, piv, rot, mir in B:
    rows.append(f'        root.getChild("{part}").addOrReplaceChild("{name}", CubeListBuilder.create(){".mirror()" if mir else ""}.texOffs({uv[0]}, {uv[1]}).addBox({", ".join(map(f, at))}, {size[0]}, {size[1]}, {size[2]}, new CubeDeformation({f(grow)})), PartPose.offsetAndRotation({", ".join(map(f, piv + rot))}));')
(ROOT / 'src/main/java/dev/yucktheslime/tensurahearthwright/client/shadow/ShadowSuitModel.java').write_text('''package dev.yucktheslime.tensurahearthwright.client.shadow;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** The boxes of the shadow suit. Written by tools/shadow/make_suit.py, change them there. */
final class ShadowSuitModel {
    private ShadowSuitModel() {}

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (String part : new String[] {"head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg"}) root.addOrReplaceChild(part, CubeListBuilder.create(), PartPose.ZERO);
''' + '\n'.join(rows) + f'''
        return LayerDefinition.create(mesh, {N}, {N});
    }}
}}
''')
print(len(B), 'boxes')
def rotm(x, y, z):
    X = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]]); Y = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]]); Z = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return Z @ Y @ X
def view(path):
    skin = np.full((N * K, N * K, 4), 255, np.uint8); skin[..., :3] = (196, 154, 120); hair = skin.copy(); hair[..., :3] = (58, 40, 32)
    piv = {'head': (0, 0, 0), 'body': (0, 0, 0), 'right_arm': (-5, 2, 0), 'left_arm': (5, 2, 0), 'right_leg': (-1.9, 12, 0), 'left_leg': (1.9, 12, 0)}; prot = {'right_arm': (.1, 0, .12), 'left_arm': (-.1, 0, -.12), 'right_leg': (-.12, 0, .02), 'left_leg': (.12, 0, -.02)}
    bones = [('head', 'h', (-4, -8, -4), (8, 8, 8), 0, (0, 0), (0, 0, 0), (0, 0, 0), False, skin), ('head', 'hair', (-4, -8, -4), (8, 4, 8), .4, (0, 0), (0, 0, 0), (0, 0, 0), False, hair)] + [b + (im,) for b in B]
    W, H, Z = 480, 760, 19; tiles = []
    for yaw in (25, -35, 180, 215):
        pic = np.full((H, W, 3), (44., 48, 58)); dep = np.full((H, W), 1e9); V = rotm(math.radians(-8), 0, 0) @ rotm(0, math.radians(yaw), 0)
        for part, name, at, size, g, uv, pv, rt, mir, tex in bones:
            if name.startswith('coat'): i = int(name[-1]); rt = (rt[0] + (.22 if i < 2 else -.1 if i > 3 else 0), rt[1], rt[2] + (.0 if i < 2 or i > 3 else .22 * (1 if i == 2 else -1)))
            x0, y0, z0 = (at[i] - g for i in range(3)); x1, y1, z1 = (at[i] + size[i] + g for i in range(3)); s = sides(*uv, *size); fr = 'front'
            if mir: x0, x1 = x1, x0
            Q = {'front': [(x0, y0, z0), (x0, y1, z0), (x1, y1, z0), (x1, y0, z0)], 'back': [(x1, y0, z1), (x1, y1, z1), (x0, y1, z1), (x0, y0, z1)], 'right': [(x0, y0, z1), (x0, y1, z1), (x0, y1, z0), (x0, y0, z0)], 'left': [(x1, y0, z0), (x1, y1, z0), (x1, y1, z1), (x1, y0, z1)], 'up': [(x0, y0, z1), (x0, y0, z0), (x1, y0, z0), (x1, y0, z1)], 'down': [(x0, y1, z1), (x0, y1, z0), (x1, y1, z0), (x1, y1, z1)]}
            for n, q in Q.items():
                P = [V @ (np.array(piv[part]) + rotm(*prot.get(part, (0, 0, 0))) @ (np.array(pv) + rotm(*rt) @ np.array(p, float)) - np.array((0, 8, 0))) for p in q]
                P = [(W / 2 + p[0] * Z, H / 2 + p[1] * Z - 30, p[2]) for p in P]; a = s[n]; U = [(a[0], a[1]), (a[0], a[1] + a[3]), (a[0] + a[2], a[1] + a[3]), (a[0] + a[2], a[1])]
                sh = {'up': 1.25, 'down': .5, 'front': 1.1, 'back': 1.1}.get(n, .85)
                for T in ((0, 1, 2), (0, 2, 3)):
                    A, C, D = (P[i] for i in T); ar = (C[0] - A[0]) * (D[1] - A[1]) - (D[0] - A[0]) * (C[1] - A[1])
                    if abs(ar) < 1e-6: continue
                    xa, xb, ya, yb = int(max(0, min(A[0], C[0], D[0]))), int(min(W - 1, max(A[0], C[0], D[0]) + 1)), int(max(0, min(A[1], C[1], D[1]))), int(min(H - 1, max(A[1], C[1], D[1]) + 1))
                    if xb < xa or yb < ya: continue
                    gy, gx = np.mgrid[ya:yb + 1, xa:xb + 1] + .5; wa = ((C[0] - gx) * (D[1] - gy) - (D[0] - gx) * (C[1] - gy)) / ar; wb = ((D[0] - gx) * (A[1] - gy) - (A[0] - gx) * (D[1] - gy)) / ar; wc = 1 - wa - wb
                    z = wa * A[2] + wb * C[2] + wc * D[2]; u = np.clip(((wa * U[T[0]][0] + wb * U[T[1]][0] + wc * U[T[2]][0]) * K).astype(int), 0, N * K - 1); v = np.clip(((wa * U[T[0]][1] + wb * U[T[1]][1] + wc * U[T[2]][1]) * K).astype(int), 0, N * K - 1)
                    ok = (wa >= 0) & (wb >= 0) & (wc >= 0) & (z < dep[ya:yb + 1, xa:xb + 1]) & (tex[v, u, 3] > 20); c = tex[v, u, :3] * sh
                    if tex is im: c = np.maximum(c, 0) + glow[v, u, :3] * .5
                    pic[ya:yb + 1, xa:xb + 1][ok] = c[ok]; dep[ya:yb + 1, xa:xb + 1][ok] = z[ok]
        tiles.append(pic.clip(0, 255).astype(np.uint8))
    Image.fromarray(np.concatenate(tiles, 1)).save(path)
if len(sys.argv) > 1: view(sys.argv[1])
