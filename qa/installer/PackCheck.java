package io.github.adminddm.unmute;
import java.nio.file.*;
import java.net.URI;
import java.util.*;
import java.io.*;
public final class PackCheck {
 public static void main(String[] args)throws Exception{
    Path root=Path.of(args[0]);URI base=URI.create(args[1]);
    ModelPack p=new ModelPack(root,base.resolve("dialogs-ru.zip"),base.resolve("onnxruntime-1.20.0.jar"));
    if(p.ready())throw new AssertionError("fresh installation should not be ready");
    // Verify rejection of a wrong size / invalid bytes, and absence of partial installed state.
    VerifiedDownload.Asset bad=new VerifiedDownload.Asset(base.resolve("bad"),3,"0".repeat(64));
    Path badFile=root.resolve("bad-download");
    try{VerifiedDownload.fetch(bad,badFile,n->{});throw new AssertionError("accepted wrong checksum");}
    catch(IOException expected){if(Files.exists(badFile)||Files.exists(root.resolve("bad-download.part")))throw new AssertionError("left partial file");}
    System.out.println("PASS wrong checksum rejected");
    VerifiedDownload.Asset shortFile=new VerifiedDownload.Asset(base.resolve("short"),100,"0".repeat(64));
    try{VerifiedDownload.fetch(shortFile,badFile,n->{});throw new AssertionError("accepted truncated download");}
    catch(IOException expected){if(Files.exists(badFile)||Files.exists(root.resolve("bad-download.part")))throw new AssertionError("left partial file");}
    System.out.println("PASS truncated download rejected");
    List<String> stages=new ArrayList<>();
    p.install((stage,n)->{if(stages.isEmpty()||!stages.getLast().equals(stage)){stages.add(stage);System.out.println("stage: "+stage);}});
    if(!p.ready()||!stages.equals(List.of("runtime","model","verify","done")))throw new AssertionError("installation incomplete "+stages);
    if(Files.exists(root.resolve(ModelPack.VERSION+".zip"))||Files.exists(root.resolve(ModelPack.VERSION+".zip.part")))throw new AssertionError("redundant downloaded zip");
    ModelPack offline=new ModelPack(root,base.resolve("missing-model"),base.resolve("missing-runtime"));
    offline.install((stage,n)->{if(!stage.equals("done"))throw new AssertionError("unexpected download after restart");});
    System.out.println("PASS cached offline install");
    try(SpeechEngine engine=EngineLoader.open(offline)){
      if(engine.getClass().getClassLoader()==PackCheck.class.getClassLoader())throw new AssertionError("ORT not isolated");
      for(int voice=0;voice<3;voice++)for(int emotion=0;emotion<13;emotion++){
        long t=System.nanoTime();short[] pcm=engine.synthesize("Привет! Ты где сейчас? Я возле портала.",new Settings.Voice(voice,emotion,1,.9f,.667f,true,true));
        int peak=0;for(short v:pcm)peak=Math.max(peak,Math.abs((int)v));
        if(pcm.length<10000||peak<1000)throw new AssertionError("silent voice "+voice+"/"+emotion);
        System.out.printf(Locale.ROOT,"voice %s/%s: %s samples, peak %s, %.3f s%n",voice,emotion,pcm.length,peak,(System.nanoTime()-t)/1e9);
      }
    }
    System.out.println("PASS downloaded runtime; 39 voice/style combinations");
 }
}
