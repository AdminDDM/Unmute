"""Local Mat-TTS worker, using framed stdin/stdout only. No chat text or speech leaves this process."""
import os, sys, struct, json, pathlib, mmap, re

ROOT = pathlib.Path(__file__).resolve().parent
# Keep the binary protocol separate from all library log messages.
wire_out = sys.stdout.buffer
wire_in = sys.stdin.buffer
sys.stdout = sys.stderr
os.environ.update(HF_HUB_OFFLINE='1', TRANSFORMERS_OFFLINE='1', HF_DATASETS_OFFLINE='1', OMP_WAIT_POLICY='PASSIVE', OPENBLAS_NUM_THREADS='2', MKL_NUM_THREADS='2', OMP_NUM_THREADS='2')
sys.path[:0] = [str(ROOT / 'site'), str(ROOT / 'model')]


def send(status, data=b''):
    wire_out.write(struct.pack('!II', status, len(data)))
    wire_out.write(data)
    wire_out.flush()


def read_exact(size):
    payload = bytearray()
    while len(payload) < size:
        part = wire_in.read(size - len(payload))
        if not part:
            raise EOFError
        payload.extend(part)
    return bytes(payload)


class Stress:
    """Optional offline RUAccent MIT dictionary, no online accentizer. Binary-search UTF-8 words."""
    def __init__(self):
        self.dictionary = None
        self.offsets = None
        base = ROOT / 'accent'
        if (base / 'accents.tsv').is_file() and (base / 'accents.idx').is_file():
            with open(base / 'accents.tsv', 'rb') as f:
                self.dictionary = mmap.mmap(f.fileno(), 0, access=mmap.ACCESS_READ)
            with open(base / 'accents.idx', 'rb') as f:
                self.offsets = mmap.mmap(f.fileno(), 0, access=mmap.ACCESS_READ)
        import gzip
        self.yo = {}
        if (base / 'yo_words.json.gz').is_file():
            with gzip.open(base / 'yo_words.json.gz', 'rt', encoding='utf-8') as f:
                self.yo = json.load(f)

    def lookup(self, word):
        if self.dictionary is None:
            return None
        key = word.encode('utf-8')
        low, high = 0, len(self.offsets)//4-1
        while low <= high:
            m = (low+high)//2
            pos = struct.unpack_from('!I', self.offsets, m*4)[0]
            end = self.dictionary.find(b'\t', pos)
            candidate = self.dictionary[pos:end]
            if candidate == key:
                finish = self.dictionary.find(b'\n', end+1)
                return self.dictionary[end+1:finish].decode('utf-8')
            if candidate < key:
                low = m+1
            else:
                high = m-1
        return None

    def apply(self, text):
        from mat_tts.phonemizer_base import CUSTOM_STRESS_DICT
        def word(m):
            w = m.group()
            if '+' in w:
                return w
            w = self.yo.get(w, w)
            if '+' in w:
                return w
            custom = CUSTOM_STRESS_DICT.get(w)
            if custom and custom.replace('+', '') == w:
                return custom
            hit = self.lookup(w)
            if hit:
                return hit
            # Stress single-vowel standalone content words and unusual chat syllables.
            if w not in ('в', 'к', 'с', 'из', 'на', 'за', 'до', 'по', 'от', 'об', 'о', 'у', 'и', 'а', 'не', 'ли', 'же', 'бы', 'но', 'да', 'что'):
                vowels = list(re.finditer('[аеёиоуыэюя]', w))
                if len(vowels) == 1:
                    p = vowels[0].start()
                    return w[:p] + '+' + w[p:]
            return w
        return re.sub(r'[а-яё+]+', word, text.lower())


def main():
    import numpy as np
    import torch
    from scipy.signal import resample_poly
    from infer import MatTTSv3Synthesizer
    torch.set_num_threads(2)
    torch.set_num_interop_threads(1)
    # The optional download supplies exact model weights and all runtime dependencies.
    s = MatTTSv3Synthesizer.from_pretrained(precision='int8', local_dir=ROOT/'model', device='cpu', use_runorm=False, use_ruaccent=False)
    stress = Stress()
    voice = s.prepare_voice(voice_seed=5005, gender='female')
    send(0)
    while True:
        try:
            size = struct.unpack('!I', read_exact(4))[0]
            if not (0 < size <= 65536):
                raise ValueError('bad request size')
            request = json.loads(read_exact(size).decode('utf-8'))
        except EOFError:
            break
        except Exception:
            send(1, b'Invalid local synthesis request')
            break
        try:
            text = request['text']
            if not isinstance(text, str) or not text.strip() or len(text) > 1024:
                raise ValueError('bad text')
            if request.get('stress', True):
                text = stress.apply(text)
            speed = min(2.0, max(0.5, float(request.get('speed', 1.0))))
            # The fixed voice preserves identity; low variation is reproducible.
            seed = 42 if float(request.get('variation', 0)) <= 0 else int.from_bytes(os.urandom(4), 'little')
            with torch.inference_mode():
                wav, _, _ = s.synthesize(text, voice=voice, n_candidates=1, cfm_steps=4, speed=speed, seed=seed)
            # Share the previous engine's DSP and sample-boundary smoothing in Java.
            wav = np.asarray(wav, dtype=np.float32)
            if wav.ndim != 1 or not wav.size or wav.size > 24000*120 or not np.isfinite(wav).all():
                raise ValueError('invalid audio')
            samples = resample_poly(wav, 147, 160).astype('<f4')
            send(0, samples.tobytes())
        except Exception as exc:
            if os.environ.get('UNMUTE_MAT_SMOKE') == '1':
                import traceback
                traceback.print_exc(file=sys.stderr)
            send(1, ('Mat-TTS synthesis failed: ' + type(exc).__name__).encode('utf-8'))


if __name__ == '__main__':
    try:
        main()
    except Exception as e:
        if os.environ.get('UNMUTE_MAT_SMOKE') == '1':
            import traceback
            traceback.print_exc(file=sys.stderr)
        missing = (' (' + e.name + ')') if isinstance(e, (ImportError, ModuleNotFoundError)) and e.name else ''
        send(1, ('Mat-TTS initialization failed: ' + type(e).__name__ + missing).encode('utf-8'))
        raise SystemExit(1)
