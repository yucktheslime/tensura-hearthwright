"""Builds the Slime Blade as a real 3D model, its moving picture, and a view of it: python3 tools/shadow/make_blade.py [view.png]

Black blade with bevelled edges, a violet core that runs through it and beats, a guard of two curved horns, a wound grip and a gem at the end."""
import json, math, pathlib, sys
import numpy as np
from PIL import Image
OUT = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/tensura_hearthwright'
F = 8  # pictures of the animation
S = 32
# four materials, each a 16x16 field: black steel, edge, glowing core, grip
rng = np.random.default_rng(5)
sheet = np.zeros((S * F, S, 4), np.uint8)
for f in range(F):
    im = np.zeros((S, S, 3))
    g = rng.integers(0, 1) + np.random.default_rng(3).normal(0, 1, (16, 16))
    im[:16, :16] = np.array([26, 21, 38]) + g[..., None] * 2.2 + np.linspace(9, -7, 16)[None, :, None]
    im[:16, 16:] = np.array([74, 64, 100]) + g[..., None] * 3 + np.linspace(26, -14, 16)[None, :, None]
    for y in range(16):
        w = .5 + .5 * math.cos(2 * math.pi * (y / 16 + f / F))
        for x in range(16):
            c = 1 - abs(x - 7.5) / 8
            k = min(1, .30 + .7 * w ** 2 * c + .35 * c)
            im[16 + y, x] = np.array([104, 10, 226]) * (1 - k) + np.array([232, 128, 255]) * k
            wrap = (x + y) % 8 < 2
            im[16 + y, 16 + x] = [118, 40, 206] if wrap else np.array([24, 18, 32]) + g[y, x] * 2
    sheet[f * S:f * S + S, :, :3] = im.clip(0, 255); sheet[f * S:f * S + S, :, 3] = 255
BLACK, EDGE, CORE, GRIP = (0, 0), (8, 0), (0, 8), (8, 8)
els = []
def box(name, a, b, mat, rot=None, glow=False):
    u, v = mat; h = abs(b[1] - a[1]); faces = {}
    for n in ('north', 'south', 'east', 'west', 'up', 'down'):
        w = {'north': b[0] - a[0], 'south': b[0] - a[0], 'east': b[2] - a[2], 'west': b[2] - a[2]}.get(n, b[0] - a[0]); t = h if n[0] in 'nsew' else b[2] - a[2]
        w, t = max(.5, min(7.8, w * 1.6)), max(.5, min(7.8, t * (.5 if mat != GRIP else 1)))
        off = (a[1] * .7) % max(.01, 7.9 - t) if n[0] in 'nsew' else 0
        faces[n] = {'uv': [round(u + 4 - w / 2, 3), round(v + off + .05, 3), round(u + 4 + w / 2, 3), round(v + off + t, 3)], 'texture': '#0'}
    e = {'name': name, 'from': [round(q, 3) for q in a], 'to': [round(q, 3) for q in b], 'faces': faces}
    if rot: e['rotation'] = {'angle': rot[0], 'axis': rot[1], 'origin': rot[2]}
    if glow: e['neoforge_data'] = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}; e['shade'] = False
    els.append(e)
X = 8
def sym(name, x0, y0, x1, y1, z, mat, glow=False):
    box(name, (X - x1, y0, X - z), (X - x0, y1, X + z), mat, None, glow); box(name + '_r', (X + x0, y0, X - z), (X + x1, y1, X + z), mat, None, glow)
# blade, from the guard up; two bands per step: thick black body, thin bright edge
for y0, y1, body, edge in ((4, 8, 1.35, 1.85), (8, 14, 1.15, 1.6), (14, 20, 1.05, 1.5), (20, 25, 1.0, 1.4), (25, 28, .8, 1.15), (28, 30, .5, .8), (30, 31.6, .2, .42)):
    sym('body', .3 if y1 < 29 else 0, y0, body, y1, .42 if y1 < 29 else .3, BLACK)
    sym('edge', body, y0, edge, y1, .17, EDGE)
box('core', (X - .3, 3.2, X - .34), (X + .3, 28, X + .34), CORE, None, True)
box('core_low', (X - .75, 4, X - .46), (X + .75, 6.4, X + .46), CORE, (45, 'z', [X, 5.2, X]), True)
# barbs over the guard, as on the drawing
for s in (-1, 1):
    a = X + s * 1.9
    box('barb', (a - .35, 6.6, X - .2), (a + .35, 9.2, X + .2), BLACK, (22.5 * s, 'z', [a, 7, X]))
    box('barb_edge', (a - .25, 5, X - .3), (a + .4, 7, X + .3), EDGE, (-22.5 * s, 'z', [a, 6, X]))
    # horns of the guard: out, then bending towards the blade and to a point
    b = X + s * 2.4
    box('horn1', (min(b, b + s * -2.2), 2, X - .75), (max(b, b + s * -2.2), 3.9, X + .75), BLACK)
    c = X + s * 3.2
    box('horn2', (c - .75, 1.7, X - .6), (c + .75, 4.6, X + .6), BLACK, (-22.5 * s, 'z', [c, 3, X]))
    d = X + s * 4.35
    box('horn3', (d - .5, 3.3, X - .42), (d + .5, 6.4, X + .42), EDGE, (-22.5 * s, 'z', [d, 4.2, X]))
    box('horn4', (d + s * .62 - .26, 5.7, X - .26), (d + s * .62 + .26, 8, X + .26), EDGE, None)
    box('hook', (c - .4, -.2, X - .4), (c + .4, 2.2, X + .4), BLACK, (22.5 * s, 'z', [c, 2, X]))
    box('vein', (min(b, b + s * -1.7), 2.75, X - .8), (max(b, b + s * -1.7), 3.15, X + .8), CORE, None, True)
box('gem', (X - .95, 2, X - .95), (X + .95, 3.9, X + .95), CORE, (45, 'z', [X, 2.95, X]), True)
box('gem_seat', (X - 1.35, 1.6, X - .8), (X + 1.35, 4.3, X + .8), BLACK)
box('grip', (X - .55, -6, X - .55), (X + .55, 1.8, X + .55), GRIP)
for y in (-4.6, -2.4, -.2): box('band', (X - .68, y, X - .68), (X + .68, y + .35, X + .68), EDGE)
box('pommel', (X - .9, -7.9, X - .6), (X + .9, -6.1, X + .6), BLACK, (45, 'z', [X, -7, X]))
box('pommel_gem', (X - .45, -7.45, X - .75), (X + .45, -6.55, X + .75), CORE, (45, 'z', [X, -7, X]), True)
model = {'credit': 'Tensura Hearthwright, drawn by tools/shadow/make_blade.py', 'texture_size': [32, 32], 'gui_light': 'front',
         'textures': {'0': 'tensura_hearthwright:item/shadow_slime_blade_model', 'particle': 'tensura_hearthwright:item/shadow_slime_blade_model'}, 'elements': els,
         'display': {'thirdperson_righthand': {'rotation': [0, -90, 8], 'translation': [0, 9.2, -.6], 'scale': [.98, .98, .98]}, 'thirdperson_lefthand': {'rotation': [0, 90, -8], 'translation': [0, 9.2, -.6], 'scale': [.98, .98, .98]},
                     'firstperson_righthand': {'rotation': [0, -90, -28], 'translation': [1.13, 3.4, -1.8], 'scale': [.62, .62, .62]}, 'firstperson_lefthand': {'rotation': [0, 90, 28], 'translation': [1.13, 3.4, -1.8], 'scale': [.62, .62, .62]},
                     'ground': {'translation': [0, 2, 0], 'scale': [.45, .45, .45]}, 'gui': {'rotation': [0, 0, -45], 'translation': [-2.6, -2.6, 0], 'scale': [.56, .56, .56]}, 'fixed': {'rotation': [0, 180, -45], 'translation': [2.6, -2.6, 0], 'scale': [.56, .56, .56]}}}
(OUT / 'models/item/shadow_slime_blade.json').write_text(json.dumps(model, indent=1))
t = OUT / 'textures/item/shadow_slime_blade_model.png'; Image.fromarray(sheet).save(t)
t.with_suffix('.png.mcmeta').write_text('{"animation": {"frametime": 3, "interpolate": true}}\n')
print(len(els), 'parts')
def view(path):
    W, H = 620, 900; n = 4; tiles = []
    for yaw, f in ((0, 0), (35, 2), (70, 4), (20, 6)):
        im = np.full((H, W, 3), 40.); dep = np.full((H, W), -1e9); tex = sheet[f * S:f * S + S, :, :3].astype(float)
        cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)); tilt = math.radians(-14)
        for e in els:
            a, b = e['from'], e['to']; P = lambda x, y, z: (x, y, z)
            C = {'north': [(b[0], b[1], a[2]), (b[0], a[1], a[2]), (a[0], a[1], a[2]), (a[0], b[1], a[2])], 'south': [(a[0], b[1], b[2]), (a[0], a[1], b[2]), (b[0], a[1], b[2]), (b[0], b[1], b[2])], 'west': [(a[0], b[1], a[2]), (a[0], a[1], a[2]), (a[0], a[1], b[2]), (a[0], b[1], b[2])], 'east': [(b[0], b[1], b[2]), (b[0], a[1], b[2]), (b[0], a[1], a[2]), (b[0], b[1], a[2])], 'up': [(a[0], b[1], a[2]), (a[0], b[1], b[2]), (b[0], b[1], b[2]), (b[0], b[1], a[2])], 'down': [(a[0], a[1], b[2]), (a[0], a[1], a[2]), (b[0], a[1], a[2]), (b[0], a[1], b[2])]}
            for name, q in C.items():
                pts = []
                for x, y, z in q:
                    if 'rotation' in e:
                        o = e['rotation']['origin']; g = math.radians(e['rotation']['angle']); dx, dy = x - o[0], y - o[1]; x, y = o[0] + dx * math.cos(g) - dy * math.sin(g), o[1] + dx * math.sin(g) + dy * math.cos(g)
                    x, z = x - 8, z - 8; x, z = x * cy + z * sy, -x * sy + z * cy; y -= 12; y, z = y * math.cos(tilt) - z * math.sin(tilt), y * math.sin(tilt) + z * math.cos(tilt)
                    pts.append((W / 2 + x * 21, H / 2 - y * 21, z))
                uv = e['faces'][name]['uv']; U = [(uv[0], uv[1]), (uv[0], uv[3]), (uv[2], uv[3]), (uv[2], uv[1])]
                shade = 1 if e.get('neoforge_data') else {'north': .8, 'south': .95, 'up': 1.15, 'down': .5}.get(name, .65)
                for T in ((0, 1, 2), (0, 2, 3)):
                    A, B, D = (pts[i] for i in T); ar = (B[0] - A[0]) * (D[1] - A[1]) - (D[0] - A[0]) * (B[1] - A[1])
                    if abs(ar) < 1e-6: continue
                    x0, x1, y0, y1 = int(max(0, min(A[0], B[0], D[0]))), int(min(W - 1, max(A[0], B[0], D[0]) + 1)), int(max(0, min(A[1], B[1], D[1]))), int(min(H - 1, max(A[1], B[1], D[1]) + 1))
                    if x1 < x0 or y1 < y0: continue
                    gy, gx = np.mgrid[y0:y1 + 1, x0:x1 + 1] + .5
                    wa = ((B[0] - gx) * (D[1] - gy) - (D[0] - gx) * (B[1] - gy)) / ar; wb = ((D[0] - gx) * (A[1] - gy) - (A[0] - gx) * (D[1] - gy)) / ar; wc = 1 - wa - wb
                    z = wa * A[2] + wb * B[2] + wc * D[2]; ok = (wa >= 0) & (wb >= 0) & (wc >= 0) & (z > dep[y0:y1 + 1, x0:x1 + 1])
                    ui = np.clip(((wa * U[T[0]][0] + wb * U[T[1]][0] + wc * U[T[2]][0]) * 2).astype(int), 0, 31); vi = np.clip(((wa * U[T[0]][1] + wb * U[T[1]][1] + wc * U[T[2]][1]) * 2).astype(int), 0, 31)
                    im[y0:y1 + 1, x0:x1 + 1][ok] = (tex[vi, ui] * shade)[ok]; dep[y0:y1 + 1, x0:x1 + 1][ok] = z[ok]
        tiles.append(im.clip(0, 255).astype(np.uint8))
    Image.fromarray(np.concatenate(tiles, 1)).save(path)
if len(sys.argv) > 1: view(sys.argv[1])
