package io.github.adminddm.unmute;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.*;

/** Native inference in a child process: model errors do not terminate Minecraft's JVM. */
final class NativeVoiceEngine implements SpeechEngine {
 private final ModelPack pack; private final CustomRuntime runtime; private final CustomFormat format; private final int speaker;
 private volatile Process process;
 NativeVoiceEngine(CustomModelPack pack)throws IOException {
   this(pack,pack.nativeRuntime,pack.info.format(),pack.info.speaker());
 }
 NativeVoiceEngine(EnglishModelPack pack)throws IOException {this(pack,pack.nativeRuntime,CustomFormat.PIPER,0);}
 private NativeVoiceEngine(ModelPack pack,CustomRuntime runtime,CustomFormat format,int speaker)throws IOException {
   this.pack=pack;this.runtime=runtime;this.format=format;this.speaker=speaker;pack.verifyModel();
   if(!runtime.ready())throw new IOException("Custom engine is not installed");
 }
 @Override public short[] synthesize(String raw,Settings.Voice voice)throws Exception{
   String text=raw.replaceAll("[\\p{Cntrl}]+"," ").strip();
   if(text.isEmpty())return new short[0];
   if(text.codePointCount(0,text.length())>256)text=text.substring(0,text.offsetByCodePoints(0,256));
   Path dir=pack.directory().toAbsolutePath(),exe=runtime.executable().toAbsolutePath();
   Path out=Files.createTempFile("unmute-tts-",".wav");
   try{
     List<String> args=new ArrayList<>(List.of(exe.toString()));
     if(format==CustomFormat.PIPER){
       args.addAll(List.of("--model",dir.resolve("model.onnx").toString(),"--config",dir.resolve("model.onnx.json").toString(),
          "--output_file",out.toString(),"--speaker",Integer.toString(speaker),"--length_scale",Float.toString(1f/voice.speed()),
          "--noise_scale",Float.toString(voice.variation()),"--espeak_data",exe.getParent().resolve("espeak-ng-data").toString(),"--tashkeel_model",exe.getParent().resolve("libtashkeel_model.ort").toString()));
     }else{
       args.addAll(List.of("--kokoro-model="+dir.resolve("model.onnx"),"--kokoro-voices="+dir.resolve("voices.bin"),"--kokoro-tokens="+dir.resolve("tokens.txt"),
          "--kokoro-data-dir="+dir.resolve("espeak-ng-data"),"--sid="+speaker,"--kokoro-length-scale="+(1f/voice.speed()),"--num-threads=2","--output-filename="+out));
       List<String> lexicons;
       try(var files=Files.list(dir)){lexicons=files.filter(p->p.getFileName().toString().matches("lexicon[^/]*\\.txt")).map(Path::toString).toList();}
       if(!lexicons.isEmpty())args.add("--kokoro-lexicon="+String.join(",",lexicons));
       args.add(" "+text);
     }
     ProcessBuilder pb=new ProcessBuilder(args).directory(exe.getParent().toFile()).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD);
     Map<String,String> env=pb.environment();env.put("OMP_NUM_THREADS","2");env.put("OPENBLAS_NUM_THREADS","2");
     if(format==CustomFormat.KOKORO){
       Path lib=exe.getParent().getParent().resolve("lib");
       env.put("LD_LIBRARY_PATH",lib.toString());env.put("DYLD_LIBRARY_PATH",lib.toString());
       env.put("PATH",exe.getParent()+File.pathSeparator+lib+File.pathSeparator+env.getOrDefault("PATH",""));
     }
     process=pb.start();
     try(OutputStream stdin=process.getOutputStream()){
       if(format==CustomFormat.PIPER)stdin.write((text+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
     }catch(IOException closed){if(process.isAlive())throw closed;}
     if(!process.waitFor(45,TimeUnit.SECONDS)){process.destroyForcibly();throw new IOException("Voice synthesis timed out");}
     if(process.exitValue()!=0)throw new IOException("Voice model or speaker is incompatible (engine exit "+process.exitValue()+")");
     float[] a=readWave(out);
     if(a.length==0)return new short[0];
     a=PitchShift.shift(a,voice.pitch());
     return voice.normalize()?AudioPcm.resampleLeveled(a,voice.volume()):AudioPcm.resample(a,voice.volume());
   }finally{
     Process p=process;process=null;if(p!=null&&p.isAlive()){p.destroyForcibly();p.waitFor(3,TimeUnit.SECONDS);}
     Files.deleteIfExists(out);
   }
 }
 private static float[] readWave(Path wave)throws Exception {
   if(Files.size(wave)>20_000_000L)throw new IOException("Generated speech is too large");
   try(AudioInputStream in=AudioSystem.getAudioInputStream(wave.toFile())){
     AudioFormat f=in.getFormat();float rate=f.getSampleRate();
     if(f.getChannels()!=1||rate<8000||rate>96000)throw new IOException("Unsupported generated PCM");
     AudioFormat pcm=new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,rate,16,1,2,rate,false);
     try(AudioInputStream converted=AudioSystem.getAudioInputStream(pcm,in)){
       byte[] bytes=converted.readNBytes(20_000_001);
       if(bytes.length>20_000_000)throw new IOException("PCM exceeds limit");
       int n=bytes.length/2;float[] input=new float[n];
       ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
       for(int i=0;i<n;i++)input[i]=b.getShort()/32768f;
       if(rate==22050)return input;
       float[] result=new float[(int)Math.round(n*22050.0/rate)];
       for(int i=0;i<result.length;i++){double pos=i*rate/22050.0;int j=Math.min(n-1,(int)pos);result[i]=(float)(input[j]+(input[Math.min(n-1,j+1)]-input[j])*(pos-j));}
       return result;
     }
   }
 }
 @Override public void close(){Process p=process;if(p!=null&&p.isAlive())p.destroyForcibly();}
}
