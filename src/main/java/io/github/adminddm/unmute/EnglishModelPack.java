package io.github.adminddm.unmute;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/** Two independently installed Piper voices and one shared Chatterbox pack. */
final class EnglishModelPack extends ModelPack {
 private static final String PIPER="https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/en/en_US/";
 private static final String CB="https://huggingface.co/owensong/chatterbox-nano-ONNX/resolve/4a66d7dab72a9e98f24b515d49a1d7a81632df2e/";
 private static final VerifiedDownload.Asset ORT=new VerifiedDownload.Asset(URI.create("https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.27.0/onnxruntime-1.27.0.jar"),43364304L,"00546de2041215df2771c7665f318ba4b40f024feefa3903ceb2600983e159c5");
 private record Entry(String dest,VerifiedDownload.Asset asset){}
 private static Entry entry(String dest,String url,long size,String hash){return new Entry(dest,new VerifiedDownload.Asset(URI.create(url),size,hash));}
 private static Entry cb(String path,long size,String hash){return entry(path,CB+path,size,hash);}
 private static final List<Entry> CHATTERBOX=List.of(
  cb("onnx/conditional_decoder_q4.onnx",2179022L,"745faa9c2e2494a81e47f2a72601ac248639fd417ae53d999c5068bc441d1f97"),
  cb("onnx/conditional_decoder_q4.onnx_data",246397384L,"b5c5317e0b79a1a19dd3d5e2b2091ea06b15716716ab801a54eaeb906c6971ec"),
  cb("onnx/embed_tokens_fp16.onnx",1520L,"019d257243774091d78c2ad91c2c0f61e4e442740cb7b3b00b5a89109417b18d"),
  cb("onnx/embed_tokens_fp16.onnx_data",87304704L,"bcd7b35ae4f206932e2491cb60b42ebb80f6d8facfdb53ba7d7449ad00a3237b"),
  cb("onnx/language_model_q4f16.onnx",522078L,"8fe9620856d86b8a0235041d7fd2a8a47292da50828044bab5740b246e66e65b"),
  cb("onnx/language_model_q4f16.onnx_data",55911658L,"8f2fdc616373c9ccaebbf2db3210dc80c860922a672898bca111eb75f6d3abd2"),
  cb("tokenizer.json",3562272L,"3f04e34bea22f9144d1a19151154095bc9ce0430bf421304f5797e716288a906"));
 private static final Map<Path,AtomicBoolean> REMOVING=new ConcurrentHashMap<>();
 private final List<Entry> entries;
 private final AtomicBoolean sharedRemoving;
 final CustomRuntime nativeRuntime;
 EnglishModelPack(Path root,VoiceModel m){
  super(root.resolve(m.chatterbox()?"chatterbox-en-v1":m.key),m,root.resolve("runtime/onnxruntime-1.27.0.jar"));
  sharedRemoving=REMOVING.computeIfAbsent(directory().toAbsolutePath().normalize(),p->new AtomicBoolean());
  nativeRuntime=m.piper()?new CustomRuntime(root.resolve("custom-runtime"),CustomFormat.PIPER):null;
  if(m.chatterbox())entries=CHATTERBOX;
  else {
   boolean female=m==VoiceModel.EN_FAST_FEMALE;String voice=female?"ljspeech":"joe",base=PIPER+voice+"/medium/en_US-"+voice+"-medium.onnx";
   entries=List.of(entry("model.onnx",base,female?63531379L:63201294L,female?"6f52a751e2349abe7a76735eb09dc1875298c77ea2342ffd2fef79ff81b87f22":"58afce0321b8d9c46d7cdf9c16500cc55a793b4220212dba6b70fb788b3baf06"),
      entry("model.onnx.json",base+".json",female?4972L:4794L,female?"141d612cc0a95ed7efc1ca936b845c2364967f2e9217c5dbfcf69fc4d6c65860":"3d6d5410b3795cb1950595247ef8f06190719e6fdbfa3a2356d8ec368e1aad33"));
  }
 }
 @Override boolean removing(){return sharedRemoving.get();}
 @Override boolean beginRemove(){return sharedRemoving.compareAndSet(false,true);}
 @Override void endRemove(){sharedRemoving.set(false);}
 @Override boolean downloadable(){return model().supported()&&(nativeRuntime==null?chatterboxSupported():nativeRuntime.supported());}
 private static boolean chatterboxSupported(){
  String os=System.getProperty("os.name").toLowerCase(Locale.ROOT),a=System.getProperty("os.arch").toLowerCase(Locale.ROOT);
  boolean x=a.equals("amd64")||a.equals("x86_64"),arm=a.equals("aarch64")||a.equals("arm64");
  return os.contains("linux")&&(x||arm)||os.startsWith("windows")&&x||os.contains("mac")&&arm;
 }
 @Override long modelBytes(){return entries.stream().mapToLong(e->e.asset.bytes()).sum();}
 @Override long runtimeBytes(){return nativeRuntime==null?ORT.bytes():nativeRuntime.bytes();}
 @Override boolean modelReady(){
  try{
   if(!Files.isRegularFile(directory().resolve(".installed")))return false;
   for(Entry e:entries)if(!Files.isRegularFile(directory().resolve(e.dest))||Files.size(directory().resolve(e.dest))!=e.asset.bytes())return false;
   return true;
  }catch(IOException e){return false;}
 }
 @Override boolean ready(){
  try{return downloadable()&&!removing()&&modelReady()&&(nativeRuntime==null?Files.isRegularFile(runtime())&&Files.size(runtime())==ORT.bytes():nativeRuntime.ready());}
  catch(IOException e){return false;}
 }
 @Override void verifyRuntime()throws IOException {
  if(nativeRuntime==null&&!VerifiedDownload.matches(runtime(),ORT))throw new IOException("Chatterbox runtime failed SHA-256");
  if(nativeRuntime!=null&&!nativeRuntime.ready())throw new IOException("Piper is unavailable");
 }
 @Override void verifyModel()throws IOException {
  try{for(Entry e:entries)if(!VerifiedDownload.matches(directory().resolve(e.dest),e.asset))throw new IOException("Invalid English model file: "+e.dest);}
  catch(IOException e){Files.deleteIfExists(directory().resolve(".installed"));throw e;}
 }
 @Override synchronized void install(BiConsumer<String,Long> progress)throws Exception{
  if(!downloadable()||removing())throw new IOException("Voice pack unavailable");
  if(nativeRuntime!=null)nativeRuntime.install(n->progress.accept("runtime",n));
  else VerifiedDownload.fetch(ORT,runtime(),n->progress.accept("runtime",n));
  Files.createDirectories(directory());
  Files.deleteIfExists(directory().resolve(".installed"));
  long bytes=0;
  for(Entry e:entries){long offset=bytes;VerifiedDownload.fetch(e.asset,directory().resolve(e.dest),n->progress.accept("model",offset+n));bytes+=e.asset.bytes();}
  progress.accept("verify",0L);verifyModel();
  Files.writeString(directory().resolve(".installed"),"english-v1");
  progress.accept("done",bytes);
 }
 @Override synchronized void removeFiles()throws IOException{ModelPack.deleteTree(directory());}
}
