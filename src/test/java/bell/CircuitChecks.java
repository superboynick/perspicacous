package bell;

import bell.game.Commands;
import bell.game.Run;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Real course runs and replayed ties, with an isolated circuit scoreboard. */
public final class CircuitChecks {
    private CircuitChecks() {}

    private static void check(boolean ok,String message) {
        if(!ok) throw new AssertionError(message);
    }

    private static void time(double actual,double expected) {
        if(!(Math.abs(actual-expected)<1e-9))
            throw new AssertionError("Circuit clock expected "+expected+" but got "+actual);
    }

    private static void rejected(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Invalid circuit transition accepted");
        } catch(IllegalStateException expected) { }
    }

    /** In combat worlds a stationary player can lose. The port lets
     * players recover at a checkpoint without ending the attempt. */
    private static Session setback(int mode,int index) {
        Session game=Catalog.start(mode,index);
        Commands input=new Commands();
        input.forward=1;
        game.step(input);
        input.clear();
        if(mode==Session.PORT) {
            input.transform=true;
            game.step(input);
            check(game.state()==Run.State.RACING,"Port recovery ended the leg");
        } else {
            for(int i=0;i<150*Run.HZ && !game.ended();i++) game.step(input);
            check(game.state()==Run.State.LOST,"Expected a lost attempt");
        }
        return game;
    }

    /** Count retries independently and compare the HUD clock at every simulation tick. */
    private static Circuit race(CircuitBook book,int mode,Session[] wins) {
        Circuit race=book.start(mode);
        check(race.previous==null && race.result()==null && !race.record,"New circuit state");
        Session other=Catalog.start((mode+1)%Catalog.MODES,0);
        rejected(()->race.retry(other));
        if(wins.length>1)rejected(()->race.retry(Catalog.start(mode,1)));
        double total=0;
        double[] legs=new double[wins.length];
        int[] attempts=new int[wins.length];
        int retries=0;
        for(int i=0;i<wins.length;i++) {
            check(race.index()==i && !race.complete() && !book.submit(race),"Premature record");
            Session start=Catalog.start(mode,i);
            rejected(()->race.finishLeg(start));
            start.skipTime(37);
            race.retry(start);
            time(race.elapsed(start),total);
            time(race.penalty(),0);
            Commands input=new Commands();
            input.forward=1;
            start.step(input);
            start.skipTime(.25);
            rejected(()->race.finishLeg(start));
            double spent=.25+1.0/Run.HZ;
            time(race.elapsed(start),total+spent);
            race.retry(start);
            attempts[i]=2;
            if(i==(mode==Session.BELL?2:0)) {
                Session loss=setback(mode,i);
                rejected(()->race.finishLeg(loss));
                time(race.elapsed(loss),total+spent+loss.time());
                race.retry(loss);
                spent+=loss.time();
                attempts[i]++;
            }
            if(i==1) {
                Session clear=DemoRuns.visit(mode,i,s->s.events.clear());
                race.retry(clear);
                spent+=clear.time();
                attempts[i]++;
            }
            time(race.penalty(),spent);
            double before=total+spent;
            Session win=wins[i]=DemoRuns.visit(mode,i,s->{
                time(race.elapsed(s),before+s.time());
                s.events.clear();
            });
            check(win.state()==Run.State.CLEARED,"Pilot did not clear course");
            legs[i]=spent+win.time();
            total+=legs[i];
            retries+=attempts[i]-1;
            race.finishLeg(win);
            time(race.penalty(),0);
            rejected(()->race.finishLeg(win));
            rejected(()->race.retry(win));
        }
        check(race.complete() && race.index()==wins.length-1,"Circuit did not finish");
        CircuitBook.Result result=race.result();
        time(race.elapsed(wins[wins.length-1]),total);
        time(result.total(),total);
        check(result.retries()==retries,"Retry count");
        for(int i=0;i<wins.length;i++) {
            time(result.leg(i),legs[i]);
            check(result.attempts(i)==attempts[i],"Attempt counted on the wrong leg");
        }
        return race;
    }

    /** A one-tick retry on the first leg costs the same as one on the last.
     * Their double sums can differ by one unit in the last place. */
    private static Circuit oneTick(CircuitBook book,Session[] wins,int leg) {
        Circuit run=book.start(wins[0].mode);
        for(Session win:wins) {
            if(win.index==leg) {
                Session restart=Catalog.start(win.mode,leg);
                Commands input=new Commands();
                input.forward=1;
                restart.step(input);
                run.retry(restart);
            }
            run.finishLeg(win);
        }
        return run;
    }

    private static void records(Path home,int mode) {
        CircuitBook book=new CircuitBook(home);
        CircuitBook second=new CircuitBook(home);
        Session[] wins=new Session[Catalog.COUNTS[mode]];
        Circuit slow=race(book,mode,wins);
        check(book.submit(slow) && slow.record && book.writable,"Initial circuit record");
        book=new CircuitBook(home);
        CircuitBook.Result saved=book.best(mode);
        check(saved.retries()==slow.result().retries(),"Reloaded retry count");
        for(Session win:wins) {
            time(saved.leg(win.index),slow.result().leg(win.index));
            check(saved.attempts(win.index)==slow.result().attempts(win.index),"Reloaded attempts");
        }
        Circuit late=oneTick(book,wins,wins.length-1);
        check(book.submit(late),"Shorter retry did not count");
        Circuit early=oneTick(book,wins,0);
        time(early.result().total(),late.result().total());
        check(!book.submit(early) && !early.record,"Different retry leg broke a tie in "+Catalog.NAMES[mode]);
        Circuit clean=book.start(mode);
        for(Session win:wins) clean.finishLeg(win);
        check(clean.result().retries()==0 && clean.result().total()<clean.previous.total(),"Clean time");
        check(book.submit(clean) && clean.record && book.writable,"Faster circuit did not replace PB");
        Circuit stale=oneTick(second,wins,0);
        check(stale.previous==null && !second.submit(stale) && !stale.record,
                "Late window overwrote the faster circuit");
        time(second.best(mode).total(),clean.result().total());
        time(new CircuitBook(home).best(mode).total(),clean.result().total());
        check(!book.submit(slow),"Slower result displaced PB");
        time(clean.previous.total(),late.result().total());
        Circuit tie=book.start(mode);
        for(Session win:wins) {
            Tape tape=TapeChecks.record(mode,win.index);
            Tape.Player player=tape.player();
            player.seek(tape.duration());
            check(player.valid() && player.finished(),"Replay did not finish");
            tie.finishLeg(player.session());
            time(tie.previous.leg(win.index),win.time());
        }
        check(tie.result().total()==clean.result().total(),"Replayed circuit time changed");
        check(!book.submit(tie) && !tie.record && book.best(mode)==clean.result(),"Tie displaced PB");
        time(new CircuitBook(home).best(mode).total(),clean.result().total());
    }

    private static Path file(Path home,int mode) {
        return home.resolve("circuits/"+Catalog.circuitName(mode)+".bin");
    }

    private static void invalid(Path home,byte[] bytes) throws IOException {
        Path bad=file(home,Session.BELL);
        Files.write(bad,bytes);
        CircuitBook book=new CircuitBook(home);
        check(book.best(Session.BELL)==null && book.start(Session.BELL).previous==null,"Bad circuit accepted");
        check(book.best(Session.SNOW)!=null && book.best(Session.PORT)!=null,"Unrelated best lost");
        check(Arrays.equals(bytes,Files.readAllBytes(bad)),"Loading rewrote a damaged file");
    }

    private static void malformed(Path home) throws IOException {
        byte[] good=Files.readAllBytes(file(home,Session.BELL));
        invalid(home,new byte[0]);
        invalid(home,Arrays.copyOf(good,good.length-1));
        invalid(home,Arrays.copyOf(good,good.length+1));
        invalid(home,Files.readAllBytes(file(home,Session.PORT)));
        for(int offset:new int[]{0,4,8}) invalid(home,ByteBuffer.wrap(good.clone()).putInt(offset,-1).array());
        // Each 12-byte leg follows the 12-byte header, with its time before its attempt count.
        for(int offset:new int[]{12,good.length-12}) {
            for(double t:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY,1e7})
                invalid(home,ByteBuffer.wrap(good.clone()).putDouble(offset,t).array());
            for(int tries:new int[]{0,-1,1_000_001})
                invalid(home,ByteBuffer.wrap(good.clone()).putInt(offset+8,tries).array());
        }
        records(home,Session.BELL);
        check(Arrays.equals(good,Files.readAllBytes(file(home,Session.BELL))),"Failed to replace damaged record");
    }

    public static void run() throws IOException {
        Path home=Files.createTempDirectory("cutline-circuit-");
        try {
            for(int mode=0;mode<Catalog.MODES;mode++) records(home,mode);
            malformed(home);
        } finally {
            for(int mode=0;mode<Catalog.MODES;mode++) Files.deleteIfExists(file(home,mode));
            Files.deleteIfExists(home.resolve("circuits"));
            Files.deleteIfExists(home.resolve(ScoreLock.FILE));
            Files.deleteIfExists(home);
        }
        System.out.println("Verified "+Catalog.MODES+" circuits, retries, replayed ties and record recovery.");
    }

    /** Optional fault injection prints one expected save warning. Block the
     * atomic rename with a directory, then clear it and improve the record. */
    private static void writeFailure() throws IOException {
        Path home=Files.createTempDirectory("cutline-unwritable-");
        Path blocked=file(home,Session.SNOW);
        try {
            Files.createDirectories(blocked);
            CircuitBook book=new CircuitBook(home);
            Session[] wins=new Session[Catalog.COUNTS[Session.SNOW]];
            Circuit slow=race(book,Session.SNOW,wins);
            System.out.println("Simulating an unavailable save file. Expect one save warning.");
            check(book.submit(slow) && !book.writable && book.best(Session.SNOW)==slow.result(),
                    "A failed write also lost the in-memory best");
            check(new CircuitBook(home).best(Session.SNOW)==null,"Invalid best after failed write");
            Files.deleteIfExists(blocked);
            Circuit clean=book.start(Session.SNOW);
            for(Session win:wins) clean.finishLeg(win);
            check(book.submit(clean) && book.writable,"Could not save after write access returned");
            time(new CircuitBook(home).best(Session.SNOW).total(),clean.result().total());
        } finally {
            Files.deleteIfExists(blocked);
            Files.deleteIfExists(home.resolve("circuits"));
            Files.deleteIfExists(home.resolve(ScoreLock.FILE));
            Files.deleteIfExists(home);
        }
        System.out.println("Verified in-memory fallback and recovery after a failed circuit save.");
    }

    public static void main(String[] args) throws IOException {
        if(args.length>0 && args[0].equals("--write-fault")) writeFailure();
        run();
    }
}
