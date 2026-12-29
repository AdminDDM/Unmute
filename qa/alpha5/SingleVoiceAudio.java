package io.github.adminddm.unmute;
import java.nio.file.*;import java.util.*;import javax.sound.sampled.*;import java.io.*;
public final class SingleVoiceAudio {
 public static final String[] PHRASES={"бо","ми","мя","му","не","ня","да","до","ну бо","ну ми","ми мя му","бо ми мя му не ня да до","а ну да","ну не знаю","мне пора","оля","оля привет","привет оля","оля ты тут","дурак","ты дурак","это дурак","нет","привет","как дела","я дома","да да да","иди сюда","я не знаю","что как","ну что","ок","огонь","пять","да нет наверное","бубух","бух","бабах","бу бух","мяу","мама","спасибо","здравствуйте","доброе утро","я тебя слышу","можно идти","не могу","а","ой","угу"};
 public static void main(String[] args)throws Exception{
 Path root=Path.of(args[0]),dir=Path.of(args[1]);Files.createDirectories(dir);
 try(var e=new DialogsEngine(root)){
 for(int voice:new int[]{0})for(int i=0;i<PHRASES.length;i++){
 var v=voice==0?new Settings.Voice(voice,0,.8f,.9f,.3f,true,true,2f):new Settings.Voice(voice,0,1,.9f,.667f,true,true,0f);
 var pcm=e.synthesize(PHRASES[i],v);if(pcm.length<=AudioPcm.LEAD+AudioPcm.TAIL)throw new AssertionError("empty "+PHRASES[i]);
 for(int j=0;j<AudioPcm.LEAD;j++)if(pcm[j]!=0)throw new AssertionError("lead");
 for(int j=pcm.length-AudioPcm.TAIL;j<pcm.length;j++)if(pcm[j]!=0)throw new AssertionError("tail");
 if(pcm[AudioPcm.LEAD]!=0||pcm[pcm.length-AudioPcm.TAIL-1]!=0)throw new AssertionError("hard step");
 byte[] b=new byte[pcm.length*2];for(int j=0;j<pcm.length;j++){b[j*2]=(byte)pcm[j];b[j*2+1]=(byte)(pcm[j]>>>8);}try(var in=new AudioInputStream(new ByteArrayInputStream(b),new AudioFormat(48000,16,1,true,false),pcm.length)){AudioSystem.write(in,AudioFileFormat.Type.WAVE,dir.resolve(voice+"-"+i+".wav").toFile());}
 System.out.printf(Locale.ROOT,"%d %d %s %.3fs%n",voice,i,PHRASES[i],pcm.length/48000.0);
 }
 }
 }
}
