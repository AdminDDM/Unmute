#!/usr/bin/env python3
"""Build a port using official game jar/checksums and Modrinth-compatible dependencies, then run all four actual Fabric class-load checks."""
import concurrent.futures,hashlib,json,os,pathlib,shutil,subprocess,sys,urllib.parse,urllib.request,zipfile
root=pathlib.Path(__file__).resolve().parents[1]
v=sys.argv[1]
base=root/'.tools/ports'/v;base.mkdir(parents=True,exist_ok=True)
game=base/'game';game.mkdir(exist_ok=True)
def fetch(url,p,expected=None,alg='sha1'):
 p=pathlib.Path(p);p.parent.mkdir(parents=True,exist_ok=True)
 if p.exists() and (not expected or hashlib.new(alg,p.read_bytes()).hexdigest()==expected):return p
 data=urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'Unmute-release-QA/1.0'}),timeout=90).read()
 if expected and hashlib.new(alg,data).hexdigest()!=expected:raise ValueError(f'checksum {p}')
 p.write_bytes(data);return p
def getjson(url):return json.load(urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'Unmute-release-QA/1.0'}),timeout=45))
manifest=getjson('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json')
m=getjson(next(x['url'] for x in manifest['versions'] if x['id']==v));(game/'manifest.json').write_text(json.dumps(m))
java=m['javaVersion']['majorVersion'];print('MC',v,'Java',java,'assets',m['assetIndex']['id'],flush=True)
if java!=25:raise SystemExit('Need Java '+str(java))
J=root/'.tools/jdk-25.0.5.1+2/bin'
tasks=[]
for k in ['client','server']:
 d=m['downloads'][k];tasks.append((d['url'],game/(k+'.jar'),d['sha1']))
for l in m['libraries']:
 rules=l.get('rules',[])
 if rules:
  allow=False
  for r in rules:
   if r.get('os',{}).get('name') not in (None,'linux'):continue
   if 'arch' in r.get('os',{}) and r['os']['arch'] not in ('x86_64','x64'):continue
   if 'features' in r:continue
   allow=r['action']=='allow'
  if not allow:continue
 d=l.get('downloads',{}).get('artifact')
 if not d:continue
 p=game/'libraries'/d['path'];existing=root/'.tools/game/libraries'/d['path']
 if existing.exists() and hashlib.sha1(existing.read_bytes()).hexdigest()==d.get('sha1'):
  p.parent.mkdir(parents=True,exist_ok=True)
  if not p.exists():os.link(existing,p)
 else:tasks.append((d['url'],p,d['sha1']))
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:list(pool.map(lambda a:fetch(*a),tasks))
def mod(slug):
 u='https://api.modrinth.com/v2/project/'+slug+'/version?'+urllib.parse.urlencode({'loaders':json.dumps(['fabric']),'game_versions':json.dumps([v])})
 vs=getjson(u);s=next((x for x in vs if x['version_type']=='release'),vs[0] if vs else None)
 if not s:raise RuntimeError('No matching '+slug)
 f=next((x for x in s['files'] if x.get('primary')),s['files'][0]);p=fetch(f['url'],base/'mods'/f['filename'],f['hashes']['sha512'],'sha512')
 print(slug,s['version_number'],s['id'],flush=True);return (s,p)
with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:mods=dict(zip(['fabric-api','simple-voice-chat','plasmo-voice','modmenu'],pool.map(mod,['fabric-api','simple-voice-chat','plasmo-voice','modmenu'])))
(base/'deps.json').write_text(json.dumps({k:{'version':s['version_number'],'id':s['id'],'filename':p.name} for k,(s,p) in mods.items()},indent=2))
for k,(s,p) in mods.items():
 target=base/'nested'/k;target.mkdir(parents=True,exist_ok=True)
 with zipfile.ZipFile(p) as z:
  for name in z.namelist():
   if name.endswith('.jar'):(target/pathlib.Path(name).name).write_bytes(z.read(name))
classes=base/'classes';classes.mkdir(exist_ok=True)
libs=list((game/'libraries').rglob('*.jar'))+list((root/'.tools/deps/loader').glob('*.jar'))
cp=os.pathsep.join(map(str,[root/'.tools/modelqa/voicepacks/runtime/onnxruntime-1.27.0.jar',game/'client.jar',*(p for s,p in mods.values()),*libs,*list((base/'nested').rglob('*.jar'))]))
source=root/'src/main/java'
# Detect the GUI split directly from the official target jar; do not infer it from version numbers.
gui_api=subprocess.check_output([str(J/'javap'),'-classpath',str(game/'client.jar'),'net.minecraft.client.gui.Gui'],text=True)
new_gui='net.minecraft.client.gui.screens.Screen screen();' in gui_api and 'void setScreen(' in gui_api
if new_gui:
 source=base/'port-src'
 shutil.copytree(root/'src/main/java',source,dirs_exist_ok=True)
 for f in source.rglob('*.java'):
  t=f.read_text()
  for name in ('minecraft','client'):
   t=t.replace(name+'.setScreen(',name+'.gui.setScreen(').replace(name+'.screen',name+'.gui.screen()')
  t=t.replace('mc.gui.setOverlayMessage(','mc.gui.hud.setOverlayMessage(')
  f.write_text(t)
# SDL replaces GLFW/TinyFileDialogs in Minecraft 26.3; its file dialog is asynchronous.
key_api=subprocess.check_output([str(J/'javap'),'-classpath',str(game/'client.jar'),'com.mojang.blaze3d.platform.InputConstants$Type'],text=True)
if 'KEYSYM;' not in key_api:
 f=source/'io/github/adminddm/unmute/UnmuteClient.java'
 f.write_text(f.read_text().replace('InputConstants.Type.KEYSYM,',''))
if not any('lwjgl-tinyfd' in str(x) for x in libs):
 folder=source/'io/github/adminddm/unmute'
 f=folder/'CustomImportScreen.java';t=f.read_text().replace('import org.lwjgl.util.tinyfd.TinyFileDialogs;','')
 start=t.index(' private void browse(');end=t.index(' private void guessLanguage(',start)
 old=t[start:end]
 selected=old[old.index('     if(selected!=null)'):old.index('   }catch(Exception|LinkageError')]
 t=t[:start]+' private void browse(EditBox target,boolean directory){\n   if(busy)return;\n   try{\n     if(!SdlFilePicker.open(minecraft,directory,target.getValue(),selected->minecraft.execute(()->{\n       if(minecraft.gui.screen()!=this||busy)return;\n       try{\n'+selected+'       }catch(Exception e){error="unmute.custom.path_hint";}\n     })))error="unmute.custom.path_hint";\n   }catch(Exception|LinkageError e){error="unmute.custom.path_hint";}\n }\n'+t[end:]
 f.write_text(t);shutil.copy(root/'ports/sdl/SdlFilePicker.java',folder/'SdlFilePicker.java')
# 26.4 extraction API carries mouse/delta data in GuiGraphicsExtractor itself.
screen_api=subprocess.check_output([str(J/'javap'),'-classpath',str(game/'client.jar'),'net.minecraft.client.gui.screens.Screen'],text=True)
if 'extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor);' in screen_api:
 import re
 for f in source.rglob('*.java'):
  t=f.read_text()
  t=re.sub(r'(extractRenderState|extractContents)\(GuiGraphicsExtractor (\w+),int \w+,int \w+,float \w+\)',r'\1(GuiGraphicsExtractor \2)',t)
  t=re.sub(r'super\.extractRenderState\((\w+),\w+,\w+,\w+\)',r'super.extractRenderState(\1)',t)
  t=t.replace('import net.minecraft.client.renderer.RenderPipelines;','import net.minecraft.client.gui.GuiPipeline;').replace('RenderPipelines.GUI_TEXTURED','GuiPipeline.TEXTURED').replace('isHoveredOrFocused()','(isHovered()||isFocused())')
  t=t.replace('(graphics,delta)->{','graphics->{')
  t=t.replace('SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(','SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(SoundEvent.createVariableRangeEvent(').replace('model.previewPath())),1f,1f);','model.previewPath()))),1f,1f);')
  f.write_text(t)
subprocess.run([str(J/'javac'),'--release',str(java),'-proc:none','-encoding','UTF-8','-cp',cp,'-d',str(classes),*map(str,source.rglob('*.java'))],check=True)
# Rebuild the live-network harness against the target's actual API.
testsrc=base/'dual-src';shutil.copytree(root/'qa/release/dual/src',testsrc,dirs_exist_ok=True)
if new_gui:
 for f in testsrc.rglob('*.java'):
  t=f.read_text().replace('c.screen','c.gui.screen()');f.write_text(t)
testclasses=base/'dual-classes';testclasses.mkdir(exist_ok=True)
test_files=[f for f in testsrc.rglob('*.java') if f.name!='ReceiverChatThreadMixin.java' or 'extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor);' in screen_api]
subprocess.run([str(J/'javac'),'--release',str(java),'-proc:none','-encoding','UTF-8','-cp',cp,'-d',str(testclasses),*map(str,test_files)],check=True)
testmeta=json.loads((root/'qa/release/dual/resources/fabric.mod.json').read_text())
if 'extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor);' in screen_api:
 testmeta['mixins']=['unmuteqa.dual.mixins.json'];shutil.copy(root/'qa/release/dual/resources/unmuteqa.dual.mixins.json',testclasses/'unmuteqa.dual.mixins.json')
(testclasses/'fabric.mod.json').write_text(json.dumps(testmeta))

subprocess.run([str(J/'jar'),'cf',str(base/'qa-dual.jar'),'-C',str(testclasses),'.'],check=True)
res=root/'src/main/resources'
meta=json.loads((res/'fabric.mod.json').read_text());meta['depends']['minecraft']=v
out=base/f'unmute-{meta["version"]}-mc{v}.jar'
with zipfile.ZipFile(out,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=9) as z:
 for folder in (classes,res):
  for p in sorted(folder.rglob('*')):
   rel=p.relative_to(folder).as_posix()
   if p.is_dir():z.writestr(rel+'/',b'')
   elif rel=='fabric.mod.json':z.writestr(rel,json.dumps(meta,indent=2)+'\n')
   else:z.write(p,rel)
print('BUILT',out,hashlib.sha256(out.read_bytes()).hexdigest(),flush=True)
runtime_cp=os.pathsep.join(map(str,[root/'build/qa-all',game/'client.jar',*libs]))
for name,svc,pv in (('neither',False,False),('svc',True,False),('pv',False,True),('both',True,True)):
 run=base/name;md=run/'mods';md.mkdir(parents=True,exist_ok=True)
 for p in md.glob('*.jar'):p.unlink()
 items=[out,mods['fabric-api'][1],mods['modmenu'][1]]+([mods['simple-voice-chat'][1]] if svc else [])+([mods['plasmo-voice'][1]] if pv else [])
 for p in items:os.link(p,md/p.name)
 with (base/f'load-{name}.log').open('w') as log:
  subprocess.run([str(J/'java'),'-Xmx900m','-XX:ActiveProcessorCount=2','--enable-native-access=ALL-UNNAMED','--sun-misc-unsafe-memory-access=allow',f'-Dfabric.gameJarPath={game/"client.jar"}','-cp',runtime_cp,'BackendLoadCheck'],cwd=run,stdout=log,stderr=subprocess.STDOUT,check=True)
 print(next(l for l in (base/f'load-{name}.log').read_text().splitlines() if 'BACKEND_LOAD_PASS' in l),flush=True)
