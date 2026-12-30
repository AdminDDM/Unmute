package io.github.adminddm.unmute;
import java.util.*;
import java.util.function.Supplier;

/** One consumer of the speech queue at a time; a changed transport cancels pending speech. */
final class TransportManager {
 enum Backend { NONE,SIMPLE,PLASMO }
 record Target(String name,String translation,boolean enabled){}
 private static final SpeechController.Route OFFLINE=new SpeechController.Route(){public boolean connected(){return false;}public boolean muted(){return true;}public boolean disabled(){return false;}};
 private final boolean simpleInstalled,plasmoInstalled;
 private SpeechController.Route simple=OFFLINE,plasmo=OFFLINE,activeRoute=OFFLINE;
 private volatile Backend active=Backend.NONE;
 private SpeechController attached;
 private Supplier<List<Target>> targets=List::of;
 TransportManager(boolean simple,boolean plasmo){simpleInstalled=simple;plasmoInstalled=plasmo;}
 boolean simpleInstalled(){return simpleInstalled;}boolean plasmoInstalled(){return plasmoInstalled;}
 static Backend choose(VoiceTransport choice,boolean simple,boolean plasmo,boolean simpleConnected,boolean plasmoConnected){
  if(!simple&&!plasmo)return Backend.NONE;
  if(!simple)return Backend.PLASMO;
  if(!plasmo)return Backend.SIMPLE;
  if(choice==VoiceTransport.SIMPLE)return Backend.SIMPLE;
  if(choice==VoiceTransport.PLASMO)return Backend.PLASMO;
  return !simpleConnected&&plasmoConnected?Backend.PLASMO:Backend.SIMPLE;
 }
 synchronized void register(Backend type,SpeechController.Route route){
  if(type==Backend.SIMPLE)simple=Objects.requireNonNull(route);else if(type==Backend.PLASMO)plasmo=Objects.requireNonNull(route);
 }
 synchronized void targetProvider(Supplier<List<Target>> source){targets=source;}
 synchronized List<Target> targets(){try{return List.copyOf(targets.get());}catch(RuntimeException|LinkageError unavailable){return List.of();}}
 synchronized void refresh(SpeechController controller,VoiceTransport choice){
  if(controller==null)return;
  Backend next=choose(choice,simpleInstalled,plasmoInstalled,connected(simple),connected(plasmo));
  SpeechController.Route route=switch(next){case SIMPLE->simple;case PLASMO->plasmo;default->OFFLINE;};
  if(next!=active||route!=activeRoute||controller!=attached){
   active=next;activeRoute=route;attached=controller;controller.setRoute(route);
  }
 }
 private static boolean connected(SpeechController.Route r){try{return r.connected();}catch(RuntimeException|LinkageError e){return false;}}
 Backend active(){return active;}
 boolean active(Backend b){return active==b;}
}
