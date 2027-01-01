package io.github.adminddm.unmute;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.system.MemoryUtil;

/** Minecraft 26.3+ uses SDL rather than GLFW/TinyFileDialogs. SDL invokes the
 * callback exactly once, asynchronously. Keep one callback alive for the
 * client lifetime and copy native path memory before returning to SDL. */
final class SdlFilePicker {
 private static final AtomicReference<Consumer<String>> PENDING=new AtomicReference<>();
 private static final SDL_DialogFileCallback CALLBACK=SDL_DialogFileCallback.create((userdata,filelist,filter)->{
  Consumer<String> result=PENDING.getAndSet(null);
  if(result==null)return;
  String selected=null;
  if(filelist!=0){long address=MemoryUtil.memGetAddress(filelist);if(address!=0)selected=MemoryUtil.memUTF8(address);}
  result.accept(selected);
 });
 static boolean open(Minecraft mc, boolean folder, String initial, Consumer<String> result){
  if(!PENDING.compareAndSet(null,result))return false;
  try{
   long window=mc.getWindow().handle();
   String location=initial==null||initial.isBlank()?null:initial;
   if(folder)SDLDialog.SDL_ShowOpenFolderDialog(CALLBACK,0L,window,location,false);
   else SDLDialog.SDL_ShowOpenFileDialog(CALLBACK,0L,window,null,location,false);
   return true;
  }catch(RuntimeException|LinkageError failure){PENDING.compareAndSet(result,null);throw failure;}
 }
}
