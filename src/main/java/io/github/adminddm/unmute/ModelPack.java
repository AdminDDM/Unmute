package io.github.adminddm.unmute;

import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.zip.*;

final class ModelPack {
    static final String VERSION="dialogs-ru-v1";
    static final long MODEL_BYTES=289035079L,RUNTIME_BYTES=92987839L;
    static final String MODEL_HASH="c4c6c0f4bc080e37a69b1a4a51881dc6dcb1b4d9d6212a084bdb8f2c048fe8d2";
    static final String RUNTIME_HASH="c46608681692b3693914defb42fa3119ad7cb6146870581ece247e0ed5793fe8";
    private static final String PUBLIC_MODEL="https://github.com/AdminDDM/Unmute/releases/download/dialogs-ru-v1/dialogs-ru.zip";
    private static final String MAVEN_RUNTIME="https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.20.0/onnxruntime-1.20.0.jar";
    private final Path directory, runtime;
    private final VerifiedDownload.Asset modelAsset,runtimeAsset;
    private volatile boolean invalid;
    ModelPack(Path root){this(root,source("unmute.qa.modelUrl",PUBLIC_MODEL),source("unmute.qa.runtimeUrl",MAVEN_RUNTIME));}
    // Loopback only; permits testing the real GUI with a fixture and no remote dependencies.
    // The pinned bytes are verified exactly as with the public endpoints.
    private static URI source(String key,String defaultUrl) {
        String override=System.getProperty(key);
        if(override!=null){
            URI u=URI.create(override);
            if("http".equals(u.getScheme())&&"127.0.0.1".equals(u.getHost())&&u.getUserInfo()==null)return u;
        }
        return URI.create(defaultUrl);
    }
    // Package-private explicit sources for integration tests; checksums are never configurable.
    ModelPack(Path root,URI model,URI runtimeUri){
        directory=root.resolve(VERSION);runtime=root.resolve("runtime/onnxruntime-1.20.0.jar");
        modelAsset=new VerifiedDownload.Asset(model,MODEL_BYTES,MODEL_HASH);
        runtimeAsset=new VerifiedDownload.Asset(runtimeUri,RUNTIME_BYTES,RUNTIME_HASH);
    }
    Path directory(){return directory;}
    Path runtime(){return runtime;}
    boolean modelReady(){return Files.isRegularFile(directory.resolve(".installed"))&&Files.isRegularFile(directory.resolve("dialogs-ru.onnx"))&&Files.isRegularFile(directory.resolve("sha256.txt"));}
    boolean ready(){
        try{return !invalid&&modelReady()&&Files.isRegularFile(runtime)&&Files.size(runtime)==RUNTIME_BYTES;}
        catch(IOException e){return false;}
    }
    void verifyRuntime()throws IOException {
        if(!VerifiedDownload.matches(runtime,runtimeAsset)){invalid=true;throw new IOException("Inference runtime checksum mismatch; reinstall the voice pack");}
    }
    void verifyModel()throws IOException {
        try{verifyFiles(directory);}catch(IOException e){invalid=true;throw e;}
    }
    synchronized void install(BiConsumer<String,Long> progress)throws Exception{
        Files.createDirectories(directory.getParent());
        if(!VerifiedDownload.matches(runtime,runtimeAsset))
            VerifiedDownload.fetch(runtimeAsset,runtime,count->progress.accept("runtime",count));
        if(modelReady()){
            try{verifyFiles(directory);invalid=false;progress.accept("done",MODEL_BYTES);return;}
            catch(IOException broken){ /* A damaged model is reinstalled using the pinned archive. */ }
        }
        Path archive=directory.resolveSibling(VERSION+".zip");
        Path temp=Files.createTempDirectory(directory.getParent(),VERSION+".installing-");
        try{
            VerifiedDownload.fetch(modelAsset,archive,count->progress.accept("model",count));
            progress.accept("verify",0L);
            unzip(archive,temp);
            verifyFiles(temp);
            Files.writeString(temp.resolve(".installed"),VERSION);
            if(Files.exists(directory))deleteTree(directory);
            VerifiedDownload.move(temp,directory);
            // Only keep the extracted files, not a second copy of the large ZIP.
            Files.deleteIfExists(archive);
            invalid=false;progress.accept("done",MODEL_BYTES);
        }finally{deleteTree(temp);}
    }
    private static void unzip(Path archive,Path to)throws IOException {
        long total=0;Set<Path> names=new HashSet<>();
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(Files.newInputStream(archive)))){
            ZipEntry e;byte[] b=new byte[65536];
            while((e=zip.getNextEntry())!=null){
                String name=e.getName();Path dest=to.resolve(name).normalize();
                if(!dest.startsWith(to)||dest.equals(to)||name.indexOf('\\')>=0||name.indexOf(':')>=0||!names.add(dest))throw new IOException("Invalid ZIP entry");
                if(e.isDirectory()){Files.createDirectories(dest);continue;}
                Files.createDirectories(dest.getParent());
                try(OutputStream out=Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW)){
                    int n;while((n=zip.read(b))!=-1){total+=n;if(total>1_000_000_000L)throw new IOException("Expanded package exceeds limit");out.write(b,0,n);}
                }
            }
        }
    }
    private static void verifyFiles(Path dir)throws IOException{
        Path checks=dir.resolve("sha256.txt");
        Set<Path> expected=new HashSet<>();expected.add(checks);if(Files.isRegularFile(dir.resolve(".installed")))expected.add(dir.resolve(".installed"));
        for(String line:Files.readAllLines(checks)){
            if(line.isBlank())continue;
            String[] s=line.split("  ",2);
            if(s.length!=2||!s[0].matches("[a-f0-9]{64}"))throw new IOException("Invalid manifest");
            Path p=dir.resolve(s[1]).normalize();
            if(!p.startsWith(dir)||!expected.add(p)||!Files.isRegularFile(p)||!VerifiedDownload.digest(p).equals(s[0]))throw new IOException("Voice pack validation failed: "+s[1]);
        }
        try(var stream=Files.walk(dir)){
            if(!expected.equals(new HashSet<>(stream.filter(Files::isRegularFile).toList())))throw new IOException("Unexpected package files");
        }
        if(!expected.contains(dir.resolve("dialogs-ru.onnx")))throw new IOException("Missing voice model");
    }
    private static void deleteTree(Path path)throws IOException{
        if(!Files.exists(path))return;
        try(var stream=Files.walk(path)){for(Path p:stream.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}
    }
}
