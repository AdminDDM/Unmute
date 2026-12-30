package io.github.adminddm.unmute;

import java.util.List;
/** Available voice languages, separate from the Minecraft interface language. */
enum VoiceLanguage {
    ENGLISH("english",List.of(VoiceModel.EN_FAST_FEMALE,VoiceModel.EN_FAST_MALE,VoiceModel.EN_BALANCED_19,VoiceModel.EN_BALANCED_22,VoiceModel.EN_BALANCED_GEORGE,VoiceModel.EN_BALANCED_MICHAEL)),
    RUSSIAN("russian",List.of(VoiceModel.DIALOGS,VoiceModel.VOSK));
    final String key;
    final List<VoiceModel> models;
    VoiceLanguage(String key,List<VoiceModel> models){this.key=key;this.models=List.copyOf(models);}
    String labelKey(){return "unmute.language."+key;}
}
