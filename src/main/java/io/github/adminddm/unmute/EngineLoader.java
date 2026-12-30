package io.github.adminddm.unmute;

import java.io.*;
import java.net.*;
import java.nio.file.Path;

/** Keeps the optional native dependency out of Fabric's startup class path.
 * Only our small engine implementation and the pinned ORT library use this loader.
 */
final class EngineLoader {
    private static EngineClassLoader loader,chatterboxLoader;
    private static final String PKG="io.github.adminddm.unmute.";
    static synchronized SpeechEngine open(ModelPack pack) throws Exception {
        if (!pack.ready()) throw new IOException("Voice pack is not installed");
        pack.verifyModel();
        if(pack instanceof CustomModelPack cp)return new NativeVoiceEngine(cp);
        if(pack instanceof EnglishModelPack english){
            if(pack.model().piper())return new NativeVoiceEngine(english);
            pack.verifyRuntime();
            if(chatterboxLoader==null)chatterboxLoader=new EngineClassLoader(pack.runtime().toUri().toURL());
            try{return (SpeechEngine)chatterboxLoader.loadClass(PKG+"ChatterboxEngine").getConstructor(Path.class,String.class).newInstance(pack.directory(),pack.model().conditioning());}
            catch(ReflectiveOperationException e){throw new IOException("Could not initialize Chatterbox",e);}
        }
        if (loader==null) {
            pack.verifyRuntime();
            loader=new EngineClassLoader(pack.runtime().toUri().toURL());
        }
        try {
            Class<?> type=loader.loadClass(PKG+(pack.model()==VoiceModel.VOSK?"VoskEngine":"DialogsEngine"));
            return (SpeechEngine) type.getConstructor(Path.class).newInstance(pack.directory());
        } catch (ReflectiveOperationException e) {
            throw new IOException("Could not initialize offline speech engine",e);
        }
    }
    /** Releases archive handles only when the last ONNX voice is removed; native sessions are closed by the caller. */
    static synchronized void releaseRuntime() throws IOException {if(loader!=null){loader.close();loader=null;}}
    static synchronized void releaseChatterboxRuntime() throws IOException {if(chatterboxLoader!=null){chatterboxLoader.close();chatterboxLoader=null;}}
    private static final class EngineClassLoader extends URLClassLoader {
        EngineClassLoader(URL runtime) {super(new URL[]{runtime},EngineLoader.class.getClassLoader());}
        private boolean ours(String name) {
            for(String type:new String[]{"DialogsEngine","VoskEngine","RussianAccent","AudioPcm","TextPreparation","PitchShift","AlignmentModel","ChatterboxEngine","Gpt2Tokenizer"})
                if(name.equals(PKG+type)||name.startsWith(PKG+type+"$"))return true;
            return false;
        }
        @Override protected Class<?> loadClass(String name,boolean resolve)throws ClassNotFoundException {
            synchronized(getClassLoadingLock(name)){
                Class<?> c=findLoadedClass(name);
                if(c==null){
                    if(name.startsWith("ai.onnxruntime.")) c=findClass(name);
                    else if(ours(name)){
                        try(InputStream in=getParent().getResourceAsStream(name.replace('.','/')+".class")){
                            if(in==null)throw new ClassNotFoundException(name);
                            byte[] bytes=in.readAllBytes();
                            c=defineClass(name,bytes,0,bytes.length);
                        }catch(IOException e){throw new ClassNotFoundException(name,e);}
                    }else c=super.loadClass(name,false);
                }
                if(resolve)resolveClass(c);
                return c;
            }
        }
        @Override public URL getResource(String name) {
            if(name.startsWith("ai/onnxruntime/"))return findResource(name);
            return super.getResource(name);
        }
    }
}
