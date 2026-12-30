package io.github.adminddm.unmute;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.LongConsumer;
import com.google.gson.*;

final class CustomModelPack extends ModelPack {
 final CustomVoice info;final CustomRuntime nativeRuntime;
 private volatile boolean invalid;
 CustomModelPack(Path directory,Path runtimeRoot,CustomVoice info){
   super(directory,VoiceModel.custom(info.id(),info.name()),runtimeRoot);
   this.info=info;this.nativeRuntime=new CustomRuntime(runtimeRoot,info.format());
 }
 @Override boolean modelReady(){return !invalid&&Files.isRegularFile(directory().resolve("voice.json"))&&Files.isRegularFile(directory().resolve("model.onnx"))&&
    (info.format()==CustomFormat.PIPER?Files.isRegularFile(directory().resolve("model.onnx.json")):
      Files.isRegularFile(directory().resolve("voices.bin"))&&Files.isRegularFile(directory().resolve("tokens.txt"))&&Files.isDirectory(directory().resolve("espeak-ng-data")));}
 @Override boolean ready(){return !removing()&&modelReady()&&nativeRuntime.ready();}
 @Override boolean downloadable(){return false;}
 @Override void verifyModel()throws IOException {
   if(!modelReady())throw new IOException("Incomplete custom voice");
   try{
     if(info.format()==CustomFormat.PIPER)checkPiper(directory().resolve("model.onnx.json"),info.speaker());
     else if(Files.size(directory().resolve("voices.bin"))==0||Files.size(directory().resolve("tokens.txt"))==0)throw new IOException("Empty Kokoro voice data");
   }catch(IOException e){invalid=true;throw e;}
 }
 static void checkPiper(Path path,int speaker)throws IOException {
   if(Files.size(path)>2_000_000)throw new IOException("Piper configuration is too large");
   try{
     JsonObject j=JsonParser.parseString(Files.readString(path)).getAsJsonObject();
     int rate=j.getAsJsonObject("audio").get("sample_rate").getAsInt(),n=j.get("num_speakers").getAsInt();
     if(rate<8000||rate>96000||n<1||speaker>=n||j.getAsJsonObject("phoneme_id_map").size()<1)
       throw new IOException("Invalid Piper audio/speaker/phoneme configuration");
   }catch(RuntimeException e){throw new IOException("Expected a Piper .onnx.json configuration",e);}
 }
 /** Imports from local files, then runs an actual synthesis before adding the voice to the catalog. */
 static CustomModelPack importVoice(Path voicesRoot,Path runtimeRoot,CustomVoice info,Path source,Path config,LongConsumer progress)throws Exception{
   if(!Files.isRegularFile(source,LinkOption.NOFOLLOW_LINKS)||!source.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".onnx"))
      throw new IOException("Choose a local ONNX model");
   if(Files.size(source)<1024||Files.size(source)>500_000_000L)throw new IOException("Model must be between 1 KB and 500 MB");
   if(info.format()==CustomFormat.PIPER)checkPiper(config,info.speaker());
   else if(!Files.isDirectory(config,LinkOption.NOFOLLOW_LINKS))throw new IOException("Choose the extracted Kokoro model directory");
   Files.createDirectories(voicesRoot);
   // Directory name is the generated stable ID, never a user path.
   Path target=voicesRoot.resolve(info.id()),temp=Files.createTempDirectory(voicesRoot,"voice-import-");
   try{
     copy(source,temp.resolve("model.onnx"),500_000_000L);
     if(info.format()==CustomFormat.PIPER){
       copy(config,temp.resolve("model.onnx.json"),2_000_000L);
       // Piper's portable C++ frontend emits Unicode codepoints, and rejects compound
       // aliases even if unused. Preserve every individual ID and discard only aliases
       // that can already be represented by their component codepoints.
       Path local=temp.resolve("model.onnx.json");
       JsonObject json=JsonParser.parseString(Files.readString(local)).getAsJsonObject(),map=json.getAsJsonObject("phoneme_id_map");
       for(String key:List.copyOf(map.keySet()))if(key.codePointCount(0,key.length())!=1){
         if(key.isEmpty()||!key.codePoints().allMatch(cp->map.has(new String(Character.toChars(cp)))))throw new IOException("Unsupported compound phoneme");
         map.remove(key);
       }
       Files.writeString(local,CustomVoice.GSON.toJson(json));
     }
     else{
       copy(config.resolve("voices.bin"),temp.resolve("voices.bin"),160_000_000L);
       copy(config.resolve("tokens.txt"),temp.resolve("tokens.txt"),2_000_000L);
       // Kokoro v0.19 and v1.x from sherpa-onnx provide the espeak data folder in the model pack.
       Path data=config.resolve("espeak-ng-data");
       copyDirectory(data,temp.resolve("espeak-ng-data"),80_000_000L);
       try(var files=Files.list(config)){
         for(Path p:files.filter(x->x.getFileName().toString().matches("(lexicon[^/]*\\.txt|[^/]*\\.fst)")).toList())
           copy(p,temp.resolve(p.getFileName()),20_000_000L);
       }
     }
     info.write(temp);
     CustomModelPack staged=new CustomModelPack(temp,runtimeRoot,info);
     staged.nativeRuntime.install(progress);
     try(SpeechEngine engine=new NativeVoiceEngine(staged)){
       short[] pcm=engine.synthesize(sample(info.language()),new Settings.Voice(0,0,1,.75f,.5f,true,false,0));
       if(pcm.length<20000)throw new IOException("Model did not produce audible test audio");
     }
     if(Files.exists(target))throw new IOException("Voice ID already exists");
     VerifiedDownload.move(temp,target);
     return new CustomModelPack(target,runtimeRoot,info);
   }finally{ModelPack.deleteTree(temp);}
 }
 static String sample(String language){
   return switch(language.split("-")[0]){
     case "ru"->"Привет, проверка голоса.";case "es"->"Hola, prueba de voz.";case "fr"->"Bonjour, essai de voix.";
     case "de"->"Hallo, Sprachtest.";case "it"->"Ciao, prova della voce.";case "pt"->"Olá, teste de voz.";
     case "zh"->"你好，语音测试。";case "ja"->"こんにちは。";case "hi"->"नमस्ते।";
     default->"Hello, voice test.";
   };
 }
 private static void copy(Path from,Path to,long limit)throws IOException{
   if(!Files.isRegularFile(from,LinkOption.NOFOLLOW_LINKS)||Files.size(from)>limit||Files.size(from)==0)
     throw new IOException("Missing or oversized voice file: "+from.getFileName());
   Files.copy(from,to);
 }
 private static void copyDirectory(Path source,Path dest,long limit)throws IOException {
   if(!Files.isDirectory(source,LinkOption.NOFOLLOW_LINKS))throw new IOException("Missing espeak-ng-data");
   try(var paths=Files.walk(source)){
     long total=0;int count=0;
     for(Path p:paths.toList()){
       if(++count>3000)throw new IOException("Too many model support files");
       Path target=dest.resolve(source.relativize(p));if(Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS))Files.createDirectories(target);
       else{if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||(total+=Files.size(p))>limit)throw new IOException("Invalid model support files");Files.copy(p,target);}
     }
   }
 }
}
