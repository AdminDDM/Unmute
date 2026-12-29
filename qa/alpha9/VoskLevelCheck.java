package io.github.adminddm.unmute;

import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public final class VoskLevelCheck {
    static void req(boolean b,String m){if(!b)throw new AssertionError(m);}
    static Field field(Class<?> c,String name)throws Exception{Field f=c.getDeclaredField(name);f.setAccessible(true);return f;}
    static Method method(Class<?> c,String n,Class<?>...types)throws Exception{Method m=c.getDeclaredMethod(n,types);m.setAccessible(true);return m;}
    static void install(ModelPack p,Path model,Path runtime)throws Exception{
        try(var stream=Files.walk(model)){for(Path src:stream.toList()){Path dst=p.directory().resolve(model.relativize(src));if(Files.isDirectory(src))Files.createDirectories(dst);else Files.createLink(dst,src);}}
        Files.writeString(p.directory().resolve(".installed"),"vosk-model-tts-ru-0.9-multi");Files.createDirectories(p.runtime().getParent());Files.createLink(p.runtime(),runtime);
    }
    static SpeechEngine waitWarm(SpeechController c)throws Exception{
        long start=System.nanoTime();for(int i=0;i<600;i++){if(field(SpeechController.class,"warmedEngine").get(c)==VoiceModel.VOSK){System.out.printf(Locale.ROOT,"Actual Vosk background preload %.2fs%n",(System.nanoTime()-start)/1e9);return (SpeechEngine)field(SpeechController.class,"engine").get(c);}Thread.sleep(100);}throw new AssertionError("preload did not complete");
    }
    static double db(double x){return 20*Math.log10(Math.max(1e-10,x));}
    public static void main(String[] args)throws Exception{
        Path model=Path.of(args[0]),rt=Path.of(args[1]),root=Files.createTempDirectory(model.getParent(),"unmute-vosk-real-");VoicePacks packs=new VoicePacks(root);ModelPack pack=packs.get(VoiceModel.VOSK);install(pack,model,rt);Settings s=new Settings();s.selectModel(VoiceModel.VOSK);s.preload=true;
        SpeechController c=new SpeechController(packs,()->s);
        try{
            c.worldActive(true);SpeechEngine engine=waitWarm(c);long t=System.nanoTime();short[] first=engine.synthesize("ми",s.voice());req(first.length>AudioPcm.LEAD+AudioPcm.TAIL,"silent first");System.out.printf(Locale.ROOT,"First actual speech after preload %.3fs%n",(System.nanoTime()-t)/1e9);
            Class<?> type=engine.getClass();ClassLoader cl=type.getClassLoader();Method infer=method(type,"infer",String.class,Settings.Voice.class),prep=method(type,"prepare",String.class,boolean.class),trim=method(type,"trimModelPadding",float[].class),shift=method(cl.loadClass("io.github.adminddm.unmute.PitchShift"),"shift",float[].class,float.class);Class<?> pcm=cl.loadClass("io.github.adminddm.unmute.AudioPcm");Method before=method(pcm,"resample",float[].class,float.class),after=method(pcm,"resampleLeveled",float[].class,float.class);Method stress=method(cl.loadClass("io.github.adminddm.unmute.TextPreparation"),"stressStandalone",String.class);
            List<Double> old=new ArrayList<>(),updated=new ArrayList<>();String[] phrases={"ми", "мя", "бо", "ну бо", "дурак", "Оля, ты где?", "Привет, как твои дела?", "Меня зовут Олинт, я админ ДДМ. Заходите играть на мой сервер.", "Сегодня мы будем тестировать мод, чтобы проверить насколько хорошо звучит озвучка."};
            for(String raw:phrases){String text=(String)prep.invoke(null,raw,true);if(text.toLowerCase(Locale.ROOT).matches("[а-яё]+[.!?]*")){String st=(String)stress.invoke(null,text.toLowerCase(Locale.ROOT));int a=st.indexOf('+');if(a>=0)text=text.substring(0,a)+"+"+text.substring(a);}float[] wave=(float[])infer.invoke(engine,text,s.voice());wave=(float[])trim.invoke(null,(Object)wave);wave=(float[])shift.invoke(null,wave,s.pitch);short[] a=(short[])before.invoke(null,wave,s.volume);short[] b=(short[])after.invoke(null,wave,s.volume);double x=db(LoudnessCheck.active(a)),y=db(LoudnessCheck.active(b));old.add(x);updated.add(y);req(b.length==a.length,"timing changed");System.out.printf(Locale.ROOT,"%-82s %.2f -> %.2f dBFS%n",raw,x,y);}
            double a=Collections.max(old)-Collections.min(old),b=Collections.max(updated)-Collections.min(updated);System.out.printf(Locale.ROOT,"Actual voiced-level spread %.2f -> %.2f dB%n",a,b);req(b<3&&b<a,"did not level actual Vosk phrases");
            req(c.removePack(VoiceModel.VOSK).get(20,TimeUnit.SECONDS)&&!pack.hasData()&&!Files.exists(pack.runtime()),"real model or runtime not removed");System.out.println("PASS loaded Vosk model and runtime removed");
            install(pack,model,rt);try(SpeechEngine restored=EngineLoader.open(pack)){req(restored.synthesize("ми",s.voice()).length>AudioPcm.LEAD+AudioPcm.TAIL,"reinstall speech failed");}System.out.println("PASS reinstall and native runtime reopened in same JVM");
        }finally{c.close();Thread.sleep(500);try(var stream=Files.walk(root)){for(Path p:stream.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
    }
}
