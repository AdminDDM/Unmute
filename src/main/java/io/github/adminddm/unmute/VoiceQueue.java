package io.github.adminddm.unmute;

import java.util.ArrayDeque;
import java.util.Arrays;

/** A bounded FIFO, plus a generation epoch to invalidate in-flight synthesis. */
final class VoiceQueue {
    record Packet(short[] frame,short[] startPcm){}
    record Job(String text,Settings.Voice voice,VoiceModel model,long epoch,boolean preview){}
    private final ArrayDeque<Job> pending=new ArrayDeque<>();
    private long epoch;
    private short[] pcm; private int offset;
    synchronized void add(String text, Settings.Voice voice,int limit,boolean preview){add(text,voice,VoiceModel.DIALOGS,limit,preview);}
    synchronized void add(String text, Settings.Voice voice,VoiceModel model,int limit,boolean preview){while(pending.size()>=limit)pending.removeFirst();pending.addLast(new Job(text,voice,model,epoch,preview));}
    synchronized Job next(){return pending.pollFirst();}
    synchronized boolean valid(Job j){return j.epoch()==epoch;}
    synchronized void clear(){epoch++;pending.clear();pcm=null;offset=0;}
    synchronized boolean play(Job j,short[] data){if(!valid(j))return false;pcm=data;offset=0;return true;}
    synchronized Packet packet(){if(pcm==null)return null;short[] complete=offset==0?pcm:null;short[] a=new short[960];int n=Math.min(960,pcm.length-offset);System.arraycopy(pcm,offset,a,0,n);offset+=n;if(offset>=pcm.length){pcm=null;offset=0;}return new Packet(a,complete);}
    synchronized short[] frame(){Packet p=packet();return p==null?null:p.frame();}
    synchronized void finish(Job j){if(valid(j)){pcm=null;offset=0;}}
    synchronized boolean playing(){return pcm!=null;}
    synchronized boolean hasPending(){return !pending.isEmpty();}
}
