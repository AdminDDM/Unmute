#!/usr/bin/env python3
"""Build optional Mat-TTS packs for the current host and verify exact upstream inputs.
Run on the actual native OS, then run smoke_mat_pack.py before publishing.
"""
import argparse, concurrent.futures, gzip, hashlib, json, os, pathlib, shutil, struct, subprocess, sys, tarfile, zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
META = ROOT/'packaging/mat'
MODEL_REV = '221edba97e34718eef57f7ed257f6c8002f7acfe'
ACCENT_REV = 'b78ae5ea1e62beaf138bed1865cd8c3b0b5ca855'
PYTHON_BASE = 'https://github.com/astral-sh/python-build-standalone/releases/download/20251014/'
RUNTIMES = {
    'linux-x64': ('x86_64-unknown-linux-gnu','c74addcd1b033a6e4d60ead3ab47fcc995569027e01d3061c4a934f363c4a0cf'),
    'windows-x64': ('x86_64-pc-windows-msvc','3c8b9b10a933909c98b9916297e2093b24a9c2abaa23df1c2622c2bfe052cb94'),
}


def digest(file):
    with file.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()


def download(url, out, sha, n=None):
    out.parent.mkdir(parents=True,exist_ok=True)
    if out.is_file() and (n is None or out.stat().st_size==n) and digest(out)==sha:
        return
    temp = out.with_suffix(out.suffix+'.tmp')
    subprocess.run(['curl','-fLsS','--retry','3','--max-time','600','-o',str(temp),url],check=True)
    if (n is not None and temp.stat().st_size!=n) or digest(temp)!=sha:
        temp.unlink(missing_ok=True)
        raise RuntimeError(f'Checksum failed: {url}')
    temp.replace(out)


def make_accent(pack, workspace):
    base=f'https://huggingface.co/ruaccent/accentuator/resolve/{ACCENT_REV}/dictionary/'
    dictionary=workspace/'accents.json.gz'
    download(base+'accents.json.gz',dictionary,'aa460ebba90de00fbbf3d41d121961f605b98667e45efb7920f127473b15515e')
    dest=pack/'accent'; dest.mkdir(parents=True,exist_ok=True)
    download(base+'yo_words.json.gz',dest/'yo_words.json.gz','a19fa89a964a0691d9fe4ee384783e3934904891843d8f59a1c480d67947a82a')
    with gzip.open(dictionary,'rt',encoding='utf-8') as f:
        entries=json.load(f)
    offset=0
    with (dest/'accents.tsv').open('wb') as f,(dest/'accents.idx').open('wb') as ix:
        for word,value in sorted(entries.items()):
            b=(word+'\t'+value+'\n').encode();ix.write(struct.pack('!I',offset));f.write(b);offset+=len(b)
    assert digest(dest/'accents.tsv')=='4d055bd4422374f1366608697b025bb9def131de840501527fa043590c788a10'
    assert digest(dest/'accents.idx')=='17481c3bde7de76a9ad7a78628b260863674b8f48677a3cc71ceed13e7adb149'
    (pack/'licenses').mkdir(exist_ok=True)
    shutil.copyfile(ROOT/'licenses/RUAccent-MIT.txt',pack/'licenses/RUAccent-MIT.txt')


def make_model(pack,local_model):
    files=json.loads((META/'model-files.json').read_text())
    base=f'https://huggingface.co/matreek/mat-tts-v3/resolve/{MODEL_REV}/'
    def get(item):
        name, meta=item; dest=pack/'model'/name
        if local_model:
            dest.parent.mkdir(parents=True,exist_ok=True)
            shutil.copyfile(local_model/name,dest)
            if dest.stat().st_size!=meta['bytes'] or digest(dest)!=meta['sha256']:
                raise RuntimeError(f'Local model checksum mismatch: {name}')
        else:
            download(base+name+'?download=true',dest,meta['sha256'],meta['bytes'])
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as executor:
        list(executor.map(get,files.items()))
    (pack/'licenses').mkdir(exist_ok=True)
    shutil.copyfile(pack/'model/LICENSE',pack/'licenses/Mat-TTS-v3-OpenRAIL.txt')


def install_python(pack,workspace,platform):
    arch,sha=RUNTIMES[platform]
    tar=workspace/'python.tar.gz'
    download(PYTHON_BASE+f'cpython-3.12.12+20251014-{arch}-install_only_stripped.tar.gz',tar,sha)
    with tarfile.open(tar) as f:
        f.extractall(pack,filter='data')
    # Python includes non-runtime development/test/share assets and terminfo symlinks.
    runtime=pack/'python'
    for sub in ('share','include','Scripts','lib/python3.12/test','Lib/test','lib/pkgconfig'):
        p=runtime/sub
        if p.is_dir():shutil.rmtree(p)
    # ZIP consumers create regular files: make runtime symlinks real and self-contained.
    for p in runtime.rglob('*'):
        if p.is_symlink():
            if p.resolve().is_file():
                content=p.resolve().read_bytes();mode=p.resolve().stat().st_mode;p.unlink();p.write_bytes(content);p.chmod(mode)
            elif not p.exists():p.unlink()
            else:raise RuntimeError('Unexpected Python directory symlink')
    return runtime/('python.exe' if platform.startswith('windows') else 'bin/python3')


def install_packages(py,pack):
    pip=[str(py),'-m','pip','install','--disable-pip-version-check','--no-cache-dir','--no-compile','--target',str(pack/'site')]
    subprocess.run(pip+['--index-url','https://download.pytorch.org/whl/cpu','torch==2.8.0+cpu'],check=True)
    # Core deps are pinned to a stable, prebuilt cross-platform CPython 3.12 set.
    subprocess.run(pip+['numpy==2.2.6','scipy==1.15.3','safetensors==0.6.2','soundfile==0.13.1','PyYAML==6.0.2','huggingface_hub==0.34.4','onnxruntime==1.20.1'],check=True)
    subprocess.run(pip+['--no-deps','vocos==0.1.0'],check=True)


def files_to_pack(pack):
    return sorted(p for p in pack.rglob('*') if p.is_file() and '__pycache__' not in p.parts and p.suffix!='.pyc' and p.name!='sha256.txt')


def archive(pack,out):
    paths=files_to_pack(pack)
    # No generated bytecode in an installed pack; integrity check is exact.
    with (pack/'sha256.txt').open('w',encoding='utf-8',newline='\n') as f:
        for p in paths:f.write(f'{digest(p)}  {p.relative_to(pack).as_posix()}\n')
    out.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED,compresslevel=3,allowZip64=True) as z:
        for p in paths+[pack/'sha256.txt']:
            z.write(p,p.relative_to(pack).as_posix())
    print(f'{out}: {out.stat().st_size} bytes, SHA256 {digest(out)}',flush=True)


def main():
    args=argparse.ArgumentParser()
    args.add_argument('--platform',choices=RUNTIMES,default='windows-x64' if os.name=='nt' else 'linux-x64')
    args.add_argument('--workspace',type=pathlib.Path,default=ROOT/'build/mat-work')
    args.add_argument('--output',type=pathlib.Path,default=ROOT/'build/mat-release')
    args.add_argument('--local-model',type=pathlib.Path)
    args.add_argument('--existing-pack',type=pathlib.Path,help='Archive a prepared and verified local pack directory')
    a=args.parse_args(); workspace=a.workspace.absolute()
    if a.existing_pack:
        archive(a.existing_pack.absolute(),a.output/f'mat-{a.platform}.zip');return
    pack=workspace/'pack';pack.mkdir(parents=True,exist_ok=True)
    py=install_python(pack,workspace,a.platform)
    install_packages(py,pack)
    make_model(pack,a.local_model)
    make_accent(pack,workspace)
    shutil.copyfile(META/'worker.py',pack/'worker.py')
    # Test native runtime and actual synthesis before ever archiving.
    subprocess.run([sys.executable,str(ROOT/'tools/smoke_mat_pack.py'),str(pack)],check=True,timeout=600)
    archive(pack,a.output/f'mat-{a.platform}.zip')


if __name__=='__main__':main()
