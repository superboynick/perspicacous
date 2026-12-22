package bell;

import bell.game.Commands;
import bell.game.Run;
import bell.game.Trace;
import bell.workshop.MapReplay;

import java.util.BitSet;

import static java.lang.Math.*;

/** Re-simulate a verified custom run. Only a temporary scene changes while scrubbing. */
final class WorkshopReview {
    static final int FORWARD=1, LEFT=2, BACK=4, RIGHT=8, FIRE=16, HOOK=32, DASH=64, POWER=128,
            JUMP=256, SLIDE=512, TURN=1024;
    static final double[] SPEEDS={.25,.5,1,2};
    private final Commands scratch=new Commands();
    private final BitSet presses=new BitSet();
    private final BitSet goals=new BitSet();
    private final int[] buttons;
    final MapReplay tape;
    Session scene;
    int target, speed=2;
    private double fraction;
    boolean playing, changed;

    WorkshopReview(MapReplay tape,int tick) {
        this.tape=tape;
        buttons=new int[tape.ticks()+1];
        for(int i=1;i<buttons.length;i++){
            tape.read(i,scratch);
            buttons[i]=mask(scratch);
            if((buttons[i]&~buttons[i-1])!=0 || scratch.dash || scratch.grapple || scratch.jump)
                presses.set(i);
        }
        for(Trace.Split s:tape.trace().splits)goals.set(round(s.time()*Run.HZ));
        seek(tick);
        rewind();
    }

    private static int mask(Commands c) {
        return (c.forward>0?FORWARD:0) | (c.strafe<0?LEFT:0) | (c.forward<0?BACK:0)
                | (c.strafe>0?RIGHT:0) | (c.fire?FIRE:0) | (c.grapple||c.heldRight?HOOK:0)
                | (c.dash||c.heldShift?DASH:0) | (c.transform?POWER:0)
                | (c.jump||c.heldJump?JUMP:0) | (c.slide?SLIDE:0) | (c.turn?TURN:0);
    }

    static Session at(MapReplay tape,int tick){
        Run simulation=tape.seek(tick);
        // Looking around before the first action is free. Restore that initial
        // aim without pressing a key, moving, or starting the practice clock.
        if(simulation.ticks==0)tape.apply(simulation,new Commands());
        return new Session(simulation);
    }

    private void rewind(){
        scene=at(tape,0);
        changed=true;
    }

    int length(){return tape.ticks();}
    int tick(){return scene.bell.ticks;}
    int keys(){return buttons[tick()];}
    int nextAction(int from){return presses.nextSetBit(from);}
    boolean seeking(){return target!=tick();}

    void seek(int tick){
        playing=false;
        fraction=0;
        target=max(0,min(tick,length()));
    }

    void toggle(){
        if(playing){playing=false;return;}
        if(target==length())seek(0);
        playing=true;
    }

    void changeRate(int delta){speed=max(0,min(SPEEDS.length-1,speed+delta));}

    void jump(boolean seals,boolean forward){
        BitSet stop=seals?goals:presses;
        int index=forward?stop.nextSetBit(target+1):stop.previousSetBit(target-1);
        seek(index<0?(forward?length():0):index);
    }

    /** Pick the nearest point along the path. At crossings prefer the current visit. */
    int nearest(float x,float z){
        var samples=tape.trace().points;
        float best=Float.POSITIVE_INFINITY;
        int step=0;
        for(int i=1;i<samples.size();i++){
            Trace.Sample a=samples.get(i-1), b=samples.get(i);
            float dx=b.x()-a.x(), dz=b.z()-a.z(), len=dx*dx+dz*dz;
            float u=len==0?0:max(0,min(1,((x-a.x())*dx+(z-a.z())*dz)/len));
            float ex=x-a.x()-u*dx, ez=z-a.z()-u*dz;
            float d=ex*ex+ez*ez;
            int t=round((a.time()+u*(b.time()-a.time()))*Run.HZ);
            if(d<best-1e-4f || abs(d-best)<=1e-4f && abs(t-target)<abs(step-target)){
                best=d;
                step=t;
            }
        }
        return step;
    }

    // An expensive backward seek can span several displayed frames. The clock,
    // game view and lit keys all refer to the last step actually simulated.
    void advance(double seconds){
        if(playing && !seeking()){
            fraction+=max(0,min(seconds,.25))*Run.HZ*SPEEDS[speed];
            int move=(int)fraction;
            fraction-=move;
            target=min(length(),target+move);
        }
        if(tick()>target)rewind();
        long start=System.nanoTime();
        int moved=0;
        while(tick()<target){
            tape.apply(scene.bell,scratch);
            scene.step(scratch);
            scene.events.clear();
            changed=true;
            if((++moved&31)==0 && System.nanoTime()-start>5_000_000L)break;
        }
        if(tick()==length())playing=false;
    }
}
