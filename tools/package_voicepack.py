#!/usr/bin/env python3
"""Package verified ONNX data, RUAccent dictionaries and notices (never samples/user speech)."""
import pathlib,zipfile,hashlib,sys
root=pathlib.Path(sys.argv[1] if len(sys.argv)>1 else 'model-pack');out=pathlib.Path(sys.argv[2] if len(sys.argv)>2 else 'build/voicepacks/dialogs-ru.zip');out.parent.mkdir(parents=True,exist_ok=True)
paths=[root/'dialogs-ru.onnx',root/'symbols.txt',root/'accent/accents.idx',root/'accent/accents.tsv']
paths += [p for p in (root/'accent').rglob('*') if p.is_file() and (p.suffix in ('.onnx','.json','.txt','.gz')) and p.name!='accents.json.gz']
paths += [p for p in (root/'licenses').glob('*') if p.is_file()]
assert len(paths)>12 and all(p.is_file() for p in paths)
with zipfile.ZipFile(out,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=5) as z:
 checks=[]
 for p in sorted(set(paths)):
  name=p.relative_to(root).as_posix();h=hashlib.sha256();
  with p.open('rb') as f:
   for b in iter(lambda:f.read(1024*1024),b''):h.update(b)
  checks.append(h.hexdigest()+'  '+name);z.write(p,name)
 z.writestr('sha256.txt','\n'.join(checks)+'\n')
print(out, out.stat().st_size)
