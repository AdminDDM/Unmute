"""Run actual CPU inference in an installed pack, validate protocol and audio."""
import json, os, pathlib, struct, subprocess, sys, time, wave

if hasattr(sys.stdout,"reconfigure"):sys.stdout.reconfigure(encoding="utf-8",errors="backslashreplace")
pack = pathlib.Path(sys.argv[1]).absolute()
py = pack / ('python/python.exe' if os.name == 'nt' else 'python/bin/python3')
cmd = [str(py if py.is_file() else pathlib.Path(sys.executable)), '-I', '-B', '-u', str(pack/'worker.py')]
# Only synthetic public test phrases; production suppresses all Python stderr.
env = dict(os.environ, UNMUTE_MAT_SMOKE='1')
with subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE, env=env) as p:
    def response():
        head = p.stdout.read(8)
        if len(head) != 8:
            raise RuntimeError('invalid worker response; see traceback above')
        status, n = struct.unpack('!II', head)
        payload = p.stdout.read(n)
        assert len(payload) == n
        if status:
            raise RuntimeError(payload.decode())
        return payload
    assert not response()
    for i, phrase in enumerate(['м+я.', 'н+у б+о.', '+оля, дур+ак.', 'мен+я зов+ут +олинт, пр+ивет!']):
        payload = json.dumps(dict(text=phrase, speed=1, variation=0, stress=True)).encode()
        p.stdin.write(struct.pack('!I', len(payload)) + payload); p.stdin.flush()
        t = time.monotonic()
        audio = response()
        samples = struct.unpack('<' + str(len(audio)//4)+'f', audio)
        assert len(samples) > 2500 and all(-2 < x < 2 for x in samples) and max(map(abs,samples))>0.01
        print(f'{phrase}: {len(samples)/22050:.2f}s audio; synthesis {time.monotonic()-t:.2f}s',flush=True)
        if len(sys.argv)>2:
            target=pathlib.Path(sys.argv[2]);target.mkdir(parents=True,exist_ok=True)
            with wave.open(str(target/f'mat-{i}.wav'),'wb') as w:
                w.setparams((1,2,22050,0,'NONE','not compressed'));w.writeframes(struct.pack('<'+str(len(samples))+'h',*[round(max(-1,min(1,x))*32767) for x in samples]))
    p.stdin.close(); assert p.wait(timeout=15)==0
