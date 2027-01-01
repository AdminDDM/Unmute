package io.github.adminddm.unmute;
import java.nio.file.*;
public class PackInstallCheck{
 public static void main(String[] args)throws Exception{
  var packs=new VoicePacks(Path.of(args[0]));
  for(var v:VoiceModel.values()){
    long t=System.nanoTime();packs.install(v,(stage,bytes)->{});
    if(!packs.get(v).ready())throw new AssertionError(v);
    packs.get(v).verifyModel();packs.get(v).verifyRuntime();
    System.out.println("PASS "+v+" actual verified install "+((System.nanoTime()-t)/1e9)+" s");
  }
  System.out.println("PACK_INSTALL_PASS 8");
 }
}
