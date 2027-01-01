"""The sounds of the Earth items, made out of nothing with the tools of the Shadow Slime: python3 tools/hersummon/make_sounds.py. They start when the item is used."""
import json, pathlib, subprocess, sys
import numpy as np
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1] / 'shadow'))
from make_sounds import T, SR, noise, band, curve, glide, tone, hit, drive, norm, fade, mix, sweep, room, crunch, fall, roar, swish

rng = np.random.default_rng(21)
def bubbles(sec, n, lo, hi):
    r = np.random.default_rng(4); return mix(sec, *[(r.random() * (sec - .2), .2 + r.random(), tone(glide(.12, (0, f), (.12, f * 1.9))) * hit(.12, .01, .035)) for f in lo * (hi / lo) ** r.random(n)])
def laser():
    click = band(noise(.03), 2500, None) * hit(.03, .0005, .006); whine = tone(glide(.25, (0, 300), (.25, 1700)), shape='saw') * curve(.25, (0, 0), (.24, 1), (.25, 0))
    ray = drive(norm(tone(glide(.85, (0, 92), (.85, 70)), shape='saw') + .7 * tone(glide(.85, (0, 139), (.85, 104)), shape='saw') + .6 * band(noise(.85), 300, 7000) + .25 * tone(np.full(int(.85 * SR), 1180.), shape='saw')), 3) * (.85 + .15 * np.sin(2 * np.pi * 31 * T(.85))) * curve(.85, (0, 0), (.015, 1), (.7, .9), (.85, 0))
    boil = norm(bubbles(3.6, 190, 60, 300)) * curve(3.6, (0, 0), (.4, .7), (2., 1), (3.6, 0)); blasts = mix(3.3, *[(.083 * i, .8 if i != 3 else 1.3, fall(2.4, 125 - 6 * i, 26, .7)) for i in range(6)], (0, 1, roar(3.2, glide(3.2, (0, 3200), (1., 700), (3.2, 110)), (0, 0), (.04, 1), (1.4, .8), (3.2, 0))), (.1, .5, norm(crunch(2.8, [1400, 2200, 600, 80], 50, 3200, .06))))
    return mix(4.2, (0, .4, click), (0, .35, norm(whine)), (.10, .9, ray), (.12, .8, fall(1., 150, 34, .3)), (.3, .22, boil), (.95, 1.15, norm(drive(norm(blasts), 2.2))))
def spray():
    puff = band(noise(.42), 2200, 9000) * curve(.42, (0, 0), (.02, 1), (.3, .7), (.42, 0)); big = mix(2.9, (0, 1.2, fall(2.4, 120, 30, .8)), (0, .8, roar(2.9, glide(2.9, (0, 5200), (.5, 1500), (2.9, 200)), (0, 0), (.03, 1), (1., .6), (2.9, 0)))); return mix(3.5, (0, .30, norm(puff)), (.40, .55, norm(swish(.25, 1200, 8000, .3))), (.60, 1, norm(drive(norm(big), 1.7))))
def lighter():
    burn = band(noise(3.0), 60, 900) * (1 + .5 * np.interp(np.arange(int(3.0 * SR)), np.linspace(0, 3.0 * SR, 130), rng.standard_normal(130))) + .5 * band(noise(3.0), 900, 4200) * .5; snaps = crunch(3.0, [260, 220, 150, 60], 900, 7000, .010)
    return mix(3.3, (0, .35, norm(band(crunch(.12, [500], 2000, 8000, .004), 2000, None))), (.04, .6, norm(sweep(noise(.5), glide(.5, (0, 260), (.5, 900)), .7)) * curve(.5, (0, 0), (.2, 1), (.5, .3))), (.20, 1, norm(sweep(noise(.6), glide(.6, (0, 180), (.25, 1100), (.6, 200)), .6)) * curve(.6, (0, 0), (.22, 1), (.6, 0))), (.40, .8, fall(1.2, 105, 36, .3)), (.25, .75, norm(burn) * curve(3.0, (0, 0), (.2, 1), (1.2, .7), (3.0, 0))), (.3, .55, norm(snaps)))
def bandage():
    cloth = lambda sec, k: norm(band(noise(sec), 700, 5200) * (.6 + .4 * np.sign(np.sin(2 * np.pi * (34 + 5 * k) * T(sec))))) * curve(sec, (0, 0), (sec * .5, 1), (sec, 0)); pull = mix(.5, (0, 1, cloth(.16, 4)), (.10, 1.1, fall(.35, 170, 70, .05)), (.10, .5, band(noise(.05), 400, 3000) * hit(.05, .001, .012)))
    return norm(room(mix(1.6, (0, .6, swish(.26, 500, 3400, .4)), *[(.20 + .12 * i, .35 + .06 * i, cloth(.16, i)) for i in range(5)], (.84, 1, norm(pull))), .7, 3800, .15), .75)
def pharmacy():
    gather = mix(.95, (0, .5, norm(swish(.9, 300, 1600, .5))), *[(.08 * i, .30, mix(.1, (0, 1, band(noise(.05), 600, 3800) * hit(.05, .001, .010)), (0, .6, fall(.1, 420, 240, .02)))) for i in range(11)])
    up = mix(3.2, (0, 1.1, fall(1.8, 150, 40, .5)), (0, .8, norm(sweep(noise(3.), glide(3., (0, 260), (.6, 2200), (3., 420)), .9)) * curve(3., (0, 0), (.12, 1), (1.4, .6), (3., 0))), (0, .45, norm(tone(glide(3., (0, 65), (.5, 98), (3., 82))) + .5 * tone(glide(3., (0, 130), (.5, 196), (3., 164)))) * curve(3., (0, 0), (.3, 1), (1.6, .7), (3., 0))))
    return norm(room(mix(4.1, (0, .6, gather), (.9, 1, norm(up))), 1.4, 4200, .18, tail=False), .9)

if __name__ == '__main__':
    root = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/tensura_hearthwright'; out = root / 'sounds/her_summon'; out.mkdir(parents=True, exist_ok=True); book = json.loads((root / 'sounds.json').read_text())
    for name, far in (('laser', 160), ('spray', 128), ('lighter', 48), ('bandage', 24), ('pharmacy', 96)):
        x = fade(norm(globals()[name](), .93), .002, .05); subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '5', '-map_metadata', '-1', str(out / (name + '.ogg'))], input=x.astype(np.float32).tobytes(), check=True)
        book['her_summon.' + name] = {'sounds': [{'name': f'tensura_hearthwright:her_summon/{name}', 'attenuation_distance': far}]}; print(name, round(len(x) / SR, 2))
    (root / 'sounds.json').write_text(json.dumps(book, indent=2) + '\n')
