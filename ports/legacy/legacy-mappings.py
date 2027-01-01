"""Generate Tiny v2 official/named/intermediary maps from Mojang and Fabric mappings."""
import pathlib, re, zipfile, sys
base=pathlib.Path(sys.argv[1]) if len(sys.argv)>1 else pathlib.Path(".")
pro=(base/'game/client_mappings.txt').read_text().splitlines()
C={}
for l in pro:
 if l and not l[0].isspace() and not l.startswith('#') and l.endswith(':'):
  n,o=l[:-1].split(' -> '); C[n.replace('.','/')]=o.replace('.','/')
prim=dict(zip(('void','boolean','byte','char','short','int','long','float','double'),'VZBCSIJFD'))
def descriptor(x):
 x=x.strip();a=''
 while x.endswith('[]'):a+='[';x=x[:-2]
 x=x.replace('.','/')
 return a+(prim[x] if x in prim else 'L'+C.get(x,x)+';')
# Obfuscated members keyed by (class, kind, desc, obfuscated name).
M={}
p=None
for l in pro:
 if not l or l.startswith('#'):continue
 if not l[0].isspace():
  p=C[l[:-1].split(' -> ')[0].replace('.','/')];continue
 if ' -> ' not in l:continue
 a,b=l.strip().split(' -> ')
 a=re.sub(r'^\d+:\d+:','',a)
 a=re.sub(r':\d+(?::\d+)?$','',a)
 if '(' in a:
  mt=re.fullmatch(r'(\S+) (\S+)\(([^)]*)\)',a)
  if not mt:continue
  t,n,ps=mt.groups(); ds='('+''.join(descriptor(x) for x in ps.split(',') if x)+')'+descriptor(t); k='m'
 else:
  mt=re.fullmatch(r'(\S+) (\S+)',a)
  if not mt:continue
  t,n=mt.groups(); ds=descriptor(t); k='f'
 if '.' in n:continue # inlining records from different owners not declarations
 M[(p,k,ds,b)]=n
I={};IM={}
with zipfile.ZipFile(base/'intermediary.jar') as z:tiny=z.read('mappings/mappings.tiny').decode().splitlines()
assert tiny[0].split('\t')[3:]==['official','intermediary'],tiny[0]
p=None
for l in tiny[1:]:
 a=l.split('\t')
 if a[0]=='c':p=a[1];I[p]=a[2]
 elif a[0]=='' and a[1] in ('m','f'):_,k,ds,o,i=a[:5];IM[(p,k,ds,o)]=i
N={o:n for n,o in C.items()}
classes=sorted(set(N)|set(I))
by={}
for key in set(M)|set(IM):by.setdefault(key[0],[]).append(key)
out=['tiny\t2\t0\tofficial\tnamed\tintermediary']
for o in classes:
 out.append('\t'.join(['c',o,N.get(o,o),I.get(o,o)]))
 for k in sorted(by.get(o,[])):
  _,t,ds,x=k
  out.append('\t'.join(['',t,ds,x,M.get(k,x),IM.get(k,x)]))
(base/'legacy.tiny').write_text('\n'.join(out)+'\n')
print('mapped',len(N),len(I),len(M),len(IM),len(out))
