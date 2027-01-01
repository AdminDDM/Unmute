#!/usr/bin/env python3
"""Download the game assets necessary to launch the QA client, excluding music."""
import hashlib,concurrent.futures,urllib.request,pathlib,json,sys
root=pathlib.Path('.').resolve()
v=sys.argv[1]
m=json.loads((root/'.tools/ports'/v/'game/manifest.json').read_text())
d=m['assetIndex'];base=root/'.tools/game/assets'
index=base/'indexes'/f"{d['id']}.json"
def fetch(url,p,expected):
 p.parent.mkdir(parents=True,exist_ok=True)
 if p.exists() and hashlib.sha1(p.read_bytes()).hexdigest()==expected:return
 data=urllib.request.urlopen(url,timeout=60).read()
 if hashlib.sha1(data).hexdigest()!=expected:raise RuntimeError('checksum '+str(p))
 p.write_bytes(data)
fetch(d['url'],index,d['sha1'])
items=json.loads(index.read_text())['objects']
objects={x['hash'] for k,x in items.items() if not (k.startswith('minecraft/sounds/music') or '/music/' in k or '/records/' in k)}
def obj(h):fetch('https://resources.download.minecraft.net/'+h[:2]+'/'+h,base/'objects'/h[:2]/h,h)
with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:list(pool.map(obj,objects))
print(v,'non-music objects',len(objects))
