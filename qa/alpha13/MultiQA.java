package io.github.adminddm.unmute;
import java.nio.file.*;import java.util.*;
public class MultiQA{public static void main(String[] z)throws Exception{
 Path assets=Path.of(z[0]),root=Path.of(z[1]);Files.createDirectories(root.resolve("custom-runtime"));Files.copy(assets.resolve("sherpa-old.tar.bz2"),root.resolve("custom-runtime/sherpa-onnx-v1.12.20-linux-x64-shared.tar.bz2"),StandardCopyOption.REPLACE_EXISTING);
 VoicePacks packs=new VoicePacks(root);Path k=assets.resolve("kokoro-int8-multi-lang-v1_1");
 var p=packs.importVoice(new CustomVoice("custom-"+UUID.randomUUID().toString().replace("-",""),"Kokoro 1.1","zh-CN",CustomFormat.KOKORO,0),k.resolve("model.int8.onnx"),k,x->{});
 try(var e=EngineLoader.open(p)){short[] pcm=e.synthesize("你好，欢迎来到游戏。",new Settings.Voice(0,0,1,.75f,.5f,true,false,0));int peak=0;for(short v:pcm)peak=Math.max(peak,Math.abs((int)v));if(peak<100||pcm.length<22000)throw new AssertionError();System.out.println("PASS Kokoro 1.1 zh-CN "+pcm.length+" peak="+peak);}
 }}
