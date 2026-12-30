import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;
public final class DualMixinLoadCheck{
 public static void main(String[] args)throws Exception{
  ClassLoader loader=new Knot(EnvType.CLIENT).init(args);
  for(String name:new String[]{"su.plo.voice.client.audio.capture.VoiceAudioCapture","su.plo.voice.client.audio.capture.VoiceClientActivation","de.maxhenkel.voicechat.voice.client.MicThread","net.minecraft.client.gui.screens.ChatScreen"}){
   Class<?> test=Class.forName(name,false,loader);
   if(java.util.Arrays.stream(test.getDeclaredMethods()).noneMatch(m->m.getName().contains("unmute$")))throw new AssertionError("Missing hook "+name);
   System.out.println("PASS "+name);
  }
  System.out.println("DUAL_MIXIN_PASS");
 }
}
