package io.github.adminddm.unmute;

import com.google.gson.JsonObject;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.*;

/** Optional, isolated CPU Mat-TTS runtime. No external Python install or network requests. */
public final class MatEngine implements SpeechEngine {
    private static final int MAX_AUDIO_BYTES=22050*120*4;
    private final Path directory, executable;
    private final Object lifecycle=new Object();
    private final ScheduledExecutorService timeout=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"Unmute-Mat-watchdog");t.setDaemon(true);return t;});
    private volatile Process process;
    private DataInputStream input;
    private DataOutputStream output;
    private volatile boolean closed;

    public MatEngine(Path packDir) throws IOException {
        directory=packDir.toAbsolutePath().normalize();
        Path windows=directory.resolve("python/python.exe"), linux=directory.resolve("python/bin/python3");
        Path alternate=directory.resolve("python/bin/python.exe");
        executable=Files.isRegularFile(windows)?windows:Files.isRegularFile(alternate)?alternate:linux;
        if(!Files.isRegularFile(executable)||!Files.isRegularFile(directory.resolve("worker.py")))throw new IOException("Mat-TTS runtime is missing");
        // ZIP installers cannot restore Unix mode attributes. Do so explicitly for the interpreter.
        if(!Files.isExecutable(executable)&&!executable.toFile().setExecutable(true,true))throw new IOException("Mat-TTS runtime is not executable");
    }

    private void start() throws Exception {
        Process p;
        synchronized(lifecycle){
            if(closed)throw new IOException("Mat-TTS is closed");
            if(process!=null&&process.isAlive())return;
            ProcessBuilder pb=new ProcessBuilder(executable.toString(),"-I","-B","-u",directory.resolve("worker.py").toString());
            pb.directory(directory.toFile());pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            pb.environment().put("HF_HUB_OFFLINE","1");
            pb.environment().put("PYTHONNOUSERSITE","1");
            pb.environment().put("PYTHONDONTWRITEBYTECODE","1");
            p=pb.start();process=p;
            input=new DataInputStream(new BufferedInputStream(p.getInputStream()));
            output=new DataOutputStream(new BufferedOutputStream(p.getOutputStream()));
        }
        ScheduledFuture<?> watchdog=timeout.schedule(()->destroy(p),180,TimeUnit.SECONDS);
        try{if(readResponse().length!=0)throw new IOException("Invalid Mat-TTS startup response");}
        catch(Exception e){destroy(p);throw e;}finally{watchdog.cancel(false);}
    }

    private byte[] readResponse() throws IOException {
        int status=input.readInt(),size=input.readInt();
        if(size<0||size>MAX_AUDIO_BYTES||(status!=0&&size>4096))throw new IOException("Invalid Mat-TTS response length");
        byte[] bytes=input.readNBytes(size);
        if(bytes.length!=size)throw new EOFException("Mat-TTS stopped before completing speech");
        if(status!=0)throw new IOException(new String(bytes,StandardCharsets.UTF_8));
        return bytes;
    }

    @Override public synchronized void warmup() throws Exception { if(!closed)start(); }

    @Override public synchronized short[] synthesize(String raw,Settings.Voice voice) throws Exception {
        String text=TextPreparation.prepare(raw,voice.normalize());
        if(text.isEmpty()||closed)return new short[0];
        start();
        Process p=process;
        if(p==null||closed)return new short[0];
        JsonObject request=new JsonObject();
        request.addProperty("text",text);request.addProperty("speed",voice.speed());
        request.addProperty("variation",voice.variation());request.addProperty("stress",voice.autoStress());
        byte[] payload=request.toString().getBytes(StandardCharsets.UTF_8);
        ScheduledFuture<?> watchdog=timeout.schedule(()->destroy(p),180,TimeUnit.SECONDS);
        try{
            output.writeInt(payload.length);output.write(payload);output.flush();
            byte[] data=readResponse();
            if(data.length%4!=0)throw new IOException("Mat-TTS returned malformed PCM");
            if(closed||Thread.currentThread().isInterrupted())return new short[0];
            float[] wave=new float[data.length/4];
            ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(wave);
            return AudioPcm.resample(PitchShift.shift(wave,voice.pitch()),voice.volume());
        }catch(IOException e){destroy(p);throw e;}finally{watchdog.cancel(false);}
    }

    private void destroy(Process p){
        if(p==null)return;
        synchronized(lifecycle){
            if(process==p)process=null;
            p.descendants().forEach(ProcessHandle::destroyForcibly);
            if(p.isAlive())p.destroyForcibly();
        }
    }

    @Override public void close(){
        synchronized(lifecycle){closed=true;destroy(process);}
        timeout.shutdownNow();
    }
}
