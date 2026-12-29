package io.github.adminddm.unmute;
import java.nio.file.*;import java.lang.reflect.*;public class Stress {
 public static void main(String[] args)throws Exception{try(var e=new DialogsEngine(Path.of(args[0]))){e.synthesize("привет",new Settings.Voice(2,0,1,.9f,.3f,true,true));var af=DialogsEngine.class.getDeclaredField("accent");af.setAccessible(true);var a=(RussianAccent)af.get(e);
 String[] x={"звонит","торты","каталог","договор","баловать","красивее","средства","свёкла","включит","облегчить","кухонный","жалюзи","диспансер","досуг","феномен","цемент","осведомиться","ложишься","ты звонишь","красивее будет","мы договорились","мне пора","дорога домой","на горе стоит замок","я закрыл замок","я купил муку","это была мука","дурак","бубух","оля","не могу","хорошо"};
 for(String s:x)System.out.println(s+" -> "+a.apply(s));
 }}
}
