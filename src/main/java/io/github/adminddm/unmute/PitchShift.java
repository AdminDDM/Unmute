package io.github.adminddm.unmute;

/** Offline speech pitch shifting; resampling plus waveform-similarity overlap/add.
 * Operates on unpadded 22.05 kHz synthesis, preserving sample count and user-selected speed.
 */
final class PitchShift {
 private static final int PHASES=256,RADIUS=12,TAPS=24;
 static float[] shift(float[] input,float semitones){
  if(input.length<64||Math.abs(semitones)<.001f)return input;
  double factor=Math.pow(2,Math.clamp(semitones,-6,6)/12.0);
  float[] pitched=resample(input,factor);
  return stretch(pitched,input.length,factor);
 }
 private static float[] resample(float[] a,double factor){
  int size=Math.max(1,(int)Math.ceil(a.length/factor));
  float[] b=new float[size];double cutoff=Math.min(1,1/factor);
  double[][] filter=new double[PHASES][TAPS];
  for(int p=0;p<PHASES;p++){
   double sum=0;
   for(int k=0;k<TAPS;k++){
    double d=p/(double)PHASES-(k-RADIUS+1),x=Math.PI*d*cutoff;
    if(Math.abs(d)>=RADIUS)continue;
    double w=(Math.abs(x)<1e-8?cutoff:cutoff*Math.sin(x)/x)*(.5+.5*Math.cos(Math.PI*d/RADIUS));
    filter[p][k]=w;sum+=w;
   }
   for(int k=0;k<TAPS;k++)filter[p][k]/=sum;
  }
  for(int i=0;i<size;i++){
   double pos=i*factor;int at=(int)pos,p=Math.min(PHASES-1,(int)((pos-at)*PHASES));
   double sum=0;for(int k=0;k<TAPS;k++){int j=at+k-RADIUS+1;if(j>=0&&j<a.length&&Float.isFinite(a[j]))sum+=a[j]*filter[p][k];}
   b[i]=(float)sum;
  }
  return b;
 }
 private static float[] stretch(float[] a,int target,double factor){
  float[] out=new float[target];
  int window=Math.min(882,Math.min(a.length,target));
  if(window<32){System.arraycopy(a,0,out,0,Math.min(a.length,target));return out;}
  if(window%2==1)window--;int hop=window/2,search=Math.min(200,hop/2);
  System.arraycopy(a,0,out,0,window);
  int maxStart=Math.max(0,a.length-window),prior=0;
  // Choose each analysis position near its ideal time, not relative to the previous
  // match, so small alignment errors never accumulate into repeated/skipped words.
  for(int pos=hop;pos<target;pos+=hop){
   int expected=Math.clamp((int)Math.round(pos/factor),0,maxStart);
   int end=Math.min(target,pos+window),overlap=Math.min(hop,end-pos);
   int best=expected;
   if(pos+window>=target)best=maxStart;
   else{
    int low=Math.max(0,expected-search),high=Math.min(maxStart,expected+search);
    low=Math.max(low,Math.min(prior,maxStart));double max=-Double.MAX_VALUE;
    for(int cand=low;cand<=high;cand+=2){
     double xy=0,xx=1e-9,yy=1e-9;
     for(int i=0;i<overlap;i+=2){double x=out[pos+i],y=a[cand+i];xy+=x*y;xx+=x*x;yy+=y*y;}
     double score=xy/Math.sqrt(xx*yy)-.02*Math.abs(cand-expected)/Math.max(1,search);
     if(score>max){max=score;best=cand;}
    }
   }
   prior=best;
   for(int i=0;i<end-pos;i++){
    float value=a[Math.min(a.length-1,best+i)];
    if(i<overlap){
     double w=.5-.5*Math.cos(Math.PI*(i+1)/(overlap+1.0));out[pos+i]=(float)(out[pos+i]*(1-w)+value*w);
    }else out[pos+i]=value;
   }
   if(end==target)break;
  }
  return out;
 }
}
