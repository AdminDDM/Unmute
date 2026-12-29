package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.*;
import javax.sound.sampled.*;
import java.io.*;
public final class Baseline {
  public static void main(String[] args)throws Exception{
    Path root=Path.of(args[0]);
    try(SpeechEngine e=new DialogsEngine(root)){
      String[] words={"ма","ми","ня","не","а","о","да","нет","привет","пока","ладно","как дела","не знаю","я дома","иди сюда","доброе утро"};
      for(int voice=0;voice<3;voice++)for(int i=0;i<words.length;i++){
        short[] pcm=e.synthesize(words[i],new Settings.Voice(voice,0,1,.9f,.667f,true,true));
        if(pcm.length==0)throw new AssertionError("Empty short phrase "+words[i]);
        int peak=0;for(short v:pcm)peak=Math.max(peak,Math.abs((int)v));
        if(peak<100)throw new AssertionError("silent phrase "+words[i]);
        byte[] b=new byte[pcm.length*2];
        for(int j=0;j<pcm.length;j++){b[j*2]=(byte)pcm[j];b[j*2+1]=(byte)(pcm[j]>>>8);}
        try(AudioInputStream ais=new AudioInputStream(new ByteArrayInputStream(b),new AudioFormat(48000,16,1,true,false),pcm.length)){
          AudioSystem.write(ais,AudioFileFormat.Type.WAVE,Path.of("qa/short/baseline-"+voice+"-"+i+".wav").toFile());
        }
        System.out.printf(Locale.ROOT,"voice %s phrase %s pcm %.3fs peak %d%n",voice,words[i],pcm.length/48000.0,peak);
      }
    }
    System.out.println("PASS: 48 nonempty utterances, baseline PCM");
  }
}
