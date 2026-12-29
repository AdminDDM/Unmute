package io.github.adminddm.unmute;
import java.nio.file.*;
import javax.sound.sampled.*;
import java.io.*;
public final class PitchVoiceCheck {
 public static void main(String[] args)throws Exception{
  Settings legacy=Settings.load(Path.of(args[1]));
  if(legacy.voice().emotion()!=0||legacy.voice().pitch()!=3f||legacy.voice().speaker()!=0||Settings.nextSpeaker(0)!=2||Settings.nextSpeaker(2)!=0)throw new AssertionError("legacy config not migrated");
  try(var e=new DialogsEngine(Path.of(args[0]))){
   for(int v:new int[]{0,2}){
    int expected=-1;
    for(float pitch:new float[]{0,-6,6}){
     short[] pcm=e.synthesize("Привет! Ты где сейчас? Я возле портала.",new Settings.Voice(v,0,1,.9f,0,true,true,pitch));
     if(expected>=0&&pcm.length!=expected)throw new AssertionError("Pitch modifies duration");
     expected=pcm.length;
     byte[] b=new byte[pcm.length*2];for(int i=0;i<pcm.length;i++){b[i*2]=(byte)pcm[i];b[i*2+1]=(byte)(pcm[i]>>>8);}
     try(var in=new AudioInputStream(new ByteArrayInputStream(b),new AudioFormat(48000,16,1,true,false),pcm.length)){
      AudioSystem.write(in,AudioFileFormat.Type.WAVE,Path.of("qa/short/pitch-"+v+"-"+(int)pitch+".wav").toFile());
     }
    }
   }
  }
  System.out.println("PASS: six real voice/pitch combinations, same duration, migrated old emotion setting");
 }
}
