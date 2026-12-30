package io.github.adminddm.unmute;
import com.google.gson.*;
import java.io.*;
import java.util.*;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.Identifier;
public final class VoicePreviewCheck{
  static int checks;
  static void check(boolean pass,String text){if(!pass)throw new AssertionError(text);System.out.println("PASS "+text);checks++;}
  static InputStream resource(String name){return VoicePreviewCheck.class.getResourceAsStream("/assets/unmute/"+name);}
  static final class RecordingSounds extends SoundManager{
    final List<SoundInstance> played=new ArrayList<>(),stopped=new ArrayList<>();
    RecordingSounds(){super(null);}
    @Override public SoundEngine.PlayResult play(SoundInstance s){played.add(s);return SoundEngine.PlayResult.STARTED;}
    @Override public void stop(SoundInstance s){stopped.add(s);}
  }
  public static void main(String[] args)throws Exception{
    Gson gson=new GsonBuilder().registerTypeAdapter(SoundEventRegistration.class,new SoundEventRegistrationSerializer()).create();
    JsonObject sounds;try(var in=resource("sounds.json")){sounds=JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();}
    check(sounds.size()==2,"only two packaged previews");
    for(VoiceModel model:VoiceModel.values()){
      SoundEventRegistration event=gson.fromJson(sounds.get(model.previewPath()),SoundEventRegistration.class);
      check(event.getSounds().size()==1,"one vanilla sound asset for "+model);
      Sound audio=event.getSounds().getFirst();
      check(audio.shouldPreload()&&!audio.shouldStream(),"preloaded local UI sound "+model);
      check(audio.getPath().equals(Identifier.fromNamespaceAndPath("unmute","sounds/"+model.previewPath()+".ogg")),"actual Minecraft resource path "+model);
      try(var in=resource("sounds/"+model.previewPath()+".ogg");var vorbis=new JOrbisAudioStream(in)){
        var f=vorbis.getFormat();
        check(f.getSampleRate()==48000&&f.getChannels()==1,"Minecraft Vorbis decoder accepts 48k mono "+model);
        long[] n={0};float[] max={0};
        while(vorbis.readChunk((float v)->{n[0]++;max[0]=Math.max(max[0],Math.abs(v));})){}
        check(n[0]>4L*48000&&n[0]<6L*48000&&max[0]>.1f,"real decoded speech-length non-silent audio "+model+" samples="+n[0]);
      }
    }
    RecordingSounds manager=new RecordingSounds();
    VoicePreview.play(manager,VoiceModel.DIALOGS);
    check(manager.played.size()==1&&manager.stopped.isEmpty(),"first preview plays locally without a pack");
    var a=manager.played.get(0);
    check(a.getSource()==SoundSource.UI&&a.isRelative()&&!a.isLooping(),"normal Minecraft UI category, non-positional and nonlooping");
    check(a.getIdentifier().equals(Identifier.fromNamespaceAndPath("unmute","preview/dialogs")),"Fast routes to its own clip");
    VoicePreview.play(manager,VoiceModel.VOSK);
    check(manager.stopped.equals(List.of(a))&&manager.played.size()==2,"switch stops previous preview before starting new one");
    var b=manager.played.get(1);check(b.getIdentifier().equals(Identifier.fromNamespaceAndPath("unmute","preview/vosk")),"Balanced routes to its own clip");
    VoicePreview.stop(manager);VoicePreview.stop(manager);
    check(manager.stopped.equals(List.of(a,b)),"closing stops current preview; repeated stop is safe");
    System.out.println("VOICE_PREVIEW_PASS "+checks);
  }
}
