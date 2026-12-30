package io.github.adminddm.unmute;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public final class Settings {
    private static final Gson GSON = new GsonBuilder().registerTypeAdapter(VoiceModel.class,VoiceModel.SERIALIZER).registerTypeAdapter(VoiceModel.class,VoiceModel.DESERIALIZER).setPrettyPrinting().create();
    transient boolean retiredSelection;
    boolean enabled = true, monitor = true, autoStress = true, normalize = true, preload = false, setupDone = false;
    int queueLimit = 3;
    String voiceOnlyPrefix = "%";
    VoiceTransport voiceTransport=VoiceTransport.AUTO;
    String plasmoActivation="proximity";
    float speed = .8f, volume = 0.9f, variation = .30f, pitch = 2f;
    Map<String,Integer> commands = new LinkedHashMap<>();
    VoiceModel model = VoiceModel.DIALOGS;
    Map<VoiceModel,ModelProfile> modelProfiles = new LinkedHashMap<>();
    record ModelProfile(float speed,float volume,float variation,boolean normalize,boolean autoStress,float pitch){}
    synchronized VoiceModel model(){return model==null?VoiceModel.DIALOGS:model;}
    synchronized void selectModel(VoiceModel next){
        if(next==null||next==model())return;
        if(modelProfiles==null)modelProfiles=new LinkedHashMap<>();
        modelProfiles.put(model(),new ModelProfile(speed,volume,variation,normalize,autoStress,pitch));
        model=next;
        ModelProfile profile=modelProfiles.get(next);
        if(profile==null)profile=defaults(next);
        speed=profile.speed();volume=profile.volume();variation=profile.variation();normalize=profile.normalize();autoStress=profile.autoStress();pitch=profile.pitch();validate();
    }
    private static ModelProfile defaults(VoiceModel model){
        if(model==VoiceModel.DIALOGS)return new ModelProfile(.8f,.9f,.3f,true,true,2f);
        if(model==VoiceModel.VOSK)return new ModelProfile(1.15f,.60f,.20f,true,true,.5f);
        return new ModelProfile(1f,.75f,.5f,true,false,0f);
    }
    static Settings load(Path file) {
        try {
            if(Files.isRegularFile(file)) {
                JsonObject json=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                boolean retired=json.has("model")&&json.get("model").isJsonPrimitive()&&"MAT".equalsIgnoreCase(json.get("model").getAsString());
                boolean oldProfiles=false;
                JsonObject profiles=json.has("modelProfiles")&&json.get("modelProfiles").isJsonObject()?json.getAsJsonObject("modelProfiles"):null;
                if(profiles!=null){for(String key:List.copyOf(profiles.keySet()))if("MAT".equalsIgnoreCase(key)){profiles.remove(key);oldProfiles=true;}}
                if(retired){
                    // Switch to the recommended model, never apply Mat's former active sliders to it.
                    json.addProperty("model","VOSK");
                    JsonObject profile=profiles!=null&&profiles.has("VOSK")&&profiles.get("VOSK").isJsonObject()?profiles.getAsJsonObject("VOSK"):GSON.toJsonTree(defaults(VoiceModel.VOSK)).getAsJsonObject();
                    for(var entry:profile.entrySet())if(Set.of("speed","volume","variation","normalize","autoStress","pitch").contains(entry.getKey()))json.add(entry.getKey(),entry.getValue());
                }
                Settings s=GSON.fromJson(json,Settings.class);
                if(s!=null){
                    boolean legacy=json.has("speaker")||json.has("voiceProfiles")||json.has("emotion");
                    s.retiredSelection=retired;
                    if(legacy)s.migrateLegacy(json);
                    s.validate();
                    if(legacy||oldProfiles&&!retired)s.save(file); // discard obsolete selector and profiles
                    return s;
                }
            }
        } catch(Exception e){UnmuteClient.LOG.warn("Could not read Unmute configuration",e);}
        return new Settings();
    }
    void validate() {
        if(model==null)model=VoiceModel.DIALOGS;
        if(modelProfiles==null)modelProfiles=new LinkedHashMap<>();
        modelProfiles.entrySet().removeIf(e->e.getKey()==null||e.getValue()==null);
        queueLimit = Math.clamp(queueLimit, 1, 20);
        if(voiceTransport==null)voiceTransport=VoiceTransport.AUTO;
        if(plasmoActivation==null||plasmoActivation.isBlank()||plasmoActivation.length()>128||plasmoActivation.codePoints().anyMatch(Character::isISOControl))plasmoActivation="proximity";
        if(voiceOnlyPrefix==null)voiceOnlyPrefix="%";
        else if(!VoiceOnlyChat.validPrefix(voiceOnlyPrefix))voiceOnlyPrefix="";
        ModelProfile defaults=defaults(model);
        speed = sane(speed, defaults.speed(), .5f, 2f); volume = sane(volume,defaults.volume(),0f,1f); variation = sane(variation,defaults.variation(),0f,1.5f); pitch=sane(pitch,defaults.pitch(),-6f,6f);
        if(commands == null) commands=new LinkedHashMap<>();
        Map<String,Integer> valid=new LinkedHashMap<>(); commands.forEach((k,v)-> { if(k != null && v != null && canonical(k).matches("[a-z0-9_:.\\-]+") && !sensitive(canonical(k))) valid.put(canonical(k), Math.clamp(v,0,50)); }); commands=valid;
    }
    /** Preserve the surviving voice profile from previous versions, but never
     * make another speaker accessible or serialize the obsolete profile map. */
    private void migrateLegacy(JsonObject json){
        int formerSpeaker=0;
        try{if(json.has("speaker"))formerSpeaker=json.get("speaker").getAsInt();}catch(RuntimeException ignored){}
        JsonObject saved=null;
        try{if(json.has("voiceProfiles")&&json.get("voiceProfiles").isJsonObject()){
            var old=json.getAsJsonObject("voiceProfiles");
            if(old.has("masha")&&old.get("masha").isJsonObject())saved=old.getAsJsonObject("masha");
        }}catch(RuntimeException ignored){}
        if(saved!=null){
            // Defaults are retained for missing/corrupt legacy subfields.
            Settings profile=GSON.fromJson(saved,Settings.class);
            speed=profile.speed;volume=profile.volume;variation=profile.variation;pitch=profile.pitch;
            autoStress=profile.autoStress;normalize=profile.normalize;
        }else if(formerSpeaker!=0){
            Settings defaults=new Settings();
            speed=defaults.speed;volume=defaults.volume;variation=defaults.variation;pitch=defaults.pitch;
            autoStress=defaults.autoStress;normalize=defaults.normalize;
        }
    }
    private static float sane(float x,float def,float min,float max) {return Float.isFinite(x)?Math.clamp(x,min,max):def;}
    synchronized void save(Path file) { validate(); try {Files.createDirectories(file.getParent()); Path tmp=file.resolveSibling(file.getFileName()+".tmp"); Files.writeString(tmp,GSON.toJson(this)); try {Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);} catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);} } catch(IOException e){UnmuteClient.LOG.warn("Could not save settings",e);} }
    static String canonical(String text){return text.strip().replaceFirst("^/", "").toLowerCase(Locale.ROOT);}
    static boolean sensitive(String name){return Set.of("login","l","register","reg","changepassword","changepass","password","auth","2fa","email","pin").contains(name.substring(name.lastIndexOf(':')+1));}
    synchronized String commandText(String command) {
        String[] parts=command.strip().replaceFirst("^/", "").split("\\s+",2); String key=canonical(parts[0]);
        if(parts.length<2 || sensitive(key) || !commands.containsKey(key))return "";
        int skip=commands.get(key); String remaining=parts[1].strip();
        while(skip-->0 && !remaining.isEmpty()){String[] split=remaining.split("\\s+",2); remaining=split.length<2?"":split[1].strip();}
        return remaining;
    }
    public record Voice(int speaker,int emotion,float speed,float volume,float variation,boolean normalize,boolean autoStress,float pitch){
        public Voice {speaker=0;emotion=0;}
        public Voice(int speaker,int emotion,float speed,float volume,float variation,boolean normalize,boolean autoStress){this(speaker,emotion,speed,volume,variation,normalize,autoStress,0f);}
    }
    synchronized Voice voice(){return new Voice(0,0,speed,volume,variation,normalize,autoStress,pitch);}
}
