package bell;

import bell.breakline.BreaklineChecks;
import bell.game.*;
import bell.whiteout.WhiteoutChecks;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static java.lang.Math.*;

/** The fast verification path is pure Java, with no window, audio device or network. */
public final class GameChecks {
    private GameChecks() {}
    private static void expect(boolean ok,String message) {
        if(!ok) throw new AssertionError(message);
    }
    private static void near(double n,double expected,double tolerance,String message) {
        expect(abs(n-expected)<=tolerance,message+" expected "+expected+" got "+n);
    }
    private static void invalid(String source) {
        try { new Maze(source); throw new AssertionError("Malformed map accepted"); }
        catch(IllegalArgumentException expected) { }
    }

    private static Run lane(char obstruction) {
        return new Run(Stage.THRESHOLD,new Maze("""
                #######
                #..E..#
                #..S..#
                #..S..#
                #..?..#
                #..@..#
                #.....#
                #######
                """.replace('?',obstruction)));
    }

    private static void maps() {
        invalid("");
        invalid("#####\n#@ES#\n####");
        invalid("#####\n#@E?#\n#####");
        invalid("#####\n#@ES.\n#####");
        invalid("#####\n#@@S#\n#####");
        invalid("#####\n#@EE#\n#####");
        invalid("#####\n#@..#\n#####");
        for (Stage stage:Stage.values()) {
            Run run=new Run(stage);
            Maze maze=run.maze;
            expect(maze.seals.size()>=3 && maze.seals.size()<=12,"Bell map objectives");
            expect(run.nav.steps(maze.exit)!=Integer.MAX_VALUE,"No pedestrian exit on "+stage);
            for(Maze.Point point:maze.seals) {
                expect(run.nav.steps(point)!=Integer.MAX_VALUE,"No walking route on "+stage);
                int i=run.nav.index(point.x(),point.z());
                int start=run.nav.index(run.player.x,run.player.z);
                for(int n=0;n<run.nav.steps(point);n++) {
                    int next=run.nav.next(i);
                    expect(abs(i%maze.width-next%maze.width)+abs(i/maze.width-next/maze.width)==1,"Nonadjacent path");
                    i=next;
                }
                expect(i==start,"Parent chain missed the start");
            }
            expect(maze.at(-1,0)=='#' && maze.at(0,maze.depth)=='#',"Open boundary");
        }
        Run r=lane('%');
        Maze m=r.maze;
        Runner p=r.player;
        expect(r.aim(false)==null && r.aim(true)==null,"Targeting through a closed gate");
        near(m.cast(p.x,p.eyeY(),p.z,0,0,-1,100),2,.0001,"Ray hit on gate");
        near(m.cast(p.x,p.eyeY(),p.z,0,-1,0,100),p.eyeY(),.0001,"Ray hit on floor");
        near(m.cast(p.x,p.eyeY(),p.z,0,1,0,100),100,.001,"Open sky ray");
        Commands fire=new Commands();
        fire.fire=true;
        r.step(fire);
        expect(m.revision==1 && m.at(3,4)=='.',"Opening timber gate");
        expect(!m.breakGate(3,4) && m.revision==1,"Gate must only break once");
        expect(r.aim(false)!=null && r.aim(true)!=null,"Newly exposed target");
        for(int i=0;i<22;i++) r.step(fire);
        expect(r.count==1 && r.shots==2 && r.trace.splits.size()==1,"Seal collection by fire");
        expect(r.aim(false)==null && r.aim(true)!=null,"Shot and hook range must differ");
        Commands hook=new Commands();
        hook.grapple=true;
        for(int i=0;i<85;i++) r.step(hook);
        expect(r.grapples==1 && r.count==2 && r.open(),"Grapple objective");
        near(p.charge,1,.001,"Two seals charge the transformation");
        hook.transform=true; r.step(hook);
        expect(p.powered() && r.changes==1 && p.charge==0,"Demon transformation");
        Commands wait=new Commands();
        for(int i=0;i<670;i++) r.step(wait);
        expect(!p.powered(),"Transformation did not expire");
    }

    private static void movement(){
        Run r=lane('.');
        Runner p=r.player;
        Commands move=new Commands();
        move.forward=1;
        for(int i=0;i<12;i++)r.step(move);
        near(p.speed,Runner.SPEED,.01,"Time to running speed");
        move.strafe=1;
        for(int i=0;i<15;i++)r.step(move);
        near(p.speed,Runner.SPEED,.01,"Diagonal run");
        move.clear();
        for(int i=0;i<14;i++)r.step(move);
        near(p.speed,0,.01,"Ground braking");
        move.jump=true;
        r.step(move);
        expect(r.jumps==1 && p.vy>9 && !p.grounded,"First jump");
        for(int i=0;i<71;i++)r.step(move);
        expect(!p.grounded && p.vy<0,"Jump descent");
        move.jump=true;
        for(int i=0;i<12;i++)r.step(move);
        expect(r.jumps==2 && !p.grounded,"Buffered landing jump");
        Run wall=lane('#');
        move.clear();move.forward=1;move.dash=true;
        for(int i=0;i<190;i++)wall.step(move);
        near(wall.player.z,20+Runner.RADIUS,.003,"Dash clipped through a wall");
        expect(wall.dashes==1 && wall.count==0,"One press gave multiple dashes");
        Run crouch=lane('c');
        for(int i=0;i<70;i++)crouch.step(move);
        near(crouch.player.z,20+Runner.RADIUS,.003,"Standing under a low roof");
        move.slide=true;
        for(int i=0;i<21;i++)crouch.step(move);
        expect(crouch.player.low && crouch.player.eyeY()<Maze.CEILING,"Enter slide");
        move.slide=false;
        for(int i=0;i<75;i++)crouch.step(move);
        expect(!crouch.player.low && crouch.player.z<16,"Stand after leaving the roof");
    }

    private static void trace(){
        Trace trace=new Trace();
        Runner p=new Runner(0,0);
        p.yaw=(float)toRadians(179);
        trace.sample(0,0,p,true);
        p.x=10;p.yaw=(float)toRadians(-179);
        trace.sample(6,.05f,p,false);
        near(trace.position(.025f).x(),5,.001,"Ghost interpolation");
        near(abs(trace.position(.025f).yaw()),PI,.001,"Ghost spun across angle boundary");
        expect(trace.position(.051f)==null,"Ghost lasted past end");
        for(int tick=12;tick<=Run.HZ*3700;tick+=6)trace.sample(tick,tick*Run.STEP,p,false);
        expect(trace.points.size()<=Trace.MAX_SAMPLES,"Unbounded route history");
        near(trace.points.get(0).time(),0,0,"Lost first sample during thinning");
        float last=-1;
        for(Trace.Sample sample:trace.points) {
            expect(sample.time()>last,"Repeated sample in thinned trace");
            last=sample.time();
        }
    }

    private static void route(Session s) {
        String course=s.title(false);
        expect(s.state()==Run.State.CLEARED,course+" failed to finish");
        expect(s.time()>0 && s.time()<120,course+" unexpected time");
        expect(s.grade(s.target()).equals("S") && s.grade(s.target()+.1).equals("A"),"Grade boundaries");
        expect(s.grade(s.target()*1.5).equals("B") && s.grade(s.target()*2).equals("C"),"Lower grades");
        float last=-1;
        for(Trace.Sample sample:s.trace.points) {
            expect(sample.time()>last && Float.isFinite(sample.x()+sample.y()+sample.z()+sample.yaw()),"Bad ghost");
            last=sample.time();
        }
        near(last,s.time(),.0002,"Missing end of ghost");
        last=0;
        Set<Integer> seen=new HashSet<>();
        for(Trace.Split split:s.trace.splits) {
            expect(seen.add(split.seal()),"Duplicate split "+course);
            expect(split.time()>=last && split.time()<=s.time()+.001,"Split order "+course);
            last=split.time();
        }
        expect(!seen.isEmpty(),"Missing split times");
        double t=s.time();
        Commands c=new Commands();c.dash=c.fire=true;
        s.step(c);s.skipTime(1.5);
        near(s.time(),t,0,"Finished timer");
    }

    private static void settings(Path profile) throws IOException {
        Options options=new Options();
        options.load(profile);
        expect(options.newProfile,"Unexpected data in temporary directory");
        expect(options.sensitivity==100 && options.lastMode==Session.BELL,"Solo profile");
        expect(options.radiansPerPixel()==15*.0000205f,"Restore previous minimum exactly");
        for (int level=0;level<=100;level++){
            options.setSensitivityPosition(level/100f);
            expect(options.sensitivity==level,"Linear mouse slider "+level);
            near(options.radiansPerPixel(),level*.15*.0000205,4e-11,"Mouse rotation "+level);
            expect(options.save(profile),"Sensitivity write");
            Options read=new Options();
            read.load(profile);
            expect(read.sensitivity==level,"Sensitivity did not round-trip "+level);
            options.adjustSensitivity(-1);
            expect(options.sensitivity==Math.max(0,level-1),"Fine adjustment");
        }
        options.setSensitivityPosition(1.1f);
        options.adjustSensitivity(1);
        expect(options.sensitivity==100,"Sensitivity cap");
        for(int old:new int[]{0,1,5,10,14,15,100,300}){
            Files.writeString(profile.resolve("settings.properties"),"sensitivity="+old+"\nfov=82\nmode=2\n");
            Options legacy=new Options(); legacy.load(profile);
            int expected=Math.min(100,(old*100+7)/15);
            expect(legacy.sensitivity==expected && legacy.fov==82 && legacy.lastMode==2,"Legacy profile "+old);
            if(old==15)expect(legacy.radiansPerPixel()==old*.0000205f,"Legacy minimum changed");
        }
        options.sensitivity=77;options.fov=88;options.motion=12;options.quality=1;
        options.ghost=false;options.zh=true;options.lastMode=2;options.lastCourse=5;
        expect(options.save(profile),"Settings write");
        Options restored=new Options();restored.load(profile);
        expect(!restored.newProfile && restored.zh && !restored.ghost && restored.lastMode==2 && restored.lastCourse==5,"Flags");
        expect(restored.fov==88 && restored.motion==12 && restored.quality==1 && restored.sensitivity==77,"Sliders");
        Files.writeString(profile.resolve("settings.properties"),"sensitivityScale=2\nsensitivity=9999\nfov=-18\nquality=NaN\nmotion=x\n");
        Options bounded=new Options();bounded.load(profile);
        expect(bounded.sensitivity==100 && bounded.fov==55 && bounded.quality==2 && bounded.motion==65,"Settings bounds");
    }

    private static void records(Path profile) throws IOException {
        RecordBook book=new RecordBook(profile);
        Catalog catalog=new Catalog();
        expect(book.finished()==0,"New profile contains records");
        for(int mode=0;mode<Catalog.MODES;mode++) for(int index=0;index<Catalog.COUNTS[mode];index++){
            Session s=Catalog.start(mode,index);
            expect(s.key()==mode*100+index && !s.title(true).isEmpty(),"Catalog key");
            expect(!book.record(s),"Saved an unstarted time");
            Commands c=new Commands();
            c.turn=true;
            for(int j=0;j<160;j++)s.step(c);
            s.skipTime(1);
            expect(s.time()==0 && s.state()==Run.State.READY,"Free look started timer");
            c.forward=1;
            for(int j=0;j<Run.HZ;j++) s.step(c);
            s.skipTime(.37);
            near(s.time(),1.37,1e-6,"Clock drift");
            expect(catalog.preview(mode,index).time()==0,"Shared mutable preview");
            Session complete=DemoRuns.visit(mode,index,f->f.events.clear());
            route(complete);
            expect(book.record(complete),"Personal best not saved");
            expect(!book.record(complete),"Ties are not new records");
            Session repeated=DemoRuns.visit(mode,index,f->f.events.clear());
            expect(complete.trace.points.equals(repeated.trace.points)
                    && complete.trace.splits.equals(repeated.trace.splits),"Non-deterministic run "+complete.title(false));
            System.out.printf("%-10s %-18s %s   %s   %2d splits%n",Catalog.NAMES[mode],complete.title(false),
                    Catalog.time(complete.time()),complete.grade(complete.time()),complete.trace.splits.size());
        }
        RecordBook second=new RecordBook(profile);
        expect(second.finished()==Catalog.TOTAL && book.writable,"Incomplete reload");
        for(int m=0;m<Catalog.MODES;m++) for(int i=0;i<Catalog.COUNTS[m];i++){
            int k=m*100+i;
            near(second.time(k),book.time(k),0,"Round trip");
            expect(second.best(k).trace().points.equals(book.best(k).trace().points),"Saved samples changed");
            expect(second.best(k).trace().splits.equals(book.best(k).trace().splits),"Saved splits changed");
        }
        Path file=profile.resolve("times/race-0.bin");
        byte[] good=Files.readAllBytes(file);
        Files.write(file,java.util.Arrays.copyOf(good,good.length-1));
        expect(new RecordBook(profile).finished()==Catalog.TOTAL-1,"Truncated record");
        Files.write(file,java.util.Arrays.copyOf(good,good.length+4));
        expect(new RecordBook(profile).finished()==Catalog.TOTAL-1,"Trailing garbage");
        good[0]^=1;
        Files.write(file,good);
        expect(new RecordBook(profile).finished()==Catalog.TOTAL-1,"Unexpected file header");
        expect(book.time(0)>0,"In-memory record changed after disk error");
    }

    private static void assets() throws IOException {
        for(String music:List.of("cutline","menu","chase","middle","fury","snowfall","avalanche","wake","redline"))
            asset("audio/"+music+".ogg","OggS");
        for(String sound:List.of("confirm","ready","restart","snow_fire","port_dash","shatter","seal","ui"))
            asset("audio/"+sound+".wav","RIFF");
        for(Cue.Kind kind:Cue.Kind.values()){
            if(kind==Cue.Kind.FOOT)continue;
            asset("audio/"+Soundtrack.name(Session.DEPTHS,kind)+".wav","RIFF");
        }
        for(String theme:Catalog.KEYS)asset("art/"+theme+".png","\211PNG");
        Runner listener=new Runner(0,0);
        Cue warn=new Cue(Cue.Kind.GUARD_AIM,26,1,0);
        near(Soundtrack.pan(warn,listener),.76,1e-5,"Warning starts on the right");
        near(Soundtrack.gain(warn,listener),.145,1e-5,"Distance attenuates the warning");
        listener.look((float)Math.PI,0);
        near(Soundtrack.pan(warn,listener),-.76,1e-5,"Turning reverses the warning");
        near(Soundtrack.pan(new Cue(Cue.Kind.PUNCH,26,1,0),listener),0,0,"Hand sounds stay centered");
        expect(Catalog.time(59.9996).equals("01:00.000"),"Minute carry");
        expect(Catalog.time(0).equals("00:00.000"),"Zero timer");
    }
    private static void asset(String file,String signature) throws IOException {
        try(InputStream in=GameChecks.class.getResourceAsStream("/"+file)) {
            expect(in!=null,"No such resource "+file);
            for(char c:signature.toCharArray())expect(in.read()==c,"Bad resource "+file);
        }
    }

    private static void legacyCrypt() throws IOException {
        Path home=Files.createTempDirectory("cutline-legacy");
        Path[] legacy={home.resolve("times/race-300.bin"),home.resolve("circuits/circuit-3.bin"),
                home.resolve("replays/race-300.ctape")};
        try {
            for(Path p:legacy){
                Files.createDirectories(p.getParent());
                Files.writeString(p,"old data");
            }
            Session win=DepthPilot.play(0,null,s->s.events.clear());
            CircuitBook book=new CircuitBook(home);
            Circuit run=book.start(Session.DEPTHS);
            run.finishLeg(win);
            expect(book.submit(run) && new CircuitBook(home).best(Session.DEPTHS)!=null,"New circuit");
            expect(new RecordBook(home).record(win) && new RecordBook(home).time(win.key())>0,"New time");
            expect(TapeChecks.record(win.mode,win.index).save(home) && Tape.load(home,win.key())!=null,"New tape");
            for(Path p:legacy)expect(Files.readString(p).equals("old data"),"Legacy profile overwritten");
        } finally {
            Files.deleteIfExists(home.resolve("times/"+Catalog.recordName(300)+".bin"));
            Files.deleteIfExists(home.resolve("circuits/"+Catalog.circuitName(3)+".bin"));
            Files.deleteIfExists(Tape.path(home,300));
            Files.deleteIfExists(home.resolve(ScoreLock.FILE));
            for(Path p:legacy){
                Files.deleteIfExists(p);
                Files.deleteIfExists(p.getParent());
            }
            Files.deleteIfExists(home);
        }
    }

    public static void main(String[] args) throws IOException {
        long begin=System.nanoTime();
        maps();movement();trace();assets();
        legacyCrypt();
        Path profile=Files.createTempDirectory("cutline-check");
        try {
            settings(profile);
            records(profile);
        } finally {
            for(int mode=0;mode<Catalog.MODES;mode++) for(int i=0;i<Catalog.COUNTS[mode];i++)
                Files.deleteIfExists(profile.resolve("times/"+Catalog.recordName(mode*100+i)+".bin"));
            Files.deleteIfExists(profile.resolve("times"));
            Files.deleteIfExists(profile.resolve("settings.properties"));
            Files.deleteIfExists(profile.resolve(ScoreLock.FILE));
            Files.deleteIfExists(profile);
        }
        BellChecks.verify();
        DepthChecks.verify();
        DepthPilot.verify();
        TempleHintChecks.run();
        WhiteoutChecks.verify();
        BreaklineChecks.run();
        bell.net.RoomCodeTest.run();
        bell.net.LinkClockTest.run();
        bell.net.ClockSkewTest.run();
        OnlineChecks.checkFinishPrecision();
        bell.net.TrailGapTest.run();
        bell.net.LiveTrailTest.run();
        bell.net.BoardTest.run();
        bell.net.EchoTest.run();
        bell.net.AddressTest.run();
        bell.breakline.NetworkPilot.main(new String[0]);
        PortHintChecks.run();
        TapeChecks.verify();
        CircuitChecks.run();
        ResponseChecks.run();
        InputEdgeChecks.run();
        KeyLayoutChecks.run();
        GuideChecks.run();
        RecordRecoveryChecks.run();
        RaceExchangeChecks.run();
        PracticeChecks.run();
        SplitChecks.run();
        CoachChecks.run(false);
        System.out.printf("Verified %d courses in %.2fs%n",Catalog.TOTAL,(System.nanoTime()-begin)/1e9);
    }
}
