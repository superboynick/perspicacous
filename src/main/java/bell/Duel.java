package bell;

import bell.game.Run;

/**
 * Two players share one keyboard. A turn ends on its first clear.
 * Only the two routes from this round live here, never in the record book.
 */
public final class Duel {
    public enum Phase { READY, RUNNING, LOST, HANDOFF, COMPLETE }

    public final int mode, level;
    private int round=1;
    private Phase phase=Phase.READY;
    private final RecordBook.Best[] results=new RecordBook.Best[2];
    private final int[] wins=new int[2];

    public Duel(int mode,int level) {
        if(mode<0 || mode>=Catalog.MODES || level<0 || level>=Catalog.COUNTS[mode])
            throw new IllegalArgumentException("Unknown duel course");
        this.mode=mode;
        this.level=level;
    }

    public Phase phase(){return phase;}
    public int round(){return round;}
    public int first(){return (round-1)%2;}
    public int player(){return opponent()==null?first():1-first();}
    public RecordBook.Best opponent(){return results[first()];}
    public RecordBook.Best result(int player){return results[player];}
    public int wins(int player){return wins[player];}

    /** Start a turn, retry it, or give the second player first go in a rematch. */
    public void begin() {
        if(phase==Phase.COMPLETE){
            round++;
            results[0]=results[1]=null;
        }
        phase=Phase.RUNNING;
    }

    public void finish(Session game) {
        if(phase!=Phase.RUNNING || game.mode!=mode || game.index!=level || !game.ended())
            throw new IllegalStateException("Unexpected duel finish");
        if(game.state()==Run.State.LOST){
            phase=Phase.LOST;
            return;
        }
        int runner=player();
        results[runner]=new RecordBook.Best(game.time(),game.trace);
        if(runner==first()){
            phase=Phase.HANDOFF;
        }else{
            phase=Phase.COMPLETE;
            int winner=winner();
            if(winner>=0)wins[winner]++;
        }
    }

    // Compare the two displayed clocks. A hidden fraction cannot break a tie.
    private long difference(){
        if(phase!=Phase.COMPLETE)throw new IllegalStateException("Both runs are required");
        return Math.round(results[0].time()*1000)-Math.round(results[1].time()*1000);
    }

    public int winner(){
        long delta=difference();
        return delta==0?-1:delta<0?0:1;
    }

    public double gap(){return Math.abs(difference())/1000.0;}
}
