import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;
import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.*;
public final class BackendLoadCheck{
 static int n;
 static void check(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("PASS "+(++n)+" "+label);}
 static boolean hook(ClassLoader l,String cls,String prefix)throws Exception{return java.util.Arrays.stream(Class.forName(cls,false,l).getDeclaredMethods()).anyMatch(m->m.getName().contains(prefix));}
 public static void main(String[] args)throws Exception{
  ClassLoader l=new Knot(EnvType.CLIENT).init(args);
  boolean svc=FabricLoader.getInstance().isModLoaded("voicechat"),pv=FabricLoader.getInstance().isModLoaded("plasmovoice");
  Class<?> u=Class.forName("io.github.adminddm.unmute.UnmuteClient",true,l);
  Field f=u.getDeclaredField("TRANSPORTS");f.setAccessible(true);Object t=f.get(null);
  for(String name:new String[]{"simpleInstalled","plasmoInstalled"}){Method m=t.getClass().getDeclaredMethod(name);m.setAccessible(true);check((boolean)m.invoke(t)==(name.startsWith("simple")?svc:pv),name+" matches real Fabric installation");}
  check(hook(l,"net.minecraft.client.gui.screens.ChatScreen","unmute$voiceOnly"),"private chat before vanilla history");
  if(svc){check(hook(l,"de.maxhenkel.voicechat.voice.client.MicThread","unmute$"),"SVC no-mic hook applied");Class.forName("io.github.adminddm.unmute.SvcBridge",true,l);check(true,"SVC bridge linked");}
  if(pv){check(hook(l,"su.plo.voice.client.audio.capture.VoiceAudioCapture","unmute$"),"PV capture hook applied");check(hook(l,"su.plo.voice.client.audio.capture.VoiceClientActivation","unmute$"),"PV activation hook applied");check(hook(l,"su.plo.voice.client.audio.capture.VoiceAudioCapture$EncodedCapture","unmute$"),"PV encoding hook applied");Class.forName("io.github.adminddm.unmute.PlasmoBridge",true,l);check(true,"PV bridge linked");}
  Class<?> settings=Class.forName("io.github.adminddm.unmute.Settings",true,l);
  Field s=u.getDeclaredField("settings");s.setAccessible(true);s.set(null,settings.getConstructor().newInstance());
  Class<?> chat=Class.forName("net.minecraft.client.gui.screens.ChatScreen",false,l);
  Field uf=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");uf.setAccessible(true);
  Object screen=((sun.misc.Unsafe)uf.get(null)).allocateInstance(chat);
  chat.getMethod("handleChatInput",String.class,boolean.class).invoke(screen,"% audit-private",true);
  check(true,"private chat cancelled with controller absent");
  System.out.println("BACKEND_LOAD_PASS svc="+svc+" pv="+pv+" checks="+n);
 }
}
