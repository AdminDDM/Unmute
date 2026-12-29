package io.github.adminddm.unmute;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;

/** Removes only package paths managed by pre-alpha.10 releases, not user files or remaining models. */
final class RetiredVoicePack {
    private static final List<String> VERSIONS=List.of("mat-tts-v3-v1-linux-x64","mat-tts-v3-v1-windows-x64");
    private RetiredVoicePack(){}
    static void clean(Path root)throws IOException{
        if(!Files.isDirectory(root))return;
        try(var children=Files.list(root)){
            for(Path path:children.toList()){
                String name=path.getFileName().toString();
                if(VERSIONS.stream().anyMatch(v->name.equals(v)||name.equals(v+".zip")||name.equals(v+".zip.part")||name.startsWith(v+".installing-")))
                    ModelPack.deleteTree(path); // Files.walk does not follow symlinks.
            }
        }
    }
    static void cleanAsync(Path root){
        Thread worker=new Thread(()->{
            for(int i=0;i<20;i++)try{clean(root);return;}
            catch(IOException e){
                if(i==19){UnmuteClient.LOG.warn("Could not remove retired voice pack; will retry next launch",e);return;}
                try{Thread.sleep(150);}catch(InterruptedException interrupted){Thread.currentThread().interrupt();return;}
            }
        },"Unmute retired pack cleanup");worker.setDaemon(true);worker.start();
    }
}
