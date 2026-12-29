import json,urllib.request,pathlib,hashlib,concurrent.futures,zipfile,os
base=pathlib.Path('.tools/game');base.mkdir(parents=True,exist_ok=True)
def get(url,path,sha=None):
 p=base/path;p.parent.mkdir(parents=True,exist_ok=True)
 if p.exists() and (sha is None or hashlib.sha1(p.read_bytes()).hexdigest()==sha):return p
 data=urllib.request.urlopen(url,timeout=60).read()
 if sha and hashlib.sha1(data).hexdigest()!=sha:raise ValueError('bad hash '+str(p))
 p.write_bytes(data);return p
v=json.load(urllib.request.urlopen('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'));entry=next(i for i in v['versions'] if i['id']=='26.1.2');m=json.load(urllib.request.urlopen(entry['url']));(base/'manifest.json').write_text(json.dumps(m));tasks=[]
for k in ['client','server']:
 d=m['downloads'][k]; tasks.append((d['url'],pathlib.Path(k+'.jar'),d['sha1']))
for l in m['libraries']:
 if not all(r.get('action')=='allow' for r in l.get('rules',[]) if r.get('os',{}).get('name') in (None,'linux')):continue
 if l.get('rules') and not any(r.get('os',{}).get('name') in (None,'linux') and r.get('action')=='allow' for r in l['rules']):continue
 d=l.get('downloads',{}).get('artifact');
 if d: tasks.append((d['url'],pathlib.Path('libraries')/d['path'],d.get('sha1')))
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
 for p in pool.map(lambda t:get(*t),tasks):print(p,flush=True)
print('game libraries downloaded')
