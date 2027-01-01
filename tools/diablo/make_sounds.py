"""The sounds of the three cutscenes, made out of nothing with the tools of the Shadow Slime: python3 tools/diablo/make_sounds.py
Each pair is as long as its film: `release` until it goes off, `impact` from there."""
import pathlib, subprocess, sys
import numpy as np
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1] / 'shadow'))
import make_sounds as m
from make_sounds import T, SR, noise, band, curve, glide, tone, hit, drive, norm, fade, mix, sweep, room, metal, crunch, choir, crack, fall, roar, swish, shing, squelch, growl

def sparkle(sec, n, lo, hi, *dense):
    """Little glass pieces; dense says when most of them fall."""
    r = np.random.default_rng(8); w = curve(sec, *dense); w = np.cumsum(w) / w.sum(); return mix(sec, *[(np.searchsorted(w, q) / SR, .15 + r.random() ** 2, metal(lo * (hi / lo) ** r.random(), .5, (1, 1.52, 2.31, 3.4), .05 + .12 * r.random(), .7)) for q in r.random(n) * .97])
def scrape(sec, f): return band(crunch(sec, [200, 900, 1400, 700], 90, 2600, .03), 70, 2200) + .6 * sweep(noise(sec), glide(sec, (0, f), (sec, f * 1.7)), 1.6)

def annihilation_release():
    hum = lambda f, k: drive(tone(glide(.42, (0, f), (.42, f * 2.1)), shape='saw'), 1.3) * curve(.42, (0, 0), (.36, 1), (.42, .2)) * k
    beam = drive(norm(.8 * band(noise(.95), 500, 9000) + tone(glide(.95, (0, 1900), (.95, 1250)), shape='saw') * .5 + tone(glide(.95, (0, 96), (.95, 70)), shape='saw')), 2.2) * curve(.95, (0, 0), (.02, 1), (.5, .85), (.95, 0))
    hole = norm(tone(glide(2.4, (0, 58), (2.4, 31)), shape='saw') * .5 + sweep(noise(2.4), glide(2.4, (0, 260), (1.9, 1500), (2.4, 5200)), 1.3)) * curve(2.4, (0, 0), (.3, .35), (1.9, .8), (2.28, 1), (2.33, 0), (2.4, 0))
    zap = mix(2.1, *[(.1 + .27 * i, .4 + .06 * i, band(noise(.09), 1800, 9000) * hit(.09, .001, .022)) for i in range(7)])
    return mix(4.0, (0, .30, hum(170, 1)), (0, .26, hum(255, 1)), (0, .4, swish(.36, 300, 4200, .7)), (.38, .9, norm(shing(2300, 1.3))), (.38, .55, norm(metal(310, 1.4, decay=.5))), (.38, .7, fall(.8, 160, 48, .2)), (.55, .62, beam), (1.0, .8, fall(1., 210, 40, .28)), (1.0, .5, norm(squelch(.3, 260))), (1.02, .42, norm(crunch(1.4, [1600, 900, 300], 80, 3000, .04))), (1.58, .85, hole), (1.7, .5, zap))
def annihilation_impact():
    boom = mix(4.1, (0, 1.2, fall(2.4, 150, 30, .7)), (0, .9, roar(4., glide(4., (0, 3200), (.6, 700), (4., 120)), (0, 0), (.02, 1), (.9, .6), (4., 0))), (0, .5, norm(crunch(3.4, [2600, 1100, 300, 60], 60, 3800, .05))))
    return fade(mix(4.2, (0, .12, metal(2637, .3, decay=.05)), (.17, 1, norm(drive(norm(boom), 2))), (.17, .34, norm(room(metal(196, 2.6, decay=1.1, bright=.93), 1.5, 5000, .3, tail=False))), (.17, .22, norm(shing(1700, 1.6))), (.9, .2, norm(sparkle(3., 60, 1500, 5200, (0, 1), (3, .1))))), .001, .5)
def nova_release():
    # almost nothing, and then really nothing
    glass = metal(1568, 2.6, (1, 2.0, 3.01, 4.17), 1.1, .5); thread = (tone(2093 + 5 * np.sin(2 * np.pi * 5.5 * T(2.8))) * .5 + tone(3136 + 6 * np.sin(2 * np.pi * 4.3 * T(2.8))) * .22) * curve(2.8, (0, 0), (.4, 1), (1.9, .7), (2.7, 0), (2.8, 0))
    beat = lambda: fall(.35, 70, 40, .09); return mix(3.2, (0, .30, norm(room(glass, 1.8, 7000, .4, tail=False))), (.1, .09, norm(thread)), (.2, .05, norm(choir([1046.5, 1318.5], 2.4, 'u')) * curve(2.4, (0, 0), (.9, 1), (2.4, 0))), (1.55, .38, beat()), (1.76, .24, beat()), (2.35, .42, beat()), (2.55, .26, beat()))
def nova_impact():
    white = (tone(1046.5) if False else tone(np.full(int(3.2 * SR), 1046.5)) * .4 + tone(np.full(int(3.2 * SR), 1568.)) * .3 + tone(np.full(int(3.2 * SR), 2093.)) * .2) * curve(3.2, (0, 0), (.05, 1), (.7, .6), (3.2, 0))
    big = mix(4.1, (0, 1.3, fall(3.6, 105, 24, 1.3)), (0, 1., roar(4.1, glide(4.1, (0, 6000), (.35, 2200), (1.6, 520), (4.1, 110)), (0, 0), (.03, 1), (1.6, .8), (2.8, .35), (4.1, 0))), (.12, .45, norm(crunch(3.6, [700, 2200, 900, 100], 40, 2200, .07))), (.5, .5, fall(2., 60, 27, .8)))
    return fade(mix(4.25, (0, .22, metal(3136, .3, decay=.04)), (.13, 1, norm(drive(norm(big), 1.9))), (.13, .20, norm(room(white, 1.4, 8000, .35, tail=False))), (1.7, .28, norm(sparkle(2.5, 120, 2000, 7800, (0, .4), (1, 1), (2.5, .1))))), .001, .45)
def throne_release():
    beat = lambda k=1.: mix(.8, (0, 1, fall(.5, 82 * k, 38, .12)), (.24, .7, fall(.5, 70 * k, 34, .10)))
    step = mix(2.2, (0, 1.2, fall(1.8, 130, 28, .5)), (0, .5, norm(crunch(2., [3000, 1200, 200], 50, 3200, .05))), (.02, .3, norm(crack(.4))))
    close = sweep(noise(1.4), glide(1.4, (0, 2600), (1.4, 160)), .8) * curve(1.4, (0, 0), (.9, 1), (1.4, 0)); rise = norm(scrape(1.5, 190)) * curve(1.5, (0, 0), (.3, .8), (1.3, 1), (1.5, 0))
    low = norm(choir([65.4, 77.8, 98., 130.8], 3.9, 'o')) * curve(3.9, (0, 0), (2.4, 1), (3.5, .8), (3.9, 0)); iron = mix(1.2, *[(.05 * i, .4 + .5 * (i % 3 == 0), metal(900 + 190 * (i * 7 % 5), .25, decay=.05)) for i in range(18)], (.9, 1., norm(metal(180, .3, decay=.1))))
    inhale = norm(sweep(noise(.7), glide(.7, (0, 500), (.7, 3800)), 1.)) * curve(.7, (0, 0), (.66, 1), (.7, 0))
    void = (tone(np.full(int(3.8 * SR), 41.)) + .5 * tone(np.full(int(3.8 * SR), 61.7)) + .25 * tone(np.full(int(3.8 * SR), 43.))) * curve(3.8, (0, 0), (.6, .6), (2.2, 1), (2.6, .15), (3.7, .9), (3.8, 0))
    arms = norm(sweep(noise(2.), glide(2., (0, 300), (1., 1400), (2., 220)), 2.2)) * curve(2., (0, 0), (1., 1), (2., 0)) * (.7 + .3 * np.sin(2 * np.pi * 9 * T(2.)))
    ice = splits(1.1, [0, .22, .40, .54, .65, .74, .82, .89, .95, 1.0]); verdict = mix(1.3, (0, 1.2, fall(1.3, 120, 26, .6)), (0, .7, roar(1.3, glide(1.3, (0, 2600), (1.3, 300)), (0, 0), (.02, 1), (1.3, .15))))
    return mix(10., (.12, .9, norm(step)), (.3, .35, norm(close)), (1.1, .5, norm(low)), (1.25, .55, rise), (2.62, .7, norm(fall(.9, 110, 30, .3))), (2.8, .4, norm(iron)), (3.3, .5, beat()), (4.05, .6, beat(1.1)), (4.28, .5, inhale), (5.02, .55, norm(void)), (5.4, .22, arms), (7.62, .75, norm(growl(1.1, 62, 38)) * curve(1.1, (0, 0), (.15, 1), (1.1, 0))), (8.35, .5, norm(inhale)), (8.80, .95, norm(drive(norm(verdict), 1.8))), (8.9, .75, norm(ice)))
def gravity_release():
    """Three sigils break, and each one sets something free; the arrow comes back down, the well closes, nothing, and then the beam."""
    def breaks(f): return mix(1.1, (0, .8, norm(crack(.3))), (0, .55, norm(metal(f, .9, (1, 1.41, 2.09, 2.9), .28, .6))), (0, .9, fall(.7, f * .55, 44, .12)), (.02, .25, norm(sparkle(.8, 16, f * 2, f * 5, (0, 1), (.8, .1)))))
    arc = norm(sweep(noise(1.2), glide(1.2, (0, 180), (1.2, 1100)), 1.6) + .6 * tone(glide(1.2, (0, 52), (1.2, 78)), shape='saw')) * curve(1.2, (0, 0), (.5, 1), (1.2, 0))
    well = norm(tone(glide(2.8, (0, 44), (2.8, 36)), shape='saw') * .6 + sweep(noise(2.8), glide(2.8, (0, 200), (2.8, 900)), 1.2)) * curve(2.8, (0, 0), (.25, .7), (2.3, 1), (2.6, .5), (2.8, 0))
    dive = norm(sweep(noise(1.45), glide(1.45, (0, 500), (1.45, 5200)), 1.4) + .8 * tone(glide(1.45, (0, 130), (1., 210), (1.45, 620)), shape='saw')) * curve(1.45, (0, 0), (.4, .25), (1.38, 1), (1.45, 0))
    gulp = mix(.5, (0, 1, fall(.45, 300, 38, .10)), (0, .5, norm(squelch(.3, 190)))); inhale = norm(sweep(noise(.3), glide(.3, (0, 400), (.3, 6000)), 1.)) * curve(.3, (0, 0), (.28, 1), (.3, 0))
    body = drive(norm(tone(glide(2.2, (0, 84), (1.1, 62), (2.2, 34)), shape='saw') + .7 * tone(glide(2.2, (0, 127), (2.2, 70)), shape='saw') + .9 * band(noise(2.2), 90, 5200)), 2.6) * curve(2.2, (0, 0), (.015, 1), (.95, .9), (1.5, .3), (2.2, 0))
    beam = mix(2.3, (0, 1, norm(body)), (0, 1.2, fall(1.8, 140, 26, .5)), (.03, .4, norm(crunch(2., [2600, 1200, 300, 60], 60, 3600, .05))))
    return mix(7.2, (0, .6, norm(breaks(520))), (.05, .45, arc), (1., .65, norm(breaks(390))), (1.02, .5, norm(swish(.6, 300, 4800, .5))), (1.68, .5, norm(fall(.6, 240, 50, .12))), (2.1, .75, norm(breaks(262))), (2.15, .55, well), (2.4, .35, norm(scrape(2.2, 140)) * curve(2.2, (0, 0), (.6, 1), (2., .8), (2.2, 0))), (3.15, .6, dive), (4.58, .9, norm(gulp)), (4.68, .35, inhale), (5.0, 1.05, norm(drive(norm(beam), 1.8))))
def gravity_impact():
    """The tendrils: out of the ground at .0, and a stab every second after the first."""
    stab = lambda k: mix(.8, (0, .9, norm(squelch(.28, 210 * k))), (0, .7, fall(.5, 170 * k, 46, .08)), (.01, .4, norm(crack(.2))), (.02, .3, norm(growl(.6, 70 * k, 44)) * curve(.6, (0, 1), (.6, 0))))
    crawl = norm(scrape(5.6, 110)) * curve(5.6, (0, .2), (.3, 1), (4.9, .6), (5.6, 0))
    return fade(mix(5.8, (0, .28, crawl), (0, .55, norm(crunch(.8, [900, 300], 60, 1800, .05))), *[(.8 + i, .95, norm(stab(1 - .05 * i))) for i in range(5)], (5.0, .6, norm(fall(.7, 90, 28, .25)))), .001, .4)
def splits(sec, when):
    """Something huge that cracks: dry snaps with a deep knock under each, no glass in it."""
    r = np.random.default_rng(12); return mix(sec + .6, *[(t, .5 + .5 * r.random(), mix(.6, (0, 1, drive(band(noise(.10), 500, 5200) * hit(.10, .0006, .016), 2.5)), (.012 + .03 * r.random(), .6, band(noise(.07), 900, 7000) * hit(.07, .0005, .010)), (0, .9, fall(.5, 190 + 90 * r.random(), 52, .07)))) for t in when])
def throne_impact():
    r = np.random.default_rng(5); first = splits(1.2, [0, .07, .16, .30, .41, .55, .72, .85, 1.0]); falls = [(.55 + 2.2 * (i / 15) ** .8, .45 + .55 * r.random(), mix(1.1, (0, 1, fall(1., 95 + 50 * r.random(), 30, .22)), (0, .55, norm(crunch(1., [1800, 700, 120], 60, 2600, .045))))) for i in range(16)]
    groan = norm(sweep(tone(glide(2.2, (0, 74), (2.2, 41)), shape='saw') + .6 * noise(2.2), glide(2.2, (0, 210), (1., 420), (2.2, 130)), 2.2)) * curve(2.2, (0, 0), (.3, 1), (2.2, 0)); wind = band(noise(4.2), 120, 900) * curve(4.2, (0, 0), (2.4, .5), (3.3, .4), (4.2, 0))
    return fade(mix(4.2, (0, .8, norm(first)), (.1, .5, groan), (.5, 1, norm(drive(norm(mix(3.7, *[(a - .5, k, x) for a, k, x in falls])), 1.6))), (0, .12, norm(wind))), .001, .5)

if __name__ == '__main__':
    out = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/tensura_hearthwright/sounds/cross_reverie'
    for name, sound, peak in (('annihilation_sphere_release', annihilation_release, .92), ('annihilation_sphere_impact', annihilation_impact, .97), ('white_nova_release', nova_release, .45), ('white_nova_impact', nova_impact, .97), ('abyssal_throne_release', throne_release, .95), ('abyssal_throne_impact', throne_impact, .9), ('gravity_abyss_release', gravity_release, .95), ('gravity_abyss_impact', gravity_impact, .85)):
        if len(sys.argv) > 1 and not name.startswith(sys.argv[1]): continue
        x = fade(norm(drive(norm(sound()), 1.25), peak), .002, .03); assert np.isfinite(x).all()
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '5', '-map_metadata', '-1', str(out / (name + '.ogg'))], input=x.astype(np.float32).tobytes(), check=True)
        e = [round(float(np.sqrt((c ** 2).mean())), 3) for c in np.array_split(x, max(4, int(len(x) / SR * 2)))]; print(f'{name}: {len(x) / SR:.2f} s, loudness every half second {e}', flush=True)
