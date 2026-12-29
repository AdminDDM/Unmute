#!/usr/bin/env python3
import pathlib,zipfile
root=pathlib.Path('.')
out=root/'build/libs/unmute-0.1.0-alpha.2-mc26.1.2.jar'
out.parent.mkdir(parents=True,exist_ok=True)
with zipfile.ZipFile(out,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=9) as z:
 for folder in ('build/classes','src/main/resources'):
  base=root/folder
  for p in sorted(base.rglob('*')):
   if p.is_file():z.write(p,p.relative_to(base).as_posix())
print(out,out.stat().st_size)
