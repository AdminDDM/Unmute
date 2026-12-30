package io.github.adminddm.unmute;
enum VoiceTransport {
 AUTO,SIMPLE,PLASMO;
 String key(){return "unmute.transport."+name().toLowerCase(java.util.Locale.ROOT);}
}
