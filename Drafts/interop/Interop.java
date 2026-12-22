package bell;
import bell.game.*;
import bell.workshop.*;
import java.io.*;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import static com.badlogic.gdx.Input.Keys.F;
import static com.badlogic.gdx.Input.Keys.SHIFT_LEFT;
import static bell.Workshop.*;
import static bell.Cutline.Page.*;
import static bell.WorkshopRace.Source.*;
import static bell.WorkshopRace.Mode.*;

public class Interop {
    static Path dir,resources=Path.of(System.getProperty("test.challenges","../../workshop/src/main/resources/challenges"));
    static final Map<String,Path> runs=new LinkedHashMap<>(),maps=new LinkedHashMap<>();
    static final Set<Integer> down=new HashSet<>(),edge=new HashSet<>();
    static final Method receive=method("receive"),checkImport=method("checkImport");
    static final Field loading=field("loading");
    static int count;
    static void ok(boolean condition,String message){count++;if(!condition) throw new AssertionError(message);}
    static Method method(String key){try{Method m=Workshop.class.getDeclaredMethod(key);m.setAccessible(true);return m;}catch(Exception e){throw new AssertionError(e);}}
    static Field field(String key){try{Field m=Workshop.class.getDeclaredField(key);m.setAccessible(true);return m;}catch(Exception e){throw new AssertionError(e);}}
    static void bindMock(){
        Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(p,m,v)->{
            if(m.getName().equals("isKeyPressed"))return down.contains(v[0]);
            if(m.getName().equals("isKeyJustPressed"))return edge.contains(v[0]);
            if(m.getReturnType()==boolean.class)return false;
            return 0;
        });
    }
    static class App extends Workshop implements AutoCloseable{
        App(Path root){
            super(root,new Options(),true,true);
            sound=new Soundtrack(options,false);
            board=new MapBoard(null);
            ui=new WorkshopUi(this,null,board);
            race.request(slot);
        }
        void ready()throws Exception{
            long start=System.nanoTime();
            while(race.planning()&&System.nanoTime()-start<3_000_000_000L){race.poll();Thread.yield();}
            ok(!race.planning(),"Planning blocked");
        }
        void drop(Path p)throws Exception{
            ok(page==HOME,"drop in wrong place "+page);
            filesDropped(new String[]{p.toString()});
            receive.invoke(this);
            Future<?> f=(Future<?>)loading.get(this);
            if(f!=null){
                try{f.get(3,TimeUnit.SECONDS);}catch(java.util.concurrent.ExecutionException ignored){}
                checkImport.invoke(this);
            }
        }
        void accept(Path p)throws Exception{
            drop(p);ok(page==COURSES,"no confirmation "+p+" "+notice);
            sameLayout();
            command(YES);
            ready();
            ok(page==HOME,"did not return to editor");
        }
        Path export(int command)throws Exception{
            Path output=maps.store.folder().resolve("exports");
            Set<Path> before=new HashSet<>();
            if(Files.isDirectory(output))try(var files=Files.list(output)){before.addAll(files.toList());}
            command(command);
            try(var files=Files.list(output)){
                List<Path> created=files.filter(x->!before.contains(x)).toList();
                ok(created.size()==1,"bad export "+created);
                return created.get(0);
            }
        }
        void watch(WorkshopRace.Mode kind){
            race.drillStart=Math.min(race.route.ticks()-1,race.route.ticks()/2);
            game=race.start(slot,kind);
            Commands input=new Commands();
            int limit=0;
            while(!game.ended()&&limit++<5000){
                if(kind==WorkshopRace.Mode.DEMO)race.drive(.06,options);
                else {race.route.apply(game.bell,input);game.step(input);}
                game.events.clear();
            }
            ok(game.state()==Run.State.CLEARED,"not cleared");
            race.complete(slot);
            ok(race.completed==null&&!race.record,"Accidental PB");
        }
        void twoShots(){
            game=race.start(slot,CHASE);down.addAll(Set.of(SHIFT_LEFT,F));edge.addAll(down);
            for(int i=0;i<25&&!game.ended();i++){
                race.drive(1./60,options);
                game.events.clear();edge.clear();
            }
            down.clear();edge.clear();
            ok(game.state()==Run.State.CLEARED&&game.bell.shots==2,"not a real two-shot attempt "+game.state()+" "+game.bell.ticks);
            race.complete(slot);
            page=RESULTS;
            ok(race.completed!=null,"no local replay");
        }
        public void close(){race.close();}
    }
    static void fixtures()throws Exception{
        Path inbox=Files.createDirectories(dir.resolve("Windows 分享 #1 (%20) Ω & test 🚩"));
        int n=0;
        try(var files=Files.list(resources)){
            for(Path src:files.sorted().toList()){
                String name=src.getFileName().toString();
                if(!name.endsWith(".maze")&&!name.endsWith(".mazerun"))continue;
                Path folder=Files.createDirectories(inbox.resolve("同名 移动 "+(n++)));
                String base=name.split("\\.")[0];
                if(name.endsWith(".maze")){
                    String original=DraftStore.read(src);
                    Path p=folder.resolve("班级作业.TXT");
                    Files.writeString(p,"\ufeff"+original.replace("\n","\r\n"));
                    ok(DraftStore.read(p).equals(original),"map text differs");
                    maps.put(base,p);
                }else{
                    Path p=folder.resolve("同名 (1).MaZeRuN");
                    Files.copy(src,p);
                    ok(Files.mismatch(p,src)==-1,"wrong copy");
                    runs.put(base,p);
                }
            }
        }
        ok(runs.size()==8&&maps.size()==3,"sample count");
    }
    static void workflows()throws Exception{
        Path profile=dir.resolve("教室 & student's [本机] "+("长".repeat(74))+"/路径"+("档".repeat(98)));
        Set<Path> output=new HashSet<>();
        try(App a=new App(profile)){
            for(var e:runs.entrySet()){
                Path p=e.getValue();
                MapReplay tape=MapReplay.load(p);
                a.command(SLOT+5);a.ready();
                String old=a.slot.source();
                a.drop(p);
                ok(a.level==5&&a.page==COURSES&&a.incoming!=null,"Premature slot change");
                a.sameLayout();a.command(Workshop.BACK);
                ok(a.level==5&&old.equals(a.slot.source())&&a.incoming==null,"Cancel failed");
                a.accept(p);
                ok(a.level==tape.slot()&&a.race.source==GUEST&&a.slot.source().equals(tape.source()),"wrong slot/source");
                a.watch(WorkshopRace.Mode.DEMO);a.watch(DRILL);
                ok(a.slot.best()==null&&a.maps.goals.count()==0,"Watching awarded a score");
                a.command(INSPECT);
                ok(a.page==REPLAY&&a.review.tape==a.race.route,"wrong review");
                Path copy=a.export(EXPORT_RUN);
                ok(Files.mismatch(copy,p)==-1&&output.add(copy),"guest export differs");
                a.command(Workshop.BACK);
                Path map=a.export(EXPORT);
                ok(output.add(map)&&DraftStore.read(map).equals(tape.source()),"wrong map export");
                System.out.printf("shared %-14s slot=%d time=%d map=%s nameLength=%d%n",e.getKey(),a.level+1,tape.ticks(),a.slot.code(),copy.toAbsolutePath().toString().length());
            }
            for(var e:maps.entrySet()){
                a.command(SLOT+4);String old=a.slot.source();a.accept(e.getValue());
                ok(a.level==4&&a.slot.source().equals(DraftStore.read(e.getValue())),"wrong map import");
                a.command(UNDO);a.ready();ok(old.equals(a.slot.source()),"undo import failed");
                a.command(REDO);a.ready();ok(a.slot.source().equals(DraftStore.read(e.getValue())),"redo import failed");
            }
            ok(a.closeWindow(),"close blocked on saved maps");
        }
        try(App b=new App(profile)){
            for(int i=0;i<3;i++){
                b.command(SLOT+i);b.ready();
                ok(b.slot.source().equals(Challenges.source(i))&&b.slot.best()==null,"reopen profile mismatch");
                System.out.printf("reopen slot=%d selected=%s hasGuest=%s PB=%s%n",i+1,b.race.source,b.slot.guest!=null,b.slot.best()!=null);
            }
            ok(b.maps.goals.count()==0,"imported marks persisted");
        }
    }
    static void broken()throws Exception{
        Path profile=dir.resolve("bad fixture test"),bad=Files.createDirectories(dir.resolve("errors"));
        try(App a=new App(profile)){
            a.accept(runs.get("01-OneShot"));a.ready();
            byte[] base=Files.readAllBytes(runs.get("02-Intact"));
            String old=a.slot.source();var target=a.race.route;
            byte[] corrupt=base.clone();corrupt[43]^=1;
            for(byte[] raw:List.of(new byte[0],new byte[390539],Arrays.copyOf(base,12),Arrays.copyOf(base,base.length-1),corrupt)){
                a.drop(Files.write(bad.resolve("同名 (1).MaZeRuN"),raw));
                ok(a.page==HOME&&a.incoming==null&&a.race.route==target&&a.slot.source().equals(old),"failed drop changed editor");
            }
            for(String raw:List.of("","\u0085","garbage"," ".repeat(4097),"\ufeff🌍")){
                a.drop(Files.writeString(bad.resolve("收件箱.MAZE"),raw));
                ok(a.page==HOME&&a.race.route==target&&a.slot.source().equals(old),"bad map changed editor");
            }
            a.drop(Files.write(bad.resolve("renamed.txt"),base));
            ok(a.page==HOME&&a.race.route==target,"file extension confusion");
            Path f=Files.copy(runs.get("02-Fork"),bad.resolve("reuse.mazerun"));
            a.drop(f);ok(a.page==COURSES&&a.incoming.ticks()==347,"expected offer");
            Files.copy(runs.get("03-Skyline"),f,StandardCopyOption.REPLACE_EXISTING);
            a.command(YES);a.ready();ok(a.level==1&&a.race.route.ticks()==347,"file changed after confirmation");
            ok(a.slot.best()==null,"unexpected best");
            a.filesDropped(new String[]{f.toString(),runs.get("01-OneShot").toString()});
            receive.invoke(a);ok(a.page==HOME&&a.level==1,"multi-drop");
        }
    }
    static void own()throws Exception{
        Path profile=dir.resolve("local PB");
        Path one=runs.get("01-OneShot"),two=runs.get("01-Keyhole");
        try(App a=new App(profile)){
            a.accept(one);
            a.twoShots();
            ok(a.race.record&&a.race.persisted&&a.maps.goals.have(1)&&a.slot.best().time()==26./120,"genuine own score missing");
            Path local=a.export(EXPORT_RUN);
            ok(Files.mismatch(local,two)==-1,"wrong result tape");
            a.command(EDIT);a.command(INSPECT);
            Path after=a.export(EXPORT_RUN);
            System.out.printf("after back > I > X selected=%s sameTime=%s ownTwoShots=%s guestOneShot=%s%n",a.race.source,a.race.route.ticks()==a.race.completed.ticks(),Files.mismatch(after,two)==-1,Files.mismatch(after,one)==-1);
            a.command(SOURCE+LATEST.ordinal());Path selected=a.export(EXPORT_RUN);
            ok(Files.mismatch(selected,two)==-1,"choice latest");
            a.command(Workshop.BACK);
            a.command(SLOT+3);a.accept(maps.get("01-Keyhole"));ok(a.slot.best()==null,"record bleed across slots");
            a.command(SLOT);a.ready();ok(a.slot.best()!=null,"best lost on switch");
            a.command(RANDOM);a.ready();ok(a.slot.best()==null,"record bleed across geometry");
            a.command(UNDO);a.ready();ok(a.slot.best()!=null,"best missing after undo");
        }
        try(App b=new App(profile)){
            b.ready();ok(b.slot.best()!=null&&b.slot.best().time()==26./120&&b.maps.goals.count()==1,"reopen PB failed");
            System.out.printf("reopen own=%s PB=%s selected=%s%n",b.slot.latest!=null,b.slot.best().time(),b.race.source);
        }
    }
    static void conflict()throws Exception{
        Path profile=dir.resolve("冲突 双窗口");
        try(App a=new App(profile)){
            a.command(SLOT+1);a.command(RANDOM);a.ready();
            App b=new App(profile);
            try{
                b.command(SLOT+1);b.ready();
                a.command(RANDOM);a.ready();
                manual(b);b.ready();
                String local=b.slot.source();
                ok(b.slot.storage()==WorkshopMaps.Storage.CONFLICT&&b.slot.atRisk(),"no conflict");
                b.command(SLOT+5);b.ready();
                b.accept(runs.get("02-Intact"));
                ok(b.level==1,"wrong target");
                Path saved=b.export(EXPORT);
                boolean safe=b.closeWindow();
                var after=new WorkshopMaps(profile).select(1);
                System.out.printf("conflict import -> X close=%s slotHasOld=%s exportHasOld=%s oldUndo=%s riskMask=%d%n",safe,after.source().equals(local),DraftStore.read(saved).equals(local),b.slot.draft.canUndo(),b.maps.riskMask());
                try(var listing=Files.walk(profile)){
                    long matches=listing.filter(p->p.toString().endsWith(".txt")).filter(p->{
                        try{return DraftStore.read(p).equals(local);}catch(IOException no){return false;}
                    }).count();
                    System.out.printf("on-disk copies of old custom layout before exit: %d%n",matches);
                    ok(matches>=1,"old custom map not preserved");
                }
                b.command(UNDO);b.ready();
                System.out.printf("undo before closing restores=%s riskAfterUndo=%s%n",b.slot.source().equals(local),b.slot.atRisk());
            }finally{b.close();}
        }
    }
    static void manual(App a)throws Exception{
        var d=a.slot.draft;
        for(int z=1;z<d.height()-1;z++)for(int x=1;x<d.width()-1;x++)if(d.at(x,z)=='.'){
            ok(d.paint(x,z,'+'),"add custom token");method("commit").invoke(a);
            System.out.printf("manual token at col=%d row=%d code=%s state=%s%n",x,z,a.slot.code(),a.slot.storage());
            return;
        }
        throw new AssertionError("No open tile");
    }
    static void unwriteableThenFixed()throws Exception{
        Path profile=Files.createDirectories(dir.resolve("records save blocked"));
        Path block=Files.writeString(profile.resolve("records"),"test");
        try(App a=new App(profile)){
            a.accept(runs.get("01-OneShot"));
            a.twoShots();
            ok(a.race.record&&!a.race.persisted,"expected memory PB");
            Path tape=a.export(EXPORT_RUN);
            Files.delete(block);Files.createDirectory(block);
            a.command(EDIT);
            a.twoShots();
            boolean close=a.closeWindow();
            System.out.printf("PB folder fixed, tied score record=%s persisted=%s inMemory=%s close=%s replayExists=%s reopenHasPB=%s%n",
                a.race.record,a.race.persisted,a.slot.best()!=null,close,Files.isRegularFile(tape),new WorkshopMaps(profile).slot().best()!=null);
            ok(a.race.persisted&&new WorkshopMaps(profile).slot().best()!=null,"tied score not restored");
        }
    }
    static void staleBetweenWindows()throws Exception{
        Path profile=dir.resolve("shared scores");
        try(App a=new App(profile);App b=new App(profile)){
            a.accept(runs.get("01-OneShot"));b.accept(runs.get("01-OneShot"));
            a.twoShots();
            System.out.printf("B already open stale PB=%s on disk loaded=%s%n",b.slot.best()==null,new WorkshopMaps(profile).slot().best()!=null);
            b.twoShots();ok(!b.race.record&&b.slot.best()!=null,"duplicate award");
            ok(b.maps.goals.count()==1,"challenge");
            boolean closing=b.closeWindow();
            System.out.printf("B imported same target, storage=%s identicalToDisk=%s closing=%s%n",b.slot.storage(),b.slot.source().equals(b.maps.store.load(0)),closing);
            ok(closing&&b.slot.storage()==WorkshopMaps.Storage.STORED,"matching draft conflict");
            ok(a.closeWindow(),"first window close safe");
        }
    }
    static void unreachableCopy()throws Exception{
        Path profile=Files.createDirectories(dir.resolve("malformed save"));
        Path invalid=Files.writeString(profile.resolve("slot-1.txt"),"damaged");
        try(App a=new App(profile)){
            manual(a);a.ready();
            ok(a.slot.atRisk()&&!a.closeWindow(),"unreadable should be guarded");
            a.command(Workshop.BACK);Path copy=a.export(EXPORT);
            ok(a.closeWindow(),"export protection");
            Files.move(copy,copy.resolveSibling("给同学 改名.txt"));
            ok(!a.closeWindow(),"deleted backup recheck");
            ok(Files.readString(invalid).equals("damaged"),"overwrote damaged source");
        }
    }
    public static void main(String[] args)throws Exception{
        Locale.setDefault(Locale.ROOT);
        dir=Files.createTempDirectory(Path.of(System.getProperty("java.io.tmpdir")),"test-").toAbsolutePath();
        System.out.println("JDK "+System.getProperty("java.version")+" fixture "+dir.getFileName());
        bindMock();fixtures();workflows();broken();own();conflict();unwriteableThenFixed();staleBetweenWindows();unreachableCopy();
        System.out.println("Checks "+count);
    }
}
