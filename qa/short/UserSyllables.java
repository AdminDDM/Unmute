package io.github.adminddm.unmute;
import java.nio.file.*;
import javax.sound.sampled.*;
import java.io.*;
public final class UserSyllables {
 public static void main(String[] args)throws Exception{
  String[] syllables={"бо","ми","мя","му","не","ня","да","до","ма","ба","бу","бе","ха","хи","ой","а","о","ну","нет","ага","привет","ладно","как дела","не знаю"};
  try(var e=new DialogsEngine(Path.of(args[0]))){
   for(int voice:new int[]{0,2})for(int i=0;i<syllables.length;i++){
    short[] pcm=e.synthesize(syllables[i],new Settings.Voice(voice,0,1,.9f,.667f,true,true));
    if(pcm.length<=AudioPcm.LEAD+AudioPcm.TAIL)throw new AssertionError("Empty short phrase "+syllables[i]);
    int first=-1,last=-1,peak=0;for(int j=0;j<pcm.length;j++){int a=Math.abs((int)pcm[j]);if(a>300){if(first<0)first=j;last=j;}peak=Math.max(peak,a);}
    if(first<AudioPcm.LEAD||last>=pcm.length-AudioPcm.TAIL||peak<1000)throw new AssertionError("missing boundary or silent");
    byte[] b=new byte[pcm.length*2];for(int j=0;j<pcm.length;j++){b[j*2]=(byte)pcm[j];b[j*2+1]=(byte)(pcm[j]>>>8);}
    try(var in=new AudioInputStream(new ByteArrayInputStream(b),new AudioFormat(48000,16,1,true,false),pcm.length)){
     AudioSystem.write(in,AudioFileFormat.Type.WAVE,Path.of("qa/short/user-"+voice+"-"+i+".wav").toFile());
    }
    System.out.printf(java.util.Locale.ROOT,"%s %s %.3fs peak=%d voiced=%.3fs%n",voice,syllables[i],pcm.length/48000.0,peak,(last-first)/48000.0);
   }
  }
  System.out.println("PASS: 48 additional utterances, nonempty guarded audio");
 }
}
