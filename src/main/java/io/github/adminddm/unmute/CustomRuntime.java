package io.github.adminddm.unmute;

import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.function.LongConsumer;
import java.util.zip.*;
import org.apache.commons.compress.archivers.tar.*;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;

/** Only pinned official portable executables are downloaded; imported voices never run code. */
final class CustomRuntime {
 private static final String PIPER_VERSION="2023.11.14-2",SHERPA_VERSION="v1.12.20";
 private final Path root;private final CustomFormat format;
 private final Asset asset;
 record Asset(String file,String top,long bytes,String hash){
   VerifiedDownload.Asset download(CustomFormat f){String base=f==CustomFormat.PIPER?
    "https://github.com/rhasspy/piper/releases/download/"+PIPER_VERSION+"/":
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/"+SHERPA_VERSION+"/";
    return new VerifiedDownload.Asset(URI.create(base+file),bytes,hash);
   }
 }
 CustomRuntime(Path root,CustomFormat format){this.format=format;this.asset=asset(format);this.root=root.resolve(format.name().toLowerCase(Locale.ROOT)+"-"+(format==CustomFormat.PIPER?PIPER_VERSION:SHERPA_VERSION));}
 static boolean windows(){return System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");}
 static Asset asset(CustomFormat f){
   String os=System.getProperty("os.name").toLowerCase(Locale.ROOT),arch=System.getProperty("os.arch").toLowerCase(Locale.ROOT);
   boolean x64=arch.equals("amd64")||arch.equals("x86_64"),arm=arch.equals("aarch64")||arch.equals("arm64");
   if(f==CustomFormat.PIPER){
     if(windows()&&x64)return new Asset("piper_windows_amd64.zip","piper",22477236L,"f3c58906402b24f3a96d92145f58acba6d86c9b5db896d207f78dc80811efcea");
     if(os.contains("linux")&&x64)return new Asset("piper_linux_x86_64.tar.gz","piper",26460462L,"a50cb45f355b7af1f6d758c1b360717877ba0a398cc8cbe6d2a7a3a26e225992");
     if(os.contains("mac")&&x64)return new Asset("piper_macos_x64.tar.gz","piper",19146927L,"ced85c0a3df13945b1e623b878a48fdc2854d5c485b4b67f62857cf551deaf8b");
     if(os.contains("mac")&&arm)return new Asset("piper_macos_aarch64.tar.gz","piper",19146957L,"6b1eb03b3735946cb35216e063e7eebcc33a6bbf5dd96ec0217959bf1cdcb0cc");
   }else{
     if(windows()&&x64)return sherpa("win-x64",26662986L,"2aa9c11f13d6a20308afedcaa8c04a678a1aaebc206b7609e4df7d7910582f56");
     if(os.contains("linux")&&x64)return sherpa("linux-x64",26742838L,"13a2c502f5ef373f514a5fc5c5ad03cc0798dcb564a6f8cbd54f8f6ce9e47462");
     if(os.contains("mac")&&(arm||x64))return sherpa("osx-universal2",40205063L,"ee78b87028e42e461cd828ce4a4fdcaed602b659a811cd104c4219aecf0a0290");
   }
   return null;
 }
 private static Asset sherpa(String platform,long bytes,String hash){String top="sherpa-onnx-"+SHERPA_VERSION+"-"+platform+"-shared";return new Asset(top+".tar.bz2",top,bytes,hash);}
 Path path(){return root;}
 boolean supported(){return asset!=null;}
 long bytes(){return asset==null?0:asset.bytes();}
 Path executable(){if(asset==null)return root.resolve("unsupported");String suffix=windows()?".exe":"";return root.resolve(asset.top()).resolve(format==CustomFormat.PIPER?"piper"+suffix:"bin/sherpa-onnx-offline-tts"+suffix);}
 boolean ready(){return supported()&&Files.isRegularFile(executable(),LinkOption.NOFOLLOW_LINKS)&&Files.isRegularFile(root.resolve(".installed"));}
 static final Object LOCK=new Object();
 void install(LongConsumer progress)throws Exception{
   synchronized(LOCK){
     if(!supported())throw new IOException("Unsupported operating system/CPU");
     if(ready())return;
     Files.createDirectories(root.getParent());
     Path archive=root.getParent().resolve(asset.file()),temp=Files.createTempDirectory(root.getParent(),"runtime-import-");
     try{
       VerifiedDownload.fetch(asset.download(format),archive,progress);
       unpack(archive,temp);
       Path exe=temp.resolve(root.relativize(executable()));
       if(!Files.isRegularFile(exe))throw new IOException("Runtime executable missing");
       if(!windows()&&!exe.toFile().setExecutable(true,true))throw new IOException("Cannot enable native engine");
       Files.writeString(temp.resolve(".installed"),asset.hash());
       if(Files.exists(root))ModelPack.deleteTree(root);
       VerifiedDownload.move(temp,root);Files.deleteIfExists(archive);
     }finally{ModelPack.deleteTree(temp);}
   }
 }
 private static Path safe(Path base,String name)throws IOException{
   Path p=base.resolve(name).normalize();
   if(name.contains("\\")||name.contains(":")||!p.startsWith(base)||p.equals(base))throw new IOException("Invalid archive entry");
   return p;
 }
 static void unpack(Path archive,Path dest)throws IOException{
   long[] total={0};Map<Path,Path> links=new LinkedHashMap<>();
   try(InputStream raw=new BufferedInputStream(Files.newInputStream(archive))){
     if(archive.toString().endsWith(".zip")){
       try(ZipInputStream zip=new ZipInputStream(raw)){for(ZipEntry e;(e=zip.getNextEntry())!=null;){Path p=safe(dest,e.getName());if(e.isDirectory())Files.createDirectories(p);else extract(zip,p,total);}}
     }else{
       try(InputStream compressed=archive.toString().endsWith(".bz2")?new BZip2CompressorInputStream(raw):new GZIPInputStream(raw);
           TarArchiveInputStream tar=new TarArchiveInputStream(compressed)){
         for(TarArchiveEntry e;(e=tar.getNextEntry())!=null;){
           Path p=safe(dest,e.getName());
           if(e.isDirectory())Files.createDirectories(p);
           else if(e.isSymbolicLink()||e.isLink()){
             Path target=e.isLink()?safe(dest,e.getLinkName()):p.getParent().resolve(e.getLinkName()).normalize();
             if(!target.startsWith(dest)||target.equals(p))throw new IOException("Invalid archive link");links.put(p,target);
           }else if(e.isFile()){extract(tar,p,total);if((e.getMode()&0111)!=0)p.toFile().setExecutable(true,true);}
           else throw new IOException("Unsupported archive entry");
         }
       }
     }
   }
   // Materialize only internal regular-file aliases; never install a filesystem symlink.
   while(!links.isEmpty()){
     int before=links.size();
     for(var it=links.entrySet().iterator();it.hasNext();){var e=it.next();if(Files.isRegularFile(e.getValue(),LinkOption.NOFOLLOW_LINKS)){
       long size=Files.size(e.getValue());if((total[0]+=size)>512_000_000L)throw new IOException("Expanded runtime too large");
       Files.createDirectories(e.getKey().getParent());Files.copy(e.getValue(),e.getKey());it.remove();
     }}
     if(links.size()==before)throw new IOException("Unresolved archive link");
   }
 }
 private static void extract(InputStream in,Path p,long[] total)throws IOException{
   Files.createDirectories(p.getParent());try(OutputStream out=Files.newOutputStream(p,StandardOpenOption.CREATE_NEW)){
     byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){if((total[0]+=n)>512_000_000L)throw new IOException("Expanded runtime too large");out.write(b,0,n);}
   }
 }
}
