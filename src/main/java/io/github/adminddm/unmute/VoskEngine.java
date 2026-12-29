package io.github.adminddm.unmute;

import ai.onnxruntime.*;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Local Vosk TTS 0.9 multistream V1 backend.
 * Multistream punctuation features and Russian G2P adapted from
 * Alpha Cephei Inc, vosk-tts 0.3.61 (Apache-2.0):
 * https://github.com/alphacep/vosk-tts/blob/master/vosk_tts/synth.py
 * https://github.com/alphacep/vosk-tts/blob/master/vosk_tts/g2p.py
 * The Apache-2.0 license is retained in licenses/Vosk-TTS-Apache-2.0.txt.
 */
public final class VoskEngine implements SpeechEngine {
    private static final Pattern DELIMITER = Pattern.compile("\\.\\.\\.|- |[ ,.?!;:\"()]");
    private static final Pattern BASIC = Pattern.compile("[\\p{L}\\p{N}]+|[^\\s]");
    private static final Pattern NUMBERS = Pattern.compile("\\d+");
    private static final String CYR_VOWELS = "аяуюоёэеиы";
    // G2P mappings mirror the official fallback for out-of-vocabulary words.
    private static final Map<Character,String> SOFT_HARD = Map.ofEntries(
        Map.entry('б',"b"),Map.entry('в',"v"),Map.entry('г',"g"),Map.entry('д',"d"),
        Map.entry('з',"z"),Map.entry('к',"k"),Map.entry('л',"l"),Map.entry('м',"m"),
        Map.entry('н',"n"),Map.entry('п',"p"),Map.entry('р',"r"),Map.entry('с',"s"),
        Map.entry('т',"t"),Map.entry('ф',"f"),Map.entry('х',"h"));
    private static final Map<Character,String> OTHER = Map.of(
        'ж',"zh",'ц',"c",'ч',"ch",'ш',"sh",'щ',"sch",'й',"j");
    private static final Map<Character,String> VOWELS = Map.ofEntries(
        Map.entry('а',"a"),Map.entry('я',"a"),Map.entry('у',"u"),Map.entry('ю',"u"),
        Map.entry('о',"o"),Map.entry('ё',"o"),Map.entry('э',"e"),Map.entry('е',"e"),
        Map.entry('и',"i"),Map.entry('ы',"y"));
    private static final Map<Character,String> LATIN_NAMES = Map.ofEntries(
        Map.entry('a',"эй"),Map.entry('b',"би"),Map.entry('c',"си"),Map.entry('d',"ди"),
        Map.entry('e',"и"),Map.entry('f',"эф"),Map.entry('g',"джи"),Map.entry('h',"эйч"),
        Map.entry('i',"ай"),Map.entry('j',"джей"),Map.entry('k',"кей"),Map.entry('l',"эль"),
        Map.entry('m',"эм"),Map.entry('n',"эн"),Map.entry('o',"оу"),Map.entry('p',"пи"),
        Map.entry('q',"кью"),Map.entry('r',"ар"),Map.entry('s',"эс"),Map.entry('t',"ти"),
        Map.entry('u',"ю"),Map.entry('v',"ви"),Map.entry('w',"даблъю"),Map.entry('x',"икс"),
        Map.entry('y',"уай"),Map.entry('z',"зет"));
    private final OrtEnvironment env;
    private final OrtSession.SessionOptions options;
    private final OrtSession voice, bert;
    private final Dictionary dictionary;
    private final Map<String,Integer> vocab = new HashMap<>();
    private final Map<String,Long> phones = new HashMap<>();
    private final float baseNoise, baseDurationNoise, baseSpeed, scale;
    private final long speaker;

    public VoskEngine(Path packDir) throws IOException, OrtException {
        JsonObject cfg=JsonParser.parseString(Files.readString(packDir.resolve("config.json"))).getAsJsonObject();
        if (!"multistream_v1".equals(cfg.get("model_type").getAsString())
            || cfg.getAsJsonObject("audio").get("sample_rate").getAsInt()!=22050) {
            throw new IOException("Unsupported Vosk TTS model architecture");
        }
        cfg.getAsJsonObject("phoneme_id_map").entrySet().forEach(e->phones.put(e.getKey(),e.getValue().getAsLong()));
        if (!phones.keySet().containsAll(Set.of(" ", "!", "?", ".", "_", "^", "$", "-"))) {
            throw new IOException("Incomplete Vosk phoneme vocabulary");
        }
        JsonObject inf=cfg.getAsJsonObject("inference");
        baseNoise=num(inf,"noise_level",0.8f);baseDurationNoise=num(inf,"duration_noise_level",0.8f);
        baseSpeed=num(inf,"speech_rate",1f);scale=num(inf,"scale",1f);
        speaker=cfg.getAsJsonObject("speaker_id_map").get("female_0").getAsLong();
        int i=0;
        try (var lines=Files.lines(packDir.resolve("bert/vocab.txt"),StandardCharsets.UTF_8)) {
            for (Iterator<String> it=lines.iterator();it.hasNext();) vocab.putIfAbsent(it.next(),i++);
        }
        for(String symbol:List.of("[CLS]","[SEP]","[UNK]"))
            if(!vocab.containsKey(symbol))throw new IOException("Incomplete Vosk WordPiece vocabulary");
        dictionary=new Dictionary(packDir.resolve("dictionary"));
        env=OrtEnvironment.getEnvironment();env.setTelemetry(false);
        options=new OrtSession.SessionOptions();
        options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);
        options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.NO_OPT);
        options.setCPUArenaAllocator(false);options.setMemoryPatternOptimization(false);
        OrtSession voiceSession=null;
        try{
            voiceSession=env.createSession(packDir.resolve("model.onnx").toString(),options);
            bert=env.createSession(packDir.resolve("bert/model.onnx").toString(),options);
            voice=voiceSession;
        }catch(OrtException | RuntimeException e){
            if(voiceSession!=null)try{voiceSession.close();}catch(OrtException ignored){}
            options.close();
            dictionary.close();
            throw e;
        }
    }

    private static float num(JsonObject j,String key,float fallback){
        return j.has(key) ? j.get(key).getAsFloat() : fallback;
    }

    /** Preserve capitalization for Vosk's case-sensitive BERT; keep the same
     * number handling, unsupported-symbol filtering and final punctuation as
     * Unmute's existing Russian backend. */
    static String prepare(String raw,boolean normalize){
        String s=raw.replace('—','-').replace('–','-').replace("…","...").replace('’','\'');
        s=NUMBERS.matcher(s).replaceAll(m->Matcher.quoteReplacement(normalize?TextPreparation.number(m.group()):TextPreparation.digits(m.group())));
        StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray()){
            if(Character.isWhitespace(c))b.append(' ');
            else if((TextPreparation.SYMBOLS.indexOf(Character.toLowerCase(c))>=0
                &&c!='_'&&c!='<'&&c!='>'&&c!='@')||c=='"'||c=='('||c==')')b.append(c);
            else b.append(' ');
        }
        s=b.toString().replaceAll("\\s+"," ").strip();
        if(!s.codePoints().anyMatch(Character::isLetter))return "";
        s=s.replaceAll("[,;: +\\-']+$","").strip();
        return s.matches(".*[.!?]$")?s:s+".";
    }

    /** Lexemes keep punctuation separate; WordPiece positions are stored on
     * lexical spans rather than inferred from the number of BERT tokens.
     * This also handles hyphenated and unknown words without shifted prosody. */
    private record Lexeme(String text,boolean word,int bertIndex){}
    private record Tokenization(List<Lexeme> lexemes,long[] ids){}
    private Tokenization tokenize(String text){
        List<Long> ids=new ArrayList<>();ids.add((long)vocab.get("[CLS]"));
        List<Lexeme> lexemes=new ArrayList<>();
        text=text.replace(" -","- ");
        Matcher m=DELIMITER.matcher(text);int end=0;
        while(m.find()){
            if(m.start()>end)addLexeme(text.substring(end,m.start()),true,lexemes,ids);
            addLexeme(m.group(),false,lexemes,ids);end=m.end();
        }
        if(end<text.length())addLexeme(text.substring(end),true,lexemes,ids);
        ids.add((long)vocab.get("[SEP]"));
        return new Tokenization(lexemes,ids.stream().mapToLong(Long::longValue).toArray());
    }
    private void addLexeme(String lexeme,boolean word,List<Lexeme> lexemes,List<Long> ids){
        int index=ids.size();
        String normalized=lexeme.replace("+","");
        Matcher m=BASIC.matcher(normalized);
        while(m.find()){
            String basic=m.group();
            if(basic.length()>100){ids.add((long)vocab.get("[UNK]"));continue;}
            List<Long> piece=new ArrayList<>();
            int begin=0;
            while(begin<basic.length()){
                int stop=basic.length();Integer id=null;
                for(;stop>begin;stop--){
                    id=vocab.get((begin==0?"":"##")+basic.substring(begin,stop));
                    if(id!=null)break;
                }
                if(id==null){piece.clear();piece.add((long)vocab.get("[UNK]"));break;}
                piece.add((long)id);begin=stop;
            }
            ids.addAll(piece);
        }
        lexemes.add(new Lexeme(lexeme,word,index));
    }

    private record Phone(String value,String punc,int quoted,int bertIndex){}
    private record Acoustic(long[][][] input,float[][][] features){}
    private Acoustic acoustic(Tokenization tokens,float[][] embeddings,boolean autoStress){
        List<Lexeme> list=tokens.lexemes();
        int sep=tokens.ids().length-1;
        List<Phone> spoken=new ArrayList<>();spoken.add(new Phone("^","_",0,0));
        int quoted=0;
        String punc="_";
        for(int i=0;i<list.size();i++){
            Lexeme l=list.get(i);
            String word=l.text();
            if(word.equals("\"")){quoted=1-quoted;continue;}
            if(word.equals("- ")){if(punc.equals("_"))punc="-";continue;}
            if(!l.word()&&!word.equals(" ")){
                if(punc.equals("_")&&phones.containsKey(word))punc=word;
                continue;
            }
            if(word.equals(" ")){
                int next=sep;
                for(int j=i+1;j<list.size();j++)if(list.get(j).word()){
                    next=list.get(j).bertIndex();break;
                }
                spoken.add(new Phone(" ",punc,quoted,next));punc="_";continue;
            }
            for(String p:pronounce(word,autoStress))spoken.add(new Phone(p,"_",quoted,l.bertIndex()));
            punc="_";
        }
        spoken.add(new Phone(" ",punc,quoted,sep));
        spoken.add(new Phone("$","_",0,sep));
        int n=spoken.size();
        long[][][] input=new long[1][5][n];float[][][] features=new float[1][768][n];
        String prevPunc=" ",sentencePunc=" ";
        for(int i=n-1;i>=0;i--){
            Phone p=spoken.get(i);
            if(Set.of("...",".","!","?","-").contains(p.punc()))sentencePunc=p.punc();
            if(!p.punc().equals("_"))prevPunc=p.punc();
            input[0][0][i]=phones.get(p.value());
            input[0][1][i]=phones.getOrDefault(p.punc(),0L);
            input[0][2][i]=p.quoted();
            input[0][3][i]=phones.getOrDefault(prevPunc,0L);
            input[0][4][i]=phones.getOrDefault(sentencePunc,0L);
            float[] emb=embeddings[Math.min(p.bertIndex(),embeddings.length-1)];
            if(emb.length!=768)throw new IllegalStateException("Unexpected Vosk BERT output dimension");
            for(int j=0;j<768;j++)features[0][j][i]=emb[j];
        }
        return new Acoustic(input,features);
    }

    List<String> pronounce(String input,boolean autoStress){
        String word=input.toLowerCase(Locale.ROOT);
        // The native dictionary is essential for phonetics, vowel reduction and
        // lexical stresses. Auto-stress controls additional unknown single-vowel
        // words; explicit manual '+' marks always remain authoritative.
        String normal=word.contains("+")?null:dictionary.lookup(word);
        if(normal!=null){
            List<String> result=Arrays.asList(normal.strip().split("\\s+"));
            if(!result.isEmpty()&&result.stream().allMatch(phones::containsKey))return result;
        }
        // Unknown Latin words are read letter by letter in Cyrillic phonemes;
        // the official lexicon already handles common English words.
        StringBuilder expanded=new StringBuilder();
        for(char c:word.toCharArray())expanded.append(LATIN_NAMES.getOrDefault(c,String.valueOf(c)));
        word=expanded.toString();
        if(autoStress&&!word.contains("+")){
            int count=0,pos=0;
            for(int i=0;i<word.length();i++)if(CYR_VOWELS.indexOf(word.charAt(i))>=0){count++;pos=i;}
            if(count==1)word=word.substring(0,pos)+"+"+word.substring(pos);
        }
        return fallbackPhones(word).stream().filter(phones::containsKey).toList();
    }

    static List<String> fallbackPhones(String word){
        List<Character> chars=new ArrayList<>();
        List<Boolean> accents=new ArrayList<>();
        boolean stress=false;
        for(char c:("#"+word+"#").toCharArray()){
            if(c=='+'){stress=true;continue;}
            chars.add(c);accents.add(stress);stress=false;
        }
        List<String> out=new ArrayList<>();
        char prev=0;
        for(int i=0;i<chars.size();i++){
            char c=chars.get(i),next=i+1<chars.size()?chars.get(i+1):0;
            if(SOFT_HARD.containsKey(c)){
                out.add(SOFT_HARD.get(c)+("яёюиье".indexOf(next)>=0?"j":""));
            }else if(OTHER.containsKey(c)){
                out.add(OTHER.get(c));
            }else if(VOWELS.containsKey(c)){
                if("#ъьаяоёуюэеиы-".indexOf(prev)>=0&&"яюеё".indexOf(c)>=0)out.add("j");
                out.add(VOWELS.get(c)+(accents.get(i)||c=='ё'?"1":"0"));
            }
            prev=c;
        }
        return out;
    }

    private float[][] bertFeatures(long[] ids)throws OrtException{
        long[] mask=new long[ids.length];Arrays.fill(mask,1);
        try(OnnxTensor tokens=OnnxTensor.createTensor(env,new long[][]{ids});
            OnnxTensor attention=OnnxTensor.createTensor(env,new long[][]{mask});
            OnnxTensor types=OnnxTensor.createTensor(env,new long[][]{new long[ids.length]});
            OrtSession.Result result=bert.run(Map.of("input_ids",tokens,"attention_mask",attention,"token_type_ids",types))){
            Object value=result.get(0).getValue();
            if(value instanceof float[][][] actual)return actual[0];
            if(value instanceof float[][] actual&&actual.length==ids.length)return actual;
            throw new IllegalStateException("Unexpected Vosk BERT tensor shape");
        }
    }

    @Override public short[] synthesize(String raw,Settings.Voice settings)throws Exception{
        String text=prepare(raw,settings.normalize());
        if(text.isEmpty())return new short[0];
        // Chat commonly consists of just a single syllable ("бо", "да").
        // The lexicon sometimes prefers an unstressed particle pronunciation;
        // force its only vowel only when the utterance is standalone.
        if(settings.autoStress()&&text.toLowerCase(Locale.ROOT).matches("[а-яё]+[.!?]*")){
            String stressed=TextPreparation.stressStandalone(text.toLowerCase(Locale.ROOT));
            int accent=stressed.indexOf('+');
            if(accent>=0)text=text.substring(0,accent)+"+"+text.substring(accent);
        }
        float[] pcm=infer(text,settings);
        if(pcm.length>22050*90)throw new IOException("Vosk utterance too long");
        return AudioPcm.resampleLeveled(PitchShift.shift(trimModelPadding(pcm),settings.pitch()),settings.volume());
    }

    /** Vosk emits approximately 600ms of its own floor before and after each
     * phrase. Remove only quiet exterior samples, keeping at least 150ms of
     * its original padding plus AudioPcm's SVC startup/drain silence.
     * Never cut into consonants or internal pauses. */
    static float[] trimModelPadding(float[] samples){
        float peak=0f;
        for(float x:samples)if(Float.isFinite(x))peak=Math.max(peak,Math.abs(x));
        if(peak<1e-5f)return samples;
        int first=0,last=samples.length;
        float threshold=peak*0.003f;
        while(first<last&&Math.abs(samples[first])<threshold)first++;
        while(last>first&&Math.abs(samples[last-1])<threshold)last--;
        if(first==last)return samples;
        int lead=Math.min(9922,Math.max(0,first-3308));
        int tail=Math.min(9922,Math.max(0,samples.length-last-3308));
        return lead==0&&tail==0?samples:Arrays.copyOfRange(samples,lead,samples.length-tail);
    }

    private float[] infer(String text,Settings.Voice v)throws OrtException,IOException{
        Tokenization tokens=tokenize(text);
        if(tokens.ids().length>510)throw new IOException("Vosk text exceeds BERT context");
        Acoustic a=acoustic(tokens,bertFeatures(tokens.ids()),v.autoStress());
        int n=a.input()[0][0].length;
        if(n<4||n>2500)throw new IOException("Invalid Vosk phoneme count");
        // Slider 0.30 is the default in Unmute. Vosk's native default of
        // 0.8 noise and duration noise corresponds to this slider position.
        float variation=Math.clamp(v.variation()/0.3f,0f,1.875f);
        float[] scales={baseNoise*variation,1f/(baseSpeed*v.speed()),baseDurationNoise*variation};
        try(OnnxTensor input=OnnxTensor.createTensor(env,a.input());
            OnnxTensor lengths=OnnxTensor.createTensor(env,new long[]{n});
            OnnxTensor scaleTensor=OnnxTensor.createTensor(env,scales);
            OnnxTensor sid=OnnxTensor.createTensor(env,new long[]{speaker});
            OnnxTensor features=OnnxTensor.createTensor(env,a.features());
            OrtSession.Result result=voice.run(Map.of("input",input,"input_lengths",lengths,"scales",scaleTensor,"sid",sid,"bert",features))){
            Object value=result.get(0).getValue();
            float[] wav;
            if(value instanceof float[][] arr)wav=arr[0];
            else if(value instanceof float[][][] arr)wav=arr[0][0];
            else throw new IOException("Unexpected Vosk waveform shape");
            Object sizes=result.get(1).getValue();
            if(sizes instanceof long[] len&&len.length>0&&len[0]>0&&len[0]<wav.length)
                wav=Arrays.copyOf(wav,(int)len[0]);
            for(int i=0;i<wav.length;i++)wav[i]*=scale;
            return wav;
        }
    }

    @Override public void close(){
        try{voice.close();}catch(OrtException ignored){}
        try{bert.close();}catch(OrtException ignored){}
        options.close();
        dictionary.close();
    }

    /** The official 0.9 lexicon is sorted UTF-8 by word. Memory mapping and
     * binary search keep 2,066,712 dictionary rows out of the Java heap.
     * For multiple entries choose highest probability, matching Vosk. */
    private static final class Dictionary implements AutoCloseable {
        private final Arena arena;private final MemorySegment bytes;private final int size;
        Dictionary(Path path)throws IOException{
            arena=Arena.ofShared();
            try(FileChannel ch=FileChannel.open(path,StandardOpenOption.READ)){
                if(ch.size()>Integer.MAX_VALUE||ch.size()==0)throw new IOException("Invalid Vosk dictionary size");
                size=(int)ch.size();bytes=ch.map(FileChannel.MapMode.READ_ONLY,0,size,arena);
            }catch(IOException|RuntimeException e){arena.close();throw e;}
        }
        @Override public void close(){if(arena.scope().isAlive())arena.close();}
        private byte at(int i){return bytes.get(ValueLayout.JAVA_BYTE,i);}
        private int lineStart(int p){
            while(p>0&&at(p-1)!='\n')p--;return p;
        }
        private int lineEnd(int p){
            while(p<size&&at(p)!='\n')p++;return p;
        }
        private int wordEnd(int p){
            while(p<size&&at(p)!=' '&&at(p)!='\t'&&at(p)!='\n')p++;return p;
        }
        private int compare(int start,byte[] word){
            int end=wordEnd(start),len=end-start;
            for(int i=0;i<Math.min(len,word.length);i++){
                int c=Integer.compare(Byte.toUnsignedInt(at(start+i)),Byte.toUnsignedInt(word[i]));
                if(c!=0)return c;
            }
            return Integer.compare(len,word.length);
        }
        String lookup(String word){
            byte[] key=word.getBytes(StandardCharsets.UTF_8);
            int lo=0,hi=size;
            while(lo<hi){
                int start=lineStart(lo+(hi-lo)/2);
                if(compare(start,key)<0)lo=Math.min(size,lineEnd(start)+1);
                else hi=start;
            }
            if(lo>=size||compare(lo,key)!=0)return null;
            String best=null;float bestProbability=0;
            while(lo<size&&compare(lo,key)==0){
                int sep=wordEnd(lo),end=lineEnd(lo);
                byte[] line=bytes.asSlice(sep,end-sep).toArray(ValueLayout.JAVA_BYTE);
                String[] parts=new String(line,StandardCharsets.UTF_8).strip().split("\\s+",2);
                if(parts.length==2)try{
                    float probability=Float.parseFloat(parts[0]);
                    if(probability>bestProbability){bestProbability=probability;best=parts[1];}
                }catch(NumberFormatException ignored){}
                lo=Math.min(size,end+1);
            }
            return best;
        }
    }
}
