package io.github.adminddm.unmute;

import java.util.*;
import java.util.regex.*;

/** Keeps punctuation for prosody but never sends unsupported characters to VITS. */
final class TextPreparation {
    static final String SYMBOLS="_ !',-.:;<>?@+abcdefghijklmnopqrstuvwxyzабвгдежзийклмнопрстуфхцчшщъыьэюяё";
    private static final String[] SMALL={"ноль","один","два","три","четыре","пять","шесть","семь","восемь","девять","десять","одиннадцать","двенадцать","тринадцать","четырнадцать","пятнадцать","шестнадцать","семнадцать","восемнадцать","девятнадцать"};
    private static final String[] TENS={"","","двадцать","тридцать","сорок","пятьдесят","шестьдесят","семьдесят","восемьдесят","девяносто"};
    private static final String[] HUNDREDS={"","сто","двести","триста","четыреста","пятьсот","шестьсот","семьсот","восемьсот","девятьсот"};
    private static final Pattern NUM=Pattern.compile("\\d+");
    static String prepare(String raw,boolean normalize){
        String s=raw.toLowerCase(Locale.ROOT).replace('—','-').replace('–','-').replace('…','.').replace('’','\'');
        if(normalize) s=NUM.matcher(s).replaceAll(m->Matcher.quoteReplacement(number(m.group())));
        else s=NUM.matcher(s).replaceAll(m->Matcher.quoteReplacement(digits(m.group())));
        StringBuilder b=new StringBuilder();
        for(int i=0;i<s.length();i++){char c=s.charAt(i); if(Character.isWhitespace(c))b.append(' '); else if(SYMBOLS.indexOf(c)>=0 && c!='_' && c!='<' && c!='>' && c!='@')b.append(c); else b.append(' ');}
        s=b.toString().replaceAll("\\s+"," ").strip();
        if(!s.codePoints().anyMatch(Character::isLetter))return "";
        // Finish incomplete sentences for the synthesizer only, not the chat message.
        // Preserve existing sentence endings, including ellipses and questions.
        s=s.replaceAll("[,;: +\\-']+$","").strip();
        return s.matches(".*[.!?]$")?s:s+".";
    }
    /** A standalone monosyllable is stressed even when a context classifier treats it as a particle. */
    static String stressStandalone(String text){
        if(!text.matches("[а-яё]+[.!?]*")||text.contains("+"))return text;
        int vowel=-1;
        for(int i=0;i<text.length();i++)if("аеёиоуыэюя".indexOf(text.charAt(i))>=0){
            if(vowel>=0)return text;vowel=i;
        }
        return vowel<0?text:text.substring(0,vowel)+"+"+text.substring(vowel);
    }
    static String digits(String n){StringJoiner a=new StringJoiner(" "); for(char c:n.toCharArray()) if(c>='0'&&c<='9')a.add(SMALL[c-'0']);return a.toString();}
    static String number(String str){try {if(str.length()>12||str.startsWith("0")&&str.length()>1)return digits(str); long n=Long.parseLong(str);if(n==0)return SMALL[0]; String[][] names={{"","",""},{"тысяча","тысячи","тысяч"},{"миллион","миллиона","миллионов"},{"миллиард","миллиарда","миллиардов"}}; LinkedList<String> chunks=new LinkedList<>();int i=0;while(n>0){int part=(int)(n%1000);if(part!=0){String val=triplet(part,i==1);if(i>0)val+=" "+names[i][form(part)];chunks.addFirst(val);}n/=1000;i++;}return String.join(" ",chunks);}catch(Exception e){return digits(str);}}
    static int form(int n){return n%100>=11&&n%100<=14?2:n%10==1?0:n%10>=2&&n%10<=4?1:2;}
    static String triplet(int n,boolean feminine){StringJoiner s=new StringJoiner(" ");if(n>=100){s.add(HUNDREDS[n/100]);n%=100;}if(n>=20){s.add(TENS[n/10]);n%=10;}if(n>0)s.add(feminine&&n==1?"одна":feminine&&n==2?"две":SMALL[n]);return s.toString();}
    static long[][] tokenize(String text){List<Long> ids=new ArrayList<>();ids.add(0L);for(char c:text.toCharArray()){int i=SYMBOLS.indexOf(c);if(i>0){ids.add((long)i);ids.add(0L);}}// Pad even a one-letter utterance above the relative-attention window.
        while(ids.size()<17)ids.add(0L);return new long[][]{ids.stream().mapToLong(Long::longValue).toArray()};}
    static int actualLength(String text){return 1+2*(int)text.chars().filter(c->SYMBOLS.indexOf(c)>0).count();}
}
