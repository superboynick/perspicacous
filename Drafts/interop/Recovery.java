package bell;
import static bell.Interop.*;
import static bell.Workshop.*;
import static bell.WorkshopRace.Mode.*;
import static bell.Cutline.Page.*;
import bell.game.Run;
import bell.workshop.DraftStore;
import com.badlogic.gdx.Input;
import java.nio.file.*;
import java.nio.channels.*;
import java.util.*;
public class Recovery{
    static void finish(App a,boolean fast){
        a.game=a.race.start(a.slot,CHASE);
        if(!fast){
            edge.add(Input.Keys.E);a.race.drive(.1,a.options);edge.clear();
        }
        down.addAll(Set.of(Input.Keys.SHIFT_LEFT,Input.Keys.F));edge.addAll(down);
        for(int i=0;i<24&&!a.game.ended();i++){
            a.race.drive(1./60,a.options);a.game.events.clear();edge.clear();
        }
        down.clear();edge.clear();ok(a.game.state()==Run.State.CLEARED,"missing finish");a.race.complete(a.slot);
        ok(a.game.bell.ticks==(fast?26:38),"ticks "+a.game.bell.ticks);
    }
    static void scores(boolean fast)throws Exception{
        Path profile=dir.resolve("race-"+fast);
        try(App a=new App(profile)){
            a.accept(runs.get("01-Keyhole"));
            var id=WorkshopMaps.Slot.class.getDeclaredField("id");id.setAccessible(true);
            Path lockFile=Files.createDirectories(profile.resolve("records").resolve((String)id.get(a.slot))).resolve("records.lock");
            try(FileChannel channel=FileChannel.open(lockFile,StandardOpenOption.WRITE,StandardOpenOption.CREATE);
                FileLock lock=channel.lock()){
                finish(a,fast);ok(!a.race.persisted&&a.race.record,"first not held");
            }
            try(App b=new App(profile)){
                b.ready();finish(b,!fast);ok(b.race.persisted&&b.race.record,"second not saved");
            }
            ok(a.closeWindow(),"close denied");
            var fresh=new WorkshopMaps(profile);
            ok(Math.abs(fresh.slot().best().time()-26./120)<.000001,"wrong winning time");
            System.out.printf("PB recovery local %d, other %d, persisted=%d ticks%n",fast?26:38,fast?38:26,(int)Math.round(fresh.slot().best().time()*120));
        }
    }
    static void layouts(int action,boolean blocked)throws Exception{
        Path profile=Files.createDirectories(dir.resolve("action-"+action+"-"+blocked));
        Path invalid=Files.writeString(profile.resolve("slot-1.txt"),"bad");
        Path exports=profile.resolve("exports");
        if(blocked)Files.writeString(exports,"unavailable");
        try(App a=new App(profile)){
            manual(a);a.ready();
            String raw=a.slot.source();ok(a.slot.atRisk(),"not at risk");
            if(action==1001){a.drop(maps.get("03-Skyline"));a.command(YES);}
            else if(action==1002){a.command(GALLERY);edge.add(Input.Keys.NUM_3);method("galleryKeys").invoke(a);edge.clear();a.command(YES);}
            else a.command(action);
            a.ready();ok(Files.readString(invalid).equals("bad"),"damaged original overwritten");
            if(blocked){
                ok(a.slot.source().equals(raw)&&a.page==HOME&&a.slot.atRisk(),"lost original on backup error");
            }else{
                ok(!a.slot.source().equals(raw),"layout not replaced");
                try(var files=Files.walk(profile)){
                    long copies=files.filter(Files::isRegularFile).filter(p->p.toString().endsWith(".txt")).filter(p->{
                        try{return DraftStore.read(p).equals(raw);}catch(Exception ignored){return false;}
                    }).count();
                    ok(copies==1,"wrong backup count "+copies);
                }
            }
        }
    }
    static void retryBlocked()throws Exception{
        Path profile=Files.createDirectories(dir.resolve("unsaved edit"));
        Path blocked=Files.writeString(profile.resolve("records"),"blocked");
        try(App a=new App(profile)){
            a.accept(runs.get("01-Keyhole"));
            finish(a,true);ok(!a.race.persisted,"no write failure");
            a.command(RANDOM);a.ready();Files.delete(blocked);
            a.command(UNDO);a.ready();
            boolean old=a.slot.best()!=null;
            boolean allowed=a.closeWindow();var fresh=new WorkshopMaps(profile);
            System.out.printf("PB remains unavailable until after changing layout, undo memory=%s close=%s disk=%s%n",old,allowed,fresh.slot().best()!=null);
            ok(old&&allowed&&fresh.slot().best()!=null,"undo did not restore pending PB");
            ok(!a.maps.unsavedScores(),"undo retry still marked");
        }
    }
    static void switchedHistory()throws Exception{
        Path profile=Files.createDirectories(dir.resolve("restore while elsewhere"));
        Path blocked=Files.writeString(profile.resolve("records"),"blocked");
        try(App a=new App(profile)){
            a.accept(runs.get("01-OneShot"));
            finish(a,true);
            String first=a.slot.source();
            ok(a.maps.unsavedScores()&&!a.race.persisted,"initial PB should be in memory");
            a.command(RANDOM);a.ready();ok(a.slot.best()==null,"wrong PB after random");
            String second=a.slot.source();
            a.command(UNDO);a.ready();
            ok(a.slot.source().equals(first)&&a.slot.best()!=null&&!a.slot.scoreSaved(),"memory PB lost on undo");
            a.command(REDO);a.ready();
            ok(a.slot.source().equals(second)&&a.slot.best()==null,"PB bled through redo");
            a.command(SLOT+3);a.ready();
            ok(!a.closeWindow()&&a.page==QUIT&&a.maps.unsavedScores()&&a.maps.riskMask()==1,"failed score did not guard close");
            ok(!a.closeWindow(),"repeat request bypassed close");
            a.command(Workshop.BACK);a.command(SLOT+3);a.ready();
            Files.delete(blocked);
            ok(a.closeWindow()&&!a.maps.unsavedScores(),"close did not retry");
            try(App b=new App(profile)){
                b.ready();
                ok(b.slot.source().equals(second)&&b.slot.best()==null,"wrote previous time to current course");
                b.accept(runs.get("01-OneShot"));
                ok(b.slot.best()!=null&&b.slot.best().time()==26./120,"no time on original course");
            }
            System.out.println("Cross-layout pending PB: retained in RAM, double-close guarded, reinstated only on original layout.");
        }
    }
    public static void main(String[] args)throws Exception{
        dir=Files.createTempDirectory(Path.of(System.getProperty("java.io.tmpdir")),"recovery-");
        bindMock();fixtures();
        for(int action:List.of(RANDOM,ORIGINAL,RESTORE,1001,1002))for(boolean blocked:List.of(false,true))layouts(action,blocked);
        scores(true);scores(false);retryBlocked();switchedHistory();
        System.out.printf("JDK %s %d recovery checks%n",System.getProperty("java.version"),count);
    }
}
