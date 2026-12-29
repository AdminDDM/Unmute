package io.github.adminddm.unmute;
public final class PitchCheck {
 public static void main(String[] args){
  int n=22050;float[] x=new float[n];
  for(int i=0;i<n;i++)x[i]=(float)(.4*Math.sin(2*Math.PI*180*i/22050));
  if(PitchShift.shift(x,0)!=x)throw new AssertionError("neutral not bit-exact");
  for(float pitch:new float[]{-6,-3,3,6}){
   float[] y=PitchShift.shift(x,pitch);
   if(y.length!=x.length)throw new AssertionError("Duration changed");
   double expected=180*Math.pow(2,pitch/12.0),max=-1;int best=0;
   for(int lag=(int)(22050/expected*.8);lag<22050/expected*1.2;lag++){
    double sum=0,xx=0,yy=0;for(int i=2205;i<19845-lag;i++){sum+=y[i]*y[i+lag];xx+=y[i]*y[i];yy+=y[i+lag]*y[i+lag];}
    double score=sum/Math.sqrt(xx*yy);if(score>max){max=score;best=lag;}
   }
   double hz=22050.0/best;
   if(Math.abs(hz/expected-1)>.035)throw new AssertionError("Pitch mismatch: "+pitch+" "+hz+" expected "+expected);
   System.out.printf(java.util.Locale.ROOT,"pitch %+.1f st expected %.2f actual %.2f Hz, samples %d, correlation %.3f%n",pitch,expected,hz,y.length,max);
  }
  System.out.println("PASS: semitone shift, neutral identity and invariant duration");
 }
}
