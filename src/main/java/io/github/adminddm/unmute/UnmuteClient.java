package io.github.adminddm.unmute;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;
import org.slf4j.*;
import java.nio.file.Path;

public final class UnmuteClient implements ClientModInitializer {
 static final Logger LOG=LoggerFactory.getLogger("Unmute");
 static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("unmute/settings.json");
 static final VoicePacks PACKS=new VoicePacks(FabricLoader.getInstance().getGameDir().resolve("unmute/voicepacks"));
 static final ModelPack PACK=PACKS.get(VoiceModel.DIALOGS); // Compatibility for diagnostics.
 static ModelPack selectedPack(){return PACKS.get(settings.model());}
 static void chooseModel(VoiceModel model){settings.selectModel(model);controller.selectModel();settings.setupDone=true;save();}
 static volatile Settings settings;
 static volatile SpeechController controller;
 private static boolean setupShown;
 @Override public void onInitializeClient(){
  settings=Settings.load(FILE);controller=new SpeechController(PACKS,()->settings);
  ClientSendMessageEvents.CHAT.register(text->controller.submit(text,false));
  ClientSendMessageEvents.COMMAND.register(command->controller.submit(settings.commandText(command),false));
  ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->controller.clear());
  ClientPlayConnectionEvents.JOIN.register((handler,sender,client)->controller.clear());
  ClientLifecycleEvents.CLIENT_STOPPING.register(client->controller.close());
  KeyMapping.Category category=KeyMapping.Category.register(Identifier.fromNamespaceAndPath("unmute","controls"));
  KeyMapping toggle=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.unmute.toggle",InputConstants.Type.KEYSYM,InputConstants.UNKNOWN.getValue(),category));
  KeyMapping menu=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.unmute.settings",InputConstants.Type.KEYSYM,InputConstants.UNKNOWN.getValue(),category));
  // Fabric's ordinary key mapping dispatch. No speech generation or audio polling occurs on game ticks.
  ClientTickEvents.END_CLIENT_TICK.register(client->{while(toggle.consumeClick()){settings.enabled=!settings.enabled;controller.clear();save();}while(menu.consumeClick()){client.setScreen(new UnmuteScreen(client.screen));}});
  ScreenEvents.AFTER_INIT.register((client,screen,w,h)->{if(screen instanceof TitleScreen&&(!settings.setupDone||(selectedPack().modelReady()&&!selectedPack().ready()))&&!setupShown){setupShown=true;client.execute(()->{if(client.screen==screen)client.setScreen(!settings.setupDone?new ModelSelectScreen(screen):new PackScreen(screen,settings.model()));});}});
 }
 static void save(){settings.save(FILE);}
 public static boolean voicePackReady(){return selectedPack().ready();}
}
