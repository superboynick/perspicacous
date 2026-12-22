package bell;

import bell.game.Commands;

import java.util.List;

/** One segment on identical starting conditions. The two players do not
 * inherit the different inventories or speeds of two dissimilar routes. */
final class TwinDrill {
    final TwinRace recording;
    final Practice seed;
    final int side;
    final double goal;

    TwinDrill(TwinRace source,int side){
        if(source.live(0)||source.live(1))throw new IllegalArgumentException("Choose a replay lane");
        this.side=side;
        recording=source;
        Tape tape=source.tape(side);
        List<RaceSplits.Row> legs=new RaceSplits(tape,null,RaceSplits.Reference.NONE).rows;
        // Pausing on the impact itself should reproduce that shot. After
        // one more physics step the following leg becomes the active one.
        float head=(float)source.game(side).time();
        int pick=0;
        while(pick+1<legs.size() && head>(float)legs.get(pick).until())pick++;
        var row=legs.get(pick);
        seed=new Practice(tape,row.from(),row);
        goal=actual(tape,row.until())-seed.from();
        if(goal<=0)throw new IllegalStateException("Empty segment");
    }

    /** A rider can be holding jump across a gate. Continuing the hold at
     * the countdown must not inject a second jump press into the new leg. */
    Commands continuedJump(Session start){
        if(start.mode!=Session.PORT||start.other.ticks==0)return null;
        Commands keys=new Commands();
        recording.tape(side).inputs().read(start.other.ticks,keys);
        return keys.heldJump?keys:null;
    }

    static double actual(Tape tape,double point){
        Tape.InputTrack trace=tape.inputs();
        int lo=1,hi=trace.ticks();
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            if((float)trace.timeAt(mid)<(float)point)lo=mid+1;
            else hi=mid;
        }
        return trace.timeAt(lo);
    }

    String target(boolean zh){
        RaceSplits.Row r=seed.leg();
        if(r.event()==RaceSplits.Event.EXIT)return zh?"冲线":"FINISH";
        int mode=recording.game(side).mode;
        int n=r.number();
        if(mode==Session.PORT)return (zh?"计时门 ":"GATE ")+n;
        // Progress is by count. Either opponent may pick a different target.
        if(mode==Session.SNOW)return zh?"累计 "+n+" 架":n+(n==1?" DRONE":" DRONES");
        return zh?"累计 "+n+" 枚":n+(n==1?" SEAL":" SEALS");
    }
}
