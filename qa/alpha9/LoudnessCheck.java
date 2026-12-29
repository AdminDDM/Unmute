package io.github.adminddm.unmute;
import java.util.*;
public final class LoudnessCheck {
 static void req(boolean b,String s){if(!b)throw new AssertionError(s);}
 static double db(double rms){return 20*Math.log10(Math.max(1e-10,rms));}
 static double active(short[] pcm){
  int w=960;double max=0;List<double[]> e=new ArrayList<>();
  for(int j=AudioPcm.LEAD;j<pcm.length-AudioPcm.TAIL;j+=w){int n=Math.min(w,pcm.length-AudioPcm.TAIL-j);double sum=0;for(int k=0;k<n;k++){double x=pcm[j+k]/32768.;sum+=x*x;}e.add(new double[]{sum/n,n});max=Math.max(max,Math.sqrt(sum/n));}
  double gate=max*.12,total=0,n=0;for(double[] x:e)if(x[0]>=gate*gate){total+=x[0]*x[1];n+=x[1];}return Math.sqrt(total/n);
 }
 static float[] voice(int len,double amplitude,boolean pauses){float[] a=new float[len];for(int i=0;i<len;i++){if(pauses&&(i/8820)%3==1)continue;a[i]=(float)(amplitude*Math.sin(2*Math.PI*180*i/22050.)*(.75+.25*Math.sin(2*Math.PI*4*i/22050.)));}return a;}
 public static void main(String[] args){
  float[] shortVoice=voice(4410,.79,false),longVoice=voice(88200,.24,true);longVoice[9000]=.95f;
  short[] oldA=AudioPcm.resample(shortVoice,.6f),oldB=AudioPcm.resample(longVoice,.6f),a=AudioPcm.resampleLeveled(shortVoice,.6f),b=AudioPcm.resampleLeveled(longVoice,.6f);
  double oldSpread=Math.abs(db(active(oldA))-db(active(oldB))),spread=Math.abs(db(active(a))-db(active(b)));
  req(spread<1.5&&spread<oldSpread,"level spread "+spread+" vs "+oldSpread);short[] half=AudioPcm.resampleLeveled(longVoice,.3f);req(Math.abs(db(active(b))-db(active(half))-6.02)<.05,"volume slider changed");
  for(short[] x:List.of(a,b)){for(int i=0;i<AudioPcm.LEAD;i++)req(x[i]==0,"leading silence");for(int i=x.length-AudioPcm.TAIL;i<x.length;i++)req(x[i]==0,"trailing silence");for(short v:x)req(Math.abs((int)v)<32767,"clipping");}
  req(AudioPcm.resampleLeveled(new float[2000],1f).length==0,"silent input turned into speech");
  System.out.printf(Locale.ROOT,"PASS synthetic loudness spread %.2f -> %.2f dB; volume slider -6 dB, guards, no clipping%n",oldSpread,spread);
 }
}
