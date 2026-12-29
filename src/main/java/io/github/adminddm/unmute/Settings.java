package io.github.adminddm.unmute;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public final class Settings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    boolean enabled = true, monitor = false, autoStress = true, normalize = true, setupDone = false;
    int speaker = 0, queueLimit = 3;
    float speed = 1f, volume = 0.9f, variation = 0.667f, pitch = 0f;
    Map<String,Integer> commands = new LinkedHashMap<>();
    static Settings load(Path file) {
        try { if (Files.isRegularFile(file)) { Settings s = GSON.fromJson(Files.readString(file), Settings.class); if (s != null) { s.validate(); return s; } } }
        catch (Exception e) { UnmuteClient.LOG.warn("Could not read Unmute configuration", e); }
        return new Settings();
    }
    void validate() {
        speaker = speaker==2?2:0; queueLimit = Math.clamp(queueLimit, 1, 20);
        speed = sane(speed, 1f, .5f, 2f); volume = sane(volume,.9f,0f,1f); variation = sane(variation,.667f,0f,1.5f); pitch=sane(pitch,0f,-6f,6f);
        if(commands == null) commands=new LinkedHashMap<>();
        Map<String,Integer> valid=new LinkedHashMap<>(); commands.forEach((k,v)-> { if(k != null && v != null && canonical(k).matches("[a-z0-9_:.\\-]+") && !sensitive(canonical(k))) valid.put(canonical(k), Math.clamp(v,0,50)); }); commands=valid;
    }
    private static float sane(float x,float def,float min,float max) {return Float.isFinite(x)?Math.clamp(x,min,max):def;}
    synchronized void save(Path file) { validate(); try {Files.createDirectories(file.getParent()); Path tmp=file.resolveSibling(file.getFileName()+".tmp"); Files.writeString(tmp,GSON.toJson(this)); try {Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);} catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);} } catch(IOException e){UnmuteClient.LOG.warn("Could not save settings",e);} }
    static int nextSpeaker(int current){return current==2?0:2;}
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
        public Voice(int speaker,int emotion,float speed,float volume,float variation,boolean normalize,boolean autoStress){this(speaker,emotion,speed,volume,variation,normalize,autoStress,0f);}
    }
    synchronized Voice voice(){return new Voice(speaker,0,speed,volume,variation,normalize,autoStress,pitch);}
}
