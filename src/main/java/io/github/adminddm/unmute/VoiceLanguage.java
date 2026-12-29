package io.github.adminddm.unmute;

import java.util.List;
/** Available voice languages, separate from the Minecraft interface language. */
enum VoiceLanguage {
    RUSSIAN("russian",List.of(VoiceModel.DIALOGS,VoiceModel.VOSK,VoiceModel.MAT));
    final String key;
    final List<VoiceModel> models;
    VoiceLanguage(String key,List<VoiceModel> models){this.key=key;this.models=List.copyOf(models);}
    String labelKey(){return "unmute.language."+key;}
}
