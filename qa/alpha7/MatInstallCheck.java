package io.github.adminddm.unmute;
import java.nio.file.*;
public class MatInstallCheck {
 public static void main(String[] args)throws Exception{
  var root=Path.of(args[0]);var p=new ModelPack(root,VoiceModel.MAT);
  if(!p.downloadable()||p.modelBytes()<1)throw new AssertionError("incorrect pin");
  p.install((step,n)->{if(step.equals("done"))System.out.println("installed Mat "+n);});
  if(!p.ready())throw new AssertionError("not ready");p.verifyModel();
  System.out.println("PASS: verified pinned Mat ZIP, portable interpreter and pack manifest readback");
 }
}
