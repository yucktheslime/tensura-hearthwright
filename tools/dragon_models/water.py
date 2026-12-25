"""The Water True Dragon's own shape, added on top of the shared body: ear fins, a head fin and a whale fluke. Import before building."""
import gen0 as g, eggs, numpy as np
from gen0 import V, D, NECK, TAIL, TAILN, horn, nrm
import math
H = NECK[7]
LOOK = dict(scale=[(6, 40, 58), (12, 92, 112), (62, 172, 176)], belly=[(140, 186, 182), (236, 248, 238)], mem=[(8, 74, 104), (74, 206, 212)],
            horn=[(12, 84, 104), (150, 244, 232)], glow=(120, 255, 240), horns='fins', spike=1.2, bulk=.94, tail='fluke', vein=(190, 250, 240))
g.VAR['elemental_water'] = LOOK
if eggs.VAR is not g.VAR: eggs.VAR['elemental_water'] = LOOK
base = g.build
def build(name):
    m, P = base(name)
    if P['horns'] == 'fins':
        h = lambda x, y, z: H + V(x, y, z)
        for i, (a, L) in enumerate(((62, 40), (38, 54), (14, 60), (-10, 52), (-34, 36))):      # ear fans, spread like a hand
            d = V(.62, math.sin(D(a)) * 1.05, math.cos(D(a)) * .95)
            horn(m, 'horns', h(11, 7 - 2.2 * i, 5 - .6 * i), d, L, 7.4, 5, -16, V(0, 1, 0), flat=.26, tip=.05, pw=.5, sides=4, up=V(1, 0, 0))
        for i, L in enumerate((30, 38, 34, 26)):                                               # low fin along the skull
            horn(m, 'horns', h(0, 13.5 - .8 * i, -16 + 8 * i), V(0, .9, .75), L, 6.4, 4, -30, V(1, 0, 0), mirror=False, flat=.24, tip=.06, pw=.6, sides=4, up=V(1, 0, 0))
    if P['tail'] == 'fluke':
        tb = f'tail{TAILN}'; T = TAIL[-1]; td = nrm(TAIL[-1] - TAIL[-2])
        horn(m, tb, T - td * 4, td, 26, 6, 4, 0, mirror=False, flat=.5)
        for a, L in ((28, 44), (50, 62), (70, 58)):
            horn(m, tb, T - td * 3, td + V(math.tan(D(a)), 0, 0), L, 9, 6, 26, V(0, 1, 0), flat=.24, tip=.05, pw=.55, sides=4, up=V(0, 1, 0))
        for i in range(1, 4):                                                                  # small side fins before it
            horn(m, f'tail{TAILN - 1 - 2 * i}', TAIL[TAILN - 1 - 2 * i], V(1, 0, .8), 26 - 3 * i, 5, 4, 20, V(0, 1, 0), flat=.26, tip=.06, pw=.6, sides=4, up=V(0, 1, 0))
    return m, P
g.build = build
