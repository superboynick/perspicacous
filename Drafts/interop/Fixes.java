package bell;
import static bell.Interop.*;
import static bell.Workshop.*;
import static bell.WorkshopRace.Source.*;
import static bell.Cutline.Page.*;
import bell.workshop.*;
import java.nio.file.*;
import java.util.*;
import java.io.*;
public class Fixes {
    static void sameNonStarter()throws Exception{
        Path profile=dir.resolve("existing");
        try(App pre=new App(profile)){pre.command(RANDOM);pre.ready();}
        try(App a=new App(profile);App b=new App(profile)){
            a.accept(runs.get("01-Keyhole"));
            b.accept(runs.get("01-Keyhole"));
            boolean identical=b.slot.source().equals(b.maps.store.load(0));
            System.out.printf("same target, existing nonstarter: storage=%s identical=%s risk=%s canClose=%s%n",b.slot.storage(),identical,b.slot.atRisk(),b.closeWindow());
            ok(identical&&b.slot.storage()==WorkshopMaps.Storage.STORED&&!b.slot.atRisk()&&b.closeWindow(),"same nonstarter conflict");
        }
    }
    static void noBackupAvailable()throws Exception{
        Path profile=Files.createDirectories(dir.resolve("blocked backups"));
        Path dest=Files.writeString(profile.resolve("exports"),"blocked");
        Path invalid=Files.writeString(profile.resolve("slot-1.txt"),"bad");
        try(App a=new App(profile)){
            manual(a);a.ready();String old=a.slot.source();
            a.command(SLOT+5);a.ready();
            a.drop(runs.get("01-OneShot"));
            a.command(YES);a.ready();
            ok(a.slot.source().equals(old)&&a.slot.atRisk()&&a.race.get(GUEST)==null&&a.incoming==null,"backup failure replaced old");
            ok(!a.closeWindow(),"close accepted without backup");
            a.command(Workshop.BACK);
            Files.delete(dest);a.accept(runs.get("01-OneShot"));
            Path fresh=a.export(EXPORT);
            try(var listing=Files.list(profile.resolve("exports"))){
                List<Path> paths=listing.toList();
                ok(paths.size()==2,"expected old + new");
                for(Path p:paths){
                    String content=DraftStore.read(p);
                    ok(p.equals(fresh)?content.equals(a.slot.source()):content.equals(old),"wrong backup");
                    ok(p.getFileName().toString().startsWith(p.equals(fresh)?"CUTLINE-":"Backup-"),"ambiguous export names");
                    System.out.println((p.equals(fresh)?"current ":"backup  ")+p.getFileName());
                }
            }
            ok(a.closeWindow()&&Files.readString(invalid).equals("bad"),"backup or invalid original lost");
        }
    }
    static void names()throws Exception{
        Path profile=dir.resolve("same 26");
        try(App a=new App(profile)){
            a.accept(runs.get("01-OneShot"));a.twoShots();
            Path local=a.export(EXPORT_RUN);a.command(EDIT);a.command(INSPECT);
            Path rival=a.export(EXPORT_RUN);
            ok(local.getFileName().toString().contains("Local")&&rival.getFileName().toString().contains("Rival"),"origins not named");
            System.out.println("new labels "+local.getFileName()+" / "+rival.getFileName());
            ok(Files.mismatch(local,runs.get("01-Keyhole"))==-1&&Files.mismatch(rival,runs.get("01-OneShot"))==-1,"wrong transfer");
            a.command(SOURCE+AUTO.ordinal());ok(a.export(EXPORT_RUN).getFileName().toString().contains("Guide"),"guide name");
            a.command(SOURCE+EXPERT.ordinal());ok(a.export(EXPORT_RUN).getFileName().toString().contains("Expert"),"expert name");
        }
    }
    static void pbOnClose()throws Exception{
        Path profile=Files.createDirectories(dir.resolve("restore PB"));
        Path block=Files.writeString(profile.resolve("records"),"blocked");
        try(App a=new App(profile)){
            a.accept(runs.get("01-Keyhole"));a.twoShots();ok(!a.race.persisted,"expected storage failure");
            Files.delete(block);ok(a.closeWindow(),"unexpected close block");
            ok(new WorkshopMaps(profile).slot().best().time()==26./120,"no retry on close");
        }
    }
    public static void main(String[] args)throws Exception{
        dir=Files.createTempDirectory(Path.of(System.getProperty("java.io.tmpdir")),"fixed-").toAbsolutePath();
        bindMock();fixtures();sameNonStarter();noBackupAvailable();names();pbOnClose();
        System.out.printf("JDK %s, %d checks%n",System.getProperty("java.version"),count);
    }
}
