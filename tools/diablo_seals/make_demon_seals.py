"""The demonic sigils of Diablo's single spells, drawn from nothing: python3 tools/diablo_seals/make_demon_seals.py OUT [name ...]
One family: a double ring with a band of runes, horns that grow out of the ring, and one creature in the middle. Every spell has its own creature and colour."""
import math, pathlib, random, sys
import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter
S, C, R = 2048, 1024., 738.   # R: one unit, the inside of the rune band

class Ink:
    """x to the right, y up, 1 is the inner ring. Everything drawn with `both` appears on the left as well."""
    def __init__(s): s.m = Image.new('L', (S, S), 0); s.d = ImageDraw.Draw(s.m); s.two = False
    def _do(s, f):
        f(1)
        if s.two: f(-1)
    def xy(s, p, k=1): return (C + p[0] * k * R, C - p[1] * R)
    def fill(s, pts, v=90): s._do(lambda k: s.d.polygon([s.xy(p, k) for p in pts], fill=v))
    def line(s, pts, w=.014, w1=None, v=255):
        """An inked stroke that runs from one thickness to another."""
        w1 = w if w1 is None else w1; a = np.array(pts, float); seg = np.hypot(*np.diff(a, axis=0).T); t = np.concatenate([[0], np.cumsum(seg)]); n = max(2, int(t[-1] * R / 3)); u = np.linspace(0, t[-1], n); q = np.stack([np.interp(u, t, a[:, 0]), np.interp(u, t, a[:, 1])], 1); r = np.linspace(w, w1, n) * R * .66
        def f(k):
            for (x, y), h in zip(q, r): X, Y = s.xy((x, y), k); h = max(h, .8); s.d.ellipse([X - h, Y - h, X + h, Y + h], fill=v)
        s._do(f)
    def shape(s, pts, w=.014, v=80): s.fill(pts, v); s.line(list(pts) + [pts[0]], w)
    def hole(s, pts, w=.012): s.fill(pts, 0); s.line(list(pts) + [pts[0]], w)
    def ring(s, r, w, x=0, y=0, v=255): h = w * R * .66; X, Y = s.xy((x, y)); s.d.ellipse([X - r * R - h, Y - r * R - h, X + r * R + h, Y + r * R + h], outline=v, width=max(1, int(w * R * 1.32)))
    def disk(s, r, x=0, y=0, v=255): s._do(lambda k: s.d.ellipse([*(c - r * R for c in s.xy((x, y), k)), *(c + r * R for c in s.xy((x, y), k))], fill=v))
def P(r, a): return (r * math.cos(a), r * math.sin(a))
def curve(*c, n=40):
    """Through the control points of a Bezier curve of any degree."""
    t = np.linspace(0, 1, n)[:, None]; p = [np.array([q], float).repeat(n, 0) for q in c]
    while len(p) > 1: p = [(1 - t) * a + t * b for a, b in zip(p, p[1:])]
    return [tuple(q) for q in p[0]]
def horn(a, bend, tip, wide, n=40):
    """Filled, from two feet on a ring to one point."""
    (x0, y0), (x1, y1) = a; mx, my = (x0 + x1) / 2, (y0 + y1) / 2; return curve((x0, y0), (bend[0] + (x0 - mx) * wide, bend[1] + (y0 - my) * wide), tip, n=n) + curve((x1, y1), (bend[0] + (x1 - mx) * wide, bend[1] + (y1 - my) * wide), tip, n=n)[::-1]

def rune(i, r, a, size, g):
    ca, sa = math.cos(a), math.sin(a); q = lambda u, v: ((r + v * size) * ca - u * size * sa, (r + v * size) * sa + u * size * ca)
    i.line([q(0, -.5), q(0, .5)], .0085)
    for _ in range(g.choice([1, 2, 2])): v, k = g.uniform(-.42, .42), g.choice([-1, 1]); i.line([q(0, v), q(k * .34, v + g.uniform(-.32, .32))], .0085)
    if g.random() < .25: i.line([q(-.28, .5), q(.28, .5)], .0085)
def frame(i, seed, spikes=8, big=4, turn=0.):
    """What makes them one family."""
    g = random.Random(seed); i.two = False; i.ring(1.0, .016); i.ring(.965, .006); i.ring(1.115, .008); i.ring(1.145, .020)
    for k in range(44): rune(i, 1.04, k * math.tau / 44 + .03, .088, g)
    for k in range(big): # the horns of the ring, two and two bent toward each other
        m = math.pi / 2 + turn + k * math.tau / big
        for q in (-1, 1): a = m + q * .155; tip = P(1.362, m + q * .060); i.shape(horn((P(1.14, a - .050), P(1.14, a + .050)), P(1.27, a + q * .050), tip, .55), .008, 130)
        i.fill([P(1.15, m - .05), P(1.235, m), P(1.15, m + .05)], 255)
    for k in range(spikes * big):
        a = math.pi / 2 + turn + (k + .5) * math.tau / (spikes * big); near = abs((a - turn - math.pi / 2 + math.pi / big) % (math.tau / big) - math.pi / big)
        if near > .26: i.fill([P(1.145, a - .022), P(1.145 + (.085 if k % 2 else .05), a), P(1.145, a + .022)], 255)
def eye(i, x, y, w, h, slit=True, v=70):
    """An almond eye with a slit; on both sides if `two` is on."""
    top, low = curve((x - w, y), (x - w * .2, y + h * 2.0), (x + w, y)), curve((x + w, y), (x + w * .2, y - h * 1.5), (x - w, y)); i.fill(top + low, v); i.line(top, .020); i.line(low, .013); i.disk(h * .80, x, y, 150)
    if slit: i.fill(curve((x, y + h * .84), (x - h * .30, y), (x, y - h * .84)) + curve((x, y - h * .84), (x + h * .30, y), (x, y + h * .84)), 0)
    i.disk(h * .12, x + h * .3, y + h * .34)
def skull(i, s=1., y=0., jaw=True, v=95):
    """A skull from the front: hard brows, no kindness."""
    q = lambda *p: [(a * s, b * s + y) for a, b in p]; i.two = True
    i.fill(curve(*q((0, .46), (.34, .47), (.38, .16), (.33, .02))) + curve(*q((.33, .02), (.30, -.10), (.20, -.10), (.19, -.20))) + q((.15, -.27), (0, -.27)), v)
    i.line(curve(*q((0, .46), (.34, .47), (.38, .16), (.33, .02))) + curve(*q((.33, .02), (.30, -.10), (.20, -.10), (.19, -.20))) + q((.15, -.27)), .016 * max(.7, s))
    i.hole(q((.055, .035), (.10, -.045), (.20, -.035), (.275, .065), (.255, .155), (.16, .115)), .013 * max(.7, s)); i.disk(.022 * s, .165 * s, .04 * s + y)
    i.line(q((.035, .10), (.16, .165), (.30, .235)), .022 * s, .006 * s); i.hole(q((.008, -.055), (.050, -.135), (.022, -.145), (.008, -.115)), .007)
    for k in range(4): x = .020 + .042 * k; i.hole(q((x, -.205), (x + .034, -.205), (x + .017, -.30 - .03 * (k == 1 or k == 3))), .006)
    if jaw: i.shape(q((.215, -.16), (.20, -.33), (.12, -.47), (0, -.50), (0, -.43), (.09, -.40), (.145, -.31), (.165, -.20)), .012 * max(.7, s), v); [i.fill(q((.022 + .044 * k, -.405 + .035 * k), (.050 + .040 * k, -.39 + .045 * k), (.032 + .042 * k, -.315 + .02 * k)), 255) for k in range(3)]
    i.two = False
def wing(i, s=1., x=.10, y=.10, fingers=4, v=80, lift=1.):
    """A torn bat wing to the right, mirrored by `two`."""
    root, wrist = (x, y), (x + .34 * s, y + .46 * s * lift); tips = [(x + .80 * s * math.cos(a), y + .05 * s + .74 * s * math.sin(a) * lift) for a in np.linspace(.62, -.80, fingers)]; i.two = True; edge = [root] + curve(root, (x + .06 * s, y + .40 * s * lift), wrist, n=20) + [tips[0]]
    for a, b in zip(tips, tips[1:] + [(x, y - .42 * s)]): m = ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2); edge += curve(a, (m[0] * .70 + root[0] * .30, m[1] * .70 + root[1] * .30), b, n=18)
    i.fill(edge, v); i.line(edge + [root], .012); i.line(curve(root, (x + .06 * s, y + .40 * s * lift), wrist), .030 * s, .024 * s); i.line(curve(wrist, (wrist[0] + .05 * s, wrist[1] + .11 * s), (wrist[0] - .02 * s, wrist[1] + .19 * s)), .026 * s, .004)
    for t in tips: i.line(curve(wrist, ((wrist[0] + t[0]) / 2 + .07 * s, (wrist[1] + t[1]) / 2 + .05 * s), t), .020 * s, .007)
    i.two = False
def blade(i, x, top, low, w, v=130): i.shape([(x, top), (x + w, top - w * 1.8), (x + w * .55, low + w * 3), (x, low), (x - w * .55, low + w * 3), (x - w, top - w * 1.8)], .012, v); i.line([(x, top - w), (x, low + w)], .010)
def star(i, n, r, step, w=.014, turn=0.):
    p = [P(r, math.pi / 2 + turn + k * math.tau / n) for k in range(n)]
    for k in range(n): i.line([p[k], p[(k + step) % n]], w)

# ---- one creature for every spell ----
def dark_arc_seek(i):
    """The eye that finds you, inside three sickles."""
    frame(i, 11, big=3)
    for k in range(3):
        a = math.pi / 2 + k * math.tau / 3; o = curve(P(.93, a), P(1.00, a - .62), P(.90, a - 1.25), P(.52, a - 1.72)); q = curve(P(.52, a - 1.72), P(.76, a - 1.15), P(.80, a - .55), P(.93, a)); i.shape(o + q, .013, 110); i.line(curve(P(.60, a - .25), P(.70, a - .70), P(.62, a - 1.2)), .010, .004)
    i.ring(.53, .010); i.ring(.495, .005); eye(i, 0, 0, .44, .155); i.two = True
    for k, h in ((.10, .30), (.22, .24), (.32, .16)): i.line(curve((k, .17 - k * .18), (k * 1.25, h), (k * 1.05, h + .10)), .020, .004); i.line(curve((k, -.13 + k * .14), (k * 1.2, -h * .8), (k * 1.02, -h - .05)), .016, .004)
    i.two = False
def black_hole_arrow(i):
    """A goat with an arrow for a beard, in a star of seven."""
    frame(i, 22, spikes=6, big=7, turn=math.pi / 7); star(i, 7, .955, 3, .013, math.pi); star(i, 7, .60, 1, .007, math.pi); i.fill([(-.30, .30), (.30, .30), (.20, -.55), (-.20, -.55)], 0); i.two = True
    i.shape(curve((.085, .20), (.16, .44), (.52, .48), (.52, .76)) + curve((.52, .76), (.68, .34), (.34, .16), (.17, .10)), .014, 120)
    for k in range(6): t = .18 + .12 * k; a, b = curve((.085, .20), (.16, .44), (.52, .48), (.52, .76))[int(t * 39)], curve((.17, .10), (.34, .16), (.68, .34), (.52, .76))[int(t * 39)]; i.line([a, b], .008)
    i.shape(curve((.17, .06), (.36, .10), (.58, -.04)) + curve((.58, -.04), (.36, -.10), (.16, -.05)), .012, 100); i.line([(.22, .01), (.44, -.02)], .010, .004)
    face = [(0, .24), (.10, .20), (.18, .07), (.15, -.14), (.10, -.38), (.085, -.52), (.035, -.60), (0, -.61)]; i.fill(face, 100); i.line(face, .016); i.hole([(.045, -.005), (.085, -.055), (.145, -.02), (.155, .055), (.11, .045)], .011); i.disk(.016, .105, 0); i.line([(.02, .05), (.085, .095), (.165, .135)], .020, .006); i.hole([(.018, -.44), (.055, -.47), (.03, -.505)], .008); i.line([(0, -.54), (.05, -.555)], .008)
    i.shape([(0, -.95), (.13, -.74), (.045, -.77), (.045, -.64), (0, -.60)], .010, 200); i.two = False; i.fill([(0, .15), (.03, .10), (0, .05), (-.03, .10)], 255)
def black_well(i):
    """A throat. Teeth around teeth around nothing."""
    frame(i, 33, spikes=5, big=6)
    for n, r0, r1, w, v in ((18, .955, .60, .13, 110), (14, .66, .385, .15, 140), (10, .41, .22, .18, 200)):
        for k in range(n): a = k * math.tau / n + r0; tip = P(r1, a + .16); i.shape(horn((P(r0, a - w), P(r0, a + w)), P((r0 + r1) / 2, a + .02), tip, .6), .010, v)
        i.ring(r0, .012)
    i.disk(.205, v=0); i.ring(.205, .012); i.fill(curve((0, .17), (-.055, 0), (0, -.17)) + curve((0, -.17), (.055, 0), (0, .17)), 255)
def darkness_lance(i):
    """A spear through the skull, and the wings it came on."""
    frame(i, 44); wing(i, 1.0, .12, .06); i.two = False; blade(i, 0, .95, -.95, .075); i.two = True; i.shape(curve((.05, .60), (.20, .62), (.30, .84)) + curve((.30, .84), (.26, .54), (.06, .49)), .011, 140); i.two = False; i.disk(.37, 0, .08, 0); i.disk(.24, 0, -.28, 0); skull(i, .92, -.02); i.two = True; i.shape(horn(((.12, .37), (.25, .28)), (.44, .48), (.34, .74), .7), .013, 130); i.two = False
def shining_lance(i):
    """An angel that fell: six wings, one eye, a broken halo."""
    frame(i, 55); i.two = True
    for a0, l, w in ((1.02, .88, .20), (.18, .93, .23), (-.72, .86, .20)):
        for k in range(6): a = a0 - .085 * k * 1.25 + .2; ll = l * (1 - .085 * k); tip = P(ll, a); i.shape(curve(P(.24, a0 + .05), P(ll * .62, a + .17), tip) + curve(tip, P(ll * .60, a - .02), P(.24, a0 - .07)), .008, 70 + 12 * k)
    i.two = False; i.ring(.285, .016); i.disk(.27, v=0); eye(i, 0, 0, .25, .10)
    for k in range(24): a = k * math.tau / 24; i.line([P(.305, a), P(.37 if k % 2 else .345, a)], .010, .004)
    blade(i, 0, -.30, -.95, .060); i.two = True; i.shape(curve((.06, .29), (.09, .50), (.27, .56)) + curve((.27, .56), (.20, .42), (.15, .25)), .012, 160); i.line(curve((.05, .70), (.20, .69), (.27, .78)), .018, .006); i.two = False; i.fill([(0, .95), (.045, .80), (0, .62), (-.045, .80)], 220)
def flare_burst(i):
    """A mask of fire, and it laughs."""
    frame(i, 66, spikes=7); g = random.Random(4)
    for k in range(22): a = k * math.tau / 22; l = .93 if k % 2 else .78; s = (1 if k % 4 < 2 else -1) * .11; i.shape(curve(P(.50, a - .15), P(.72, a - .12 + s), P(l, a + s)) + curve(P(l, a + s), P(.70, a + .10 + s * .3), P(.50, a + .15)), .010, 90)
    i.disk(.54, v=0); i.ring(.54, .012); i.two = True
    f = curve((0, .42), (.26, .50), (.44, .22), (.36, -.06)) + curve((.36, -.06), (.33, -.34), (.16, -.46), (0, -.50)); i.fill(f, 85); i.line(f, .018); i.hole(curve((.065, .02), (.18, .03), (.33, .20)) + curve((.33, .20), (.30, -.01), (.16, -.07)), .014); i.disk(.024, .20, .045); i.line(curve((.03, .12), (.18, .13), (.37, .33)), .030, .006); i.line(curve((.02, .22), (.08, .30), (.03, .38)), .014, .005); i.line([(.02, -.04), (.055, -.13), (.015, -.16)], .012, .008)
    i.hole(curve((0, -.24), (.16, -.25), (.30, -.10)) + curve((.30, -.10), (.24, -.36), (0, -.41)), .014); [i.fill([(.005 + .058 * k, -.24 + .012 * k * k * .7), (.055 + .056 * k, -.235 + .014 * k * k * .7), (.03 + .056 * k, -.325 + .022 * k)], 255) for k in range(4)]; [i.fill([(.012 + .058 * k, -.405 + .020 * k), (.062 + .05 * k, -.395 + .026 * k), (.036 + .054 * k, -.335 + .022 * k)], 255) for k in range(3)]
    i.shape(horn(((.17, .40), (.32, .30)), (.50, .46), (.42, .74), .7), .013, 140); i.two = False
def flight_magic(i):
    """Only wings and an eye."""
    frame(i, 77, big=2); wing(i, 1.12, .13, .02, 5, lift=1.0); i.disk(.24, 0, 0, 0); i.ring(.24, .016); eye(i, 0, 0, .205, .085); i.two = True; i.shape(horn(((.06, .23), (.17, .17)), (.30, .32), (.20, .52), .7), .012, 140); i.line(curve((.05, -.24), (.20, -.44), (.03, -.62), (.0, -.90)), .020, .006); i.two = False; i.fill([(0, -.95), (.07, -.80), (0, -.84), (-.07, -.80)], 255)
def naraku(i):
    """The gate at the bottom of everything. It is a mouth."""
    frame(i, 88, spikes=6); i.two = True; arch = [(.62, -.72)] + curve((.62, -.72), (.62, .30), (.50, .62), (0, .93)); inner = [(.47, -.72)] + curve((.47, -.72), (.47, .22), (.38, .46), (0, .70)); i.fill(arch + inner[::-1], 95); i.line(arch, .016); i.line(inner, .012); i.line([(0, -.72), (.66, -.72), (.66, -.80), (0, -.80)], .014)
    for k in range(6): t = int(4 + k * 6); a, b = arch[1:][t], inner[1:][t]; i.line([a, b], .010)
    for k in range(3): x = .11 + .135 * k; i.line([(x, -.72), (x, .05 - .10 * k)], .020, .014); i.fill([(x - .03, .05 - .10 * k), (x, .17 - .10 * k), (x + .03, .05 - .10 * k)], 255); i.fill([(x - .045, .0 + .30), (x + .045, .30 - .02 * k), (x, .14 - .06 * k)], 0)
    i.two = False; i.fill([(-.30, .58), (.30, .58), (.24, -.14), (-.24, -.14)], 0); skull(i, .72, .22, False); i.two = True; i.shape(horn(((.10, .53), (.22, .46)), (.30, .70), (.06, .84), .6), .011, 130); i.shape(horn(((.62, .10), (.62, -.10)), (.84, .08), (.88, .36), .6), .012, 120); i.shape(horn(((.62, -.38), (.62, -.56)), (.80, -.42), (.86, -.20), .6), .011, 100); i.two = False; i.line([(0, -.72), (0, -.20)], .020, .014)
def infinity_detonation(i):
    """Two snakes that eat each other, for ever."""
    frame(i, 99, spikes=5, big=6); i.ring(.90, .006); g = np.linspace(0, math.tau, 300); body = [(.74 * math.sin(a), .60 * math.sin(a) * math.cos(a) * 1.25) for a in g]
    for q0, q1, v in ((0, 1, 1),): i.line(body, .150, .150, 255); i.line(body, .122, .122, 60)
    for k in range(0, 300, 7): x, y = body[k]; dx, dy = body[(k + 1) % 299][0] - x, body[(k + 1) % 299][1] - y; l = math.hypot(dx, dy) + 1e-9; nx, ny = -dy / l, dx / l; i.line([(x + nx * .058, y + ny * .058), (x + dx / l * .035, y + dy / l * .035), (x - nx * .058, y - ny * .058)], .008)
    for s in (1, -1): # the heads, where they cross
        f = lambda *p: [(x * s, y * s) for x, y in p]; h = f((.02, .10), (.16, .21), (.34, .22), (.45, .13), (.36, .07), (.44, .0), (.30, -.01), (.16, .01), (.04, -.02)); i.shape(h, .014, 150); i.disk(.024, .25 * s, .145 * s, 0); i.disk(.011, .255 * s, .148 * s); i.fill(f((.38, .09), (.40, .015), (.355, .07)), 255); i.fill(f((.33, .075), (.34, .01), (.30, .06)), 255); i.line(f((.12, .19), (.05, .30), (.12, .36)), .024, .004)
    i.two = True
    for a, l in ((1.57, .88), (1.15, .84), (.80, .86), (-.80, .86), (-1.15, .84), (-1.57, .88)): i.fill([P(.50 if abs(a) > 1 else .66, a - .07), P(l, a), P(.50 if abs(a) > 1 else .66, a + .07)], 130)
    i.two = False
def absolute_zero(i):
    """Something that has been in the ice for a long time."""
    frame(i, 111, spikes=5, big=6)
    for k in range(6):
        a = math.pi / 2 + k * math.tau / 6; i.line([P(.40, a), P(.95, a)], .018, .010)
        for r, l in ((.60, .15), (.72, .17), (.84, .12)): [i.line([P(r, a), (P(r, a)[0] + l * math.cos(a + q), P(r, a)[1] + l * math.sin(a + q))], .013, .005) for q in (-.85, .85)]
        b = a + math.pi / 6; i.shape([P(.50, b - .16), P(.90, b), P(.50, b + .16), P(.44, b)], .011, 90); i.line([P(.50, b), P(.86, b)], .007)
    i.disk(.50, v=0); star(i, 6, .505, 1, .016); star(i, 6, .505, 2, .006); skull(i, .74, .0); i.two = True; i.shape([(.13, .31), (.20, .52), (.24, .62), (.25, .40), (.23, .24)], .012, 150); i.shape([(.23, .24), (.36, .36), (.40, .46), (.37, .26), (.27, .14)], .011, 120); i.two = False
def lightning_bullet(i):
    """Two horns, and what jumps between them."""
    frame(i, 122, big=2); i.two = True; i.shape(curve((.10, -.52), (.62, -.52), (.94, .10), (.50, .86)) + curve((.50, .86), (.66, .16), (.42, -.16), (.14, -.20)), .015, 110)
    for k in range(6): t = int(5 + k * 5.4); i.line([curve((.10, -.52), (.62, -.52), (.94, .10), (.50, .86))[t], curve((.14, -.20), (.42, -.16), (.66, .16), (.50, .86))[t]], .009)
    i.line([(.47, .80), (.30, .70), (.36, .56), (.14, .52), (.20, .38), (.0, .40)], .020, .012); i.line([(.44, .44), (.28, .36), (.30, .24), (.12, .20)], .014, .006); i.two = False; i.shape([(.06, .34), (-.20, -.10), (-.03, -.06), (-.12, -.50), (.20, .02), (.03, -.02), (.17, .34)], .014, 200); i.two = True; i.line(curve((.10, -.56), (.20, -.72), (.06, -.92)), .024, .004); i.disk(.03, .34, -.60); i.two = False
def aero_shredder(i):
    """Three claws in one wind."""
    frame(i, 133, big=3)
    for k in range(3):
        a = math.pi / 2 + k * math.tau / 3
        for j, (r, v) in enumerate(((.95, 120), (.80, 95), (.66, 75))): b = a - j * .26; i.shape(curve(P(.20, b + .7), P(r * .62, b + .62), P(r, b + .30), P(r * .985, b - .42)) + curve(P(r * .985, b - .42), P(r * .80, b + .22), P(r * .52, b + .30), P(.20, b + .25)), .011, v)
    i.disk(.27, v=0); i.ring(.27, .014); eye(i, 0, 0, .23, .09)
def magic_mine(i):
    """A trap that is already open."""
    frame(i, 144); i.ring(.90, .010)
    for q in (1, -1):
        for k in range(9): a = q * math.pi / 2 + (k - 4) * .30; i.shape([P(.90, a - .125), P(.55 if k % 2 else .48, a), P(.90, a + .125)], .011, 120)
    i.two = True; i.shape([(.90, .07), (.70, .10), (.70, -.10), (.90, -.07)], .012, 140); i.disk(.03, .80, 0, 0); i.two = False; i.ring(.40, .014); i.disk(.385, v=0); star(i, 3, .385, 1, .014, math.pi); eye(i, 0, .02, .21, .085)
def dark_bullet(i):
    """One claw mark."""
    frame(i, 155, spikes=6); star(i, 3, .955, 1, .012, math.pi); star(i, 3, .80, 1, .006, math.pi); i.two = False
    for k, (x, l) in enumerate(((-.42, .62), (-.14, .84), (.14, .88), (.42, .66))): i.shape(curve((x + .22, l), (x + .05, .10), (x - .16, -l)) + curve((x - .16, -l), (x - .10, .05), (x + .10, l * .82)), .013, 150)

SEALS = {'dark_arc_seek_demon': (dark_arc_seek, 0xFFC9D0, 0xFF2448), 'black_hole_arrow_demon': (black_hole_arrow, 0xFFD6FA, 0xE32CD0), 'black_well_demon': (black_well, 0xE6D2FF, 0x9038FF), 'darkness_lance_demon': (darkness_lance, 0xFFC8E4, 0xF0208C), 'shining_lance_demon': (shining_lance, 0xFFF6CE, 0xF2B21E), 'flare_burst_demon': (flare_burst, 0xFFE6B8, 0xFF6A10), 'flight_magic_demon': (flight_magic, 0xD6E8FF, 0x3C86F0), 'naraku_demon': (naraku, 0xD2FFE0, 0x1EC870), 'infinity_detonation_demon': (infinity_detonation, 0xFFD2C6, 0xFF3A24), 'absolute_zero_demon': (absolute_zero, 0xEEFCFF, 0x3CC6F0), 'lightning_bullet_demon': (lightning_bullet, 0xFFE2FC, 0xC84CF4), 'aero_shredder_demon': (aero_shredder, 0xF4FFD4, 0x96D42A), 'magic_mine_demon': (magic_mine, 0xF2F8FF, 0x86A8F0), 'dark_bullet_demon': (dark_bullet, 0xFFC6D2, 0xC01848)}
def paint(name, out, ring, size=1024):
    """Two pictures: the ring, which turns in the game, and the creature, which does not."""
    f, core, glow = SEALS[name]; i = Ink(); f(i); m = i.m; yy, xx = np.mgrid[0:S, 0:S]; far = np.hypot(xx - C, yy - C) / R; m = Image.fromarray((np.asarray(m) * ((far > .982) == ring)).astype(np.uint8)); rgb = lambda c: (c >> 16 & 255, c >> 8 & 255, c & 255); a = np.asarray(m, float) / 255; blur = lambda r: np.asarray(m.filter(ImageFilter.GaussianBlur(r)), float) / 255
    near, wide = np.clip(blur(10) * 2.1, 0, 1), np.clip(blur(36) * 2.2, 0, 1); edge = np.clip((1016 - np.hypot(xx - C, yy - C)) / 26, 0, 1); hot = np.clip((a - .62) / .38, 0, 1)[..., None]
    col = np.array(rgb(glow), float) * (1 - hot) + np.array(rgb(core), float) * hot; alpha = np.clip(np.maximum(a * (a < .99) * 1.0 + (a >= .99), np.maximum(near * .72, wide * .42)), 0, 1) * edge
    im = np.dstack([np.clip(col, 0, 255), alpha * 255]).astype(np.uint8); p = im.astype(float); p[..., :3] *= alpha[..., None]; q = np.dstack([np.asarray(Image.fromarray(p[..., c].astype(np.float32)).resize((size, size), Image.LANCZOS)) for c in range(4)]); al = np.clip(q[..., 3:], 1e-3, 255) / 255; o = np.dstack([np.clip(q[..., :3] / al, 0, 255), np.clip(q[..., 3], 0, 255)]).astype(np.uint8); o[..., :3] = np.where(o[..., 3:] < 90, np.array(rgb(glow), np.uint8), np.minimum(255, (o[..., :3].astype(int) + 8) // 16 * 16)); o[..., 3] = np.where(o[..., 3] < 3, 0, np.minimum(255, (o[..., 3].astype(int) + 2) // 4 * 4)); o[o[..., 3] == 0] = 0; Image.fromarray(o, 'RGBA').save(pathlib.Path(out) / (name + ('_ring' if ring else '') + '.png'), optimize=True)
if __name__ == '__main__':
    for n in sys.argv[2:] or SEALS: paint(n, sys.argv[1], True); paint(n, sys.argv[1], False); print(n, flush=True)
