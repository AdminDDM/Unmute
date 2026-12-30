package io.github.adminddm.unmute;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongConsumer;
import java.util.function.BiConsumer;

final class VoicePacks {
 private final Map<VoiceModel,ModelPack> packs=new ConcurrentHashMap<>();
 private final Path customRoot,runtimeRoot;
 VoicePacks(Path root){
   customRoot=root.resolve("custom");runtimeRoot=root.resolve("custom-runtime");
   for(VoiceModel m:VoiceModel.values())packs.put(m,m.english()?new EnglishModelPack(root,m):new ModelPack(root,m));
   if(Files.isDirectory(customRoot))try(var children=Files.list(customRoot)){
     for(Path folder:children.filter(p->Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS)&&p.getFileName().toString().matches("custom-[a-f0-9]{32}")).toList()){
       try{CustomModelPack pack=new CustomModelPack(folder,runtimeRoot,CustomVoice.read(folder));packs.put(pack.model(),pack);}
       catch(Exception ignored){/* A broken import does not prevent other voices loading. */}
     }
   }catch(IOException ignored){}
 }
 boolean contains(VoiceModel m){return packs.containsKey(m);}
 ModelPack get(VoiceModel m){return packs.getOrDefault(m,packs.get(VoiceModel.DIALOGS));}
 List<CustomModelPack> custom(){return packs.values().stream().filter(CustomModelPack.class::isInstance).map(CustomModelPack.class::cast)
   .sorted(Comparator.comparing((CustomModelPack p)->p.info.language()).thenComparing(p->p.info.name()).thenComparing(p->p.info.id())).toList();}
 synchronized CustomModelPack importVoice(CustomVoice info,Path model,Path config,LongConsumer progress)throws Exception{
   CustomModelPack p=CustomModelPack.importVoice(customRoot,runtimeRoot,info,model,config,progress);packs.put(p.model(),p);return p;
 }
 CustomRuntime runtime(CustomFormat f){return new CustomRuntime(runtimeRoot,f);}
 synchronized void install(VoiceModel m,BiConsumer<String,Long> progress)throws Exception{ModelPack p=packs.get(m);if(p==null)throw new IOException("Unknown voice");p.install(progress);}
 synchronized void remove(VoiceModel m)throws IOException,InterruptedException{
  // Retry briefly for Windows native mappings.
  ModelPack removed=packs.get(m);if(removed==null)throw new IOException("Unknown voice");
  IOException failure=null;
  for(int attempt=0;attempt<20;attempt++){
   try{
    removed.removeFiles();
    if(removed instanceof EnglishModelPack english){
      if(m.chatterbox()){EngineLoader.releaseChatterboxRuntime();Files.deleteIfExists(english.runtime());Files.deleteIfExists(english.runtime().resolveSibling(english.runtime().getFileName()+".part"));}
      else if(packs.values().stream().noneMatch(p->p!=removed&&p.model().piper()&&p.hasData())&&custom().stream().noneMatch(p->p.info.format()==CustomFormat.PIPER))ModelPack.deleteTree(english.nativeRuntime.path());
      return;
    }
    if(m.custom()){
      if(removed instanceof CustomModelPack cp&&custom().stream().noneMatch(p->p!=cp&&p.info.format()==cp.info.format())&&(cp.info.format()!=CustomFormat.PIPER||packs.values().stream().noneMatch(p->p.model().piper()&&p.hasData())))
        ModelPack.deleteTree(cp.nativeRuntime.path());
      packs.remove(m,removed);
      return;
    }
    // ORT is shared only by Dialogs and Vosk; never remove it while another pack needs it.
    if(!get(VoiceModel.DIALOGS).hasData()&&!get(VoiceModel.VOSK).hasData()){
     EngineLoader.releaseRuntime();
     Path runtime=get(m).runtime();Files.deleteIfExists(runtime.resolveSibling(runtime.getFileName()+".part"));Files.deleteIfExists(runtime);
     Path dir=runtime.getParent();if(Files.isDirectory(dir)){boolean empty;try(var files=Files.list(dir)){empty=files.findAny().isEmpty();}if(empty)Files.deleteIfExists(dir);}
    }
    return;
   }catch(IOException e){failure=e;if(attempt<19)Thread.sleep(150);}
  }
  throw failure;
 }
}
