package io.github.adminddm.unmute;
final class AudioPcm {
 static short[] resample(float[] a,float volume){if(a.length==0)return new short[0];float peak=1e-8f;for(float x:a)if(Float.isFinite(x))peak=Math.max(peak,Math.abs(x));int n=(int)Math.round(a.length*48000.0/22050);short[] b=new short[n];float gain=.95f*volume*32767/peak;for(int i=0;i<n;i++){double pos=i*22050.0/48000;int j=Math.min(a.length-1,(int)pos);float x=Float.isFinite(a[j])?a[j]:0,y=Float.isFinite(a[Math.min(j+1,a.length-1)])?a[Math.min(j+1,a.length-1)]:0;b[i]=(short)Math.clamp(Math.round((x+(y-x)*(pos-j))*gain),-32768,32767);}return b;}
}
