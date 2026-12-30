package io.github.adminddm.unmute;

import java.util.concurrent.ConcurrentHashMap;
import com.google.gson.*;

/** Stable IDs shared by voice selection, queue snapshots and saved profiles. */
final class VoiceModel {
 static final VoiceModel DIALOGS=new VoiceModel("DIALOGS","dialogs",null);
 static final VoiceModel VOSK=new VoiceModel("VOSK","vosk",null);
 static final VoiceModel EN_FAST_FEMALE=new VoiceModel("EN_FAST_FEMALE","en_fast_female",null);
 static final VoiceModel EN_FAST_MALE=new VoiceModel("EN_FAST_MALE","en_fast_male",null);
 static final VoiceModel EN_BALANCED_19=new VoiceModel("EN_BALANCED_19","en_balanced_19",null);
 static final VoiceModel EN_BALANCED_22=new VoiceModel("EN_BALANCED_22","en_balanced_22",null);
 static final VoiceModel EN_BALANCED_GEORGE=new VoiceModel("EN_BALANCED_GEORGE","en_balanced_george",null);
 static final VoiceModel EN_BALANCED_MICHAEL=new VoiceModel("EN_BALANCED_MICHAEL","en_balanced_michael",null);
 private static final ConcurrentHashMap<String,VoiceModel> CUSTOM=new ConcurrentHashMap<>();
 final String key,id;
 volatile String title;
 private VoiceModel(String id,String key,String title){this.id=id;this.key=key;this.title=title;}
 static VoiceModel[] values(){return new VoiceModel[]{DIALOGS,VOSK,EN_FAST_FEMALE,EN_FAST_MALE,EN_BALANCED_19,EN_BALANCED_22,EN_BALANCED_GEORGE,EN_BALANCED_MICHAEL};}
 static VoiceModel custom(String id,String title){
   if(!id.matches("custom-[a-f0-9]{32}"))throw new IllegalArgumentException("Invalid voice ID");
   VoiceModel model=CUSTOM.computeIfAbsent(id,k->new VoiceModel(k,k,k));if(title!=null)model.title=title;return model;
 }
 static VoiceModel valueOf(String id){return switch(id){case "DIALOGS"->DIALOGS;case "VOSK"->VOSK;case "EN_FAST_FEMALE"->EN_FAST_FEMALE;case "EN_FAST_MALE"->EN_FAST_MALE;case "EN_BALANCED_19"->EN_BALANCED_19;case "EN_BALANCED_22"->EN_BALANCED_22;case "EN_BALANCED_GEORGE"->EN_BALANCED_GEORGE;case "EN_BALANCED_MICHAEL"->EN_BALANCED_MICHAEL;default->custom(id,null);};}
 static final JsonSerializer<VoiceModel> SERIALIZER=(v,t,c)->new JsonPrimitive(v.id);
 static final JsonDeserializer<VoiceModel> DESERIALIZER=(v,t,c)->{
   try{return valueOf(v.getAsString());}catch(RuntimeException e){return null;}
 };
 boolean english(){return key.startsWith("en_");}
 boolean piper(){return this==EN_FAST_FEMALE||this==EN_FAST_MALE;}
 boolean chatterbox(){return english()&&!piper();}
 String conditioning(){return switch(id){case "EN_BALANCED_19"->"p229";case "EN_BALANCED_22"->"p236";case "EN_BALANCED_GEORGE"->"p315";case "EN_BALANCED_MICHAEL"->"p360";default->throw new IllegalStateException();};}
 boolean samePack(VoiceModel other){return this==other||other!=null&&chatterbox()&&other.chatterbox();}
 boolean custom(){return title!=null;}
 String labelKey(){return "voice."+key;}
 String detailKey(){return "voice."+key+".detail";}
 String licenseKey(){return "voice."+key+".license";}
 String diskKey(){return "voice."+key+".disk";}
 String installSpaceKey(){return "voice."+key+".install-space";}
 String previewPath(){return "preview/"+key;}
 boolean supported(){return !piper()||CustomRuntime.asset(CustomFormat.PIPER)!=null;}
 @Override public String toString(){return id;}
}
