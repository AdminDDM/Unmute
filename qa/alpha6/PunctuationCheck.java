package io.github.adminddm.unmute;
public final class PunctuationCheck {
 public static void main(String[] args) {
  String[][] cases={{"бо","бо."},{"ну бо","ну бо."},{"бо ми мя му","бо ми мя му."},{"оля","оля."},{"дурак","дурак."},{"бубух","бубух."},{"Привет","привет."},{"привет.","привет."},{"как дела?","как дела?"},{"да!","да!"},{"ну...","ну..."},{"да?!","да?!"},{"   да   ","да."},{"да 💚","да."},{"да! 💚","да!"},{"да,","да."},{"да:","да."},{"да;","да."},{"да -","да."},{"123","сто двадцать три."},{"1 2","один два."},{"!!! :) 💚",""},{"",""},{"привет, как дела","привет, как дела."},{"да…","да."}};
  for(String[] c:cases){String actual=TextPreparation.prepare(c[0],true);if(!actual.equals(c[1]))throw new AssertionError(c[0]+" -> "+actual+" != "+c[1]);}
  if(!TextPreparation.prepare("42",false).equals("четыре два."))throw new AssertionError("digit mode");
  if(AudioPcm.LEAD!=9600||AudioPcm.TAIL!=12000)throw new AssertionError("padding");
  short[] a=AudioPcm.resample(new float[22050],1);if(a.length!=0)throw new AssertionError("silent");
  float[] wave=new float[22050];for(int i=0;i<wave.length;i++)wave[i]=(float)Math.sin(i*.08);
  a=AudioPcm.resample(wave,1);
  if(a.length!=69600)throw new AssertionError("duration "+a.length);
  for(int i=0;i<9600;i++)if(a[i]!=0)throw new AssertionError("lead");
  for(int i=a.length-12000;i<a.length;i++)if(a[i]!=0)throw new AssertionError("tail");
  if(a[9600]!=0||a[a.length-12001]!=0)throw new AssertionError("fade");
  System.out.println("PASS: 26 text cases; exact 200 ms lead + 250 ms tail and unchanged fade.");
 }
}
