"""Makes every sound of the Shadow Slime out of nothing: noise, sine waves, and a free synthetic voice (flite, inside ffmpeg) that is taken apart and
put together again. No recording of anybody is used.

    python3 tools/shadow/make_sounds.py [name ...]     needs numpy, scipy and an ffmpeg with flite and libvorbis
"""
import json
import pathlib
import subprocess
import sys

import numpy as np
from scipy import signal

SR = 44100
OUT = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/tensura_hearthwright'
rng = np.random.default_rng(1)


# ---- building blocks ----
def T(sec): return np.arange(int(sec * SR)) / SR
def noise(sec): return rng.standard_normal(int(sec * SR))
def band(x, lo, hi, order=2):
    if lo and hi: s = signal.butter(order, [lo, min(hi, SR * .49)], 'band', fs=SR, output='sos')
    elif lo: s = signal.butter(order, lo, 'high', fs=SR, output='sos')
    else: s = signal.butter(order, min(hi, SR * .49), 'low', fs=SR, output='sos')
    return signal.sosfilt(s, x)
def curve(sec, *points):
    """Straight lines between (time, value)."""
    t, v = zip(*points); return np.interp(T(sec), t, v)
def glide(sec, *points):
    """The same for frequencies, even in pitch."""
    t, v = zip(*points); return np.exp(np.interp(T(sec), t, np.log(v)))
def tone(freq, sec=None, shape='sine', phase=0.):
    f = np.broadcast_to(freq, int(sec * SR)) if sec else np.asarray(freq); p = phase + np.cumsum(f) / SR
    return np.sin(2 * np.pi * p) if shape == 'sine' else 2 * (p % 1) - 1 if shape == 'saw' else np.sign(np.sin(2 * np.pi * p))
def hit(sec, attack, decay): t = T(sec); return np.minimum(1, t / max(attack, 1e-4)) * np.exp(-np.maximum(0, t - attack) / decay)
def drive(x, k): return np.tanh(x * k) / np.tanh(k)
def norm(x, peak=.95): return x * (peak / max(1e-9, np.abs(x).max()))
def fade(x, a=.004, b=.02):
    x = x.copy(); n, m = int(a * SR), int(b * SR); x[:n] *= np.linspace(0, 1, n); x[-m:] *= np.linspace(1, 0, m); return x
def mix(sec, *parts):
    """parts: (start, loudness, sound)"""
    o = np.zeros(int(sec * SR))
    for at, k, x in parts:
        i = int(at * SR); n = min(len(x), len(o) - i)
        if n > 0: o[i:i + n] += k * x[:n]
    return o
def sweep(x, freq, q=1.2, kind='band'):
    """A filter whose middle moves along freq, in short overlapping pieces."""
    hop, size = 512, 1024; w = np.hanning(size + 1)[:-1]; f = np.interp(np.arange(len(x)), np.linspace(0, len(x), len(freq)), freq); o = np.zeros(len(x) + size); g = np.fft.rfftfreq(size, 1 / SR)
    x = np.pad(x, (0, size))
    for i in range(0, len(o) - size, hop):
        m = f[min(i, len(f) - 1)]; r = np.maximum(g, 1) / m
        h = 1 / np.sqrt(1 + (q * (r - 1 / r)) ** 2) if kind == 'band' else 1 / np.sqrt(1 + r ** 6)
        o[i:i + size] += np.fft.irfft(np.fft.rfft(x[i:i + size] * w) * h)
    return o[:len(x) - size]
def room(x, sec=2.2, dark=2600, wet=.4, early=0.02, tail=True):
    n = int(sec * SR); r = np.random.default_rng(3); ir = r.standard_normal(n) * np.exp(-6.9 * np.arange(n) / n); ir = band(ir, 120, dark, 1); ir[:int(early * SR)] = 0; ir /= np.sqrt((ir ** 2).sum())
    y = signal.fftconvolve(x, ir); d = np.concatenate([x, np.zeros(n - 1)]); y = d * (1 - wet) + y * wet * 1.6; return y if tail else y[:len(x)]
def hall(x, sec, dark, wet, before=.05, under=.18):
    """A big empty room that waits until the word is out: under it there is hardly any echo, after it all of it."""
    n = int(sec * SR); ir = np.random.default_rng(3).standard_normal(n) * np.exp(-6.9 * np.arange(n) / n); ir = band(ir, 200, dark, 1); ir[:int(before * SR)] = 0; ir /= np.sqrt((ir ** 2).sum())
    d = np.concatenate([x, np.zeros(n - 1)]); y = signal.fftconvolve(x, ir); e = signal.sosfiltfilt(signal.butter(1, 7, 'low', fs=SR, output='sos'), np.abs(d)); e = np.clip(e / (e.max() * .22), 0, 1); return d + y * wet * (1 - (1 - under) * e)
def metal(base, sec, ratios=(1, 1.51, 1.98, 2.44, 2.99, 3.76, 4.61, 5.87, 7.3), decay=.5, bright=1.):
    t = T(sec); return sum(np.sin(2 * np.pi * base * r * t + i) * np.exp(-t / (decay / (1 + i * .35))) * bright ** i / (1 + i * .3) for i, r in enumerate(ratios))
def crunch(sec, density, lo, hi, size=.02):
    """Earth and stone breaking: many short knocks."""
    o = np.zeros(int(sec * SR)); d = np.interp(np.linspace(0, 1, len(o)), np.linspace(0, 1, len(density)), density); n = int(size * SR)
    for i in np.flatnonzero(rng.random(len(o)) < d / SR):
        k = rng.integers(n // 4, n); e = min(len(o), i + k); o[i:e] += (rng.standard_normal(k) * np.exp(-np.arange(k) / (k / 5)))[:e - i] * rng.random() ** 2
    return band(o, lo, hi)
VOWEL = {'a': ((730, 90, 1), (1090, 110, .5), (2440, 160, .25), (3400, 250, .12)), 'o': ((430, 70, 1), (820, 90, .5), (2400, 160, .1)), 'u': ((310, 60, 1), (750, 90, .3), (2300, 150, .06))}
def choir(notes, sec, vowel='a', voices=5, spread=.006):
    o = np.zeros(int(sec * SR))
    for n in notes:
        for v in range(voices):
            f = n * (1 + spread * rng.uniform(-1, 1)) * (1 + .006 * np.sin(2 * np.pi * rng.uniform(4.6, 5.8) * T(sec) + rng.uniform(0, 6))); o += tone(f, shape='saw', phase=rng.random()) / voices
    return sum(k * signal.sosfilt(signal.butter(1, [c - w, c + w], 'band', fs=SR, output='sos'), o) for c, w, k in VOWEL[vowel])


# ---- the voice ----
def speak(text, voice='rms'):
    raw = subprocess.run(['ffmpeg', '-loglevel', 'error', '-f', 'lavfi', '-i', f"flite=voice={voice}:text='{text}'", '-ar', str(SR), '-ac', '1', '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    x = np.frombuffer(raw, np.float32).astype(float); loud = np.flatnonzero(np.abs(x) > .02 * np.abs(x).max()); return x[max(0, loud[0] - 400):loud[-1] + 900]
def bend(x, pitch, tempo, formant='shifted'):
    """Higher or lower, faster or slower. shifted: the throat grows with the pitch."""
    r = subprocess.run(['ffmpeg', '-loglevel', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', '-af', f'rubberband=pitch={pitch}:tempo={tempo}:formant={formant}:pitchq=quality', '-f', 'f32le', '-'], input=x.astype(np.float32).tobytes(), capture_output=True, check=True)
    return np.frombuffer(r.stdout, np.float32).astype(float)
def lpc(x, order):
    r = np.correlate(x, x, 'full')[len(x) - 1:len(x) + order]; r[0] = r[0] * 1.0005 + 1e-9
    from scipy.linalg import solve_toeplitz
    a = solve_toeplitz(r[:-1], r[1:]); return np.concatenate([[1], -a]), np.sqrt(max(1e-12, r[0] - (a * r[1:]).sum()) / len(x))
def breathe(x, order=44, breath=1.):
    """The same words without a voice behind them: every sound keeps the shape the mouth gave it, but only air runs through."""
    size, hop = 1323, 330; w = np.hanning(size); o = np.zeros(len(x) + size); pre = signal.lfilter([1, -.94], 1, x); n = rng.standard_normal(len(o)); peak = np.abs(x).max()
    for i in range(0, len(x) - size, hop):
        s = pre[i:i + size] * w
        if np.abs(s).max() < .004 * peak: continue
        a, g = lpc(s, order); o[i:i + size] += signal.lfilter([g], a, n[i:i + size]) * w
    return band(o[:len(x)], 260, 11000)


def angry(word, sec, start, end):
    """Broken out between the teeth: hard start, a growl under it, falling."""
    x = speak(word); x = bend(x, .80, len(x) / SR / sec); t = np.arange(len(x)) / SR
    low = bend(x, .5, 1.); low = np.resize(np.pad(low, (0, max(0, len(x) - len(low)))), len(x))
    rough = 1 + .38 * np.sin(2 * np.pi * np.cumsum(np.linspace(start, end, len(x)) / 2) / SR) + .16 * np.sin(2 * np.pi * 31 * t)
    y = norm(x) * rough + .34 * norm(band(low, None, 700)) + .10 * norm(breathe(x)); y = y + .8 * band(y, 1500, 4200) + .25 * band(y, 80, 240); y = drive(norm(y), 1.9)
    y *= np.minimum(1, t / .010) * (1 + .7 * np.exp(-t / .06)); return fade(norm(y), .002, .05)
def lecture(text, sec):
    """Slowly, as if to a child that will never get it: every word by itself, a little up in the middle, down at the end."""
    out = [np.zeros(0)]
    for word, k, pitch, gap in text:
        x = speak(word); out += [fade(norm(bend(x, pitch, len(x) / SR / k), .8), .006, .03), np.zeros(int(gap * SR))]
    x = np.concatenate(out); x = band(x, 75, None); x = x + .30 * band(x, 90, 260) + .22 * band(x, 2600, 6500); return drive(norm(x), 1.15)


def voice_i(): return norm(hall(angry('I', .60, 150, 92), 1.6, 2600, .34))
def voice_am(): return norm(hall(angry('am', .90, 142, 74), 2.0, 2500, .40))
def voice_range(): return norm(hall(lecture([('the', .22, .84, .05), ('all', .58, .88, .10), ('range', .84, .80, 0)], 1.8), 1.5, 3200, .20))
def whisper():
    x = speak('atomic'); x = bend(x, .92, len(x) / SR / 1.05); a, b = breathe(x), breathe(bend(x, .94, 1.))
    y = mix(1.25, (0, 1, norm(a)), (.011, .35, norm(b)[:len(a)])); y = y + .35 * band(y, 3800, 9000) + .25 * band(y, 300, 800); y = drive(norm(y), 1.5)
    deep = mix(1.25, (0, .16, norm(band(bend(x, .55, 1.), 60, 900)))) # hardly there, under the breath
    return norm(hall(norm(y) + deep, 4.0, 5600, .55, .07, .10))


# ---- the light ----
def charge(sec=8.):
    """Loops while the key is held; the game raises its pitch."""
    t = T(sec); k = np.round(np.array([41.2, 55, 82.4, 110]) * sec) / sec; drone = sum(np.sin(2 * np.pi * f * t + i) * (1, .7, .45, .25)[i] for i, f in enumerate(k)); drone *= .75 + .25 * np.sin(2 * np.pi * 2 * t)
    c = choir([110, 130.8, 164.8, 220], sec + 1, 'o', 4); n = int(SR); c[:n] = c[:n] * np.linspace(0, 1, n) + c[-n:] * np.linspace(1, 0, n); c = c[:-n]
    s = np.zeros(len(t))
    for i in range(150):
        f = rng.choice([1760, 2093, 2637, 3520, 4186, 5274]) * rng.choice([1, 1.003]); g = fade(np.sin(2 * np.pi * f * T(.18)) * hit(.18, .004, .05)); j = rng.integers(0, len(s)); s[np.arange(j, j + len(g)) % len(s)] += g * rng.random()
    air = noise(sec); air = band(np.concatenate([air, air]), 500, 3200)[len(air):] * (.6 + .4 * np.sin(2 * np.pi * 1 * t + 1)); return norm(drive(norm(drone), 1.8) * .75 + norm(c) * .42 + norm(s) * .16 + norm(air) * .07, .8)
def pull():
    """Everything is drawn into one point, and then there is nothing."""
    sec = 1.1; x = sweep(noise(sec), glide(sec, (0, 250), (.95, 7000), (1.1, 9000)), .8) * curve(sec, (0, 0), (.9, 1), (.965, 1), (.975, 0), (1.1, 0)); y = tone(glide(sec, (0, 60), (.96, 480), (1.1, 520))) * curve(sec, (0, 0), (.95, .8), (.97, 0), (1.1, 0)); return norm(norm(x) + .5 * y, .8)
def crack(k=1.): return mix(.5, (0, 1, metal(2900 * k, .5, decay=.12)), (0, .8, band(noise(.05), 3000, None) * hit(.05, .0005, .008)))
def fall(sec, hi, lo, decay): return drive(tone(lo + (hi - lo) * np.exp(-T(sec) / .11)) * hit(sec, .004, decay), 2.6)
def roar(sec, dark, *loud): x = noise(sec); return drive(norm(sweep(x, np.asarray(dark), .5, 'low') + .35 * band(x, 28, 90)), 1.6) * curve(sec, *loud)
def atomic():
    sec = 6.5; f = glide(sec, (0, 7000), (.25, 2600), (1.2, 700), (6.5, 110)); return fade(norm(drive(norm(mix(sec, (0, .40, norm(crack())), (.06, 1.1, fall(3.2, 150, 27, 1.0)), (.05, .95, roar(6.4, f, (0, 0), (.02, 1), (.5, .72), (1.8, .42), (6.4, 0))), (.10, .30, norm(crunch(5, [900, 700, 250, 60, 10], 90, 2400))), (.05, .20, norm(choir([55, 82.4, 110, 164.8], 4.5, 'a')) * curve(4.5, (0, 0), (.05, 1), (1.4, .5), (4.5, 0))))), 1.7)), .001, .8)
def box():
    """Four walls and a roof."""
    parts = []
    for i, at in enumerate((0, .11, .22, .33, .52)): parts += [(at, .9, fall(.7, 170 - 12 * i, 46, .14)), (at, .33, metal(310 + 47 * i, 1.6, decay=.45, bright=.9)), (at, .25, band(noise(.09), 1200, 7000) * hit(.09, .001, .02))]
    for i in range(16): parts.append((.02 + i * .034, .09, fade(tone(880 * 2 ** (rng.integers(0, 24) / 12), .045, 'square') * hit(.045, .002, .02))))
    return norm(room(mix(1.9, *parts), 1.8, 4200, .30), .9)
def box_blast():
    """All of it, and the walls hold: deep and close, with glass that wants to break."""
    sec = 5.; t = T(sec); beat = .5 + .5 * np.sin(2 * np.pi * (3 + 1.6 * t) * t); g = sum(np.sin(2 * np.pi * f * t + 4 * np.sin(2 * np.pi * 3.1 * t + i)) for i, f in enumerate((219, 331, 497, 742, 1130))) * beat * curve(sec, (0, 0), (.15, 1), (2.6, .6), (3.4, 0), (5, 0))
    return fade(norm(drive(norm(mix(sec, (0, .35, norm(crack(.7))), (.03, 1.2, fall(2.6, 120, 33, .9)), (.03, .8, roar(4.9, glide(4.9, (0, 1500), (.8, 420), (3.2, 300), (4.9, 90)), (0, 0), (.03, 1), (2.6, .85), (3.3, .2), (4.9, 0))), (0, .22, norm(g)), (3.1, .5, norm(sum(metal(f, 1.8, decay=.35) * np.roll(np.ones(int(1.8 * SR)), 0) for f in (1900, 2530, 3380)))))), 1.6)), .001, .5)
def release(grow=(0, 2.8, 6.0), sec=17.):
    """Bigger, and bigger, and bigger."""
    parts = [(0, .4, norm(crack(.8)))]
    for i, at in enumerate(grow):
        size = 1 + i * .5; parts += [(at + .05, (.85, 1.05, 1.35)[i], fall(4.5, 130 - 22 * i, 30 - 3 * i, .9 * size)), (at, (.5, .62, .8)[i], roar(5 + i, glide(5 + i, (0, 5200), (.35, 1900), (5 + i, 160)), (0, 0), (.05, 1), (1.6, .45), (5 + i, 0))), (at + .1, .32 * size, norm(crunch(4 + i, [500 * size, 900 * size, 500, 160, 30], 60, 1900, .04))), (at - .55 if at else 0, .22 if at else 0, sweep(noise(.6), glide(.6, (0, 300), (.6, 5000)), .8) * curve(.6, (0, 0), (.57, 1), (.6, 0)) * .8)]
    under = roar(sec, glide(sec, (0, 240), (6, 420), (11, 620), (17, 90)), (0, 0), (.4, .35), (3, .5), (7, .8), (10.5, 1), (13, .55), (17, 0)); song = norm(choir([41.2, 55, 82.4, 110, 164.8, 220], sec, 'a', 4)) * curve(sec, (0, 0), (1, .3), (6, .6), (10, 1), (12.5, .5), (17, 0))
    return fade(norm(drive(norm(mix(sec, (0, .75, under), (0, .20, song), *parts)), 1.9)), .001, 1.5)
def heal():
    parts = []
    for i, f in enumerate((523.3, 659.3, 784, 987.8, 1174.7, 1568)): parts.append((.09 * i, .5, metal(f, 3.2, (1, 2.0, 3.01, 4.2), 1.1, .5)))
    return fade(norm(room(mix(4., *parts, (.2, .35, norm(choir([261.6, 329.6, 392, 493.9], 3.6, 'u')) * curve(3.6, (0, 0), (.8, 1), (3.6, 0)))), 2.6, 6000, .4), .8), .002, .6)


# ---- the body ----
def squelch(sec=.4, f=300): return band(noise(sec), 90, 1400) * hit(sec, .01, sec / 4) * (1 + np.sin(2 * np.pi * glide(sec, (0, 34), (sec, 14)).cumsum() / SR)) + .7 * tone(glide(sec, (0, f), (sec * .4, f * .45), (sec, f * .8))) * hit(sec, .01, sec / 4)
def shing(f=3100, sec=1.2): return mix(sec, (0, .6, metal(f, sec, (1, 1.34, 1.78, 2.31, 2.9), .38)), (0, 1, sweep(noise(.25), glide(.25, (0, 2500), (.25, 9000)), 1.4) * curve(.25, (0, 0), (.05, 1), (.25, 0))))
def blade(): return norm(room(mix(1.5, (0, .9, norm(squelch(.42))), (.24, .55, norm(shing()))), 1.1, 6000, .22), .85)
def swish(sec=.34, lo=500, hi=3800, peak=.4): return norm(sweep(noise(sec), glide(sec, (0, lo), (sec * peak, hi), (sec, lo * .8)), 1.1)) * curve(sec, (0, 0), (sec * peak, 1), (sec, 0)) ** 1.6
def cut(): return norm(mix(.7, (0, 1, swish(.3, 400, 5200)), (.05, .35, norm(shing(3600, .6)))), .85)
def whirl(): return norm(room(mix(1.2, *[(i * .20, .8 + .1 * i, swish(.36, 260, 3000 + 700 * i, .5)) for i in range(4)], *[(.08 + i * .20, .25, norm(shing(2700 + 300 * i, .5))) for i in range(3)], (0, .5, tone(glide(1., (0, 70), (1., 150))) * curve(1., (0, 0), (.3, 1), (1., 0)))), .8, 5000, .18), .9)
def bullet(): return norm(mix(.32, (0, .9, tone(glide(.16, (0, 1500), (.05, 420), (.16, 170))) * hit(.16, .001, .04)), (0, .7, band(noise(.1), 900, 6000) * hit(.1, .0008, .018)), (.05, .5, norm(squelch(.22, 240)))), .8)
def chains():
    parts = [(0, .8, norm(squelch(.5, 180)))]
    for i in range(26): parts.append((.05 + i * .021 + rng.random() * .012, .16 + .16 * rng.random(), metal(rng.uniform(900, 1900), .22, decay=.05, bright=.95)))
    return norm(room(mix(1.7, *parts, (.62, 1, norm(metal(240, 1.0, decay=.3, bright=.95))), (.62, .9, fall(.6, 140, 48, .12)), (.64, .5, norm(metal(1330, .7, decay=.14)))), 1.2, 4200, .2), .9)
def string(f0, f1, sec): return drive(tone(glide(sec, (0, f0), (sec, f1)), shape='saw') * .5 + tone(glide(sec, (0, f0 * 2.01), (sec, f1 * 2.01))) * .5, 1.6) * hit(sec, .003, sec / 3)
def threads():
    parts = [(i * .055, .35, string(420 + 95 * i, 900 + 130 * i, .5)) for i in range(9)]; tight = sum(tone(glide(3., (0, f), (3., f * 2.6))) for f in (196, 247, 311)) * curve(3., (0, 0), (.6, .5), (2.8, 1), (2.9, 0), (3, 0)) * (1 + .5 * np.sin(2 * np.pi * 9 * T(3.)))
    return norm(room(mix(4., *parts, (0, .20, norm(tight)), *[(.35 + .40 * i, .45, swish(.16, 1500, 7000 + 300 * i)) for i in range(7)], (2.95, 1, norm(shing(2400, 1.)))), 1.3, 6500, .22), .88)
def growl(sec, f0, f1):
    x = tone(glide(sec, (0, f0 * .8), (sec * .3, f0), (sec, f1)) * (1 + .05 * signal.lfilter([.02], [1, -.98], noise(sec)) * 8), shape='saw') + .5 * noise(sec) * (1 + tone(38, sec)); y = sum(k * band(x, c * .8, c * 1.25, 1) for c, k in ((260, 1), (620, .8), (1150, .5), (2500, .22))); return drive(norm(y), 2.6) * curve(sec, (0, 0), (.08, 1), (sec * .6, .8), (sec, 0))
def dragons(): return norm(room(mix(2.6, (0, .9, growl(1.5, 96, 58)), (.12, .5, growl(1.2, 140, 80)), *[(.05 + .1 * i, .32, swish(.4, 200, 2200 + 260 * i)) for i in range(9)], *[(.40 + .10 * i, .5, norm(mix(.2, (0, 1, fall(.2, 260, 80, .04)), (0, .8, band(noise(.05), 1500, 8000) * hit(.05, .001, .01))))) for i in range(9)]), 1.6, 3800, .24), .92)
def flap(sec=.42): return band(noise(sec), 50, 700) * curve(sec, (0, 0), (sec * .35, 1), (sec, 0)) ** 1.5 + .4 * swish(sec, 150, 900)
def wings(): return norm(mix(1.3, (0, .5, norm(squelch(.35, 220))), (.14, .9, norm(flap(.4))), (.62, 1, norm(flap(.46)))), .9)


# ---- the mind ----
def slow():
    """The world runs down like a tape, and a heart beats in what is left."""
    sec = 4.2; d = glide(1.5, (0, 1), (1.5, .07)); x = sum(tone(f * d, shape='saw') for f in (220, 277.2, 329.6)) * curve(1.5, (0, 0), (.03, 1), (1.2, .7), (1.5, 0)); n = sweep(noise(1.5), 5200 * d + 40, .8) * curve(1.5, (0, 0), (.03, 1), (1.5, 0))
    beat = lambda k: mix(.5, (0, 1, fall(.3, 90, 42, .07)), (.17, .7, fall(.3, 80, 38, .07))) * k; tick = metal(2400, .12, decay=.02)
    return fade(norm(room(mix(sec, (0, .6, band(norm(x), None, 2400)), (0, .5, norm(n)), (1.5, .9, beat(1)), (2.8, .8, beat(1)), (2.15, .10, tick), (3.45, .10, tick)), 1.2, 2200, .2), .88), .002, .4)
def afterimage(): return norm(mix(.5, (0, .8, swish(.2, 900, 6500, .25)), (.05, .6, swish(.22, 1200, 8000, .3)), (.02, .35, tone(glide(.22, (0, 1900), (.22, 480))) * hit(.22, .002, .06))), .75)
def vanish(): x = norm(shing(2600, 1.1) + .6 * mix(1.1, (0, 1, norm(choir([440, 659.3], 1.1, 'u')) * curve(1.1, (0, .2), (1.1, 1)))))[::-1]; return fade(norm(room(mix(1.4, (0, .8, x), (.75, .6, breath())), 1.6, 6500, .35), .7), .01, .4)
def breath(sec=.6): return norm(sweep(noise(sec), glide(sec, (0, 1800), (sec, 700)), .8)) * curve(sec, (0, 0), (.1, 1), (sec, 0))
def sense(): p = tone(glide(.5, (0, 1480), (.5, 1240))) * hit(.5, .004, .11); return norm(room(mix(2.2, (0, 1, p), (.34, .42, band(p, None, 1600)), (.68, .2, band(p, None, 1300)), (1.02, .1, p), (0, .5, fall(.5, 110, 55, .1))), 2., 3600, .35), .75)
def rise():
    sec = 5.; return fade(norm(drive(norm(mix(sec, (0, .7, norm(pull())), (1.02, 1.1, fall(2.6, 160, 30, .8)), (1., .8, roar(4., glide(4., (0, 6000), (.6, 1500), (4., 140)), (0, 0), (.02, 1), (.8, .5), (4., 0))), (1.05, .45, norm(choir([110, 164.8, 220, 261.6, 329.6], 3.9, 'a')) * curve(3.9, (0, 0), (.08, 1), (1.6, .6), (3.9, 0))), (1., .3, norm(crack())))), 1.6)), .002, .7)
def cocoon():
    sec = 3.; b = mix(sec, *[(at, k, fall(.4, 74, 36, .09)) for at, k in ((.1, 1), (.38, .7), (1.6, 1), (1.88, .7))]); w = band(noise(sec), 60, 260) * (.5 + .5 * np.sin(2 * np.pi * T(sec) / sec * 2)); return fade(norm(band(b, None, 300) + .16 * norm(w) + .10 * norm(squelch(3., 90)), .8), .05, .1)
def latent(): return norm(room(mix(1.7, (0, .7, tone(glide(.9, (0, 70), (.9, 210)), shape='saw') * curve(.9, (0, 0), (.85, 1), (.9, 0)) * .5), (0, .5, sweep(noise(.9), glide(.9, (0, 200), (.9, 4200)), .9) * curve(.9, (0, 0), (.86, 1), (.9, 0))), (.88, 1, fall(.8, 170, 44, .2)), (.88, .3, norm(metal(620, .8, decay=.2)))), 1.2, 4200, .22), .88)
def hush(): return fade(norm(room(mix(1.8, (0, .8, norm(pull()) * .7), (1.0, .5, metal(1318, .8, (1, 2, 3.01), .3))), 2.2, 5000, .3), .65), .01, .5)
def ready(): return norm(room(mix(.9, (0, .8, metal(1568, .9, (1, 2.0, 3.0, 4.2), .3, .6)), (.09, .6, metal(2093, .8, (1, 2.0, 3.0), .3, .6))), 1.4, 7000, .3), .6)


# how far each can be heard, in blocks, and what the captions say
SOUNDS = {'voice_i': (96, 'Somebody declares: I...'), 'voice_am': (96, 'Somebody declares: AM...'), 'voice_range': (96, 'Somebody explains: the all-range...'), 'whisper': (96, 'A whisper: atomic'),
    'charge': (40, 'Light gathers'), 'pull': (64, 'Everything goes quiet'), 'atomic': (220, 'Atomic'), 'box': (80, 'A box of light closes'), 'box_blast': (110, 'Light beats against walls'), 'release': (640, 'The land tears open'), 'heal': (48, 'Light heals'),
    'blade': (24, 'Slime hardens'), 'cut': (24, 'Slime blade cuts'), 'whirl': (32, 'Slime blade whirls'), 'bullet': (32, 'Slime shoots'), 'chains': (40, 'Chains close'), 'threads': (40, 'Threads tighten'), 'dragons': (56, 'Dragons of slime bite'), 'wings': (24, 'Slime wings open'),
    'slow': (32, 'The world slows down'), 'afterimage': (24, 'Something was here'), 'vanish': (16, 'Somebody vanishes'), 'sense': (24, 'Magic feels around'), 'rise': (128, 'Something wakes up'), 'cocoon': (20, 'A heart beats in slime'), 'latent': (32, 'Hidden strength stirs'), 'hush': (24, 'A light goes out'), 'ready': (24, 'The light is ready')}

if __name__ == '__main__':
    folder = OUT / 'sounds/shadow'; folder.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or SOUNDS:
        rng = np.random.default_rng(sum(map(ord, name))); x = globals()[name](); x = np.clip(x, -1, 1)
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '4', '-map_metadata', '-1', str(folder / (name + '.ogg'))], input=x.astype(np.float32).tobytes(), check=True)
        print(f'{name}: {len(x) / SR:.2f} s, {(folder / (name + ".ogg")).stat().st_size // 1024} KB, loudness {np.sqrt((x ** 2).mean()):.3f}', flush=True)
    book = {f'shadow.{n}': {'subtitle': f'subtitles.tensura_hearthwright.shadow.{n}', 'sounds': [{'name': f'tensura_hearthwright:shadow/{n}', 'attenuation_distance': far, **({'stream': True} if n == 'release' else {})}]} for n, (far, _) in SOUNDS.items()}
    path = OUT / 'sounds.json'; old = json.loads(path.read_text()) if path.exists() else {}; old = {k: v for k, v in old.items() if not k.startswith('shadow.')}; old.update(book); path.write_text(json.dumps(old, indent=2) + '\n')
