package bell;

import bell.game.Run;
import java.util.Arrays;

/** One timed circuit visits a world's courses in sequence. Time lost to
 * failures belongs to that leg. A menu or pause adds no time. */
public final class Circuit {
    public final int mode;
    public final CircuitBook.Result previous;
    public boolean record;
    private final double[] times;
    private final int[] attempts;
    private int index;
    private double spent;
    private CircuitBook.Result result;

    public Circuit(int mode,CircuitBook.Result previous) {
        this.mode=mode;
        this.previous=previous;
        times=new double[Catalog.COUNTS[mode]];
        attempts=new int[times.length];
        Arrays.fill(attempts,1);
    }

    public int index(){return index;}
    public double penalty(){return spent;}
    public boolean complete(){return result!=null;}
    public CircuitBook.Result result(){return result;}

    public double elapsed(Session current) {
        if(complete())return result.total();
        double sum=spent+current.time();
        for(int i=0;i<index;i++)sum+=times[i];
        return sum;
    }

    private void validate(Session current){
        if(complete() || current.mode!=mode || current.index!=index)
            throw new IllegalStateException("Unexpected circuit course");
    }

    public void retry(Session current) {
        validate(current);
        if(current.time()>0){
            spent+=current.time();
            attempts[index]++;
        }
    }

    /** Lock in a completed course when the player chooses to continue. */
    public void finishLeg(Session current) {
        validate(current);
        if(current.state()!=Run.State.CLEARED)throw new IllegalStateException("Gate still closed");
        times[index]=spent+current.time();
        spent=0;
        if(index==times.length-1) result=new CircuitBook.Result(times,attempts);
        else index++;
    }
}
