package io.github.adminddm.unmute;

/** Stable settings IDs, never localized. Both are built-in Russian female voices. */
enum VoiceModel {
 DIALOGS("dialogs"), VOSK("vosk");
 final String key;
 VoiceModel(String key){this.key=key;}
 String labelKey(){return "voice."+key;}
 String detailKey(){return "voice."+key+".detail";}
 String licenseKey(){return "voice."+key+".license";}
 String diskKey(){return "voice."+key+".disk";}
 String installSpaceKey(){return "voice."+key+".install-space";}
 String previewPath(){return "preview/"+key;}
 boolean supported(){return true;}
}
