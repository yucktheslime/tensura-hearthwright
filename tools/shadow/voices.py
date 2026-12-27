"""Candidates for the words of the Atomics. Runs on the build machine: python tools/shadow/voices.py. Writes out/*.wav and what a listener made of machines hears in them."""
import sys, time, traceback
import numpy as np, soundfile as sf
T0 = time.time(); made = []
def keep(name, x, sr):
    x = np.asarray(x, np.float32).squeeze(); x = x / max(1e-6, np.abs(x).max()) * .9; sf.write(f'out/{name}.wav', x, sr); made.append(name); print(f'{time.time()-T0:5.0f}s {name} {len(x)/sr:.2f}s', flush=True)
ANGER = "You dare to stand before me? I have had enough of this! Every single one of you will kneel, and you will kneel right now! Do you hear me?"
LESSON = "Listen closely, because I will only explain this once. It is really not that difficult, but I understand that for somebody like you, it might be."
REFS = ['am_onyx', 'am_fenrir', 'bm_george']
try:
    from kokoro_onnx import Kokoro
    k = Kokoro('models/kokoro.onnx', 'models/voices.bin'); print('kokoro voices', [v for v in k.get_voices() if v[1] == 'm'])
    for v in REFS + ['am_michael', 'bm_lewis', 'bm_fable']:
        lang = 'en-gb' if v[0] == 'b' else 'en-us'
        for tag, text, speed in (('iam', 'I AM!', .8), ('range', 'The all range.', .85), ('atomic', 'Atomic.', .8)): x, sr = k.create(text, voice=v, speed=speed, lang=lang); keep(f'k_{v}_{tag}', x, sr)
    for v in REFS:
        lang = 'en-gb' if v[0] == 'b' else 'en-us'
        x, sr = k.create(ANGER, voice=v, speed=1.1, lang=lang); keep(f'ref_{v}_anger', x, sr); x, sr = k.create(LESSON, voice=v, speed=.9, lang=lang); keep(f'ref_{v}_lesson', x, sr)
except Exception: traceback.print_exc()
try:
    import torch; torch.set_num_threads(4)
    from chatterbox.tts import ChatterboxTTS
    m = ChatterboxTTS.from_pretrained(device='cpu'); print(f'{time.time()-T0:.0f}s chatterbox ready', flush=True)
    for v in REFS:
        for seed in range(3):
            for ex in (1.0, 1.7):
                if time.time() - T0 > 1500: break
                torch.manual_seed(seed); keep(f'c_{v}_iam_{ex}_{seed}', m.generate('I... AM!', audio_prompt_path=f'out/ref_{v}_anger.wav', exaggeration=ex, cfg_weight=.35, temperature=.8).cpu().numpy(), m.sr)
        for seed in range(2):
            if time.time() - T0 > 1800: break
            torch.manual_seed(seed); keep(f'c_{v}_range_{seed}', m.generate('The all range.', audio_prompt_path=f'out/ref_{v}_lesson.wav', exaggeration=.6, cfg_weight=.5, temperature=.7).cpu().numpy(), m.sr)
except Exception: traceback.print_exc()
import glob, os, scipy.signal as ss
old = sorted(glob.glob('src/main/resources/assets/tensura_hearthwright/sounds/shadow/*.ogg')); old = [f for f in old if 'voice_' in f or 'whisper' in f]
def load16(f):
    x, sr = sf.read(f, dtype='float32'); x = x if x.ndim == 1 else x.mean(1); return ss.resample_poly(x, 16000, sr).astype(np.float32)
try:
    from faster_whisper import WhisperModel
    w = WhisperModel('small.en', device='cpu', compute_type='int8')
except Exception: traceback.print_exc(); w = None
try:
    from transformers import pipeline
    e = pipeline('audio-classification', model='superb/wav2vec2-base-superb-er')
except Exception: traceback.print_exc(); e = None
for f in old + [f'out/{n}.wav' for n in made if not n.startswith('ref')]:
    x = load16(f); heard = feel = '?'
    try: heard = ' '.join(s.text.strip() + f' ({np.exp(s.avg_logprob):.2f})' for s in w.transcribe(np.concatenate([np.zeros(8000, np.float32), x, np.zeros(8000, np.float32)]), language='en', beam_size=5)[0])
    except Exception as q: heard = repr(q)[:80]
    try: feel = ' '.join(f"{r['label']} {r['score']:.2f}" for r in e({'raw': x if len(x) > 8000 else np.pad(x, (0, 8000 - len(x))), 'sampling_rate': 16000}))
    except Exception as q: feel = repr(q)[:80]
    print(f'{os.path.basename(f):32} {len(x)/16000:.2f}s | {heard} | {feel}', flush=True)
