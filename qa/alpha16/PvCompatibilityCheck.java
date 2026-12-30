package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
public final class PvCompatibilityCheck{
 static int n;
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);System.out.println("PASS "+(++n)+" "+message);}
 public static void main(String[] args)throws Exception{
  var A=VoiceTransport.AUTO;var S=VoiceTransport.SIMPLE;var P=VoiceTransport.PLASMO;
  var simple=TransportManager.Backend.SIMPLE;var pv=TransportManager.Backend.PLASMO;
  check(TransportManager.choose(A,true,false,false,false)==simple,"SVC only");
  check(TransportManager.choose(A,false,true,false,false)==pv,"Plasmo only");
  check(TransportManager.choose(A,true,true,true,true)==simple,"both connected: default SVC");
  check(TransportManager.choose(A,true,true,false,true)==pv,"auto uses the only connected Plasmo");
  check(TransportManager.choose(P,true,true,true,true)==pv,"prefer Plasmo");
  check(TransportManager.choose(S,true,true,false,true)==simple,"explicit SVC does not leak to Plasmo");
  check(TransportManager.choose(P,true,true,true,false)==pv,"explicit Plasmo does not leak to SVC");
  check(TransportManager.choose(A,false,false,false,false)==TransportManager.Backend.NONE,"no backend");
  short[] a=new short[960];for(int i=0;i<a.length;i++)a[i]=(short)(i-480);
  for(int rate:List.of(8000,16000,24000,48000)){
   short[] mono=PlasmoBridge.resizeFrame(a,rate/50);check(mono.length==rate/50,"20ms mono at "+rate);
   short[] stereo=PlasmoBridge.channels(mono,true);check(stereo.length==mono.length*2,"stereo size "+rate);
   boolean equal=true;for(int i=0;i<mono.length;i++)if(stereo[2*i]!=mono[i]||stereo[2*i+1]!=mono[i])equal=false;
   check(equal,"identical synthetic left/right "+rate);
  }
  for(Path file:Files.list(Path.of(args[0])).filter(t->t.toString().endsWith(".jar")).sorted().toList()){
   try(ZipFile zip=new ZipFile(file.toFile())){
    check(PvCompatibility.check(name->{try(var in=zip.getInputStream(zip.getEntry(name+".class"))){return in.readAllBytes();}catch(Exception e){return null;}}),file.getFileName()+" safety-critical capture hooks");
   }
  }
  check(!PvCompatibility.check(name->null),"unknown future implementation fails closed");
  System.out.println("PV_COMPATIBILITY_PASS "+n);
 }
}
