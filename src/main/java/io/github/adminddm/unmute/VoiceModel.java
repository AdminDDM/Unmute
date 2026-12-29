package io.github.adminddm.unmute;

/** Stable settings IDs, never localized. All three are built-in Russian female voices. */
enum VoiceModel {
 DIALOGS("dialogs"), VOSK("vosk"), MAT("mat");
 final String key;
 VoiceModel(String key){this.key=key;}
 String labelKey(){return "voice."+key;}
 String detailKey(){return "voice."+key+".detail";}
 String licenseKey(){return "voice."+key+".license";}
 boolean supported(){
  if(this!=MAT)return true;
  String os=System.getProperty("os.name","").toLowerCase(java.util.Locale.ROOT);
  String arch=System.getProperty("os.arch","").toLowerCase(java.util.Locale.ROOT);
  return (arch.equals("amd64")||arch.equals("x86_64"))&&(os.contains("win")||os.contains("linux"));
 }
 String platform(){return System.getProperty("os.name","").toLowerCase(java.util.Locale.ROOT).contains("win")?"windows-x64":"linux-x64";}
}
