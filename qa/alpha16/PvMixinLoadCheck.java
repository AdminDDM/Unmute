import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;
public final class PvMixinLoadCheck{
 public static void main(String[] args)throws Exception{
  ClassLoader loader=new Knot(EnvType.CLIENT).init(args);
  Class<?> guard=Class.forName("io.github.adminddm.unmute.PvCompatibility",true,loader);
  if(!Boolean.TRUE.equals(guard.getMethod("supported").invoke(null)))throw new AssertionError("Compatibility guard rejected release");
  for(String name:new String[]{"su.plo.voice.client.audio.capture.VoiceAudioCapture","su.plo.voice.client.audio.capture.VoiceClientActivation","su.plo.voice.client.audio.capture.VoiceAudioCapture$EncodedCapture"}){
   Class<?> test=Class.forName(name,false,loader);
   long hooks=java.util.Arrays.stream(test.getDeclaredMethods()).filter(m->m.getName().contains("unmute$")).count();
   if(hooks==0)throw new AssertionError("No injected hook "+name);
   System.out.println("PASS "+name+" hooks="+hooks);
  }
  System.out.println("PV_MIXIN_PASS");
 }
}
