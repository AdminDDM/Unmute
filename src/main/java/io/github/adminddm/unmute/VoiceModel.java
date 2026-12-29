package io.github.adminddm.unmute;

/** Stable settings IDs, never localized. Both are built-in Russian female voices. */
enum VoiceModel {
 DIALOGS("dialogs"), VOSK("vosk");
 final String key;
 VoiceModel(String key){this.key=key;}
 String labelKey(){return "voice."+key;}
 String detailKey(){return "voice."+key+".detail";}
 String licenseKey(){return "voice."+key+".license";}
 boolean supported(){return true;}
}
