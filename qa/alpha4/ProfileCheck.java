package io.github.adminddm.unmute;
import java.nio.file.*;
public class ProfileCheck{
 public static void main(String[] args)throws Exception{
 Path p=Files.createTempDirectory("unmute-profiles").resolve("settings.json");
 Settings s=Settings.load(p);if(s.speed!=.8f||s.pitch!=2f||s.variation!=.3f||s.monitor)throw new AssertionError("Masha defaults");
 s.speed=.85f;s.pitch=4;s.volume=.4f;s.variation=.2f;s.autoStress=false;s.normalize=false;s.selectSpeaker(2);
 if(s.speed!=.82f||s.pitch!=-1f||s.autoStress||!s.normalize)throw new AssertionError("Dima defaults");
 s.speed=1.2f;s.pitch=-2;s.save(p);
 s=Settings.load(p);if(s.speaker!=2||s.speed!=1.2f||s.pitch!=-2)throw new AssertionError("restart Dima");
 s.selectSpeaker(0);if(s.speed!=.85f||s.pitch!=4||s.volume!=.4f||s.variation!=.2f||s.autoStress||s.normalize)throw new AssertionError("restart Masha");
 s.selectSpeaker(2);if(s.speed!=1.2f||s.pitch!=-2)throw new AssertionError("Dima switch");
 Files.writeString(p,"{\"speaker\":2,\"speed\":0.95,\"pitch\":-3,\"variation\":0.4}");
 s=Settings.load(p);if(s.speaker!=2||s.speed!=.95f||s.pitch!=-3||s.variation!=.4f)throw new AssertionError("legacy Dima migration");
 s.selectSpeaker(0);if(s.speed!=.8f||s.pitch!=2||s.variation!=.3f)throw new AssertionError("legacy untouched voice");
 System.out.println("PASS: new profiles, independent voice switches, restart persistence, legacy migration and global monitor default");
 }
}
