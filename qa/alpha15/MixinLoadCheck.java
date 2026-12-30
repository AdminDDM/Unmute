import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;
public final class MixinLoadCheck {
 public static void main(String[] args)throws Exception{
  ClassLoader loader=new Knot(EnvType.CLIENT).init(args);
  Class<?> chat=Class.forName("net.minecraft.client.gui.screens.ChatScreen",false,loader);
  boolean injected=java.util.Arrays.stream(chat.getDeclaredMethods()).anyMatch(m->m.getName().contains("unmute$voiceOnly"));
  if(!injected)throw new AssertionError("Voice-only mixin was not applied to actual ChatScreen");
  System.out.println("MIXIN_PASS actual Minecraft ChatScreen contains Unmute voice-only callback");
  // Allocate an uninitialized screen (no window or Minecraft instance) so any
  // accidental vanilla history or packet call would dereference null and fail.
  java.lang.reflect.Field field=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);
  sun.misc.Unsafe unsafe=(sun.misc.Unsafe)field.get(null);
  Object screen=unsafe.allocateInstance(chat);
  Class<?> client=Class.forName("io.github.adminddm.unmute.UnmuteClient",true,loader);
  Class<?> settings=Class.forName("io.github.adminddm.unmute.Settings",true,loader);
  java.lang.reflect.Field s=client.getDeclaredField("settings");s.setAccessible(true);s.set(null,settings.getConstructor().newInstance());
  var submit=chat.getMethod("handleChatInput",String.class,boolean.class);
  submit.invoke(screen,"% private phrase",true); // controller intentionally absent
  System.out.println("MIXIN_PASS prefixed input returns before actual vanilla history/send, even without speech");
  try{submit.invoke(screen,"normal chat",true);throw new AssertionError("Normal chat was intercepted");}
  catch(java.lang.reflect.InvocationTargetException expected){if(!(expected.getCause() instanceof NullPointerException))throw expected;}
  System.out.println("MIXIN_PASS ordinary chat continues into vanilla path");
 }
}
