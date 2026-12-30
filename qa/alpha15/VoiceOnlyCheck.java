package io.github.adminddm.unmute;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;
public final class VoiceOnlyCheck {
 static int n;
 static void check(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("PASS "+(++n)+" "+label);}
 public static void main(String[] args)throws Exception{
  Settings s=new Settings();check(s.voiceOnlyPrefix.equals("%"),"default % prefix");
  Path config=Files.createTempDirectory("unmute-prefix-").resolve("settings.json");
  s.voiceOnlyPrefix="!!";s.save(config);s=Settings.load(config);check(s.voiceOnlyPrefix.equals("!!"),"custom prefix survives restart");
  s.voiceOnlyPrefix="";s.save(config);check(Settings.load(config).voiceOnlyPrefix.isEmpty(),"blank disables and persists");
  Files.writeString(config,"{\"model\":\"VOSK\"}");check(Settings.load(config).voiceOnlyPrefix.equals("%"),"old configs default to %");
  s.voiceOnlyPrefix="/";s.validate();check(s.voiceOnlyPrefix.isEmpty(),"invalid persisted prefix disabled");
  for(String p:List.of(" ","/","a b","012345678","\n","§"))check(!VoiceOnlyChat.validPrefix(p),"invalid prefix rejected");
  for(String p:List.of("","%","!!","мя","🌙"))check(VoiceOnlyChat.validPrefix(p),"valid prefix "+p);
  List<String> spoken=new ArrayList<>(),notice=new ArrayList<>(),server=new ArrayList<>(),history=new ArrayList<>();
  AtomicReference<String> prefix=new AtomicReference<>("%");
  AtomicBoolean ready=new AtomicBoolean(true);
  java.util.function.Predicate<String> speak=text->{if(!ready.get())return false;spoken.add(text);return true;};
  ClientSendMessageEvents.ALLOW_CHAT.register(text->!VoiceOnlyChat.intercept(text,prefix.get(),speak,notice::add));
  ClientSendMessageEvents.CHAT.register(server::add);
  java.util.function.Consumer<String> gui=text->{
    // Exact ordering of ChatScreen.handleChatInput with the new HEAD injection:
    if(VoiceOnlyChat.intercept(text,prefix.get(),speak,notice::add))return;
    history.add(text);
    if(ClientSendMessageEvents.ALLOW_CHAT.invoker().allowSendChatMessage(text))ClientSendMessageEvents.CHAT.invoker().onSendChatMessage(text);
  };
  gui.accept("% hello");check(spoken.equals(List.of("hello")),"prefix stripped and submitted exactly once");
  check(server.isEmpty()&&history.isEmpty(),"GUI interception prevents both simulated history and server send");
  gui.accept("ordinary text");check(server.equals(List.of("ordinary text"))&&history.equals(server),"ordinary chat unchanged");
  gui.accept("hello % later");check(server.size()==2&&spoken.size()==1,"prefix must be at start");
  gui.accept("%");check(server.size()==2&&spoken.size()==1&&notice.contains("unmute.voice_only.no_text"),"empty private text neither sent nor spoken");
  ready.set(false);gui.accept("% private unavailable");check(server.size()==2&&history.size()==2&&notice.contains("unmute.voice_only.unavailable"),"disabled or unavailable voice cannot leak text");
  ready.set(true);prefix.set("!!");gui.accept("!!  привет");check(spoken.getLast().equals("привет")&&server.size()==2,"custom multi-symbol prefix and Unicode body");
  gui.accept("% old prefix");check(server.size()==3,"previous prefix becomes ordinary text");
  prefix.set("");gui.accept("!! normal");check(server.size()==4,"empty prefix disables interception");
  prefix.set("%");
  check(!ClientSendMessageEvents.ALLOW_CHAT.invoker().allowSendChatMessage("% direct call"),"actual Fabric ALLOW_CHAT veto on direct client send");
  check(spoken.getLast().equals("direct call"),"fallback speaks private message");
  check(ClientSendMessageEvents.ALLOW_CHAT.invoker().allowSendChatMessage("ordinary direct"),"actual Fabric event permits normal message");
  check(VoiceOnlyChat.intercept("% secret","%",text->{throw new IllegalStateException();},key->{throw new IllegalStateException();}),"even a failed router/notification cannot publish private text");
  check(!VoiceOnlyChat.intercept("/msg bob hi","%",speak,notice::add),"slash commands unchanged");
  System.out.println("VOICE_ONLY_PASS "+n);
 }
}
