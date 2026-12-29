package io.github.adminddm.unmute;
import java.nio.file.*;import java.util.*;import javax.sound.sampled.*;import java.io.*;
public class EngineCheck {
 public static void main(String[] args)throws Exception {
  System.out.println("NUMBER: "+TextPreparation.prepare("Взял 1250 блоков!",true));
  Settings s=new Settings();s.commands.put("msg",1);assert s.commandText("msg Alex Привет всем!").equals("Привет всем!");assert s.commandText("tell Alex Привет").isEmpty();assert s.commandText("login 12345").isEmpty();assert TextPreparation.prepare("!!! :) 💚",true).isEmpty();assert TextPreparation.prepare("123",true).equals("сто двадцать три.");
  try(var e=new DialogsEngine(Path.of(args[0]))){for(int speaker=0;speaker<3;speaker++){for(int emotion=0;emotion<13;emotion++){long t=System.nanoTime();short[] pcm=e.synthesize("Привет! Ты где сейчас? Я возле портала.",new Settings.Voice(speaker,emotion,1,.9f,.667f,true,true));if(pcm.length<10000)throw new AssertionError("short audio");int peak=0;for(short sample:pcm)peak=Math.max(peak,Math.abs((int)sample));if(peak<1000)throw new AssertionError("silent");System.out.printf(Locale.ROOT,"speaker=%d emotion=%d duration=%.2fs synthesis=%.3fs peak=%d%n",speaker,emotion,pcm.length/48000.0,(System.nanoTime()-t)/1e9,peak);if(emotion==0){byte[] b=new byte[pcm.length*2];for(int i=0;i<pcm.length;i++){b[i*2]=(byte)pcm[i];b[i*2+1]=(byte)(pcm[i]>>>8);}try(AudioInputStream ais=new AudioInputStream(new ByteArrayInputStream(b),new AudioFormat(48000,16,1,true,false),pcm.length)){AudioSystem.write(ais,AudioFileFormat.Type.WAVE,Path.of("qa/java-"+speaker+".wav").toFile());}}}}
  for(String phrase:List.of("Я","Да","3","Привет, я на вершине горы!","Открываю замок ключом. На горе стоит замок.")){short[] x=e.synthesize(phrase,new Settings.Voice(0,0,1,.9f,.667f,true,true));System.out.println("length test: "+phrase+" samples="+x.length);if(x.length==0)throw new AssertionError("empty");}}
  VoiceQueue q=new VoiceQueue();for(int i=0;i<5;i++)q.add(""+i,s.voice(),3,false);assert q.next().text().equals("2");var j=q.next();q.clear();assert !q.play(j,new short[960]);System.out.println("PASS core: 39 voices/emotions, 5 length cases, command and queue checks");
 }
}
