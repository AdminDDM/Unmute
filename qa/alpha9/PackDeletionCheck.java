package io.github.adminddm.unmute;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.IOException;

public final class PackDeletionCheck {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static Path file(Path p)throws IOException{Files.createDirectories(p.getParent());Files.writeString(p,"test");return p;}
    static void fixture(ModelPack p)throws IOException{
        Path d=p.directory();file(d.resolve(".installed"));file(d.resolve("sample.onnx"));
        file(d.resolveSibling(d.getFileName()+".zip"));file(d.resolveSibling(d.getFileName()+".zip.part"));
        file(d.resolveSibling(d.getFileName()+".installing-test").resolve("temp.onnx"));
    }
    public static void main(String[] args)throws Exception{
        Path root=Files.createTempDirectory("unmute-delete-");
        VoicePacks packs=new VoicePacks(root);ModelPack vosk=packs.get(VoiceModel.VOSK),dialogs=packs.get(VoiceModel.DIALOGS),mat=packs.get(VoiceModel.MAT);
        fixture(vosk);fixture(dialogs);fixture(mat);Path shared=file(vosk.runtime());Path part=file(shared.resolveSibling(shared.getFileName()+".part"));Path unrelated=file(root.resolve("keep.txt"));
        Path otherMat=root.resolve("mat-tts-v3-v1-"+(VoiceModel.MAT.platform().equals("linux-x64")?"windows-x64":"linux-x64"));file(otherMat.resolve("worker.py"));
        check(vosk.hasData()&&dialogs.hasData()&&mat.hasData(),"installed/partial data discovery");
        Settings s=new Settings();s.selectModel(VoiceModel.VOSK);check(s.speed==1.15f&&s.pitch==.5f&&s.volume==.60f&&s.variation==.20f,"Vosk defaults");check(!s.monitor&&s.queueLimit==3&&s.autoStress&&s.normalize,"global defaults unchanged");
        s.pitch=1.5f;s.speed=1.3f;s.selectModel(VoiceModel.MAT);s.selectModel(VoiceModel.VOSK);check(s.pitch==1.5f&&s.speed==1.3f,"custom settings preserved");
        AtomicBoolean closed=new AtomicBoolean(); SpeechController controller=new SpeechController(packs,()->s);
        try{
            var ef=SpeechController.class.getDeclaredField("engine");ef.setAccessible(true);
            ef.set(controller,new SpeechEngine(){public short[] synthesize(String raw,Settings.Voice v){return new short[0];}public void close(){check(Files.exists(vosk.directory().resolve("sample.onnx")),"deleted before engine release");closed.set(true);}});
            var af=SpeechController.class.getDeclaredField("activeEngine");af.setAccessible(true);af.set(controller,VoiceModel.VOSK);
            check(controller.removePack(VoiceModel.VOSK).get(10,TimeUnit.SECONDS),"remove active");check(closed.get()&&!vosk.hasData()&&!vosk.removing(),"active engine released and all files deleted");
            check(dialogs.hasData()&&mat.hasData()&&Files.exists(shared)&&Files.exists(part)&&Files.exists(unrelated),"other model and shared runtime retained");
            check(controller.removePack(VoiceModel.MAT).get(10,TimeUnit.SECONDS)&&!mat.hasData()&&!Files.exists(otherMat),"both Mat platform directories cleaned");
            check(Files.exists(shared)&&dialogs.hasData(),"Mat removal does not remove shared runtime");
            check(controller.removePack(VoiceModel.DIALOGS).get(10,TimeUnit.SECONDS)&&!dialogs.hasData()&&!Files.exists(shared)&&!Files.exists(part)&&!Files.exists(shared.getParent()),"last ONNX pack removes shared runtime");
            check(Files.exists(unrelated),"unrelated files preserved");
            file(vosk.directory().resolveSibling(vosk.directory().getFileName()+".zip.part"));check(vosk.hasData(),"partial-only pack visible");check(controller.removePack(VoiceModel.VOSK).get(10,TimeUnit.SECONDS)&&!vosk.hasData(),"partial-only delete");
            // Symlinks must be removed without deleting their external targets, where supported.
            Path external=file(root.resolve("external/keep.txt"));try{Files.createSymbolicLink(vosk.directory(),external.getParent());check(controller.removePack(VoiceModel.VOSK).get(10,TimeUnit.SECONDS)&&Files.exists(external)&&!vosk.hasData(),"symlink traversal");}catch(UnsupportedOperationException|FileSystemException ignored){}
            check(s.pitch==1.5f&&s.speed==1.3f,"preferences persist after delete");
            System.out.println("PASS defaults, custom profiles, active engine released before delete, archive and partial cleanup, isolated model folders, shared runtime lifetime, Mat platform cleanup, symlink safety, unrelated data preserved");
        }finally{controller.close();try(var stream=Files.walk(root)){for(Path p:stream.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
    }
}
