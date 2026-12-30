package io.github.adminddm.unmute;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.network.chat.Component;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.locale.Language;
import org.slf4j.*;
import java.nio.file.Path;

public final class UnmuteClient implements ClientModInitializer {
 static final Logger LOG=LoggerFactory.getLogger("Unmute");
 static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("unmute/settings.json");
 static final VoicePacks PACKS=new VoicePacks(FabricLoader.getInstance().getGameDir().resolve("unmute/voicepacks"));
 static final TransportManager TRANSPORTS=new TransportManager(FabricLoader.getInstance().isModLoaded("voicechat"),FabricLoader.getInstance().isModLoaded("plasmovoice"));
 static final ModelPack PACK=PACKS.get(VoiceModel.DIALOGS); // Compatibility for diagnostics.
 static ModelPack selectedPack(){return PACKS.get(settings.model());}
 static void chooseModel(VoiceModel model){if(model.chatterbox()&&!settings.model().chatterbox())settings.preload=true;settings.selectModel(model);controller.selectModel();settings.setupDone=true;save();}
 static volatile Settings settings;
 static volatile SpeechController controller;
 private static boolean setupShown;
 @Override public void onInitializeClient(){
  settings=Settings.load(FILE);
  if(!PACKS.contains(settings.model())){settings.selectModel(VoiceModel.DIALOGS);settings.setupDone=PACK.ready();save();}
  if(settings.retiredSelection){
   if(!selectedPack().ready()&&PACK.ready())settings.selectModel(VoiceModel.DIALOGS);
   if(!selectedPack().ready())settings.setupDone=false;
   save();
  }
  RetiredVoicePack.cleanAsync(FabricLoader.getInstance().getGameDir().resolve("unmute/voicepacks"));
  controller=new SpeechController(PACKS,()->settings);
  refreshTransport();
  if(TRANSPORTS.plasmoInstalled())try{PlasmoBridge.load();}catch(RuntimeException|LinkageError e){LOG.warn("Plasmo Voice bridge unavailable",e);}
  HudElementRegistry.attachElementBefore(VanillaHudElements.OVERLAY_MESSAGE,Identifier.fromNamespaceAndPath("unmute","voice_loading"),(graphics,delta)->{
   Minecraft mc=Minecraft.getInstance();
   VoiceModel model=controller.loadingModel();
   if(model==null||mc.player==null)return;
   graphics.centeredText(mc.font,Component.translatable("unmute.hud.loading",modelLabel(model)),graphics.guiWidth()/2,Math.max(4,graphics.guiHeight()-82),0xffffffff);
  });
  // Fallback for non-ChatScreen callers of the vanilla sendChat path. ALLOW_CHAT
  // is fired before signing/sending the chat packet, and CHAT is not fired if false.
  ClientSendMessageEvents.ALLOW_CHAT.register(text->!interceptVoiceOnly(text));
  ClientSendMessageEvents.CHAT.register(text->controller.submit(text,false));
  ClientSendMessageEvents.COMMAND.register(command->controller.submit(settings.commandText(command),false));
  ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->controller.worldActive(false));
  ClientPlayConnectionEvents.JOIN.register((handler,sender,client)->{controller.clear();controller.worldActive(true);});
  ClientLifecycleEvents.CLIENT_STOPPING.register(client->controller.close());
  KeyMapping.Category category=KeyMapping.Category.register(Identifier.fromNamespaceAndPath("unmute","controls"));
  KeyMapping toggle=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.unmute.toggle",InputConstants.Type.KEYSYM,InputConstants.UNKNOWN.getValue(),category));
  KeyMapping menu=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.unmute.settings",InputConstants.Type.KEYSYM,InputConstants.UNKNOWN.getValue(),category));
  // Fabric's ordinary key mapping dispatch. No speech generation or audio polling occurs on game ticks.
  ClientTickEvents.END_CLIENT_TICK.register(client->{refreshTransport();while(toggle.consumeClick()){settings.enabled=!settings.enabled;controller.clear();controller.prewarm();save();}while(menu.consumeClick()){client.setScreen(new UnmuteScreen(client.screen));}showSetupWhenLoaded(client);});
 }
 private static void showSetupWhenLoaded(Minecraft client){
  if(setupShown||!(client.screen instanceof TitleScreen))return;
  setupShown=true;
  if(settings.setupDone&&(!selectedPack().modelReady()||selectedPack().ready()))return;
  // Wait for the initial resource reload; in a custom/missing-resource setup Minecraft may
  // not yet have added mod translations to its active language. Refresh them once, not every tick.
  if(!Language.getInstance().has("unmute.language.choose"))client.getLanguageManager().onResourceManagerReload(client.getResourceManager());
  if(client.screen instanceof TitleScreen screen)client.setScreen(!settings.setupDone?new LanguageSelectScreen(screen):settings.model().custom()?new LanguageSelectScreen(screen):new PackScreen(screen,settings.model()));
 }
 /** Called before the GUI adds the message to local recent-chat history. */
 public static boolean interceptVoiceOnly(String raw){
  Settings s=settings;SpeechController speech=controller;
  if(s==null)return false;
  return VoiceOnlyChat.intercept(raw,s.voiceOnlyPrefix,text->speech!=null&&speech.submit(text,false),key->{
   Minecraft mc=Minecraft.getInstance();
   if(mc.player!=null)mc.gui.setOverlayMessage(Component.translatable(key),false);
  });
 }
 static void refreshTransport(){Settings s=settings;if(s!=null)TRANSPORTS.refresh(controller,s.voiceTransport);}
 static Component modelLabel(VoiceModel model){return model.custom()?Component.literal(model.title):Component.translatable("unmute."+model.labelKey());}
 static void save(){settings.save(FILE);}
 public static boolean voicePackReady(){return selectedPack().ready();}
}
