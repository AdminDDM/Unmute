package io.github.adminddm.unmute;

import java.io.IOException;
import java.nio.file.*;
import java.util.EnumMap;
import java.util.function.BiConsumer;

final class VoicePacks {
 private final EnumMap<VoiceModel,ModelPack> packs=new EnumMap<>(VoiceModel.class);
 VoicePacks(Path root){for(VoiceModel m:VoiceModel.values())packs.put(m,new ModelPack(root,m));}
 ModelPack get(VoiceModel m){return packs.get(m);}
 synchronized void install(VoiceModel m,BiConsumer<String,Long> progress)throws Exception{get(m).install(progress);}
 synchronized void remove(VoiceModel m)throws IOException,InterruptedException{
  // Retry briefly for Windows native mappings or a Mat worker that is still shutting down.
  IOException failure=null;
  for(int attempt=0;attempt<20;attempt++){
   try{
    get(m).removeFiles();
    // ORT is shared only by Dialogs and Vosk; never remove it while another pack needs it.
    if(m!=VoiceModel.MAT&&!get(VoiceModel.DIALOGS).hasData()&&!get(VoiceModel.VOSK).hasData()){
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
