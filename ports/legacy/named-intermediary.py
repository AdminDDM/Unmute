"""Generate named-to-intermediary mappings without fake mappings for inherited overrides."""
from pathlib import Path
import re,sys
base=Path(sys.argv[1]) if len(sys.argv)>1 else Path('.')
lines=(base/'legacy.tiny').read_text().splitlines()
cn={}
for l in lines:
 a=l.split('\t')
 if a[0]=='c':cn[a[1]]=a[2]
def named_desc(s):return re.sub(r'L([^;]+);',lambda m:'L'+cn.get(m[1],m[1])+';',s)
o=['tiny\t2\t0\tnamed\tintermediary'];active=False
for l in lines[1:]:
 a=l.split('\t')
 if a[0]=='c':
  _,off,n,i=a;active=i!=off
  if active:o.append('\t'.join(['c',n,i]))
 elif active and a[1] in ('m','f'):
  _,k,d,off,n,i=a
  if i==off or n==off:continue
  o.append('\t'.join(['',k,named_desc(d),n,i]))
(base/'named-intermediary.tiny').write_text('\n'.join(o)+'\n')
print(len(o))
