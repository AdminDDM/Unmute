package io.github.adminddm.unmute;

import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.*;

final class ModelPack {
    static final String VERSION="dialogs-ru-v1";
    static final long MODEL_BYTES=289035079L,RUNTIME_BYTES=92987839L;
    static final String MODEL_HASH="c4c6c0f4bc080e37a69b1a4a51881dc6dcb1b4d9d6212a084bdb8f2c048fe8d2";
    static final String RUNTIME_HASH="c46608681692b3693914defb42fa3119ad7cb6146870581ece247e0ed5793fe8";
    private static final String PUBLIC_MODEL="https://github.com/AdminDDM/Unmute/releases/download/dialogs-ru-v1/dialogs-ru.zip";
    private static final String MAVEN_RUNTIME="https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.20.0/onnxruntime-1.20.0.jar";
    private final Path directory, runtime;
    private final VoiceModel model;
    private final String version;
    private static final String VOSK_VERSION="vosk-model-tts-ru-0.9-multi";
    private static final String MAT_VERSION="mat-tts-v3-v1";
    private static final String VOSK_URL="https://alphacephei.com/vosk/models/vosk-model-tts-ru-0.9-multi.zip";
    private static final String VOSK_MIRROR="https://github.com/AdminDDM/Unmute/releases/download/vosk-tts-ru-0.9-v1/vosk-model-tts-ru-0.9-multi.zip";
    private static final long VOSK_BYTES=782787154L;
    private static final String VOSK_HASH="0aa332451ce46bfdbd620e74765fc16a4087988067c299969121ed0f8ed5bdf2";
    // Pinned upstream Vosk archive contents. No mutable external checksums are trusted.
    private static final Map<String,String> VOSK_FILES=Map.of(
       "config.json","e155fb266a730e1858a2420442b465acf08a3236dffad7d1a507bf155b213d50",
       "dictionary","2939e72c170bb41ac8e256828cca1c5fac4db1e36717f9f53fde843b00a220ba",
       "README.md","e9db06085c65064c6f8e5220a85070f14fdf47bb8018d0b5c07cc0218cbb5a41",
       "model.onnx","0fa5a36b22a8bf7fe7179a3882c6371d2c01e5317019e717516f892d329c24b9",
       "bert/vocab.txt","bbe5063cc3d7a314effd90e9c5099cf493b81f2b9552c155264e16eeab074237",
       "bert/README.md","d9fc3039e005e2b5a6a1b07661d53ecf0b63414482520656e61de03c7c164537",
       "bert/model.onnx","2e2f1740eaae5e29c2b4844625cbb01ff644b2b5fb0560bd34374c35d8a092c1");

    private final VerifiedDownload.Asset modelAsset,runtimeAsset;
    private volatile boolean invalid;
    private final AtomicBoolean removing=new AtomicBoolean();
    ModelPack(Path root){this(root,VoiceModel.DIALOGS);}
    ModelPack(Path root,VoiceModel model){
      this(root,model,model==VoiceModel.DIALOGS?source("unmute.qa.modelUrl",PUBLIC_MODEL):
        model==VoiceModel.VOSK?source("unmute.qa.voskUrl",VOSK_MIRROR):matAsset(model),
        source("unmute.qa.runtimeUrl",MAVEN_RUNTIME));
    }
    private static URI matAsset(VoiceModel m){return source("unmute.qa.matUrl","https://github.com/AdminDDM/Unmute/releases/download/"+MAT_VERSION+"/mat-"+m.platform()+".zip");}
    private static Properties matPins(){
        Properties p=new Properties();
        try(InputStream in=ModelPack.class.getResourceAsStream("/mat-assets.properties")){if(in!=null)p.load(in);}catch(IOException ignored){}
        return p;
    }
    private static VerifiedDownload.Asset modelAsset(VoiceModel m,URI uri){
        if(m==VoiceModel.DIALOGS)return new VerifiedDownload.Asset(uri,MODEL_BYTES,MODEL_HASH);
        if(m==VoiceModel.VOSK)return new VerifiedDownload.Asset(uri,VOSK_BYTES,VOSK_HASH,uri.equals(URI.create(VOSK_MIRROR))?List.of(URI.create(VOSK_URL)):List.of());
        Properties pins=matPins();
        String key=m.platform();String sha=pins.getProperty(key+".sha256","");
        try{long n=Long.parseLong(pins.getProperty(key+".bytes","0"));if(n>0&&sha.matches("[a-f0-9]{64}"))return new VerifiedDownload.Asset(uri,n,sha);}catch(NumberFormatException ignored){}
        return null;
    }
    VoiceModel model(){return model;}
    long modelBytes(){return modelAsset==null?0:modelAsset.bytes();}
    long runtimeBytes(){return model==VoiceModel.MAT?0:RUNTIME_BYTES;}
    boolean downloadable(){return model.supported()&&modelAsset!=null;}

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
        this(root,VoiceModel.DIALOGS,model,runtimeUri);
    }
    private ModelPack(Path root,VoiceModel kind,URI uri,URI runtimeUri){
        this.model=kind;
        version=switch(kind){case DIALOGS->VERSION;case VOSK->VOSK_VERSION;case MAT->MAT_VERSION+"-"+kind.platform();};
        directory=root.resolve(version);runtime=root.resolve("runtime/onnxruntime-1.20.0.jar");
        modelAsset=modelAsset(kind,uri);
        runtimeAsset=new VerifiedDownload.Asset(runtimeUri,RUNTIME_BYTES,RUNTIME_HASH);
    }
    Path directory(){return directory;}
    boolean removing(){return removing.get();}
    boolean beginRemove(){return removing.compareAndSet(false,true);}
    void endRemove(){removing.set(false);}
    private List<Path> managedPaths()throws IOException {
        Path root=directory.getParent();List<Path> paths=new ArrayList<>();
        List<String> versions=model==VoiceModel.MAT?List.of(MAT_VERSION+"-linux-x64",MAT_VERSION+"-windows-x64"):List.of(version);
        for(String v:versions){
            paths.add(root.resolve(v));paths.add(root.resolve(v+".zip"));paths.add(root.resolve(v+".zip.part"));
        }
        if(Files.isDirectory(root))try(var children=Files.list(root)){
            paths.addAll(children.filter(p->versions.stream().anyMatch(v->p.getFileName().toString().startsWith(v+".installing-"))).toList());
        }
        return paths;
    }
    boolean hasData(){
        try{return managedPaths().stream().anyMatch(p->Files.exists(p,LinkOption.NOFOLLOW_LINKS));}
        catch(IOException e){return Files.exists(directory,LinkOption.NOFOLLOW_LINKS);}
    }
    synchronized void removeFiles()throws IOException{
        invalid=true;
        for(Path path:managedPaths())deleteTree(path);
        if(managedPaths().stream().anyMatch(p->Files.exists(p,LinkOption.NOFOLLOW_LINKS)))throw new IOException("Voice model data remains on disk");
        invalid=false;
    }
    Path runtime(){return runtime;}
    boolean modelReady(){
        if(!Files.isRegularFile(directory.resolve(".installed")))return false;
        return switch(model){
          case DIALOGS->Files.isRegularFile(directory.resolve("dialogs-ru.onnx"))&&Files.isRegularFile(directory.resolve("sha256.txt"));
          case VOSK->Files.isRegularFile(directory.resolve("model.onnx"))&&Files.isRegularFile(directory.resolve("bert/model.onnx"));
          case MAT->Files.isRegularFile(directory.resolve("worker.py"))&&Files.isRegularFile(directory.resolve("sha256.txt"));
        };
    }
    boolean ready(){
        try{return model.supported()&&!removing()&&!invalid&&modelReady()&&(model==VoiceModel.MAT||Files.isRegularFile(runtime)&&Files.size(runtime)==RUNTIME_BYTES);}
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
        if(!downloadable()||removing())throw new IOException("Pack is not available for installation");
        if(model!=VoiceModel.MAT&&!VerifiedDownload.matches(runtime,runtimeAsset))
            VerifiedDownload.fetch(runtimeAsset,runtime,count->progress.accept("runtime",count));
        if(modelReady()){
            try{verifyFiles(directory);invalid=false;progress.accept("done",modelBytes());return;}
            catch(IOException broken){ /* A damaged model is reinstalled using the pinned archive. */ }
        }
        Path archive=directory.resolveSibling(version+".zip");
        Path temp=Files.createTempDirectory(directory.getParent(),version+".installing-");
        try{
            VerifiedDownload.fetch(modelAsset,archive,count->progress.accept("model",count));
            progress.accept("verify",0L);
            unzip(archive,temp,model==VoiceModel.MAT?5_000_000_000L:1_000_000_000L);
            Path extracted=model==VoiceModel.VOSK?temp.resolve(VOSK_VERSION):temp;
            verifyFiles(extracted);
            if(model==VoiceModel.MAT)markPythonExecutable(extracted);
            Files.writeString(extracted.resolve(".installed"),version);
            if(Files.exists(directory))deleteTree(directory);
            VerifiedDownload.move(extracted,directory);
            // Only keep the extracted files, not a second copy of the large ZIP.
            Files.deleteIfExists(archive);
            invalid=false;progress.accept("done",modelBytes());
        }finally{deleteTree(temp);}
    }
    private static void unzip(Path archive,Path to,long limit)throws IOException {
        long total=0;Set<Path> names=new HashSet<>();
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(Files.newInputStream(archive)))){
            ZipEntry e;byte[] b=new byte[65536];
            while((e=zip.getNextEntry())!=null){
                String name=e.getName();Path dest=to.resolve(name).normalize();
                if(!dest.startsWith(to)||dest.equals(to)||name.indexOf('\\')>=0||name.indexOf(':')>=0||!names.add(dest))throw new IOException("Invalid ZIP entry");
                if(e.isDirectory()){Files.createDirectories(dest);continue;}
                Files.createDirectories(dest.getParent());
                try(OutputStream out=Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW)){
                    int n;while((n=zip.read(b))!=-1){total+=n;if(total>limit)throw new IOException("Expanded package exceeds limit");out.write(b,0,n);}
                }
            }
        }
    }
    private void verifyFiles(Path dir)throws IOException{
        if(model==VoiceModel.VOSK){
            Set<Path> expected=new HashSet<>();
            if(Files.isRegularFile(dir.resolve(".installed")))expected.add(dir.resolve(".installed"));
            for(var entry:VOSK_FILES.entrySet()){
                Path p=dir.resolve(entry.getKey());
                if(!Files.isRegularFile(p)||!VerifiedDownload.digest(p).equals(entry.getValue()))throw new IOException("Vosk asset mismatch: "+entry.getKey());
                expected.add(p);
            }
            try(var files=Files.walk(dir)){if(!expected.equals(new HashSet<>(files.filter(Files::isRegularFile).toList())))throw new IOException("Unexpected Vosk files");}
            return;
        }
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
        if(!expected.contains(dir.resolve(model==VoiceModel.MAT?"worker.py":"dialogs-ru.onnx")))throw new IOException("Missing voice model");
    }
    private static void markPythonExecutable(Path dir)throws IOException{
        Path python=dir.resolve("python/bin/python3");
        if(Files.isRegularFile(python)&&!python.toFile().setExecutable(true,true))throw new IOException("Cannot make packaged interpreter executable");
        Path bin=dir.resolve("python/bin");
        if(Files.isDirectory(bin))try(var files=Files.list(bin)){for(Path p:files.filter(Files::isRegularFile).toList())p.toFile().setExecutable(true,true);}
    }
    private static void deleteTree(Path path)throws IOException{
        if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))return;
        List<Path> entries;try(var stream=Files.walk(path)){entries=stream.sorted(Comparator.reverseOrder()).toList();}
        for(Path p:entries)Files.deleteIfExists(p);
    }
}
