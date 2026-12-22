package bell;

import bell.game.Run;
import bell.game.Trace;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static java.lang.Math.*;

/** A snapshot of the clocks and their common checkpoints at the finish.
 * A lap can only be replayed if both sides left complete input recordings. */
final class TwinResult {
    record Split(int first,int last,boolean finish,double a,double b) {
        long gap(){return round(a*1000)-round(b*1000);}
        double start(){return min(a,b);}
        String label(){return finish?"END":first==last?Catalog.number(first):first+"-"+last;}
    }
    final TwinRace race;
    final TwinSet.Event event;
    final List<Split> splits;
    final int winner;
    final int biggestSwing;
    final int reversals;
    final String[] tags;
    final Path[] exported=new Path[2];

    TwinResult(TwinRace race,TwinSet.Event event,String[] tags) {
        this.race=race;
        this.event=event;
        this.tags=tags.clone();
        if(!race.done() && !clear(0) && !clear(1))
            throw new IllegalStateException("No finish yet");
        winner=race.done()?race.winner():(clear(0)?0:1);
        List<Split> points=new ArrayList<>();
        List<Trace.Split> a=race.game(0).trace.splits,b=race.game(1).trace.splits;
        int shared=min(a.size(),b.size());
        for(int i=0;i<shared;){
            int first=i;
            // Chained or simultaneous hits are one pass through a checkpoint.
            while(i+1<shared && (a.get(i+1).time()==a.get(i).time() || b.get(i+1).time()==b.get(i).time()))i++;
            points.add(new Split(first+1,i+1,false,
                    a.get(i).time()+race.reaction(0),b.get(i).time()+race.reaction(1)));
            i++;
        }
        if(clear(0)&&clear(1)){
            if(!points.isEmpty()){
                Split last=points.get(points.size()-1);
                if(abs(last.a-time(0))<.0005 && abs(last.b-time(1))<.0005)
                    points.remove(points.size()-1);
            }
            points.add(new Split(shared,shared,true,time(0),time(1)));
        }
        splits=List.copyOf(points);
        long largest=-1,prev=startGap(),leader=signumLong(prev);
        int index=-1,flips=0;
        for(int i=0;i<points.size();i++){
            long d=points.get(i).gap();
            if(abs(d-prev)>largest){
                largest=abs(d-prev);
                index=i;
            }
            if(d!=0){
                if(leader!=0 && leader!=signumLong(d))flips++;
                leader=signumLong(d);
            }
            prev=d;
        }
        reversals=flips;
        biggestSwing=index;
    }

    private static int signumLong(long n){return Long.compare(n,0);}
    long startGap(){return round(race.reaction(0)*1000)-round(race.reaction(1)*1000);}
    boolean clear(int side){return race.game(side).state()==Run.State.CLEARED;}
    double time(int side){return race.time(side);}
    boolean replayable(){return clear(0)&&clear(1)&&race.tape(0)!=null&&race.tape(1)!=null;}
    boolean canSave(int i){return race.live(i)&&clear(i)&&race.tape(i)!=null;}
    boolean saved(){return exported[0]!=null||exported[1]!=null;}
    boolean pending(){return canSave(0)&&exported[0]==null || canSave(1)&&exported[1]==null;}
    String difference(){
        return Catalog.time(abs(round(time(0)*1000)-round(time(1)*1000))*.001);
    }

    /** Separate folders preserve player identity, even in a tie. Retry a
     * failed write only for the lanes that still have no file on disk. */
    void export(Path root) throws IOException{
        for(int i=0;i<2;i++)
            if(canSave(i)&&exported[i]==null)
                exported[i]=RaceExchange.export(race.tape(i),root.resolve("P"+(i+1)));
    }

    TwinRace replay(){
        if(!replayable()) throw new IllegalStateException("Two recordings required");
        return new TwinRace(race.game(0).mode,race.game(0).index,race.tape(0),race.tape(1),
                race.reaction(0),race.reaction(1));
    }
}
