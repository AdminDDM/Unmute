package io.github.adminddm.unmute;
import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

/** Persistent CPU inference using the three pinned, quantized graphs.
 * Speaker conditioning is computed once from licensed reference recordings. */
public final class ChatterboxEngine implements SpeechEngine {
 private static final int START=6561,STOP=6562,SILENCE=4299;
 private final OrtEnvironment env=OrtEnvironment.getEnvironment();
 private OrtSession embed,lm,decoder;
 private final Gpt2Tokenizer tokenizer;
 private final float[] features;
 private final long[] audioTokens;
 private final long[] featureShape;
 private OnnxTensor speakerEmbedding,speakerFeatures;
 private final Random rng=new Random(1337);
 public ChatterboxEngine(Path model,String speaker)throws Exception{
  env.setTelemetry(false);
  tokenizer=new Gpt2Tokenizer(model.resolve("tokenizer.json"));
  if(!Set.of("p229","p236","p315","p360").contains(speaker))throw new IOException("Unknown licensed speaker");
  try(InputStream in=ChatterboxEngine.class.getResourceAsStream("/assets/unmute/conditioning/"+speaker+".bin")){
   if(in==null)throw new IOException("Speaker parameters missing");
   ByteBuffer b=ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
   if(b.getInt()!=0x31304243)throw new IOException("Invalid speaker parameters");
   TensorData f=read(b);features=f.floats();featureShape=f.shape();
   audioTokens=read(b).longs();
   TensorData embedding=read(b),spec=read(b);
   speakerEmbedding=floats(embedding.floats(),embedding.shape());speakerFeatures=floats(spec.floats(),spec.shape());
   if(b.hasRemaining())throw new IOException("Unexpected speaker parameters");
  }catch(Exception e){close();throw e;}
  try(OrtSession.SessionOptions options=new OrtSession.SessionOptions()){
   options.setIntraOpNumThreads(Math.max(1,Math.min(4,Runtime.getRuntime().availableProcessors()-1)));
   options.setInterOpNumThreads(1);options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
   embed=env.createSession(model.resolve("onnx/embed_tokens_fp16.onnx").toString(),options);
   lm=env.createSession(model.resolve("onnx/language_model_q4f16.onnx").toString(),options);
   decoder=env.createSession(model.resolve("onnx/conditional_decoder_q4.onnx").toString(),options);
  }catch(Exception e){close();throw e;}
 }
 private record TensorData(long[] shape,float[] floats,long[] longs){}
 private static TensorData read(ByteBuffer b)throws IOException{
  int type=b.getInt(),rank=b.getInt();if(rank<1||rank>4)throw new IOException("Invalid speaker tensor");
  long[] shape=new long[rank];int len=1;for(int i=0;i<rank;i++){shape[i]=b.getInt();if(shape[i]<1||shape[i]>10000)throw new IOException("Invalid speaker shape");len=Math.multiplyExact(len,(int)shape[i]);}
  if(len>1000000)throw new IOException("Speaker tensor too large");
  if(type==1){float[] v=new float[len];for(int i=0;i<len;i++)v[i]=b.getFloat();return new TensorData(shape,v,null);}
  if(type==2){long[] v=new long[len];for(int i=0;i<len;i++)v[i]=b.getLong();return new TensorData(shape,null,v);}
  throw new IOException("Invalid speaker tensor type");
 }
 private OnnxTensor longs(long[] in,long... shape)throws OrtException{return OnnxTensor.createTensor(env,LongBuffer.wrap(in),shape);}
 private OnnxTensor floats(float[] in,long... shape)throws OrtException{return OnnxTensor.createTensor(env,FloatBuffer.wrap(in),shape);}
 private static float[] values(OnnxValue v){FloatBuffer f=((OnnxTensor)v).getFloatBuffer();float[] a=new float[f.remaining()];f.get(a);return a;}
 private static String cacheName(int i){return "past_key_values."+(i/2)+(i%2==0?".key":".value");}
 private int sample(float[] scores,List<Long> generated,float variation){
  for(long token:new HashSet<>(generated))if(token>=0&&token<scores.length){int t=(int)token;scores[t]=scores[t]<0?scores[t]*1.2f:scores[t]/1.2f;}
  double temperature=Math.max(.15,Math.min(1.2,.3+variation));
  Integer[] order=new Integer[scores.length];for(int i=0;i<order.length;i++)order[i]=i;
  Arrays.sort(order,(a,b)->Float.compare(scores[b],scores[a]));
  int size=Math.min(1000,order.length);double[] weights=new double[size];double sum=0;
  for(int i=0;i<size;i++){weights[i]=Math.exp((scores[order[i]]-scores[order[0]])/temperature);sum+=weights[i];}
  double cutoff=.95*sum,cumulative=0;int n=0;while(n<size&&cumulative<cutoff)cumulative+=weights[n++];
  double picked=rng.nextDouble()*cumulative;
  for(int i=0;i<n;i++){picked-=weights[i];if(picked<=0)return order[i];}return order[0];
 }
 @Override public void warmup()throws Exception {generate("Hi.",.5f);}
 private float[] generate(String text,float variation)throws Exception{
  long[] ids=tokenizer.encode(text);List<Long> generated=new ArrayList<>();generated.add((long)START);
  OrtSession.Result previous=null;List<OnnxTensor> empty=new ArrayList<>();
  int context=0;
  try{
   for(int step=0;step<256;step++){
    if(Thread.currentThread().isInterrupted())throw new InterruptedException();
    try(OnnxTensor tokens=longs(ids,1,ids.length);OrtSession.Result emb=embed.run(Map.of("input_ids",tokens))){
     float[] cur=values(emb.get(0));int sequence=ids.length;
     if(step==0){float[] joined=Arrays.copyOf(features,features.length+cur.length);System.arraycopy(cur,0,joined,features.length,cur.length);cur=joined;sequence+=(int)featureShape[1];}
     long[] mask=new long[context+sequence],pos=new long[sequence];Arrays.fill(mask,1);for(int i=0;i<sequence;i++)pos[i]=context+i;
     try(OnnxTensor data=floats(cur,1,sequence,768);OnnxTensor attention=longs(mask,1,mask.length);OnnxTensor position=longs(pos,1,pos.length)){
      Map<String,OnnxTensor> inputs=new HashMap<>();inputs.put("inputs_embeds",data);inputs.put("attention_mask",attention);inputs.put("position_ids",position);
      for(int i=0;i<24;i++){
       OnnxTensor tensor;
       if(previous==null){tensor=OnnxTensor.createTensor(env,ShortBuffer.allocate(0),new long[]{1,12,0,64},OnnxJavaType.FLOAT16);empty.add(tensor);}
       else tensor=(OnnxTensor)previous.get(i+1);
       inputs.put(cacheName(i),tensor);
      }
      OrtSession.Result next=lm.run(inputs);
      if(previous!=null)previous.close();previous=next;for(OnnxTensor t:empty)t.close();empty.clear();
      FloatBuffer logits=((OnnxTensor)next.get(0)).getFloatBuffer();int width=6563;float[] scores=new float[width];logits.position(logits.limit()-width);logits.get(scores);
      int token=sample(scores,generated,variation);if(token==STOP)break;
      generated.add((long)token);ids=new long[]{token};context+=sequence;
     }
    }
   }
  }finally{if(previous!=null)previous.close();for(OnnxTensor t:empty)t.close();}
  if(generated.size()==1)return new float[0];
  long[] speech=Arrays.copyOf(audioTokens,audioTokens.length+generated.size()-1+3);
  for(int i=1;i<generated.size();i++)speech[audioTokens.length+i-1]=generated.get(i);
  Arrays.fill(speech,speech.length-3,speech.length,SILENCE);
  try(OnnxTensor speechT=longs(speech,1,speech.length);OrtSession.Result output=decoder.run(Map.of("speech_tokens",speechT,"speaker_embeddings",speakerEmbedding,"speaker_features",speakerFeatures))){
   return values(output.get(0));
  }
 }
 @Override public short[] synthesize(String raw,Settings.Voice voice)throws Exception{
  String text=raw.replaceAll("[\\p{Cntrl}]+"," ").strip();if(text.isEmpty())return new short[0];
  float[] audio=generate(text,voice.variation());if(audio.length==0)return new short[0];
  float[] converted=new float[(int)Math.round(audio.length*22050.0/24000)];
  for(int i=0;i<converted.length;i++){double pos=i*24000.0/22050;int j=Math.min(audio.length-1,(int)pos);converted[i]=(float)(audio[j]+(audio[Math.min(audio.length-1,j+1)]-audio[j])*(pos-j));}
  converted=PitchShift.shift(converted,voice.pitch());
  if(Math.abs(voice.speed()-1f)>.001)converted=PitchShift.stretch(converted,Math.max(1,Math.round(converted.length/voice.speed())),1.0/voice.speed());
  return voice.normalize()?AudioPcm.resampleLeveled(converted,voice.volume()):AudioPcm.resample(converted,voice.volume());
 }
 @Override public void close(){for(AutoCloseable c:new AutoCloseable[]{decoder,lm,embed,speakerEmbedding,speakerFeatures})if(c!=null)try{c.close();}catch(Exception ignored){}}
}
