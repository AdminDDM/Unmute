package io.github.adminddm.unmute;
import java.nio.file.*;
public class MemoryCheck {
 private static String rss() throws Exception {return Files.readAllLines(Path.of("/proc/self/status")).stream().filter(s->s.startsWith("VmRSS:")||s.startsWith("VmHWM:")||s.startsWith("VmData:")).reduce("",(a,b)->a+" "+b.trim());}
 public static void main(String[] args)throws Exception{
  var v=new Settings.Voice(0,0,.8f,.9f,.3f,true,true,2f);
  System.out.println("before "+rss());long start=System.nanoTime();
  try(var e=new DialogsEngine(Path.of(args[0]))){
   for(int i=0;i<120;i++){
    String phrase=switch(i%12){case 0->"бо";case 1->"ну бо";case 2->"дурак";case 3->"оля привет";case 4->"бо ми мя му не ня да до";case 5->"мы сегодня играем вместе?";case 6->"можно идти домой";case 7->"в этом замке висит тяжёлый замок";case 8->"я уже много раз говорил, что мне нравится этот сервер.";case 9->"привет!";case 10->"12345";default->"это длинное сообщение, которое произносится целиком, после чего мы проверяем память и правильность работы синтеза. ".repeat(2).strip();};
    var pcm=e.synthesize(phrase,v);if(pcm.length<=AudioPcm.LEAD+AudioPcm.TAIL)throw new AssertionError(i);
    if(i%12==11){System.gc();Thread.sleep(150);System.out.println((i+1)+" "+rss()+" elapsed="+((System.nanoTime()-start)/1e9));}
   }
  }System.gc();Thread.sleep(300);System.out.println("closed "+rss());
 }
}
