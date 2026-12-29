package io.github.adminddm.unmute;

/** 22.05 kHz model audio -> SVC 48 kHz mono PCM, with utterance-boundary silence. */
final class AudioPcm {
 static final int LEAD=14400,TAIL=12000; // 300 ms startup + 250 ms draining at 48 kHz
 private static final int RADIUS=12,PHASES=320,TAPS=24;
 private static final double[][] FILTER=kernel();
 private static double[][] kernel(){
  double[][] result=new double[PHASES][TAPS];
  for(int phase=0;phase<PHASES;phase++){
   double sum=0;
   for(int tap=0;tap<TAPS;tap++){
    double d=phase/(double)PHASES-(tap-RADIUS+1),ad=Math.abs(d);
    if(ad>=RADIUS)continue;
    double sinc=ad<1e-9?1:Math.sin(Math.PI*d)/(Math.PI*d);
    double w=sinc*(.5+.5*Math.cos(Math.PI*d/RADIUS));result[phase][tap]=w;sum+=w;
   }
   for(int tap=0;tap<TAPS;tap++)result[phase][tap]/=sum;
  }
  return result;
 }
 static short[] resample(float[] a,float volume){
  if(a.length==0)return new short[0];
  float peak=0;for(float x:a)if(Float.isFinite(x))peak=Math.max(peak,Math.abs(x));
  if(peak<1e-5f)return new short[0];
  int n=(int)Math.round(a.length*48000.0/22050);
  short[] b=new short[LEAD+n+TAIL];
  // Bound normalization to avoid turning the low-amplitude synthesis floor into audible noise.
  double gain=Math.min(3.0,.90/peak)*volume*32767;
  // Windowed-sinc interpolation retains consonant detail better than linear interpolation.
  // Rational 22.05 kHz -> 48 kHz, 320 phases, 24 taps; endpoints are zero extended.
  for(int i=0;i<n;i++){
   long numerator=i*147L;
   int center=(int)(numerator/PHASES),phase=(int)(numerator%PHASES);
   double sum=0;
   double[] weights=FILTER[phase];
   for(int tap=0;tap<TAPS;tap++){
    int k=center-RADIUS+1+tap;
    if(k>=0&&k<a.length&&Float.isFinite(a[k]))sum+=a[k]*weights[tap];
   }
   // Raised-cosine fades reach genuine zero without a step at the PCM edges.
   // The engine retains the final punctuation/blank, so the fade primarily
   // touches the natural decay rather than the last voiced consonant.
   double edge=Math.min(1,Math.min(i/(double)Math.max(1,Math.min(576,n/5)),(n-1-i)/(double)Math.max(1,Math.min(1440,n/5))));
   double fade=.5-.5*Math.cos(Math.PI*edge);
   long sample=Math.round(sum*gain*fade);
   b[LEAD+i]=(short)Math.clamp(sample,-32768,32767);
  }
  return b;
 }
}
