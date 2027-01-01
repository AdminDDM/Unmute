package io.github.adminddm.unmuteqa;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import java.io.File;
public final class UiHarness implements ClientModInitializer {
 int tick,shot; Screen base; boolean armed;
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::update);}
 private Screen screen(String name,Screen parent)throws Exception{
  var cls=Class.forName("io.github.adminddm.unmute."+name);var ctor=cls.getDeclaredConstructor(Screen.class);ctor.setAccessible(true);return (Screen)ctor.newInstance(parent);
 }
 private void update(Minecraft mc){try{
  if(!armed){if(!(mc.screen instanceof TitleScreen))return;base=mc.screen;armed=true;}
  if(++tick%50!=0)return;
  String[] names={"UnmuteScreen","LanguageSelectScreen","ModelSelectScreen","VoiceTransportScreen","VoicePrefixScreen"};
  if(shot>=names.length*2){mc.stop();return;}
  if(shot%2==0){mc.setScreen(screen(names[shot/2],base));System.out.println("UI_OPEN "+names[shot/2]+" "+mc.screen.width+"x"+mc.screen.height+" widgets="+mc.screen.children().size());}
  else {String name=names[shot/2]+".png";Screenshot.grab(new File("."),name,mc.getMainRenderTarget(),1,c->System.out.println("UI_SHOT "+c.getString()));}
  shot++;
 }catch(Exception e){e.printStackTrace();System.out.println("UI_ERROR");mc.stop();}}
}
