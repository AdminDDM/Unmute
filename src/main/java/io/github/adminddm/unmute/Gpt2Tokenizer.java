package io.github.adminddm.unmute;
import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.*;
import java.util.regex.*;

/** The pinned Chatterbox tokenizer is a byte-level GPT-2 BPE with two EOS suffixes. */
final class Gpt2Tokenizer {
 private static final Pattern WORDS=Pattern.compile("'s|'t|'re|'ve|'m|'ll|'d| ?\\p{L}+| ?\\p{N}+| ?[^\\s\\p{L}\\p{N}]+|\\s+(?!\\S)|\\s+",Pattern.UNICODE_CHARACTER_CLASS);
 private final Map<String,Integer> vocab=new HashMap<>();
 private final Map<String,Integer> merges=new HashMap<>();
 private static final char[] BYTE=new char[256];
 static {int extra=256;for(int i=0;i<256;i++)BYTE[i]=(char)((i>=33&&i<=126||i>=161&&i<=172||i>=174&&i<=255)?i:extra++);}
 Gpt2Tokenizer(Path p)throws IOException{
  JsonObject model=JsonParser.parseString(Files.readString(p)).getAsJsonObject().getAsJsonObject("model");
  for(var e:model.getAsJsonObject("vocab").entrySet())vocab.put(e.getKey(),e.getValue().getAsInt());
  int index=0;for(JsonElement pair:model.getAsJsonArray("merges")){JsonArray a=pair.getAsJsonArray();merges.put(a.get(0).getAsString()+"\u0000"+a.get(1).getAsString(),index++);}
 }
 long[] encode(String text){
  List<Long> out=new ArrayList<>();Matcher m=WORDS.matcher(text);
  while(m.find()){
   List<String> tokens=new ArrayList<>();
   for(byte b:m.group().getBytes(StandardCharsets.UTF_8))tokens.add(String.valueOf(BYTE[b&255]));
   while(tokens.size()>1){
    int at=-1,best=Integer.MAX_VALUE;
    for(int i=0;i+1<tokens.size();i++){Integer rank=merges.get(tokens.get(i)+"\u0000"+tokens.get(i+1));if(rank!=null&&rank<best){best=rank;at=i;}}
    if(at<0)break;
    String a=tokens.get(at),b=tokens.get(at+1);List<String> merged=new ArrayList<>();
    for(int i=0;i<tokens.size();i++)if(i+1<tokens.size()&&tokens.get(i).equals(a)&&tokens.get(i+1).equals(b)){merged.add(a+b);i++;}else merged.add(tokens.get(i));
    tokens=merged;
   }
   for(String t:tokens){Integer id=vocab.get(t);if(id==null)throw new IllegalArgumentException("Invalid GPT2 token");out.add(id.longValue());}
  }
  out.add(50256L);out.add(50256L);return out.stream().mapToLong(Long::longValue).toArray();
 }
}
