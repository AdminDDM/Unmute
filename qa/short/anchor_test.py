# Reuse the alignment experiment primitives without its main loop.
exec(open('qa/short/context_compare.py').read().split('contexts=[')[0])
for voice in (0,2):
 for text,pre,target,suffix in [
  ('ня','в+от: ','н+я','ня. вс+ё.'),
  ('ня','в+от: ме','н+я','. вс+ё.'),
  ('ня','ск+ажи: ','нь+а','.'),
  ('ня','ск+ажи: ','н+я','ня.'),
  ('мя','в+от: ','м+я','ч. вс+ё.'),
  ('мя','ск+ажи: ','мь+а','.'),
  ('ми','в+от: ','м+и','р. вс+ё.'),
  ('му','в+от: ','м+у','ха. вс+ё.'),
  ('до','в+от: ','д+о','м. вс+ё.'),
 ]:
  y,edges,d=synth(pre,target,suffix,voice,1.25)
  print(voice,text,pre+target+suffix,decode(y,r0),decode(y,r1),round(len(y)/22050,2),flush=True)
