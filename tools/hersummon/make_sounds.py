"""The sounds of the Earth items, made out of nothing with the tools of the Shadow Slime: python3 tools/hersummon/make_sounds.py. They start when the item is used."""
import json, pathlib, subprocess, sys
import numpy as np
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1] / 'shadow'))
from make_sounds import T, SR, noise, band, curve, glide, tone, hit, drive, norm, fade, mix, sweep, room, metal, crunch, choir, fall, roar, swish, shing

def bubbles(sec, n, lo, hi):
    r = np.random.default_rng(4); return mix(sec, *[(r.random() * (sec - .2), .2 + r.random(), tone(glide(.12, (0, f), (.12, f * 1.9))) * hit(.12, .01, .035)) for f in lo * (hi / lo) ** r.random(n)])
def laser():
    click = band(noise(.03), 2500, None) * hit(.03, .0005, .006); ray = (tone(np.full(int(.62 * SR), 2640.)) * .5 + tone(np.full(int(.62 * SR), 3962.)) * .25 + tone(glide(.62, (0, 120), (.62, 96)), shape='saw') * .35 + band(noise(.62), 4000, None) * .25) * curve(.62, (0, 0), (.03, 1), (.5, .8), (.62, 0))
    boil = norm(bubbles(3.6, 150, 90, 420)) * curve(3.6, (0, 0), (.4, .7), (2., 1), (3.6, 0)); hiss = band(noise(3.6), 2600, 9000) * curve(3.6, (0, 0), (.3, .5), (3.6, 0))
    blasts = mix(3.3, *[(.083 * i, .8 if i != 3 else 1.2, fall(2., 130 - 6 * i, 30, .55)) for i in range(6)], (0, .8, roar(3.2, glide(3.2, (0, 2600), (1., 620), (3.2, 120)), (0, 0), (.05, 1), (1.2, .7), (3.2, 0))), (.1, .5, norm(crunch(2.8, [900, 1800, 500, 80], 60, 3200, .05))))
    return mix(4.2, (0, .5, click), (.05, .42, norm(ray)), (.25, .22, norm(boil)), (.25, .10, norm(hiss)), (.85, 1, norm(drive(norm(blasts), 1.9))))
def spray():
    puff = band(noise(.42), 2200, 9000) * curve(.42, (0, 0), (.02, 1), (.3, .7), (.42, 0)); light = norm(choir([261.6, 392., 523.3, 659.3], 2.8, 'a')) * curve(2.8, (0, 0), (.3, 1), (1.4, .7), (2.8, 0))
    big = mix(2.9, (0, 1.2, fall(2.4, 120, 30, .8)), (0, .8, roar(2.9, glide(2.9, (0, 5200), (.5, 1500), (2.9, 200)), (0, 0), (.03, 1), (1., .6), (2.9, 0)))); return mix(3.5, (0, .30, norm(puff)), (.40, .55, norm(shing(3000, 1.))), (.60, 1, norm(drive(norm(big), 1.7))), (.64, .30, light))
def lighter(): return mix(2.1, (0, .35, norm(metal(2100, .2, decay=.03))), (.04, .8, norm(sweep(noise(1.0), glide(1., (0, 240), (.35, 1500), (1., 260)), .7)) * curve(1., (0, 0), (.32, 1), (1., 0))), (.20, .5, swish(.4, 200, 1800, .6)), (.35, .8, fall(1.4, 110, 38, .35)), (.35, .6, norm(band(noise(1.7), 70, 1500) * (.6 + .4 * np.sign(np.sin(2 * np.pi * 17 * T(1.7) + 3 * np.sin(2 * np.pi * 3.1 * T(1.7))))) * curve(1.7, (0, 0), (.1, 1), (1.7, 0)))), (.4, .3, norm(crunch(1.6, [400, 300, 60], 800, 6000, .012))))
def bandage(): return norm(room(mix(1.8, *[(.12 * i, .35 + .07 * i, swish(.22, 900, 5200)) for i in range(5)], (.74, .8, norm(metal(1046.5, 1., (1, 1.5, 2., 3.), .5, .7))), (.74, .35, norm(choir([523.3, 659.3, 784.], 1., 'u')) * curve(1., (0, 1), (1., 0)))), 1.5, 7000, .35), .8)
def pharmacy():
    orbit = norm(sum(swish(.9, 300, 1600, .5)[:int(.9 * SR)] * k for k in (1,))); gather = mix(.95, (0, .4, orbit), *[(.08 * i, .22, metal(1200 + 260 * (i * 5 % 7), .25, decay=.05)) for i in range(11)])
    up = mix(3.2, (0, 1, fall(1.6, 160, 46, .4)), (0, .5, norm(sweep(noise(3.), glide(3., (0, 500), (.7, 3600), (3., 900)), 1.2)) * curve(3., (0, 0), (.15, 1), (1.4, .5), (3., 0))), (0, .55, norm(choir([196., 293.7, 392., 493.9, 587.3], 3.2, 'a')) * curve(3.2, (0, 0), (.25, 1), (1.6, .8), (3.2, 0))), *[(.5 + .11 * i, .12, metal([1568, 1976, 2349, 2637, 3136][i * 3 % 5], .7, (1, 2., 3.01), .2, .6)) for i in range(20)])
    return norm(room(mix(4.1, (0, .6, gather), (.9, 1, norm(up))), 1.8, 7000, .25, tail=False), .9)

if __name__ == '__main__':
    root = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/tensura_hearthwright'; out = root / 'sounds/her_summon'; out.mkdir(parents=True, exist_ok=True); book = json.loads((root / 'sounds.json').read_text())
    for name, far in (('laser', 160), ('spray', 128), ('lighter', 48), ('bandage', 24), ('pharmacy', 96)):
        x = fade(norm(globals()[name](), .93), .002, .05); subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '5', '-map_metadata', '-1', str(out / (name + '.ogg'))], input=x.astype(np.float32).tobytes(), check=True)
        book['her_summon.' + name] = {'sounds': [{'name': f'tensura_hearthwright:her_summon/{name}', 'attenuation_distance': far}]}; print(name, round(len(x) / SR, 2))
    (root / 'sounds.json').write_text(json.dumps(book, indent=2) + '\n')
