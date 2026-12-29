#!/usr/bin/env python3
"""Verify the independently built pack and reproduce its exact published archive.
Refuse publication if an extracted file differs from the tested package. ZIP serialization may differ across zlib versions.
"""
import hashlib,json,pathlib,sys,zipfile
root=pathlib.Path('.')
generated=root/'build/voicepacks/dialogs-ru.zip'
output=root/'build/voicepacks/dialogs-ru-pinned.zip'
manifest=(root/'packaging/dialogs-ru-v1.sha256.txt').read_bytes()
metadata=json.loads((root/'packaging/dialogs-ru-v1.zip-metadata.json').read_text())
expected=dict((p,h) for h,p in (line.split('  ',1) for line in manifest.decode().splitlines() if line))
with zipfile.ZipFile(generated) as z,zipfile.ZipFile(output,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=5) as dest:
 assert set(z.namelist())==set(expected)|{'sha256.txt'},'Unexpected model-pack layout'
 for meta in metadata:
  name=meta['name']; data=z.read(name)
  assert data==manifest if name=='sha256.txt' else hashlib.sha256(data).hexdigest()==expected[name], f'Model asset mismatch: {name}'
  info=zipfile.ZipInfo(name,tuple(meta['date_time']));info.external_attr=meta['external_attr'];info.create_system=meta['create_system'];info.compress_type=zipfile.ZIP_DEFLATED
  dest.writestr(info,data,compress_type=zipfile.ZIP_DEFLATED,compresslevel=5)
digest=hashlib.sha256(output.read_bytes()).hexdigest()
print('Exact pinned model files verified. ZIP size:',output.stat().st_size,'SHA-256:',digest)
