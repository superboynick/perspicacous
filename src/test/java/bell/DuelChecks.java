package bell;

import bell.game.Commands;
import bell.game.Run;

import static bell.Duel.Phase.*;

/** Two real, independent runs per course. Keep failures outside the first clear's clock. */
public final class DuelChecks {
    private DuelChecks() {}

    private static void check(boolean ok,String message) {
        if(!ok)throw new AssertionError(message);
    }

    private static void reject(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Invalid duel transition accepted");
        } catch(IllegalStateException expected) { }
    }

    /** Charge a controlled stall on the first moving tick, without editing a result. */
    static Session clear(int mode,int level,double stall) {
        Session run=DemoRuns.visit(mode,level,s->{
            if(s.time()==1.0/Run.HZ)s.skipTime(stall);
            s.events.clear();
        });
        check(run.state()==Run.State.CLEARED,"Pilot did not finish "+run.key());
        return run;
    }

    private static void course(int mode,int level) {
        Duel match=new Duel(mode,level);
        Session fast=clear(mode,level,0), slow=clear(mode,level,.125);
        check(match.phase()==READY && match.round()==1 && match.player()==0
                && match.opponent()==null && match.result(1)==null,"Duel inherited a route");
        reject(()->match.finish(fast));
        match.begin();
        reject(()->match.finish(Catalog.start(mode,level)));
        match.finish(slow);
        RecordBook.Best ghost=match.opponent();
        check(match.phase()==HANDOFF && match.player()==1 && ghost==match.result(0)
                && ghost.trace()==slow.trace && ghost.time()==slow.time(),"Wrong handoff");
        reject(match::winner);
        reject(match::gap);
        reject(()->match.finish(fast));
        match.begin();
        match.begin(); // Retry before finishing the second turn.
        check(match.phase()==RUNNING && match.opponent()==ghost && match.player()==1,"Retry lost the ghost");
        match.finish(fast);
        check(match.phase()==COMPLETE && match.winner()==1 && match.gap()==.125
                && match.wins(1)==1 && match.wins(0)==0,"Wrong second-run victory");
        check(match.result(0)==ghost && match.result(1).trace()==fast.trace,"Results were swapped");
        reject(()->match.finish(slow));

        match.begin();
        check(match.round()==2 && match.first()==1 && match.player()==1 && match.opponent()==null
                && match.result(0)==null && match.result(1)==null,"Rematch retained a route");
        match.finish(slow);
        check(match.player()==0 && match.opponent()==match.result(1),"Rematch did not change sides");
        match.begin();
        match.finish(fast);
        check(match.winner()==0 && match.wins(0)==1 && match.wins(1)==1,"Rematch lost the score");
        match.begin();
        check(match.round()==3 && match.first()==0,"Starting order did not alternate");
        match.finish(fast);
        match.begin();
        match.finish(fast);
        check(match.winner()==-1 && match.gap()==0 && match.wins(0)==1 && match.wins(1)==1,
                "Tie awarded a point");
    }

    private static void lostTurn(int mode) {
        int level=mode==Session.BELL?2:0;
        Session loss=Catalog.start(mode,level);
        Commands input=new Commands();
        input.forward=1;
        loss.step(input);
        input.clear();
        for(int i=0;i<150*Run.HZ && !loss.ended();i++)loss.step(input);
        check(loss.state()==Run.State.LOST,"Expected a loss");
        Duel match=new Duel(mode,level);
        Session cleared=clear(mode,level,0);
        match.begin();
        reject(()->match.finish(clear(mode,1,0)));
        reject(()->match.finish(clear(Session.PORT,level,0)));
        for(int player=0;player<2;player++) {
            if(player==1)match.begin();
            RecordBook.Best before=match.opponent();
            match.finish(loss);
            check(match.phase()==LOST && match.player()==player && match.opponent()==before
                    && match.result(player)==null,"Failure changed the running order");
            reject(()->match.finish(cleared));
            match.begin();
            match.finish(cleared);
        }
        check(match.winner()==-1 && match.result(1).time()==cleared.time(),"Failures changed the result");
    }

    private static void precision() {
        Duel match=new Duel(Session.SNOW,0);
        double base=clear(Session.SNOW,0,0).time();
        double align=Math.ceil(base*1000)/1000-base;
        // These differ by almost a millisecond but round to the same displayed time.
        match.begin();
        match.finish(clear(Session.SNOW,0,align+.00051));
        match.begin();
        match.finish(clear(Session.SNOW,0,align+.00149));
        check(match.result(0).time()!=match.result(1).time()
                && Catalog.time(match.result(0).time()).equals(Catalog.time(match.result(1).time()))
                && match.winner()==-1 && match.gap()==0,"Invisible fraction broke a tie");
        // The next two are only 20 microseconds apart but straddle a display boundary.
        match.begin();
        match.finish(clear(Session.SNOW,0,align+.00049));
        match.begin();
        match.finish(clear(Session.SNOW,0,align+.00051));
        check(match.winner()==1 && match.gap()==.001 && match.wins(1)==1 && match.wins(0)==0,
                "Gap was rounded before comparing the displayed clocks");
    }

    public static void run() {
        for(int mode=0;mode<Catalog.MODES;mode++)
            for(int level=0;level<Catalog.COUNTS[mode];level++)course(mode,level);
        lostTurn(Session.BELL);
        lostTurn(Session.SNOW);
        precision();
        System.out.printf("Verified %d local duels, retries, rematches and millisecond ties.%n",Catalog.TOTAL);
    }
}
