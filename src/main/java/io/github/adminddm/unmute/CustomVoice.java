package io.github.adminddm.unmute;

import com.google.gson.*;
import java.util.Locale;
import java.nio.file.*;
import java.io.*;

/** Metadata stored beside the imported, copied model, never a path to the source file. */
record CustomVoice(String id,String name,String language,CustomFormat format,int speaker) {
 static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
 CustomVoice {
   if(id==null||!id.matches("custom-[a-f0-9]{32}")||format==null||name==null||language==null
       ||name.isBlank()||name.length()>64||name.chars().anyMatch(Character::isISOControl)
       ||!language.matches("[a-zA-Z]{2,3}(?:[-_][a-zA-Z0-9]{2,8}){0,3}")||speaker<0||speaker>9999)
       throw new IllegalArgumentException("Invalid voice metadata");
   language=language.replace('_','-').toLowerCase(Locale.ROOT);
 }
 static CustomVoice read(Path folder)throws IOException {
   Path file=folder.resolve("voice.json");
   if(Files.size(file)>16384)throw new IOException("Invalid voice manifest");
   try{
     CustomVoice v=GSON.fromJson(Files.readString(file),CustomVoice.class);
     if(v==null||!folder.getFileName().toString().equals(v.id()))throw new IOException("Voice ID mismatch");
     return v;
   }catch(RuntimeException e){throw new IOException("Invalid voice manifest",e);}
 }
 void write(Path folder)throws IOException{Files.writeString(folder.resolve("voice.json"),GSON.toJson(this),StandardOpenOption.CREATE_NEW);}
}
