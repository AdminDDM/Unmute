package io.github.adminddm.unmute;

import java.util.concurrent.ConcurrentHashMap;
import com.google.gson.*;

/** Stable IDs shared by voice selection, queue snapshots and saved profiles. */
final class VoiceModel {
 static final VoiceModel DIALOGS=new VoiceModel("DIALOGS","dialogs",null);
 static final VoiceModel VOSK=new VoiceModel("VOSK","vosk",null);
 private static final ConcurrentHashMap<String,VoiceModel> CUSTOM=new ConcurrentHashMap<>();
 final String key,id;
 volatile String title;
 private VoiceModel(String id,String key,String title){this.id=id;this.key=key;this.title=title;}
 static VoiceModel[] values(){return new VoiceModel[]{DIALOGS,VOSK};}
 static VoiceModel custom(String id,String title){
   if(!id.matches("custom-[a-f0-9]{32}"))throw new IllegalArgumentException("Invalid voice ID");
   VoiceModel model=CUSTOM.computeIfAbsent(id,k->new VoiceModel(k,k,k));if(title!=null)model.title=title;return model;
 }
 static VoiceModel valueOf(String id){return switch(id){case "DIALOGS"->DIALOGS;case "VOSK"->VOSK;default->custom(id,null);};}
 static final JsonSerializer<VoiceModel> SERIALIZER=(v,t,c)->new JsonPrimitive(v.id);
 static final JsonDeserializer<VoiceModel> DESERIALIZER=(v,t,c)->{
   try{return valueOf(v.getAsString());}catch(RuntimeException e){return null;}
 };
 boolean custom(){return title!=null;}
 String labelKey(){return "voice."+key;}
 String detailKey(){return "voice."+key+".detail";}
 String licenseKey(){return "voice."+key+".license";}
 String diskKey(){return "voice."+key+".disk";}
 String installSpaceKey(){return "voice."+key+".install-space";}
 String previewPath(){return "preview/"+key;}
 boolean supported(){return true;}
 @Override public String toString(){return id;}
}
