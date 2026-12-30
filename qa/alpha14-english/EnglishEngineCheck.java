package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.*;
import java.io.*;
public final class EnglishEngineCheck {
 public static void main(String[] args)throws Exception{
  Path root=Path.of(args[0]);VoicePacks packs=new VoicePacks(root);
  for(VoiceModel model:VoiceLanguage.ENGLISH.models){
   if(!model.chatterbox())continue;
   ModelPack pack=packs.get(model);if(!pack.ready())throw new AssertionError("Shared pack not ready "+model);
   long t=System.nanoTime();try(SpeechEngine engine=EngineLoader.open(pack)){
    System.out.printf("%s opened %.3f s%n",model,(System.nanoTime()-t)/1e9);
    engine.warmup();
    for(String line:List.of("Hey, wait!","Are you coming with us?","Hello, dear player! Thank you for downloading this mod.")){
     t=System.nanoTime();short[] pcm=engine.synthesize(line,new Settings.Voice(0,0,1,.75f,.5f,true,false,0));
     int active=0,first=-1;for(int i=0;i<pcm.length;i++)if(Math.abs((int)pcm[i])>300){active++;if(first<0)first=i;}
     if(active<5000)throw new AssertionError("No audio "+model+" "+line);
     System.out.printf("%s %.3f s audio=%.3f s first=%.3f s %s%n",model,(System.nanoTime()-t)/1e9,pcm.length/48000.0,first/48000.0,line);
    }
   }
  }
  System.out.println("English Balanced all four voices passed");
 }
}
