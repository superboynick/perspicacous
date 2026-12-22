package bell;

import bell.breakline.Breakline;
import bell.game.Cue;

import java.util.Arrays;
import static bell.OpeningInput.*;
import static bell.Session.*;
import static bell.game.Cue.Kind.*;

/** Reproduce the table in docs/START.md without creating a window. */
public final class OpeningTimings {
    private static final int NEVER=5000;
    private final OpeningInput keys=new OpeningInput(new Options());
    private final int[] first=new int[Cue.Kind.values().length];
    private Session game;
    private int now;

    private void start(int mode){
        game=Catalog.start(mode,0);
        now=0;
        keys.reset();
        Arrays.fill(first,0);
    }

    private void advance(int mask,int steps){
        keys.read(game,mask,steps);
        for(int i=0;i<steps;i++){
            keys.step(game);
            now++;
            for(Cue cue:game.events){
                int kind=cue.kind().ordinal();
                if(first[kind]==0)first[kind]=(int)Math.round(game.time()*120);
            }
            game.events.clear();
        }
    }

    private int split(int n){
        if(game.trace.splits.size()<n)throw new AssertionError("Missed objective "+n);
        return Math.round(game.trace.splits.get(n-1).time()*120);
    }

    // Delay is the onset of key b relative to key a, in 120 Hz steps.
    private int pair(int a,int b,int delay){
        return (now>=Math.max(0,-delay)?a:0)|(now>=Math.max(0,delay)?b:0);
    }

    private int approach(int mode,int offset){
        start(mode);
        while(now<200){
            int mask=mode==BELL?pair(G,F,offset):pair(W,G,offset);
            advance(mask,2);
            if(mode==BELL && !game.trace.splits.isEmpty())break;
            if(mode==SNOW && first[LAND.ordinal()]!=0)break;
        }
        if(mode==BELL && (game.bell.grapples!=1 || first[SEAL.ordinal()]!=split(1)))
            throw new AssertionError("Hook");
        if(mode==SNOW && (first[BREAK.ordinal()]!=split(1) || split(1)>=first[BOOST.ordinal()]
                || first[BOOST.ordinal()]>=first[JUMP.ordinal()] || first[JUMP.ordinal()]>=first[LAND.ordinal()]))
            throw new AssertionError("Vault");
        return split(1);
    }

    private int secondGate(int stride,int stagger){
        start(PORT);
        while(game.trace.splits.size()<2 && now<850)advance(pair(W,SPACE,stagger),stride);
        if(game.trace.splits.size()!=2)throw new AssertionError("Missed gate two");
        return now;
    }

    private int course(int stride,int stagger,int change,int brake){
        start(PORT);
        int stop=NEVER;
        while(now<1400 && now<stop+180){
            int mask=now<change?pair(W,SPACE,stagger):now<stop+brake?W|D:0;
            advance(mask,stride);
            if(game.trace.splits.size()==3 && stop==NEVER)stop=now;
        }
        var port=(Breakline)game.other;
        if(port.gates!=3 || port.falls!=0 || port.resets!=0 || port.dashes!=0 ||
                !game.player.grounded || game.player.speed>.01f)
            throw new AssertionError("Stop failed at "+stride+"/"+stagger+"/"+change+"/"+brake);
        return split(3);
    }

    private void check(){
        int cue=secondGate(2,0);
        System.out.println("offset_ms,bell_seal,snow_hit,snow_catch,snow_vault,snow_land,port_third_gate");
        for(int delay=-18;delay<=18;delay+=6){
            int bell=approach(BELL,delay), snow=approach(SNOW,delay);
            System.out.printf("%d,%d,%d,%d,%d,%d,%d%n",delay*1000/120,bell,snow,
                    first[BOOST.ordinal()],first[JUMP.ordinal()],first[LAND.ordinal()],
                    course(2,0,cue+delay,18));
        }
        int count=0;
        for(int stride=1;stride<=4;stride++){
            // Test 50 ms spacing at 120 Hz, plus every input frame at 60, 40 and 30 Hz.
            int step=stride==1?6:stride;
            for(int start=-18;start<=18;start++){
                if(start%step!=0)continue;
                int display=secondGate(stride,start);
                for(int delay=-18;delay<=48;delay++){
                    if(delay%step!=0)continue;
                    for(int brake=0;brake<=36;brake+=(stride==4?4:6)){
                        course(stride,start,display+delay,brake);
                        count++;
                    }
                }
            }
        }
        if(count!=8733)throw new AssertionError(count);
        System.err.printf("%d two-key trials stopped safely after gate 3.%n",count);
    }

    public static void main(String[] args){
        new OpeningTimings().check();
    }
}
