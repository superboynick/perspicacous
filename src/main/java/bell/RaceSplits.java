package bell;

import bell.game.Run;
import bell.game.Trace;
import java.util.ArrayList;
import java.util.List;

/**
 * Compare progress counts. A hunter can take a different seal first, so the
 * third seal in either run is the third progress event regardless of its ID.
 * Breakline's final gate is its finish. The other worlds have an exit leg.
 */
public final class RaceSplits {
    public enum Reference { NONE, BEST, GUIDE, RIVAL }
    public enum Event { OBJECTIVE, EXIT, LOSS }

    public record Row(Event event, int first, int number, double from, double until,
                      double segmentDelta, double totalDelta) {
        public double duration(){return until-from;}

        /** Interpolate the endpoints between route samples. A short leg
         * can start and end inside the same 20 Hz sampling interval. */
        public Trace section(Trace route) {
            Trace segment=new Trace();
            Trace.Sample start=route.position((float)from),end=route.position((float)until);
            if(start!=null)segment.points.add(start);
            for(Trace.Sample sample:route.points){
                if(sample.time()>=(float)until)break;
                if(sample.time()>(float)from)segment.points.add(sample);
            }
            if(end!=null && until>from)segment.points.add(end);
            return segment;
        }
    }

    public final List<Row> rows;
    public final Reference comparison;
    public final Trace reference;
    public final double longest;
    public final int mostTimeLost;

    public RaceSplits(Tape tape,RecordBook.Best other,Reference kind) {
        comparison=other==null?Reference.NONE:kind;
        reference=other==null?null:other.trace();
        List<Row> result=new ArrayList<>();
        double from=0,otherFrom=0;
        List<Trace.Split> points=tape.splits();
        boolean finished=tape.state()==Run.State.CLEARED;
        // A long-range last hit while already in the exit area can win
        // on the same tick. Such a run has no independent exit leg.
        boolean combinedFinish=finished && !points.isEmpty()
                && points.get(points.size()-1).time()==(float)tape.duration();
        for(int i=0;i<points.size();i++) {
            // An arc shot can drop two drones on the same simulation tick.
            // Treat these as one playable leg. There is no frame between them.
            int first=i+1;
            while(i+1<points.size() && points.get(i+1).time()==points.get(i).time())i++;
            boolean last=combinedFinish && i+1==points.size();
            double until=last?tape.duration():Math.min(points.get(i).time(),tape.duration());
            double target=reference!=null && i<reference.splits.size()?
                    (last?other.time():reference.splits.get(i).time()):Double.NaN;
            Event event=last && tape.mode()!=Session.PORT?Event.EXIT:Event.OBJECTIVE;
            result.add(new Row(event,first,i+1,from,until,until-from-(target-otherFrom),until-target));
            from=until;
            otherFrom=target;
        }
        if(!combinedFinish){
            double target=finished && other!=null?other.time():Double.NaN;
            result.add(new Row(finished?Event.EXIT:Event.LOSS,0,0,from,tape.duration(),
                    tape.duration()-from-(target-otherFrom),tape.duration()-target));
        }
        rows=List.copyOf(result);
        double length=0,lost=.0005;
        int index=-1;
        for(int i=0;i<rows.size();i++){
            Row row=rows.get(i);
            length=Math.max(length,row.duration());
            if(row.segmentDelta()>lost){lost=row.segmentDelta();index=i;}
        }
        longest=length;
        mostTimeLost=index;
    }

    /** Select the leg in progress rather than the one already completed. */
    public int current(double head){
        // A manual step lands at a double-precision tick. Split stamps use
        // floats, so compare both sides at the same precision.
        for(int i=0;i<rows.size();i++)if((float)head<(float)rows.get(i).until())return i;
        return rows.size()-1;
    }
}
