package io.github.adminddm.unmute;
import java.nio.file.*;
public class VoskInstallCheck {
 public static void main(String[] args)throws Exception{
  var root=Path.of(args[0]);
  var p=new ModelPack(root,VoiceModel.VOSK);
  if(!p.downloadable()||p.modelBytes()!=782787154L)throw new AssertionError("incorrect pin");
  p.install((step,n)->{if(step.equals("done"))System.out.println("installed Vosk "+n);});
  if(!p.ready())throw new AssertionError("not ready");
  p.verifyModel();p.verifyRuntime();
  if(Files.exists(root.resolve("vosk-model-tts-ru-0.9-multi.zip")))throw new AssertionError("redundant archive");
  new ModelPack(root,VoiceModel.VOSK).verifyModel();
  System.out.println("PASS: verified pinned Vosk ZIP, nested extraction, shared ONNX runtime, offline readback");
 }
}
