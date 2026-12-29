#!/usr/bin/env python3
import json,pathlib,zipfile,io
root=pathlib.Path('.');out=root/'build/libs/unmute-0.1.0-alpha.1-mc26.1.2.jar';out.parent.mkdir(parents=True,exist_ok=True)
# No remapping needed in 26.1.2 (official Mojang names in the distributed game).
# Fabric nested library metadata equivalent to Loom include for the Java ONNX dependency.
buf=io.BytesIO()
with zipfile.ZipFile('.tools/deps/onnxruntime.jar') as src,zipfile.ZipFile(buf,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=2) as dst:
 for n in src.namelist():
  if n.upper().startswith('META-INF/') and n.upper().endswith(('.SF','.RSA','.DSA')):continue
  dst.writestr(n,src.read(n))
 dst.writestr('fabric.mod.json',json.dumps({'schemaVersion':1,'id':'unmute_onnxruntime','version':'1.20.0','name':'ONNX Runtime for Unmute','environment':'client','license':'Apache-2.0'}))
with zipfile.ZipFile(out,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=2) as z:
 for p in (root/'build/classes').rglob('*.class'):z.write(p,p.relative_to(root/'build/classes').as_posix())
 for p in (root/'src/main/resources').rglob('*'):
  if p.is_file() and p.name!='fabric.mod.json':z.write(p,p.relative_to(root/'src/main/resources').as_posix())
 meta=json.loads((root/'src/main/resources/fabric.mod.json').read_text());meta['jars']=[{'file':'META-INF/jars/onnxruntime.jar'}];z.writestr('fabric.mod.json',json.dumps(meta));z.writestr('META-INF/jars/onnxruntime.jar',buf.getvalue(),compress_type=zipfile.ZIP_STORED);z.write('build/voicepacks/dialogs-ru.zip','voicepacks/dialogs-ru.zip',compress_type=zipfile.ZIP_STORED)
print(out,out.stat().st_size)
