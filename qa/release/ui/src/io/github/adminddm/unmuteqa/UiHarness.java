package io.github.adminddm.unmuteqa;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import java.io.File;
public final class UiHarness implements ClientModInitializer {
 int tick,shot,previewTicks; Screen base; boolean armed;
 net.minecraft.client.resources.sounds.SoundInstance preview;
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::update);}
 private Screen screen(String name,Screen parent)throws Exception{
  var cls=Class.forName("io.github.adminddm.unmute."+name);
  if(name.equals("CustomLanguageScreen")){
   var language=screen("LanguageSelectScreen",parent);
   var ctor=cls.getDeclaredConstructor(language.getClass());ctor.setAccessible(true);
   return (Screen)ctor.newInstance(language);
  }
  if(name.equals("CustomImportScreen")){
   var format=Class.forName("io.github.adminddm.unmute.CustomFormat");var ctor=cls.getDeclaredConstructor(Screen.class,format);
   ctor.setAccessible(true);return (Screen)ctor.newInstance(parent,Enum.valueOf((Class)format,"PIPER"));
  }
  var ctor=cls.getDeclaredConstructor(Screen.class);ctor.setAccessible(true);return (Screen)ctor.newInstance(parent);
 }
 private void update(Minecraft mc){try{
  if(!armed){if(!(mc.screen instanceof TitleScreen))return;base=mc.screen;armed=true;for(String key:new String[]{"key.unmute.toggle","key.unmute.settings"}){var mapping=net.minecraft.client.KeyMapping.get(key);if(mapping==null)throw new AssertionError("Missing key "+key);System.out.println("UI_KEY "+key+" "+mapping.getTranslatedKeyMessage().getString());}}
  if(preview!=null && ++previewTicks>=8){
   if(!mc.getSoundManager().isActive(preview))throw new AssertionError("Preview did not play");
   System.out.println("UI_PREVIEW_PASS");preview=null;
  }
  if(++tick%50!=0)return;
  String[] names=Boolean.getBoolean("unmute.qa.uiCustomOnly")?new String[]{"CustomLanguageScreen","CustomImportScreen"}:new String[]{"UnmuteScreen","LanguageSelectScreen","ModelSelectScreen","VoiceTransportScreen","VoicePrefixScreen","CustomLanguageScreen","CustomImportScreen"};
  if(shot>=names.length*2){mc.stop();return;}
  if(shot%2==0){mc.setScreen(screen(names[shot/2],base));System.out.println("UI_OPEN "+names[shot/2]+" "+mc.screen.width+"x"+mc.screen.height+" widgets="+mc.screen.children().size());
   if(names[shot/2].equals("ModelSelectScreen")){
    var cls=Class.forName("io.github.adminddm.unmute.VoicePreview");var model=Class.forName("io.github.adminddm.unmute.VoiceModel");
    var play=cls.getDeclaredMethod("play",Minecraft.class,model);play.setAccessible(true);
    var selected=model.getDeclaredField("DIALOGS");selected.setAccessible(true);play.invoke(null,mc,selected.get(null));
    var playing=cls.getDeclaredField("playing");playing.setAccessible(true);preview=(net.minecraft.client.resources.sounds.SoundInstance)playing.get(null);previewTicks=0;
   }
   if(names[shot/2].equals("CustomImportScreen")){
    String sample=System.getProperty("unmute.qa.sampleModel");
    if(sample!=null){var model=java.nio.file.Path.of(sample);var cfg=java.nio.file.Path.of(sample+".json");
     mc.screen.onFilesDrop(java.util.List.of(model,cfg));
     for(var pair:java.util.Map.of("model",model.toString(),"config",cfg.toString()).entrySet()){
      var f=mc.screen.getClass().getDeclaredField(pair.getKey());f.setAccessible(true);
      var box=(net.minecraft.client.gui.components.EditBox)f.get(mc.screen);
      if(!box.getValue().equals(pair.getValue()))throw new AssertionError("Drop did not populate "+pair.getKey());
     }
     System.out.println("UI_CUSTOM_DROP_PASS");
    }
   }
  }
  else {String name=names[shot/2]+".png";Screenshot.grab(new File("."),name,mc.getMainRenderTarget(),1,c->System.out.println("UI_SHOT "+c.getString()));}
  shot++;
 }catch(Exception|AssertionError e){e.printStackTrace();System.out.println("UI_ERROR");mc.stop();}}
}
