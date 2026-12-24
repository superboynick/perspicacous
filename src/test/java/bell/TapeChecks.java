package bell;

import bell.breakline.Breakline;
import bell.breakline.BreaklinePilot;
import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Stage;
import bell.game.Trace;
import bell.whiteout.WhiteoutPilot;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;

/** Run the production simulation twice, checking every input tick against
 * the independent pilot run. No desktop, user profile or sound device needed. */
public final class TapeChecks {
    private TapeChecks() {}

    private static void check(boolean test,String message) {
        if(!test) throw new AssertionError(message);
    }

    /** Entry point for an offscreen review, trailer or replay UI test. */
    public static Tape record(int mode,int index) {
        return new Attempt(false).pilot(mode,index,0);
    }

    private record Frame(double time, Run.State state, float x,float y,float z,float yaw,float pitch,
                         float vx,float vy,float vz,float charge,float demon,int hearts,List<Cue> events) {
        static Frame from(Session s) {
            Runner p=s.player;
            return new Frame(s.time(),s.state(),p.x,p.y,p.z,p.yaw,p.pitch,p.vx,p.vy,p.vz,p.charge,
                    p.demon,p.hearts,List.copyOf(s.events));
        }
    }

    /** Capture the actual commands before the simulation consumes their edges. */
    private record Input(float forward,float strafe,boolean fire,boolean firePressed,boolean slide,boolean jump,boolean dash,
                         boolean grapple,boolean turn,boolean transform,boolean heldJump,boolean heldRight,boolean heldShift) {
        static Input from(Commands c) {
            return new Input(c.forward,c.strafe,c.fire,c.firePressed,c.slide,c.jump,c.dash,c.grapple,c.turn,c.transform,
                    c.heldJump,c.heldRight,c.heldShift);
        }
    }

    private static void seekTicks(Tape.Player player,Tape.InputTrack track,int... requested) {
        for(int tick:requested) {
            int expected=Math.max(0,Math.min(tick,track.ticks()));
            double time=track.timeAt(tick);
            player.seek(time);
            check(player.valid() && player.tickNumber()==expected && player.time()==time
                    && player.session().time()==time,"Seek missed input tick "+expected);
        }
    }

    private static final class Attempt {
        private final Tape.Recorder recorder=new Tape.Recorder();
        private final List<Frame> expected;
        private final List<Input> commands=new ArrayList<>();
        private Session game;
        private int ticks;
        private double delay;
        private boolean held;

        Attempt(boolean inspect) { expected=inspect?new ArrayList<>():null; }

        private void skip(double seconds) {
            recorder.skip(game,seconds);
            game.skipTime(seconds);
        }

        private void before(Commands input) {
            if(game.mode==Session.DEPTHS){
                input.firePressed=input.fire && !held;
                held=input.fire;
            }
            if(ticks==50 && delay>0) {
                skip(delay*.25);
                skip(delay*.75);
            }
            if(expected!=null && (game.state()!=Run.State.READY || input.active())) commands.add(Input.from(input));
            recorder.capture(game,input);
        }

        private void after() {
            if(game.state()!=Run.State.READY) {
                if(expected!=null) expected.add(Frame.from(game));
                ticks++;
            }
            game.events.clear();
        }

        private void tick(Commands input) {
            before(input);
            game.step(input);
            after();
        }

        Tape pilot(int mode,int index,double delay) {
            this.delay=delay;
            switch(mode) {
                case Session.DEPTHS -> DepthPilot.play(index,(s,c)->{
                    if(game==null)game=s;
                    before(c);
                },s->after());
                case Session.BELL -> RoutePilot.play(Stage.values()[index],(run,c)->{
                    if(game==null) game=new Session(run);
                    before(c);
                },run->after());
                case Session.SNOW -> WhiteoutPilot.play(index,(run,c)->{
                    if(game==null) game=new Session(mode,run);
                    before(c);
                },run->after());
                case Session.PORT -> BreaklinePilot.play(index,(run,c)->{
                    if(game==null) game=new Session(mode,run);
                    before(c);
                },run->after());
                default -> throw new IllegalArgumentException("Unknown mode");
            }
            check(game.state()==Run.State.CLEARED,"Pilot did not finish");
            Tape tape=recorder.finish(game);
            if(game.time()<=900) check(tape!=null,"Could not record "+game.title(false));
            return tape;
        }

        private void same(int index,Session s) {
            check(game!=s && game.player!=s.player && game.trace!=s.trace,"Live game reused");
            if(!expected.get(index).equals(Frame.from(s)))
                throw new AssertionError(game.title(false)+" diverged at tick "+(index+1));
        }

        private void inspect(Tape tape,Tape.Player player) {
            byte[] original=tape.encoded();
            Tape.InputTrack track=tape.inputs();
            check(track==tape.inputs() && track.ticks()==ticks && commands.size()==ticks,"Input index length");
            check(track.timeAt(Integer.MIN_VALUE)==0 && track.timeAt(0)==0
                    && track.timeAt(Integer.MAX_VALUE)==tape.duration(),"Input time bounds");
            Commands sample=new Commands();
            Input neutral=Input.from(sample);
            for(int tick:new int[]{Integer.MIN_VALUE,-1,0,ticks+1,Integer.MAX_VALUE}) {
                sample.forward=sample.strafe=1;
                sample.firePressed=sample.fire=sample.slide=sample.jump=sample.dash=sample.grapple=sample.turn=sample.transform=true;
                sample.heldJump=sample.heldRight=sample.heldShift=true;
                track.read(tick,sample);
                check(neutral.equals(Input.from(sample)),"Out-of-range input retained a key");
            }
            // Run one player forward while another reader inspects the tape backwards.
            for(int i=0;i<ticks;i++) {
                track.read(ticks-i,sample);
                check(commands.get(ticks-i-1).equals(Input.from(sample)),"Reversed input sample");
                sample.clear();
                track.read(i+1,sample);
                check(commands.get(i).equals(Input.from(sample)),"Input sample changed");
                check(player.step() && player.tickNumber()==i+1,"Step rejected");
                check(track.timeAt(i+1)==player.time(),"Stall or tick time changed");
                same(i,player.session());
            }
            check(Arrays.equals(tape.encoded(),original),"Inspecting inputs changed the recording");
        }

        private void replay(Tape tape) {
            check(tape.duration()==game.time() && tape.ticks()==ticks && tape.key()==game.key(),"Timing header");
            check(tape.mode()==game.mode && tape.index()==game.index && tape.state()==game.state(),"Course header");
            check(tape.splits().equals(game.trace.splits),"Checkpoint metadata");
            Tape.Player player=tape.player();
            check(player.time()==0 && player.tickNumber()==0 && !player.finished() && player.valid(),"Replay initialization");
            inspect(tape,player);
            check(player.finished() && player.valid() && !player.step(),"Finished step");
            check(player.session().trace.points.equals(game.trace.points),"Ghost route changed");
            check(player.session().trace.splits.equals(game.trace.splits),"Split route changed");

            seekTicks(player,tape.inputs(),ticks-1,ticks,51,50,49,51,1,0);
            int[] seen={0};
            player.advance(.5/Run.HZ,s->seen[0]++);
            check(seen[0]==0 && player.tickNumber()==0 && player.time()>0,"Premature tick");
            double[] dt={1.0/240,1.0/144,1.0/60,1.0/30,.097};
            int iterations=0;
            while(!player.finished()){
                player.advance(dt[iterations++ % dt.length],s->same(seen[0]++,s));
                check(player.session().events.isEmpty(),"Repeated events after advance");
                check(iterations<ticks*3,"Playback stalled");
            }
            check(seen[0]==ticks && player.valid() && player.time()==tape.duration(),"Playback duration");
            if(delay>0) {
                player.seek(50.0/Run.HZ+delay*.5);
                check(player.tickNumber()==50 && player.session().time()==50.0/Run.HZ,"Advanced through a stall");
                check(player.step() && player.tickNumber()==51,"Could not cross a stall");
                same(50,player.session());
            }
            List<Trace.Split> splits=tape.splits();
            for(int i=splits.size()-1;i>=0;i--){
                player.seek(splits.get(i).time());
                check(player.session().trace.splits.size()>=i+1,"Seek missed the checkpoint tick");
                check(player.session().events.isEmpty(),"Seeking leaked audio");
            }
            player.seek(-1);
            check(player.session().state()==Run.State.READY && player.time()==0,"Seek below zero");
            player.seek(Double.POSITIVE_INFINITY);
            check(player.finished() && player.valid() && player.session().state()==game.state(),"Seek past end");
        }
    }

    private static void roundTrip(Path home,int mode,int index) {
        Attempt attempt=new Attempt(true);
        Tape tape=attempt.pilot(mode,index,index==1?.29173:0);
        RecordBook.Best expected=new RecordBook.Best(attempt.game.time(),attempt.game.trace);
        check(tape.matches(expected),"Best route not recognized");
        check(!tape.matches(null) && !tape.matches(new RecordBook.Best(expected.time()+.01,expected.trace())),
                "Ignored PB timing mismatch");
        check(tape.save(home) && tape.save(home),"Atomic save and replacement");
        Tape fromDisk=Tape.load(home,tape.key());
        check(fromDisk!=null && fromDisk.matches(expected),"Cannot reload tape");
        attempt.replay(fromDisk);
        Trace stale=new Trace();
        stale.splits.addAll(expected.trace().splits);
        check(!fromDisk.matches(new RecordBook.Best(expected.time(),stale)),"Stale replay matched");
    }

    private static void edgeInputs(Path home) {
        Attempt attempt=new Attempt(true);
        attempt.game=Catalog.start(Session.BELL,2);
        Commands input=new Commands();
        input.turn=true;
        input.heldJump=input.heldShift=input.heldRight=true;
        for(int i=0;i<75;i++) {
            attempt.game.player.look(.01f,-.002f);
            attempt.tick(input);
        }
        attempt.skip(12);
        check(attempt.game.time()==0,"Waiting consumed time");
        input.forward=.132134f;input.strafe=-.923413f;
        input.turn=input.jump=input.grapple=input.transform=input.dash=input.slide=input.fire=true;
        attempt.tick(input);
        input.clear();
        for(int i=0;i<150*Run.HZ && !attempt.game.ended();i++) attempt.tick(input);
        check(attempt.game.state()==Run.State.LOST,"Expected a failed attempt");
        Tape lost=attempt.recorder.finish(attempt.game);
        check(lost!=null && !lost.save(home),"A failed attempt could overwrite a best");
        attempt.replay(lost);
        check(Tape.load(home,lost.key())!=null,"Failure damaged saved data");
    }

    /** Wait at the pier, then follow a normal sprint's inputs. This exercises
     * the actual maximum buffer size without waiting for wall-clock time. */
    private static Tape longRun(int idleTicks) {
        Attempt attempt=new Attempt(false);
        attempt.game=Catalog.start(Session.PORT,0);
        Commands c=new Commands();
        c.transform=true;
        for(int i=0;i<idleTicks;i++) attempt.tick(c);
        BreaklinePilot.play(0,(pilot,input)->{
            Runner p=attempt.game.player;
            p.look(pilot.player.yaw-p.yaw,pilot.player.pitch-p.pitch);
            c.forward=input.forward;
            c.strafe=input.strafe;
            c.jump=input.jump;
            c.heldJump=input.heldJump;
            c.slide=input.slide;
            c.dash=input.dash;
            attempt.tick(c);
        },frame->frame.events.clear());
        check(attempt.game.state()==Run.State.CLEARED,"Recording limit stopped the race");
        return attempt.recorder.finish(attempt.game);
    }

    private static void timeLimit(Path home) {
        int idleTicks=900*Run.HZ-record(Session.PORT,0).ticks();
        Tape atLimit=longRun(idleTicks);
        check(atLimit!=null && atLimit.duration()==900 && atLimit.save(home),"15 minute boundary");
        Tape restored=Tape.load(home,atLimit.key());
        check(restored!=null && restored.ticks()==900*Run.HZ,"Long replay did not load");
        Tape.Player player=restored.player();
        seekTicks(player,restored.inputs(),-1,1,idleTicks,idleTicks+1,restored.ticks()-1,Integer.MAX_VALUE);
        check(player.valid() && player.finished(),"Long replay did not finish");
        for(int i=0;i<restored.splits().size();i++) {
            player.seek(restored.splits().get(i).time());
            check(player.session().trace.splits.size()==i+1,"Rounded split seek in a long race");
        }
        check(longRun(idleTicks+1)==null,"Recording continued beyond the limit");
    }

    private static void invalidFile(Path home,int key,byte[] bytes) throws IOException {
        Path file=Tape.path(home,key);
        Files.write(file,bytes);
        check(Tape.load(home,key)==null,"Invalid replay accepted");
        check(Arrays.equals(Files.readAllBytes(file),bytes),"Opening a damaged replay modified it");
    }

    /** Recompute the corruption check so the structural tests exercise the decoder. */
    private static byte[] seal(byte[] bytes) {
        CRC32 crc=new CRC32();
        crc.update(bytes,0,bytes.length-4);
        ByteBuffer.wrap(bytes).putInt(bytes.length-4,(int)crc.getValue());
        return bytes;
    }

    /** Recorded on bdab748. The same early blade taps
     * now connect during the outward swing and avoid a hit on the stairs. */
    private static void oldWellSwing(Path home) throws IOException {
        byte[] bytes;
        try(var in=TapeChecks.class.getResourceAsStream("/legacy/well-early-swing.ctape")){
            check(in!=null,"Missing early-swing recording");
            bytes=in.readAllBytes();
        }
        int key=Session.DEPTHS*100;
        Path path=Tape.path(home,key);
        Files.write(path,bytes);
        Tape old=Tape.load(home,key);
        check(old!=null && old.ticks()==992,"Early-swing recording rejected");
        Tape.Player player=old.player();
        for(int i=0;i<2;i++){
            player.seek(1.8);
            player.seek(old.duration());
            check(player.valid() && player.session().state()==Run.State.CLEARED
                    && player.session().bell.hitsTaken==1,"Old swing changed after rewind");
        }
        check(old.save(home) && Arrays.equals(Files.readAllBytes(path),bytes),"Rewriting changed old timing");
        ByteBuffer.wrap(bytes).putInt(4,3);
        Files.write(path,seal(bytes));
        Tape revised=Tape.load(home,key);
        check(revised!=null,"New combat rules rejected");
        player=revised.player();
        player.seek(revised.duration());
        check(!player.valid() && player.session().bell.hitsTaken==0,"Early cut failed to connect");
        check(ByteBuffer.wrap(record(Session.DEPTHS,0).encoded()).getInt(4)==4,"New run saved old timing");
    }

    /** Recorded on 72c9f81. Holding jump from tick 300 missed the first landing.
     * This file includes the recovery and the rest of a real finished run. */
    private static void oldHarborJump(Path home) throws IOException {
        Path file=Tape.path(home,200);
        check(ByteBuffer.wrap(Files.readAllBytes(file)).getInt(4)==2,"New course saved old jump physics");
        byte[] original;
        try(var in=TapeChecks.class.getResourceAsStream("/legacy/port-early-jump.ctape")) {
            check(in!=null,"Missing legacy recording");
            original=in.readAllBytes();
        }
        Files.write(file,original);
        Tape classic=Tape.load(home,200);
        check(classic!=null && classic.ticks()==1611,"Legacy recording rejected");
        Tape.Player replay=classic.player();
        Tape.InputTrack track=classic.inputs();
        Commands input=new Commands();
        track.read(301,input);
        check(input.jump && input.heldJump && input.forward==1,"Legacy jump edge lost");
        track.read(302,input);
        check(!input.jump && input.heldJump,"Legacy held jump repeated its edge");
        seekTicks(replay,track,300,301,302,301,300);
        for(int i=0;i<2;i++) {
            replay.seek(2);
            replay.seek(classic.duration());
            check(replay.valid() && replay.session().state()==Run.State.CLEARED
                    && ((Breakline)replay.session().other).falls==1,"Legacy landing or recovery changed");
        }
        check(classic.save(home) && Arrays.equals(Files.readAllBytes(file),original),
                "Resaving a legacy recording changed the simulation version");
        // The same controls now clear the gap. Replaying the original record
        // with the new rules should correctly detect a different route.
        ByteBuffer.wrap(original).putInt(4,2);
        Files.write(file,seal(original));
        Tape revised=Tape.load(home,200);
        check(revised!=null,"New simulation version rejected");
        replay=revised.player();
        replay.seek(revised.duration());
        check(!replay.valid() && ((Breakline)replay.session().other).falls==0,
                "Updated physics did not protect the early held jump");
    }

    /** Version 4 spends one formerly unused bit on a fresh trigger press.
     * The gap marker remains a stand-alone code, including before a click. */
    private static void wellPresses(Path home) throws IOException {
        int key=Session.DEPTHS*100;
        Path path=Tape.path(home,key);
        Tape take=new Attempt(true).pilot(Session.DEPTHS,0,.123);
        check(take!=null && take.save(home),"Well press recording");
        Tape loaded=Tape.load(home,key);
        check(loaded!=null && Arrays.equals(take.encoded(),loaded.encoded()),"Lost Well press flag");
        Commands c=new Commands();
        int presses=0;
        boolean down=false;
        for(int i=1;i<=take.ticks();i++){
            loaded.inputs().read(i,c);
            check(c.firePressed==(c.fire && !down),"Fresh press at "+i);
            if(c.firePressed)presses++;
            down=c.fire;
        }
        check(presses>0,"Missing fresh trigger input");
        Tape.Player replay=loaded.player();
        replay.seek(loaded.duration());
        check(replay.valid() && replay.finished(),"Press timing diverged");
        byte[] data=loaded.encoded();
        int at=36+16*ByteBuffer.wrap(data).getInt(32);
        for(int bad:new int[]{2048,2048|2,1024|1,1024|2048,1024|2048|1,4096|1}){
            byte[] invalid=data.clone();
            ByteBuffer.wrap(invalid).putShort(at,(short)bad);
            invalidFile(home,key,seal(invalid));
        }
        for(int version=1;version<=3;version++){
            byte[] old=data.clone();
            ByteBuffer.wrap(old).putInt(4,version);
            invalidFile(home,key,seal(old));
        }
        // Version 3 used the same six routes before edge-aware input.
        for(WellRoute route:WellRoute.values()){
            byte[] old=DepthPilot.record(route).encoded();
            ByteBuffer.wrap(old).putInt(4,3);
            Files.write(path,seal(old));
            Tape prior=Tape.load(home,key);
            check(prior!=null && Arrays.equals(old,prior.encoded()),"Changed previous "+route);
            replay=prior.player();
            replay.seek(prior.duration());
            check(replay.valid() && replay.finished(),"Previous route failed "+route);
        }
        Files.write(path,data);
    }

    private static void malformed(Path home) throws IOException {
        byte[] good=Files.readAllBytes(Tape.path(home,0));
        invalidFile(home,1,good);
        invalidFile(home,0,new byte[0]);
        invalidFile(home,0,Arrays.copyOf(good,good.length-1));
        invalidFile(home,0,seal(Arrays.copyOf(good,good.length+1)));
        byte[] damaged=good.clone();damaged[damaged.length/2]^=8;
        invalidFile(home,0,damaged);
        int frames=36+16*ByteBuffer.wrap(good).getInt(32);
        for(int pos:new int[]{0,4,8,12,16,20,32,36,40,frames+2,frames+6,frames+10,frames+14}) {
            byte[] bad=good.clone();
            ByteBuffer.wrap(bad).putInt(pos,0x7fc00000);
            invalidFile(home,0,seal(bad));
        }
        byte[] wrongButton=good.clone();
        ByteBuffer.wrap(wrongButton).putShort(frames,(short)0x8000);
        invalidFile(home,0,seal(wrongButton));
        byte[] duplicate=good.clone();
        ByteBuffer.wrap(duplicate).putInt(36,ByteBuffer.wrap(good).getInt(52));
        invalidFile(home,0,seal(duplicate));
        invalidFile(home,0,new byte[3_000_000]);
        check(Tape.load(home,-1)==null && Tape.load(home,Catalog.MODES*100)==null,"Unknown course");
    }

    /** Wall time includes slow motion only for the ten weighted steps of each
     * kill. Raw replay position and checkpoint times stay in race seconds. */
    private static void slowMotion(Tape tape) {
        int[] fps={240,30,60,144,120};
        Tape.Player[] players=new Tape.Player[fps.length];
        Arrays.setAll(players,i->tape.player());
        Tape.Player ref=players[0];
        int windows=0;
        do {
            for(int i=0;i<fps.length;i++){
                Tape.Player p=players[i];
                for(int f=0;f<fps[i]/2;f++)p.watch(1.0/fps[i],null,null);
                check(p.valid() && p.tickNumber()==ref.tickNumber() && Math.abs(p.time()-ref.time())<1e-9,
                        fps[i]+" fps replay drift at sample "+windows);
            }
            check(++windows<100,"Playback stopped advancing");
        }while(!ref.finished());
        Tape.Player raw=tape.player();
        double slowSeconds=0;
        while(raw.step())slowSeconds+=(raw.session().tickCost()-1)/Run.HZ;
        check(raw.valid() && slowSeconds>=.099,"Missing slow motion");
        Tape.Player p=tape.player();
        p.watch(tape.duration()+slowSeconds-.0001,null,null);
        check(!p.finished() && p.tickNumber()==tape.ticks()-1,"Early finish after stall");
        p.watch(.0001,null,null);
        check(p.finished() && p.valid() && p.time()==tape.duration(),"Late finish after stall");
        p.seek(.5);
        p.watch(.5,null,null);
        Tape.Player fresh=tape.player();
        fresh.advance(.5,null);
        fresh.watch(.5,null,null);
        check(p.tickNumber()==fresh.tickNumber() && Math.abs(p.time()-fresh.time())<1e-9,"Watch after seek");
    }

    public static void verify() {
        try {
            Path home=Files.createTempDirectory("cutline-replays-");
            try {
                check(Tape.load(home,0)==null && !Files.exists(Tape.path(home,0).getParent()),"Empty profile changed");
                for(int m=0;m<Catalog.MODES;m++) for(int i=0;i<Catalog.COUNTS[m];i++)roundTrip(home,m,i);
                slowMotion(record(Session.DEPTHS,0));
                slowMotion(new Attempt(false).pilot(Session.DEPTHS,0,.153));
                oldHarborJump(home);
                oldWellSwing(home);
                wellPresses(home);
                edgeInputs(home);
                timeLimit(home);
                malformed(home);
                check(!Files.exists(home.resolve("times")),"Replays modified personal records");
                Attempt overlong=new Attempt(false);
                check(overlong.pilot(0,0,902)==null && overlong.game.state()==Run.State.CLEARED,"Time cap");
            } finally {
                for(int m=0;m<Catalog.MODES;m++) for(int i=0;i<Catalog.COUNTS[m];i++)
                    Files.deleteIfExists(Tape.path(home,m*100+i));
                Files.deleteIfExists(home.resolve("replays"));
                Files.deleteIfExists(home);
            }
        } catch(IOException e) { throw new UncheckedIOException(e); }
        System.out.println("Verified input tapes for "+Catalog.TOTAL+" courses, stalls, seeks and failed attempts.");
    }

    public static void main(String[] args) { verify(); }
}
