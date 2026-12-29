package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.*;
public class RetiredPackCheck {
 static int n;
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);n++;System.out.println("PASS "+m);}
 static void file(Path p)throws Exception{Files.createDirectories(p.getParent());Files.writeString(p,"keep");}
 public static void main(String[] args)throws Exception{
  Path temp=Files.createTempDirectory("unmute-retired-test-"),root=temp.resolve("voicepacks"),cfg=temp.resolve("settings.json");
  try{
   for(String platform:List.of("linux-x64","windows-x64")){
    String v="mat-tts-v3-v1-"+platform;
    file(root.resolve(v+"/python/worker.py"));file(root.resolve(v+".zip"));file(root.resolve(v+".zip.part"));file(root.resolve(v+".installing-123/file"));
   }
   for(String keep:List.of("dialogs-ru-v1/model","vosk-model-tts-ru-0.9-multi/model","runtime/onnxruntime-1.20.0.jar","mat-tts-v3-v1-linux-x64-unrelated/file","keep.txt"))file(root.resolve(keep));
   file(temp.resolve("external/keep"));Files.createSymbolicLink(root.resolve("mat-tts-v3-v1-windows-x64.installing-link"),temp.resolve("external"));
   RetiredVoicePack.clean(root);RetiredVoicePack.clean(root);
   check(Files.exists(temp.resolve("external/keep")),"symlink target preserved");
   for(String platform:List.of("linux-x64","windows-x64")){
    String v="mat-tts-v3-v1-"+platform;
    for(String suffix:List.of(""," .zip".strip(),".zip.part",".installing-123",".installing-link"))check(!Files.exists(root.resolve(v+suffix),LinkOption.NOFOLLOW_LINKS),"removed "+v+suffix);
   }
   for(String keep:List.of("dialogs-ru-v1/model","vosk-model-tts-ru-0.9-multi/model","runtime/onnxruntime-1.20.0.jar","mat-tts-v3-v1-linux-x64-unrelated/file","keep.txt"))check(Files.readString(root.resolve(keep)).equals("keep"),"preserved "+keep);
   check(VoiceModel.values().length==2&&VoiceLanguage.RUSSIAN.models.size()==2,"only two selectable models");
   Files.writeString(cfg,"""
   {"model":"MAT","speed":1.8,"volume":0.1,"pitch":-4,"monitor":true,"preload":true,"queueLimit":7,"setupDone":true,"modelProfiles":{"MAT":{"speed":1},"VOSK":{"speed":1.31,"volume":0.7,"variation":0.3,"pitch":1.0,"normalize":false,"autoStress":false},"DIALOGS":{"speed":0.91,"volume":0.4,"variation":0.3,"pitch":3.0,"normalize":true,"autoStress":true}}}
   """);
   Settings s=Settings.load(cfg);
   check(s.retiredSelection&&s.model()==VoiceModel.VOSK,"old Mat selection migrated to Vosk");
   check(s.speed==1.31f&&s.volume==.7f&&s.pitch==1f&&!s.normalize&&!s.autoStress,"saved Vosk profile restored instead of Mat sliders");
   check(s.monitor&&s.preload&&s.queueLimit==7&&s.setupDone,"global settings preserved");
   s.selectModel(VoiceModel.DIALOGS);check(s.speed==.91f&&s.volume==.4f&&s.pitch==3f,"saved Dialogs profile preserved");
   s.save(cfg);check(!Files.readString(cfg).contains("MAT"),"retired model not serialized");
   Files.writeString(cfg,"{\"model\":\"MAT\",\"pitch\":-5,\"speed\":1.9}");s=Settings.load(cfg);
   check(s.model()==VoiceModel.VOSK&&s.pitch==.5f&&s.speed==1.15f&&s.volume==.6f,"recommended defaults replace old Mat values");
   Files.writeString(cfg,"{\"model\":\"DIALOGS\",\"speed\":1.17,\"modelProfiles\":{\"MAT\":{\"speed\":2}}}");s=Settings.load(cfg);
   check(s.model()==VoiceModel.DIALOGS&&s.speed==1.17f&&!s.retiredSelection,"non-Mat selected settings unchanged");
   check(!Files.readString(cfg).contains("MAT"),"inactive Mat profile removed");
   System.out.println("RETIREMENT_PASS "+n);
  }finally{ModelPack.deleteTree(temp);}
 }
}
