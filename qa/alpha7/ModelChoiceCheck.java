package io.github.adminddm.unmute;
import java.nio.file.*;
public class ModelChoiceCheck {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
  Path p=Files.createTempDirectory("unmute-model-choice").resolve("settings.json");
  Settings s=Settings.load(p);check(s.model()==VoiceModel.DIALOGS&&s.speed==.8f&&s.pitch==2f,"old default");s.speed=.73f;s.pitch=3.5f;s.monitor=true;
  s.selectModel(VoiceModel.VOSK);check(s.speed==1.15f&&s.pitch==.5f&&s.volume==.60f&&s.variation==.20f&&s.monitor,"new Vosk defaults and global monitor");s.pitch=-1.5f;s.speed=1.2f;
  s.selectModel(VoiceModel.MAT);check(s.speed==1f&&s.pitch==0,"new Mat defaults");s.pitch=.5f;
  s.selectModel(VoiceModel.DIALOGS);check(s.speed==.73f&&s.pitch==3.5f,"restore original");
  s.selectModel(VoiceModel.VOSK);check(s.pitch==-1.5f&&s.speed==1.2f,"restore Vosk");
  s.save(p);s=Settings.load(p);check(s.model()==VoiceModel.VOSK&&s.pitch==-1.5f,"persistent model");
  s.selectModel(VoiceModel.MAT);check(s.pitch==.5f,"persistent Mat profile");
  var q=new VoiceQueue();q.add("мя",s.voice(),VoiceModel.MAT,3,false);var old=q.next();check(old.model()==VoiceModel.MAT,"jobs capture model");q.clear();check(!q.valid(old),"switch invalidates pending result");
  q.add("бо",s.voice(),VoiceModel.VOSK,3,false);check(q.next().model()==VoiceModel.VOSK,"fresh model");
  System.out.println("PASS: model choice + per-model settings + restart + queue invalidation");
 }
}
