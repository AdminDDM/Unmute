package io.github.adminddm.unmute;
import de.maxhenkel.voicechat.voice.client.microphone.Microphone;
public final class SilentMic implements Microphone {
  private boolean open, started; private long next;
  public void open(){open=true;}public void start(){started=true;next=System.nanoTime();}public void stop(){started=false;}public void close(){started=false;open=false;}public boolean isOpen(){return open;}public boolean isStarted(){return started;}
  public int available(){return started&&System.nanoTime()>=next?960:0;}
  public short[] read(){next=Math.max(next+20_000_000L,System.nanoTime());return new short[960];}
 }
