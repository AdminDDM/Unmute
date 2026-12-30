package io.github.adminddm.unmute;
import java.util.function.Consumer;
import java.util.function.Predicate;
/** Pure client-side router: a matching message is consumed even if speech is unavailable. */
final class VoiceOnlyChat {
 private VoiceOnlyChat(){}
 private static void notify(Consumer<String> feedback,String key){try{feedback.accept(key);}catch(RuntimeException|LinkageError ignored){}}
 static boolean validPrefix(String prefix){
  return prefix!=null&&prefix.codePointCount(0,prefix.length())<=8
   &&prefix.codePoints().noneMatch(c->c=='/'||c=='§'||Character.isWhitespace(c)||Character.isSpaceChar(c)||Character.isISOControl(c));
 }
 static boolean intercept(String raw,String prefix,Predicate<String> speak,Consumer<String> feedback){
  if(prefix==null||prefix.isEmpty()||!validPrefix(prefix)||!raw.startsWith(prefix))return false;
  String text=raw.substring(prefix.length()).stripLeading();
  if(text.isBlank())notify(feedback,"unmute.voice_only.no_text");
  else {
   boolean accepted=false;
   try{accepted=speak.test(text);}catch(RuntimeException|LinkageError ignored){/* Never send private text as a fallback. */}
   if(!accepted)notify(feedback,"unmute.voice_only.unavailable");
  }
  return true; // Never fall back to publishing the user's voice-only text.
 }
}
