package bell;

import bell.breakline.BreaklinePilot;
import bell.game.Run;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Exercise the course records and the replay picker in a fresh, temporary profile. */
public final class RecordRecoveryChecks {
    private RecordRecoveryChecks() {}

    private static void check(boolean ok,String message) {
        if(!ok) throw new AssertionError(message);
    }

    private static Path file(Path home,int index) {
        return home.resolve("times/race-"+(Session.PORT*100+index)+".bin");
    }

    private record Attempt(Session game,Tape tape) {}

    /** A recorded stall produces slower, fully replayable finishes on the same route. */
    private static Attempt race(int index,double delay) {
        Tape.Recorder recorder=new Tape.Recorder();
        Session[] lap={null};
        BreaklinePilot.play(index,(run,input)->{
            if(lap[0]==null) lap[0]=new Session(Session.PORT,run);
            if(run.ticks==10 && delay>0) {
                recorder.skip(lap[0],delay);
                lap[0].skipTime(delay);
            }
            recorder.capture(lap[0],input);
        },run->run.events.clear());
        Tape tape=recorder.finish(lap[0]);
        check(tape!=null && lap[0].state()==Run.State.CLEARED,"Expected a complete recording");
        return new Attempt(lap[0],tape);
    }

    private static void save(Path home,RecordBook book,Attempt run) {
        check(book.record(run.game),"New personal best rejected");
        check(run.tape.matches(new RecordBook(home).best(run.game.key())),"A new best did not reach disk");
        check(book.writable,"A successful save still blocked replay recording");
        check(run.tape.save(home),"Replay save failed");
    }

    private static boolean available(Path home,int index) {
        Cutline menu=new Cutline(home,new Options(),true);
        menu.page=Cutline.Page.COURSES;
        menu.mode=Session.PORT;
        menu.level=index;
        return menu.canReplay();
    }

    private static void verify(Path home,Attempt run) {
        int key=run.game.key();
        RecordBook.Best best=new RecordBook(home).best(key);
        Tape tape=Tape.load(home,key);
        check(run.tape.matches(best) && tape!=null && tape.matches(best),"Wrong best or replay");
        check(available(home,run.game.index),"Course menu lost the matching replay");
        Tape.Player player=tape.player();
        player.seek(tape.duration());
        check(player.finished() && player.valid() && player.session().trace.points.equals(best.trace().points),
                "Saved replay diverged from the ghost");
    }

    private static void clean(Path home) throws IOException {
        for(int i=0;i<2;i++) {
            Files.deleteIfExists(file(home,i));
            Files.deleteIfExists(Tape.path(home,Session.PORT*100+i));
        }
        Files.deleteIfExists(home.resolve("times"));
        Files.deleteIfExists(home.resolve("replays"));
        Files.deleteIfExists(home.resolve(ScoreLock.FILE));
        Files.deleteIfExists(home);
    }

    /** Both windows start with an empty cache. The late finisher may be
     * slower, exactly tied, or faster than the other window's new best. */
    private static void sharedProfile() throws IOException {
        Path home=Files.createTempDirectory("cutline-shared-scores-");
        try {
            RecordBook first=new RecordBook(home), second=new RecordBook(home);
            Attempt slow=race(0,2.5), middle=race(0,1), fast=race(0,0);
            int key=fast.game.key();
            check(first.record(middle.game,middle.tape) && first.replaySaved,"First finish did not persist");
            check(!second.record(slow.game,slow.tape) && middle.tape.matches(second.best(key)),
                    "A late window lost the earlier record");
            verify(home,middle);
            check(second.record(fast.game,fast.tape) && second.replaySaved,"Late improvement rejected");
            check(!first.record(fast.game,fast.tape) && fast.tape.matches(first.best(key)),"External tie replaced");
            verify(home,fast);
            // A completed attempt from a different course cannot be saved as this replay.
            Attempt other=race(1,0);
            check(first.record(other.game,slow.tape) && first.writable && !first.replaySaved,
                    "Unrelated tape accepted");
            verify(home,fast);
        } finally { clean(home); }
        System.out.println("Verified late course finishes and matched replays across two windows.");
    }

    /** Convert the position portion to the original five-float sample layout.
     * Loading an old best should still permit its matching input replay. */
    private static void poses(Path home, Attempt attempt, Path file, byte[] data) throws IOException {
        int header=24+16*attempt.game.trace.splits.size();
        int count=attempt.game.trace.points.size();
        check(data.length==header+21*count,"Unexpected pose record layout");
        ByteBuffer old=ByteBuffer.allocate(header+20*count);
        old.put(data,0,header);
        check(old.getInt(0)==0x43555432,"Missing pose version");
        old.putInt(0,0x43555431);
        for(int i=0;i<count;i++)old.put(data,header+21*i+1,20);
        Files.write(file,old.array());
        RecordBook.Best legacy=new RecordBook(home).best(attempt.game.key());
        check(legacy!=null && legacy.trace().points.size()==count && !legacy.trace().points.get(0).hasPose(),
                "Pre-animation best lost or assigned a pose");
        check(attempt.tape.matches(legacy) && available(home,0),"Old best lost its replay");
        byte[] corrupt=data.clone();
        corrupt[header]=(byte)255;
        Files.write(file,corrupt);
        check(new RecordBook(home).best(attempt.game.key())==null,"Invalid pose flags accepted");
        Files.write(file,data);
        RecordBook.Best current=new RecordBook(home).best(attempt.game.key());
        check(current.trace().points.stream().allMatch(p->p.hasPose()),"Missing recorded stance");
        check(current.trace().points.stream().anyMatch(p->!p.grounded()),"Jump pose lost");
        check(current.trace().points.stream().anyMatch(p->p.low()),"Slide pose lost");
    }

    public static void run() throws IOException {
        sharedProfile();
        Path home=Files.createTempDirectory("cutline-records-");
        try {
            Attempt slow=race(0,1), fast=race(0,0), other=race(1,0);
            RecordBook book=new RecordBook(home);
            save(home,book,slow);
            save(home,book,other);
            check(book.record(fast.game) && book.writable,"Improvement rejected");
            check(!available(home,0),"Older replay offered for a newer best");
            check(fast.tape.save(home),"Improved replay save failed");
            verify(home,fast);

            Path score=file(home,0), replay=Tape.path(home,fast.game.key());
            byte[] good=Files.readAllBytes(score), recording=Files.readAllBytes(replay);
            check(!book.record(fast.game) && !book.record(slow.game),"Tie or slower retry replaced a best");
            check(Arrays.equals(good,Files.readAllBytes(score)) && Arrays.equals(recording,Files.readAllBytes(replay)),
                    "Retry damaged the existing files");
            poses(home,fast,score,good);

            // Change only the final facing. Matching times and splits are insufficient.
            ByteBuffer changed=ByteBuffer.wrap(good.clone());
            changed.putFloat(good.length-4,changed.getFloat(good.length-4)+.5f);
            Files.write(score,changed.array());
            check(new RecordBook(home).finished()==2 && !available(home,0),"Mismatched route accepted");
            for(byte[] bad:new byte[][]{Arrays.copyOf(good,good.length-1),Files.readAllBytes(file(home,1)),
                    ByteBuffer.wrap(good.clone()).putDouble(8,Double.NaN).array()}) {
                Files.write(score,bad);
                RecordBook loaded=new RecordBook(home);
                check(loaded.finished()==1 && loaded.best(fast.game.key())==null,"Damaged score accepted");
                check(!available(home,0) && Arrays.equals(bad,Files.readAllBytes(score)),"Damaged course changed on load");
                verify(home,other);
            }
            save(home,new RecordBook(home),fast);
            verify(home,fast);
            verify(home,other);
        } finally { clean(home); }
        System.out.println("Verified course record recovery, retry protection and replay matching.");
    }

    /** Block the final rename for one course. The other course must remain playable. */
    private static void writeFailure() throws IOException {
        Path home=Files.createTempDirectory("cutline-record-fault-");
        try {
            Attempt slow=race(0,1), fast=race(0,0), other=race(1,0);
            RecordBook book=new RecordBook(home);
            save(home,book,other);
            Files.createDirectories(file(home,0));
            System.out.println("Simulating a blocked record file. Expect one save warning.");
            check(book.record(slow.game) && !book.writable,"Write fault was not reported");
            check(slow.tape.matches(book.best(slow.game.key())),"In-memory best lost after I/O failure");
            check(new RecordBook(home).finished()==1,"Failed save created a disk record");
            verify(home,other);
            Files.deleteIfExists(file(home,0));
            check(!book.record(slow.game) && !book.writable && !Files.exists(file(home,0)),
                    "A tie falsely reported that the in-memory record had been saved");
            save(home,book,fast);
            verify(home,fast);
            verify(home,other);
        } finally { clean(home); }
        System.out.println("Verified recovery on the next personal best after a failed save.");
    }

    public static void main(String[] args) throws IOException {
        if(args.length>0 && args[0].equals("--write-fault")) writeFailure();
        run();
    }
}
