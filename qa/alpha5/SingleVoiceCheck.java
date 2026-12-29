package io.github.adminddm.unmute;
import java.nio.file.*;
public class SingleVoiceCheck {
 static void require(boolean found,String label){if(!found)throw new AssertionError(label);}
 public static void main(String[] args)throws Exception{
  Path p=Files.createTempDirectory("unmute-single-voice").resolve("settings.json");
  Settings s=Settings.load(p);require(s.speed==.8f&&s.pitch==2&&s.variation==.30f&&s.volume==.9f&&s.autoStress&&s.normalize&&!s.monitor,"new defaults");
  require(s.voice().speaker()==0&&s.voice().emotion()==0,"single speaker");
  for(int id:new int[]{-1,0,1,2,3,999})require(new Settings.Voice(id,13,1,.9f,.3f,true,true).speaker()==0,"obsolete speaker bypass");
  Files.writeString(p,"{\"speaker\":2,\"monitor\":true,\"queueLimit\":7,\"speed\":0.82,\"pitch\":-1,\"voiceProfiles\":{\"masha\":{\"speed\":0.7,\"pitch\":3.5,\"variation\":0.25,\"volume\":0.8,\"autoStress\":true,\"normalize\":false},\"dima\":{\"speed\":0.82,\"pitch\":-1}},\"commands\":{\"msg\":1}}");
  s=Settings.load(p);require(s.speed==.7f&&s.pitch==3.5f&&s.variation==.25f&&s.volume==.8f&&s.autoStress&&!s.normalize&&s.monitor&&s.queueLimit==7&&s.commands.get("msg")==1,"selected obsolete speaker should restore surviving profile");
  String saved=Files.readString(p);require(!saved.contains("speaker")&&!saved.contains("voiceProfiles")&&!saved.contains("masha")&&!saved.contains("dima"),"obsolete keys remain");
  s=Settings.load(p);require(s.speed==.7f&&s.pitch==3.5f,"restart");
  Files.writeString(p,"{\"speaker\":0,\"speed\":0.95,\"pitch\":4,\"variation\":0.4}");
  s=Settings.load(p);require(s.speed==.95f&&s.pitch==4&&s.variation==.4f,"legacy active voice settings");
  Files.writeString(p,"{\"speaker\":2,\"speed\":1.9,\"pitch\":-6,\"monitor\":true,\"queueLimit\":9}");
  s=Settings.load(p);require(s.speed==.8f&&s.pitch==2&&s.variation==.30f&&s.monitor&&s.queueLimit==9,"legacy removed speaker restores default, global settings retained");
  s.speed=1.15f;s.pitch=-2f;s.save(p);
  s=Settings.load(p);require(s.speed==1.15f&&s.pitch==-2f,"new schema persists");
  System.out.println("PASS: fixed speaker, fresh defaults, obsolete profile migration, legacy migration, saved JSON cleanup, restart persistence and global settings");
 }
}
