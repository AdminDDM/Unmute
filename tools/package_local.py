#!/usr/bin/env python3
import pathlib,zipfile,json
root=pathlib.Path('.')
version=json.loads((root/'src/main/resources/fabric.mod.json').read_text())['version']
out=root/f'build/libs/unmute-{version}-mc26.1.2.jar'
out.parent.mkdir(parents=True,exist_ok=True)
with zipfile.ZipFile(out,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=9) as z:
 dirs={str(parent)+'/' for folder in ('build/classes','src/main/resources') for p in (root/folder).rglob('*') if p.is_file() for parent in p.relative_to(root/folder).parents if str(parent)!='.'}
 for directory in sorted(dirs):z.writestr(directory,b'')
 for folder in ('build/classes','src/main/resources'):
  base=root/folder
  for p in sorted(base.rglob('*')):
   if p.is_file():z.write(p,p.relative_to(base).as_posix())
print(out,out.stat().st_size)
