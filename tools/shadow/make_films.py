"""Films every move of the Shadow Slime with its sounds: python3 tools/shadow/make_films.py <classes of Film> <folder> [clip ...]"""
import importlib.util
import pathlib
import subprocess
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location('make_sounds', HERE / 'make_sounds.py'); S = importlib.util.module_from_spec(spec); spec.loader.exec_module(S)
ASSETS = S.OUT
W, H, FPS = 960, 540, 24
CLIPS = 'release atomic box slime awakening blade whirl bullets chains threads dragons wings slow afterimage vanish sense heal'.split()
EXTRA = {'blade_soft': lambda: S.norm(S.squelch(.30, 260), .8), 'wings_flap': lambda: S.norm(S.flap(.46), .9), 'slow_heart': lambda: S.norm(S.mix(3., *[(1.3 * i, 1, S.fall(.3, 90, 42, .07)) for i in range(3)], *[(1.3 * i + .17, .7, S.fall(.3, 80, 38, .07)) for i in range(3)]))}

def load(name):
    if name in EXTRA: return EXTRA[name]()
    raw = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', str(ASSETS / f'sounds/shadow/{name}.ogg'), '-ac', '1', '-ar', str(S.SR), '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).astype(float)

out = pathlib.Path(sys.argv[2]); out.mkdir(parents=True, exist_ok=True)
for clip in sys.argv[3:] or CLIPS:
    raw = out / f'{clip}.rgb'; heard = subprocess.run(['java', f'-Dw={W}', f'-Dh={H}', f'-Dfps={FPS}', '-cp', sys.argv[1], 'Film', str(ASSETS / 'textures'), clip, str(raw)], capture_output=True, text=True, check=True).stdout
    sec = raw.stat().st_size / (W * H * 3) / FPS; track = np.zeros(int((sec + .02) * S.SR)); quiet = 1.
    for line in heard.strip().splitlines():
        tick, name, loud, pitch = line.split(); x = load(name); pitch = float(pitch); i = int(float(tick) / 20 * S.SR)
        if pitch != 1: x = np.interp(np.arange(0, len(x) - 1, pitch), np.arange(len(x)), x)
        x = x * float(loud); n = min(len(x), len(track) - i)
        if n > 0: track[i:i + n] += x[:n]
        if name == 'voice_i': track[i - int(.1 * S.SR):] *= np.interp(np.arange(len(track) - i + int(.1 * S.SR)), [0, .3 * S.SR], [1, .45])   # the hum steps back for the words
        if name == 'pull': j = i + int(.97 * S.SR); k = int(.03 * S.SR); track[j:] *= np.interp(np.arange(len(track) - j), [0, k], [1, .04])          # and is cut off for the pause
    track = np.tanh(track * .95); track[-int(.35 * S.SR):] *= np.linspace(1, 0, int(.35 * S.SR))
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS), '-i', str(raw), '-f', 'f32le', '-ar', str(S.SR), '-ac', '1', '-i', '-', '-c:v', 'libx264', '-preset', 'slow', '-crf', '26', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '144k', '-shortest', '-movflags', '+faststart', str(out / f'{clip}.mp4')], input=track.astype(np.float32).tobytes(), check=True)
    raw.unlink(); print(clip, f'{sec:.1f} s', (out / f'{clip}.mp4').stat().st_size // 1024, 'KB', flush=True)
