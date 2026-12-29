package io.github.adminddm.unmute;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Standalone smoke test, run with the actual Unmute classes, ORT and Gson.
 * Args: extracted official Vosk TTS 0.9 multistream model directory.
 * The test is not a subjective human listening test.
 */
public final class VoskBackendSmoke {
    private static void check(boolean condition,String message) {
        if(!condition)throw new AssertionError(message);
    }
    private static Settings.Voice profile(float speed,float volume,float pitch,boolean autoStress){
        return new Settings.Voice(0,0,speed,volume,.3f,true,autoStress,pitch);
    }
    private static int peak(short[] audio) {int peak=0;for(short s:audio)peak=Math.max(peak,Math.abs((int)s));return peak;}
    private static void pcm(short[] audio){
        check(audio.length>AudioPcm.LEAD+AudioPcm.TAIL,"No utterance audio");
        check(peak(audio)>100,"Unexpectedly silent utterance");
        for(int i=0;i<AudioPcm.LEAD;i++)check(audio[i]==0,"Invalid startup padding");
        for(int i=audio.length-AudioPcm.TAIL;i<audio.length;i++)check(audio[i]==0,"Invalid drain padding");
    }
    public static void main(String[] args)throws Exception{
        check(args.length==1,"Provide extracted Vosk model directory");
        check(VoskEngine.prepare("Оля",true).equals("Оля."),"Case or final punctuation");
        check(VoskEngine.prepare("!? 😀",true).isEmpty(),"Nonverbal punctuation");
        check(VoskEngine.fallbackPhones("б+о").equals(List.of("b","o1")),"Manual stress");
        check(VoskEngine.fallbackPhones("м+я").equals(List.of("mj","a1")),"Palatalization");
        float[] quiet=new float[22050*2];
        Arrays.fill(quiet,11025,22050+11025,.5f);
        float[] trimmed=VoskEngine.trimModelPadding(quiet);
        check(trimmed.length<quiet.length,"Remove acoustic padding");
        check(trimmed.length>22050,"Preserve voiced region plus margin");
        String[] prompts={"Мя","бо","ну бо","бубух","дурак","оля","да","ми","ня",
            "Мя. Меня зовут Олинт, я - админ ддм. Все привет! Заходите играть на мой сервер. Эй, ты где? Бо. Дурак.",
            "домик 26.4","привет-пока","С+ова","Olint","123"};
        long start=System.nanoTime();
        try(var engine=new VoskEngine(Path.of(args[0]))){
            System.out.printf("Vosk corpus loaded %.2fs%n",(System.nanoTime()-start)/1e9);
            check(engine.pronounce("дурак",true).equals(List.of("d","u0","r","a1","k")),"Lexicon lookup");
            check(engine.pronounce("оля",true).equals(List.of("o1","lj","a0")),"Lexicon initial vowel");
            for(String prompt:prompts){
                start=System.nanoTime();
                short[] samples=engine.synthesize(prompt,profile(1f,.9f,0f,true));
                pcm(samples);
                System.out.printf("PASS %-25s inference=%.3fs audio=%.3fs peak=%d%n",prompt,(System.nanoTime()-start)/1e9,samples.length/48000d,peak(samples));
            }
            check(engine.synthesize("!!!",profile(1f,.9f,0f,true)).length==0,"Punctuation silence");
            short[] slow=engine.synthesize("Драконы любят летать в горах.",profile(.65f,.9f,0f,true));
            short[] fast=engine.synthesize("Драконы любят летать в горах.",profile(1.7f,.9f,0f,true));
            pcm(slow);pcm(fast);check(slow.length>fast.length,"Speech speed slider");
            short[] pitch=engine.synthesize("Привет.",profile(1f,.9f,3f,true));pcm(pitch);
            short[] muted=engine.synthesize("Привет.",profile(1f,0f,0f,true));
            check(peak(muted)==0,"Volume slider");
            short[] manual=engine.synthesize("С+ова.",profile(1f,.9f,0f,false));pcm(manual);
            System.out.println("PASS all Vosk decoder checks");
        }
    }
}
