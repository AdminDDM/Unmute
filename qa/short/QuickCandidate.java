package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.*;
import javax.sound.sampled.*;
import java.io.*;
public final class QuickCandidate {
  public static void main(String[] args)throws Exception{
    Path root=Path.of(args[0]);
    try(SpeechEngine e=new DialogsEngine(root)){
      String[] words={"ма","ми","ня","не","а","о","да","нет","привет","пока","ладно","как дела","не знаю","я дома","иди сюда","доброе утро"};
      for(int voice:new int[]{0,2})for(int i=0;i<words.length;i++){
        short[] pcm=e.synthesize(words[i],new Settings.Voice(voice,0,1,.9f,.667f,true,true));
        if(pcm.length<=AudioPcm.LEAD+AudioPcm.TAIL)throw new AssertionError("Empty short phrase "+words[i]);
        for(int p=0;p<AudioPcm.LEAD;p++)if(pcm[p]!=0)throw new AssertionError("Missing leading padding");
        for(int p=pcm.length-AudioPcm.TAIL;p<pcm.length;p++)if(pcm[p]!=0)throw new AssertionError("Missing trailing padding");
        int peak=0;for(short v:pcm)peak=Math.max(peak,Math.abs((int)v));
        if(peak<100)throw new AssertionError("silent phrase "+words[i]);
        byte[] b=new byte[pcm.length*2];
        for(int j=0;j<pcm.length;j++){b[j*2]=(byte)pcm[j];b[j*2+1]=(byte)(pcm[j]>>>8);}
        try(AudioInputStream ais=new AudioInputStream(new ByteArrayInputStream(b),new AudioFormat(48000,16,1,true,false),pcm.length)){
          AudioSystem.write(ais,AudioFileFormat.Type.WAVE,Path.of("qa/short/java-"+voice+"-"+i+".wav").toFile());
        }
        System.out.printf(Locale.ROOT,"voice %s phrase %s pcm %.3fs peak %d%n",voice,words[i],pcm.length/48000.0,peak);
      }
    }
    System.out.println("PASS: 32 nonempty utterances, exact 300 ms lead and 180 ms tail");
  }
}
