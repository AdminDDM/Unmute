import java.nio.*;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;
public final class SdlPickerCheck {
 public static void main(String[] args)throws Exception{
  var l=new Knot(EnvType.CLIENT).init(args);
  var type=Class.forName("io.github.adminddm.unmute.SdlFilePicker",true,l);
  var p=type.getDeclaredField("PENDING");p.setAccessible(true);
  var c=type.getDeclaredField("CALLBACK");c.setAccessible(true);
  @SuppressWarnings("unchecked") var pending=(AtomicReference<Consumer<String>>)p.get(null);
  var callback=c.get(null);
  var invoke=Class.forName("org.lwjgl.sdl.SDL_DialogFileCallback",true,l).getMethod("invoke",long.class,long.class,int.class);
  AtomicReference<String> result=new AtomicReference<>();AtomicInteger calls=new AtomicInteger();
  Consumer<String> consume=x->{result.set(x);calls.incrementAndGet();};
  String sample="/tmp/голос 🇬🇧.onnx";
  try(MemoryStack stack=MemoryStack.stackPush()){
   ByteBuffer utf8=stack.UTF8(sample);
   var list=stack.mallocPointer(2);list.put(0,org.lwjgl.system.MemoryUtil.memAddress(utf8)).put(1,0L);
   pending.set(consume);invoke.invoke(callback,0L,list.address(),0);
   if(!sample.equals(result.get())||pending.get()!=null||calls.get()!=1)throw new AssertionError("selection");
   invoke.invoke(callback,0L,list.address(),0);if(calls.get()!=1)throw new AssertionError("duplicate callback");
   list.put(0,0L);pending.set(consume);invoke.invoke(callback,0L,list.address(),0);
   if(result.get()!=null||calls.get()!=2||pending.get()!=null)throw new AssertionError("cancel");
   pending.set(consume);invoke.invoke(callback,0L,0L,0);
   if(result.get()!=null||calls.get()!=3||pending.get()!=null)throw new AssertionError("error path");
  }
  System.out.println("SDL_PICKER_CALLBACK_PASS: UTF-8 selection, duplicate ignored, cancel, error.");
 }
}
