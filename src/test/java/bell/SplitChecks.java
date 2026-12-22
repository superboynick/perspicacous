package bell;

import bell.game.Commands;
import bell.game.Run;
import bell.game.Trace;

import static bell.RaceSplits.Event.*;
import static bell.RaceSplits.Reference.*;
import static java.lang.Math.abs;

/** Exercise the split sheet against the real recording, including cumulative
 * deltas, a route taken in a different order and two targets hit at once. */
public final class SplitChecks {
    private SplitChecks() {}

    private static void check(boolean ok,String message) {
        if(!ok)throw new AssertionError(message);
    }

    private static int compare(Tape tape){
        RecordBook.Best guide=GuideRuns.best(tape.mode(),tape.index());
        RaceSplits same=new RaceSplits(tape,guide,GUIDE);
        check(same.mostTimeLost<0 && same.comparison==GUIDE,"Time loss against the same route");
        int objectives=0;
        Tape.Player player=tape.player();
        double from=0;
        for(int n=0;n<same.rows.size();n++){
            RaceSplits.Row row=same.rows.get(n);
            check(row.duration()>0 && row.from()==from && row.duration()<=same.longest,"Unplayable leg");
            check(row.segmentDelta()==0 && row.totalDelta()==0,"Tie drift");
            check(same.current(row.from())==n,"Playhead does not follow row");
            Trace section=row.section(guide.trace());
            check(section.points.size()>=2 && section.points.get(0).time()==(float)row.from()
                    && section.points.get(section.points.size()-1).time()==(float)row.until(),
                    "The map highlight cuts off the beginning or end of a leg");
            player.seek(row.from());
            check(player.valid() && player.session().trace.splits.size()==objectives,"Wrong tick on seek");
            check(same.current(player.session().time())==n,"Stepping to a split kept the previous leg selected");
            Practice exercise=new Practice(tape,row.from(),row);
            Session attempt=exercise.restart();
            check(!exercise.reached(attempt) && attempt.trace.splits.size()==objectives
                    && attempt.time()==player.session().time(),"Already scored before takeover");
            player.seek(row.until());
            check(exercise.reached(player.session()) && !exercise.reached(attempt)
                    && abs(row.duration()-(player.session().time()-attempt.time()))<.0001,
                    "Leg did not stop on its last target");
            if(row.event()==OBJECTIVE){
                check(row.first()==objectives+1 && row.number()>=row.first(),"Broken group");
                objectives=row.number();
            }
            from=row.until();
        }
        check(objectives==tape.splits().size() && from==tape.duration(),"Number of objectives or total time");
        RaceSplits.Row finish=same.rows.get(same.current(from));
        check(finish.event()==(tape.mode()==Session.PORT?OBJECTIVE:EXIT),"Finish counted twice");
        RaceSplits solo=new RaceSplits(tape,null,BEST);
        check(solo.comparison==NONE && solo.reference==null && solo.mostTimeLost<0,"No comparison available");
        for(RaceSplits.Row row:solo.rows)
            check(Double.isNaN(row.totalDelta()) && Double.isNaN(row.segmentDelta()),"Invented comparison");
        return same.rows.size();
    }

    private static void alternateRoute(){
        Tape tape=GuideRuns.get(Session.BELL,0);
        Trace other=new Trace();
        // Different collection order. Faster to the first seal by a quarter
        // second, then gives back that quarter second and another half.
        for(int i=0;i<tape.splits().size();i++){
            Trace.Split seal=tape.splits().get(tape.splits().size()-1-i);
            float time=tape.splits().get(i).time()+(i==0?-.25f:.5f);
            other.splits.add(new Trace.Split(seal.seal(),time,seal.x(),seal.z()));
        }
        RaceSplits sheet=new RaceSplits(tape,new RecordBook.Best(tape.duration()+.75,other),RIVAL);
        check(sheet.mostTimeLost==0 && abs(sheet.rows.get(0).segmentDelta()-.25)<1e-5,"Wrong leg loss");
        check(abs(sheet.rows.get(1).segmentDelta()+.75)<1e-5 && abs(sheet.rows.get(1).totalDelta()+.5)<1e-5,
                "Compared target IDs instead of counts");
        check(abs(sheet.rows.get(3).segmentDelta()+.25)<1e-5,"Missing exit delta");
        double sum=0;
        for(RaceSplits.Row row:sheet.rows){
            sum+=row.segmentDelta();
            check(abs(sum-row.totalDelta())<1e-7,"Inconsistent time difference");
        }
        check(abs(sum+.75)<1e-7,"Wrong finish time difference");
    }

    private static void caught(){
        Session game=Catalog.start(Session.SNOW,0);
        Commands cmd=new Commands();
        Tape.Recorder recorder=new Tape.Recorder();
        for(int i=0;i<60*Run.HZ && !game.ended();i++){
            cmd.forward=i==0?1:0;
            recorder.capture(game,cmd);
            game.step(cmd);
            game.events.clear();
        }
        Tape tape=recorder.finish(game);
        check(tape!=null && game.state()==Run.State.LOST,"Missing loss recording");
        RaceSplits sheet=new RaceSplits(tape,GuideRuns.best(Session.SNOW,0),GUIDE);
        RaceSplits.Row end=sheet.rows.get(sheet.rows.size()-1);
        check(end.event()==LOSS && end.until()==tape.duration() && Double.isNaN(end.totalDelta())
                && Double.isNaN(end.segmentDelta()),"Compared a loss against a finish");
    }

    public static void run(){
        check(Catalog.diff(-.00049).equals("0.000") && Catalog.diff(0).equals("0.000")
                && Catalog.diff(-.0005).equals("-0.001") && Catalog.diff(9.9999).equals("+10.000")
                && Catalog.diff(-16.07).equals("-16.070") && Catalog.diff(Double.NaN).equals("--"),
                "Millisecond precision or sign");
        int count=0;
        for(int m=0;m<Catalog.MODES;m++)for(int i=0;i<Catalog.COUNTS[m];i++)
            count+=compare(GuideRuns.get(m,i));
        alternateRoute();
        caught();
        System.out.println("Verified "+count+" playable legs, grouped hits, alternate routes and failed attempts.");
    }

    public static void main(String[] args){run();}
}
