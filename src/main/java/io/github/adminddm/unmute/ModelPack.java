package io.github.adminddm.unmute;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.*;

final class ModelPack {
 static final String VERSION="dialogs-ru-v1";
 private final Path directory;
 ModelPack(Path root){directory=root.resolve(VERSION);}
 Path directory(){return directory;}
 boolean ready(){return Files.isRegularFile(directory.resolve(".installed"))&&Files.isRegularFile(directory.resolve("dialogs-ru.onnx"));}
 void install()throws Exception{
  if(ready())return;
  Path temp=directory.resolveSibling(VERSION+".installing");Files.createDirectories(temp);
  // The initial release ships the verified offline pack in the JAR. Installing it copies only model assets.
  try(InputStream asset=ModelPack.class.getResourceAsStream("/voicepacks/dialogs-ru.zip")){
   if(asset==null)throw new IOException("Russian voice pack is not bundled in this developer build");
   long total=0;try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(asset))){ZipEntry entry;byte[] b=new byte[65536];while((entry=zip.getNextEntry())!=null){Path p=temp.resolve(entry.getName()).normalize();if(!p.startsWith(temp)||entry.getName().startsWith("/"))throw new IOException("Invalid voice pack entry");if(entry.isDirectory()){Files.createDirectories(p);continue;}Files.createDirectories(p.getParent());try(OutputStream out=Files.newOutputStream(p)){int n;while((n=zip.read(b))>=0){total+=n;if(total>1_000_000_000L)throw new IOException("Voice pack exceeds limit");out.write(b,0,n);}}}}
  }
  if(!Files.isRegularFile(temp.resolve("sha256.txt")))throw new IOException("Missing voice pack checksums");
  for(String line:Files.readAllLines(temp.resolve("sha256.txt"))){if(line.isBlank())continue;String[] s=line.split("  ",2);Path p=temp.resolve(s[1]).normalize();if(!p.startsWith(temp)||!Files.isRegularFile(p)||!digest(p).equals(s[0]))throw new IOException("Voice pack validation failed");}
  Files.writeString(temp.resolve(".installed"),VERSION); Files.createDirectories(directory.getParent());
  try{Files.move(temp,directory,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(temp,directory);}
 }
 private static String digest(Path p)throws Exception{MessageDigest d=MessageDigest.getInstance("SHA-256");try(InputStream in=Files.newInputStream(p)){byte[] b=new byte[65536];int n;while((n=in.read(b))>=0)d.update(b,0,n);}return HexFormat.of().formatHex(d.digest());}
}
