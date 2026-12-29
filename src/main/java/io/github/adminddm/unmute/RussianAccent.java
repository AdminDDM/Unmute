package io.github.adminddm.unmute;

import ai.onnxruntime.*;
import com.google.gson.*;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.GZIPInputStream;

/** RUAccent's MIT-licensed dictionaries and neural models, loaded locally. */
final class RussianAccent implements AutoCloseable {
 private static final Pattern WORD=Pattern.compile("[а-яё+]+"), VOWEL=Pattern.compile("[аеёиоуыэюя]");
 private final MappedByteBuffer dict, offsets;
 private final JsonObject homographs, yoWords, yoHomographs;
 private final OrtEnvironment env;
 private final OrtSession accent, homograph, yoModel, usage;
 private final Map<String,Integer> charVocab, bertVocab, yoVocab, usageVocab;
 private final JsonObject yoLabels,usageLabels;
 RussianAccent(Path path,OrtEnvironment env,OrtSession.SessionOptions opt)throws Exception{
  this.env=env;try(var ch=FileChannel.open(path.resolve("accents.tsv"))){dict=ch.map(FileChannel.MapMode.READ_ONLY,0,ch.size());}try(var ch=FileChannel.open(path.resolve("accents.idx"))){offsets=ch.map(FileChannel.MapMode.READ_ONLY,0,ch.size());}
  homographs=compressedJson(path.resolve("dictionary/omographs.json.gz"));yoWords=compressedJson(path.resolve("dictionary/yo_words.json.gz"));yoHomographs=compressedJson(path.resolve("dictionary/yo_homographs.json.gz"));
  var neural=path.resolve("nn");var chars=neural.resolve("nn_accent");var bert=neural.resolve("nn_omograph/tiny");var yo=neural.resolve("nn_yo_homograph_resolver");var use=neural.resolve("nn_stress_usage_predictor");
  accent=env.createSession(chars.resolve("model.onnx").toString(),opt);homograph=env.createSession(bert.resolve("model.onnx").toString(),opt);yoModel=env.createSession(yo.resolve("model.onnx").toString(),opt);usage=env.createSession(use.resolve("model.onnx").toString(),opt);
  charVocab=new HashMap<>();List<String> lines=Files.readAllLines(chars.resolve("vocab.txt"));for(int i=0;i<lines.size();i++)charVocab.put(lines.get(i),i);
  bertVocab=bertVocab(bert);yoVocab=bertVocab(yo);usageVocab=bertVocab(use);yoLabels=readJson(yo.resolve("config.json")).getAsJsonObject("id2label");usageLabels=readJson(use.resolve("config.json")).getAsJsonObject("id2label");
 }
 private static JsonObject compressedJson(Path p)throws IOException{try(var r=new InputStreamReader(new GZIPInputStream(Files.newInputStream(p)),StandardCharsets.UTF_8)){return JsonParser.parseReader(r).getAsJsonObject();}}
 private static JsonObject readJson(Path p)throws IOException{return JsonParser.parseString(Files.readString(p)).getAsJsonObject();}
 private static Map<String,Integer> bertVocab(Path p)throws IOException{Map<String,Integer> map=new HashMap<>();JsonObject root=readJson(p.resolve("tokenizer.json"));for(var e:root.getAsJsonObject("model").getAsJsonObject("vocab").entrySet())map.put(e.getKey(),e.getValue().getAsInt());for(var a:root.getAsJsonArray("added_tokens")){JsonObject o=a.getAsJsonObject();map.put(o.get("content").getAsString(),o.get("id").getAsInt());}return map;}
 private String lookup(String word){int lo=0,hi=offsets.capacity()/4-1;byte[] key=word.getBytes(StandardCharsets.UTF_8);while(lo<=hi){int m=(lo+hi)>>>1;int p=offsets.getInt(m*4);int q=p;while(dict.get(q)!='\t')q++;int n=q-p,c=0;for(int i=0;i<Math.min(n,key.length);i++){c=Integer.compare(Byte.toUnsignedInt(dict.get(p+i)),Byte.toUnsignedInt(key[i]));if(c!=0)break;}if(c==0)c=Integer.compare(n,key.length);if(c<0)lo=m+1;else if(c>0)hi=m-1;else{int e=q+1;while(dict.get(e)!='\n')e++;byte[] bytes=new byte[e-q-1];dict.duplicate().position(q+1).get(bytes);return new String(bytes,StandardCharsets.UTF_8);}}return null;}
 private Object run(OrtSession session,long[] ids,long[] types)throws OrtException{long[] mask=new long[ids.length];Arrays.fill(mask,1);Map<String,OnnxTensor> in=new HashMap<>();try{in.put("input_ids",OnnxTensor.createTensor(env,new long[][]{ids}));in.put("attention_mask",OnnxTensor.createTensor(env,new long[][]{mask}));if(session.getInputNames().contains("token_type_ids"))in.put("token_type_ids",OnnxTensor.createTensor(env,new long[][]{types==null?new long[ids.length]:types}));try(var result=session.run(in)){return result.get(0).getValue();}}finally{for(var x:in.values())x.close();}}
 private static double probability(float[] l,int i){float max=-Float.MAX_VALUE;for(float f:l)max=Math.max(max,f);double sum=0;for(float f:l)sum+=Math.exp(f-max);return Math.exp(l[i]-max)/sum;}
 private String predictAccent(String w)throws OrtException{if(w.length()>58||VOWEL.matcher(w).results().count()<2)return w;long[] ids=new long[w.length()+2];ids[0]=charVocab.get("[bos]");ids[ids.length-1]=charVocab.get("[eos]");for(int i=0;i<w.length();i++)ids[i+1]=charVocab.getOrDefault(w.substring(i,i+1),charVocab.get("[unk]"));float[][] logits=((float[][][])run(accent,ids,null))[0];int best=-1;double p=.55;for(int i=0;i<w.length();i++){if(!VOWEL.matcher(w.substring(i,i+1)).matches())continue;float[] row=logits[i+1];double s=probability(row,1);if(s>=p&&row[1]>=row[0]&&row[1]>=row[2]){p=s;best=i;}}return best<0?w:w.substring(0,best)+"+"+w.substring(best);}
 record Piece(int id,int start,int end){}
 private static final Pattern BASIC=Pattern.compile("</?w>|[\\p{L}\\p{N}]+|[^\\s]");
 private static List<Piece> wordpiece(String text,Map<String,Integer> vocab){List<Piece> out=new ArrayList<>();Matcher m=BASIC.matcher(text);while(m.find()){String w=m.group();if(vocab.containsKey(w)){out.add(new Piece(vocab.get(w),m.start(),m.end()));continue;}int start=0;List<Piece> sub=new ArrayList<>();while(start<w.length()){int end=w.length();Integer id=null;while(end>start){id=vocab.get((start==0?"":"##")+w.substring(start,end));if(id!=null)break;end--;}if(id==null){sub.clear();sub.add(new Piece(vocab.getOrDefault("[UNK]",1),m.start(),m.end()));break;}sub.add(new Piece(id,m.start()+start,m.start()+end));start=end;}out.addAll(sub);}return out;}
 private static long[] ids(List<Piece> tokens,Map<String,Integer> vocab){long[] a=new long[Math.min(510,tokens.size())+2];a[0]=vocab.getOrDefault("[CLS]",2);for(int i=0;i<a.length-2;i++)a[i+1]=tokens.get(i).id();a[a.length-1]=vocab.getOrDefault("[SEP]",3);return a;}
 record Prediction(List<Piece> tokens,float[][] rows,JsonObject labels){}
 private Prediction predict(OrtSession model,Map<String,Integer> vocab,JsonObject labels,String context)throws OrtException{List<Piece> tokens=wordpiece(context,vocab);return new Prediction(tokens,((float[][][])run(model,ids(tokens,vocab),null))[0],labels);}
 private String classify(Prediction prediction,int start,int end){List<Piece> tokens=prediction.tokens();float[][] rows=prediction.rows();JsonObject labels=prediction.labels();double[] sum=new double[rows[0].length];int n=0;for(int i=0;i<Math.min(tokens.size(),rows.length-2);i++){Piece p=tokens.get(i);if(p.start()<end&&p.end()>start){for(int k=0;k<sum.length;k++)sum[k]+=probability(rows[i+1],k);n++;}}if(n==0)return "";int best=0;for(int k=1;k<sum.length;k++)if(sum[k]>sum[best])best=k;return labels.get(Integer.toString(best)).getAsString();}
 private String resolveHomograph(String text,int start,int end,JsonArray options)throws OrtException{String context=text.substring(0,start)+" <w>"+text.substring(start,end)+"</w> "+text.substring(end);List<Piece> left=wordpiece(context,bertVocab);String best=null;double score=-1;for(JsonElement option:options){String v=option.getAsString();List<Piece> right=wordpiece(v,bertVocab);List<Long> all=new ArrayList<>();all.add(2L);left.stream().limit(440).forEach(p->all.add((long)p.id()));all.add(3L);right.stream().limit(65).forEach(p->all.add((long)p.id()));all.add(3L);long[] ids=all.stream().mapToLong(Long::longValue).toArray();float[] result=((float[][])run(homograph,ids,null))[0];double s=probability(result,1);if(s>score){best=v;score=s;}}return best;}
 String apply(String text)throws OrtException{Matcher m=WORD.matcher(text);StringBuffer out=new StringBuffer();Prediction usePred=predict(usage,usageVocab,usageLabels,text);Prediction yoPred=text.contains("е")?predict(yoModel,yoVocab,yoLabels,text):null;while(m.find()){String w=m.group(),v=w;if(!w.contains("+")){if(yoWords.has(w))v=yoWords.get(w).getAsString();else if(yoHomographs.has(w)&&"YO".equals(classify(yoPred,m.start(),m.end())))v=yoHomographs.get(w).getAsString();if(homographs.has(v))v=resolveHomograph(text,m.start(),m.end(),homographs.getAsJsonArray(v));else if(!"NO_STRESS".equals(classify(usePred,m.start(),m.end()))){String d=lookup(v);v=d==null?predictAccent(v):d;}}m.appendReplacement(out,Matcher.quoteReplacement(v));}m.appendTail(out);return out.toString();}
 public void close(){for(OrtSession x:List.of(accent,homograph,yoModel,usage))try{x.close();}catch(OrtException ignored){}}
}
