"""The sounds of Almighty Atomic, made out of nothing with the building blocks of make_sounds.py. Only adds to sounds.json and never touches the
recordings the user supplied there.

    python3 tools/shadow/make_almighty.py [name ...]
"""
import json
import subprocess
import sys

import make_sounds as M
import numpy as np
from make_sounds import OUT, SR, T, band, choir, crack, curve, drive, fade, fall, glide, metal, mix, noise, norm, roar, room, sweep, swish, tone


def pluck(f, sec=.9):
    """One string that is struck and then stretched."""
    t = T(sec); return drive(sum(np.sin(2 * np.pi * f * k * t * (1 + .10 * t / sec)) / k ** 1.25 * np.exp(-t * (2.2 + 1.3 * k)) for k in range(1, 9)), 1.7)
def almighty_strings():
    """Out they go, they hold, they are pulled until the whole land sings, and then all of it goes up."""
    sec = 6.4; notes = (147, 196, 220, 294, 330, 392, 440, 587, 659, 784); parts = [(.10 + i * .085, .34, norm(pluck(notes[i * 7 % 10] * (1 + .5 * (i % 3 == 0))))) for i in range(19)]
    tight = sum(tone(glide(sec, (0, f), (2.1, f), (4.2, f * 1.34), (6.4, f * 2.9)), shape='saw') for f in (73.4, 110, 146.8, 220.5)) * curve(sec, (0, 0), (1.9, 0), (2.5, .5), (4.2, 1), (5.7, 1), (6.3, 0), (6.4, 0)) * (1 + .35 * np.sin(2 * np.pi * np.cumsum(curve(sec, (0, 5), (6.4, 17))) / SR))
    wind = sweep(noise(sec), glide(sec, (0, 260), (4.0, 500), (5.8, 5200), (6.4, 7800)), .8) * curve(sec, (0, 0), (2, .15), (4.1, .5), (5.7, 1), (6.3, .1), (6.4, 0)); deep = tone(glide(sec, (0, 38), (4, 46), (6.4, 92))) * curve(sec, (0, 0), (2.2, .2), (4.2, .9), (5.8, 1), (6.4, 0))
    return fade(norm(room(drive(norm(mix(sec, *parts, (0, .34, norm(band(tight, 90, 3600))), (0, .55, norm(wind)), (0, .55, deep), (2.15, .8, fall(1.2, 110, 40, .3)))), 1.4), 1.8, 4200, .26, tail=False)), .003, .12)
def almighty_space():
    """Out there is no wind. A chord that is as large as the sky, and something that turns."""
    sec = 9.9; pad = norm(choir([55, 82.4, 110, 164.8, 246.9], sec, 'u', 5)) * curve(sec, (0, 0), (1.2, .8), (5.5, .9), (8.9, 1), (9.5, 0), (9.9, 0)); high = norm(choir([493.9, 659.3, 987.8], sec, 'a', 4)) * curve(sec, (0, 0), (3, .1), (7, .5), (9.2, .8), (9.5, 0), (9.9, 0))
    turn = sweep(noise(sec), 700 + 420 * np.sin(2 * np.pi * np.cumsum(curve(sec, (0, .35), (9.9, 2.6))) / SR), 2.2) * curve(sec, (0, 0), (1.5, .6), (8.9, 1), (9.5, 0), (9.9, 0)); bells = [(.6 + 1.27 * i, .10, metal((1318, 988, 1760, 1480, 1175, 1976, 1568)[i], 2.2, (1, 2.0, 3.01, 4.2), .9, .5)) for i in range(7)]
    return fade(norm(mix(sec, (0, .8, pad), (0, .30, high), (0, .28, norm(turn)), (0, .5, tone(41.2, sec) * curve(sec, (0, 0), (2, .6), (9, 1), (9.5, 0), (9.9, 0))), *bells), .8), .05, .05)
def almighty_space_on():
    """The same sky, longer, and it leans in while he says who he is."""
    sec = 7.3; pad = norm(choir([55, 82.4, 110, 164.8, 246.9], sec, 'u', 5)) * curve(sec, (0, 0), (1.2, .8), (5.5, 1), (7.1, 1), (7.2, 0), (7.3, 0)); high = norm(choir([329.6, 493.9, 659.3], sec, 'a', 4)) * curve(sec, (0, 0), (3, .2), (7, .9), (7.2, 0), (7.3, 0))
    return fade(norm(mix(sec, (0, .8, pad), (0, .35, high), (0, .5, tone(41.2, sec) * curve(sec, (0, 0), (1, .6), (7, 1), (7.2, 0), (7.3, 0)))), .8), .05, .03)
def almighty_named(): return fade(norm(room(mix(1.6, (0, .9, fall(1.2, 120, 38, .3)), (0, .35, norm(metal(784, 1.4, (1, 1.5, 2.0, 2.99), .6, .6))), (0, .5, swish(.5, 300, 5200, .2))), 1.9, 3600, .35), .8), .002, .5)
def voice_almighty(): return np.zeros(int(.5 * SR))
def almighty_line(): return fade(norm(room(mix(1.5, (0, 1, fall(1.3, 84, 44, .38)), (0, .22, norm(choir([82.4, 123.5], 1.5, 'u')) * curve(1.5, (0, 0), (.15, 1), (1.5, 0))), (0, .10, metal(660, 1.2, (1, 2.0, 3.0), .5, .5))), 1.8, 1800, .3), .62), .004, .4)
def almighty_name():
    """The sky itself is struck."""
    sec = 3.4; big = norm(metal(98, sec, (1, 1.19, 1.5, 2.0, 2.52, 3.0, 4.02, 5.3), 1.5, .8)); voice = norm(choir([110, 164.8, 220, 277.2, 329.6], sec, 'a', 5)) * curve(sec, (0, 0), (.03, 1), (.9, .7), (1.25, 0), (sec, 0))
    return fade(norm(drive(norm(mix(sec, (0, 1, fall(2.2, 150, 34, .55)), (0, .6, big * curve(sec, (0, 1), (1.1, .8), (1.3, .05), (sec, 0))), (0, .55, voice), (0, .4, norm(crack(.7))))), 1.5)), .001, .5)
def almighty_burst():
    """Lines that run away through everything, each with its own note, and under them something that gets so large that it has to break."""
    sec = 4.6; parts = [(0, .9, fall(1.6, 130, 36, .45)), (0, .4, norm(crack(.9)))] + [(.04 + .062 * i, .20 * (1 - i / 90), norm(pluck(294 * 2 ** ((0, 3, 7, 10, 12, 15, 19, 22)[i * 5 % 8] / 12), 1.0))) for i in range(46)]
    song = norm(choir([82.4, 123.5, 164.8, 246.9, 329.6, 493.9], sec, 'a', 5)) * curve(sec, (0, .1), (1.2, .35), (4.3, 1), (4.5, .9), (4.6, 0)); air = sweep(noise(sec), glide(sec, (0, 300), (2.2, 900), (4.4, 9000), (4.6, 9500)), .7) * curve(sec, (0, .1), (2, .3), (4.4, 1), (4.55, 0), (4.6, 0)); deep = tone(glide(sec, (0, 34), (4.6, 68))) * curve(sec, (0, .5), (4.4, 1), (4.55, 0), (4.6, 0))
    return fade(norm(drive(norm(mix(sec, *parts, (0, .6, song), (0, .5, norm(air)), (0, .6, deep))), 1.5)), .001, .05)
def almighty_fall():
    """Something very small, from very far up, and one cannot stop hearing it."""
    sec = 1.55; whistle = tone(glide(sec, (0, 3900), (.5, 2900), (1.5, 320), (1.55, 300))) * curve(sec, (0, 0), (.1, .25), (1.44, 1), (1.5, 0), (1.55, 0)); air = sweep(noise(sec), glide(sec, (0, 5200), (1.5, 420), (1.55, 400)), 1.6) * curve(sec, (0, 0), (.3, .15), (1.44, 1), (1.5, 0), (1.55, 0))
    return fade(norm(mix(sec, (0, .30, whistle), (0, .9, norm(air)), (0, .5, tone(glide(sec, (0, 30), (1.55, 88))) * curve(sec, (0, 0), (1.4, 1), (1.5, 0), (1.55, 0)))), .85), .01, .01)
def almighty_blast():
    """It is hit, a heartbeat of nothing, and then all of it at once; the strings tear the land out, and in the end it rains light."""
    sec = 11.; parts = [(0, .6, norm(crack(.55))), (0, 1.25, fall(5., 150, 24, 1.2)), (.05, .9, roar(6.5, glide(6.5, (0, 7000), (.5, 2100), (3, 700), (6.5, 130)), (0, 0), (.04, 1), (1.5, .75), (4.5, .5), (6.5, 0))), (1.7, 1.0, fall(4., 105, 27, .95)), (1.7, .6, roar(5.5, glide(5.5, (0, 3200), (1, 1200), (5.5, 120)), (0, 0), (.05, 1), (2, .6), (5.5, 0)))]
    parts += [(1.9 + .23 * i + .1 * M.rng.random(), .20, norm(pluck((98, 147, 123, 196, 165, 110)[i % 6], 1.3))) for i in range(15)] + [(5.6 + .17 * i, .085 * (1 - i / 34), metal((1318, 1976, 1568, 2637, 1760, 2093)[i * 5 % 6], 1.6, (1, 2.0, 3.01), .6, .5)) for i in range(28)]
    stones = M.crunch(6, (0, 90, 160, 120, 40, 0), 70, 900, .05); song = norm(choir([55, 82.4, 110, 164.8, 220], 8, 'a', 4)) * curve(8, (0, 0), (1.6, .5), (4, 1), (8, 0))
    return fade(norm(drive(norm(mix(sec, *parts, (1., .45, norm(stones)), (.4, .20, song))), 1.8)), .001, 1.2)


SOUNDS = {'almighty_strings': 160, 'almighty_space': 160, 'almighty_space_on': 160, 'almighty_named': 160, 'voice_almighty': 128, 'almighty_line': 96, 'almighty_name': 160, 'almighty_burst': 160, 'almighty_fall': 400, 'almighty_blast': 640}

if __name__ == '__main__':
    for name in sys.argv[1:] or [n for n in SOUNDS if n != 'voice_almighty']: # never over a recording
        M.rng = np.random.default_rng(sum(map(ord, name))); x = np.clip(globals()[name](), -1, 1); path = OUT / f'sounds/shadow/{name}.ogg'
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '4', '-map_metadata', '-1', str(path)], input=x.astype(np.float32).tobytes(), check=True)
        print(f'{name}: {len(x) / SR:.2f} s, {path.stat().st_size // 1024} KB, loudness {np.sqrt((x ** 2).mean()):.3f}', flush=True)
    path = OUT / 'sounds.json'; book = json.loads(path.read_text())
    for n, far in SOUNDS.items(): book[f'shadow.{n}'] = {'subtitle': f'subtitles.tensura_hearthwright.shadow.{n}', 'sounds': [{'name': f'tensura_hearthwright:shadow/{n}', 'attenuation_distance': far}]}
    # a recording of the user that lay there unused: "the"
    book.setdefault('shadow.voice_all_range_the', {**book['shadow.voice_all_range_am'], 'sounds': [{**book['shadow.voice_all_range_am']['sounds'][0], 'name': 'tensura_hearthwright:shadow/voice_all_range_the'}]})
    path.write_text(json.dumps(book, indent=2) + '\n')
