import json,gzip,struct,pathlib
root=pathlib.Path('model-pack/accent'); d=json.load(gzip.open(root/'dictionary/accents.json.gz')); offset=0
with open(root/'accents.tsv','wb') as f,open(root/'accents.idx','wb') as ix:
 for w,v in sorted(d.items()):
  b=(w+'\t'+v+'\n').encode();ix.write(struct.pack('>I',offset));f.write(b);offset+=len(b)
print('index',len(d),'dict bytes',offset)
