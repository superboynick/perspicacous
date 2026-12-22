package bell.whiteout;

import bell.Alternative;
import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Trace;
import bell.whiteout.Valley.Solid;

import java.util.Random;
import java.util.function.Consumer;

import static java.lang.Math.*;

/** Real input scenarios, route and collision invariants, no window or save data. */
public final class WhiteoutChecks {
    private static void check(boolean condition,String problem) {
        if(!condition) throw new AssertionError(problem);
    }

    private static void ticks(Whiteout g,Commands c,int n) {
        for(int i=0;i<n;i++) g.advance(c);
    }

    private static int count(Whiteout g,Cue.Kind kind) {
        int total=0;
        for(Cue e : g.events) if(e.kind()==kind) total++;
        return total;
    }

    private static void clockAndDanger() {
        Whiteout g=new Whiteout(0);
        Commands c=new Commands();
        c.turn=true;
        ticks(g,c,240);
        check(g.state==Run.State.READY && g.time()==0 && g.trace.points.isEmpty(),"clock started early");
        check(abs(g.player.yaw)>3,"turn input was lost before the start");
        c.turn=true;
        c.forward=1;
        g.advance(c);
        c.clear();
        ticks(g,c,10*Run.HZ);
        check(g.state==Run.State.LOST && g.player.hearts==0,"a stationary target should lose");
        check(count(g,Cue.Kind.HURT)==3 && count(g,Cue.Kind.DEATH)==1,"damage or death repeated");
        int frozen=g.ticks;
        c.fire=true;
        ticks(g,c,90);
        check(g.ticks==frozen && g.count()==0,"input continued after the run");
    }

    private static void combat() {
        Commands c=new Commands();
        Whiteout g=new Whiteout(0);
        c.grapple=true;
        g.advance(c);
        check(g.tool()==0 && g.count()==0,"throw should be in flight");
        ticks(g,c,90);
        check(g.count()==1 && g.magnet.takedowns==1 && g.magnet.catches==1
                && g.magnet.ammo==3,"hit should pull a fresh replacement");

        g=new Whiteout(0);
        c.fire=true;
        g.advance(c);
        check(g.count()==1 && g.magnet.ammo==2,"opening shot missed");
        c.clear();
        c.transform=true;
        ticks(g,c,90);
        check(g.magnet.manualCatches==1 && g.magnet.ammo==3,"manual recall failed");

        g=new Whiteout(0);
        c.turn=true;
        for(int i=0;i<3;i++) {
            c.fire=true;
            g.advance(c);
            c.clear();
            ticks(g,c,25);
        }
        check(g.count()==0 && g.tool()==Magnet.SPARK && g.magnet.ammo==0,"empty tool should remain");
        c.fire=true;
        g.advance(c);
        check(g.tool()==0 && g.magnet.throwsMade==1,"a fresh click should throw the empty tool");
        c.clear();
        ticks(g,c,110);
        check(g.tool()==Magnet.SPARK && g.magnet.ammo==3,"empty hands did not recover");

        g=new Whiteout(3);
        c.fire=true;
        g.advance(c);
        check(g.count()==0 && count(g,Cue.Kind.IMPACT)==1,"shot passed through overhead timber");
    }

    private static void timber() {
        for(int index : new int[]{1,3}) {
            Whiteout standing=new Whiteout(index), sliding=new Whiteout(index);
            Commands c=new Commands();
            c.forward=1;
            ticks(standing,c,240);
            check(standing.movement.nearBeam(.5f) && standing.movement.tunnels==0,
                    "walked through a low beam");
            for(int i=0;i<240;i++) {
                c.slide=i>=100 && i<137;
                c.jump=sliding.movement.underBeam;
                sliding.advance(c);
                clearOfWalls(sliding);
            }
            check(sliding.player.z<standing.player.z-8 && !sliding.player.low
                    && sliding.movement.tunnels==1,"failed to clear and stand after a slide");
        }
    }

    private static void aid() {
        Whiteout g=new Whiteout(0);
        Commands c=new Commands();
        c.forward=1;
        g.advance(c);
        c.clear();
        for(int i=0;i<5*Run.HZ && g.player.hearts==3;i++) g.advance(c);
        check(g.player.hearts==2,"scout failed to shoot");
        c.forward=1;
        for(int i=0;i<400 && g.player.z>58.4f;i++) g.advance(c);
        check(g.movement.vaults==1,"low log stopped a run");
        c.forward=0;
        c.strafe=1;
        for(int i=0;i<420 && g.player.x<54;i++) g.advance(c);
        check(g.player.hearts==3 && count(g,Cue.Kind.SEAL)==1,"aid crate was not consumed");
        c.clear();
        ticks(g,c,600);
        check(count(g,Cue.Kind.SEAL)==1,"single-use aid applied twice");
    }

    private static void clearOfWalls(Whiteout g) {
        Runner p=g.player;
        Valley v=g.valley;
        check(p.x>=1 && p.x<=v.width-1 && p.z>=1 && p.z<=v.depth-1
                && p.y>=v.ground(p.x,p.z)-.001f && p.speed<30,"invalid pose or velocity");
        for(Solid s : v.solids) {
            if(p.y>=s.top-.06f || s.gap(p.x,p.z)>=.379f) continue;
            if(s.kind==Valley.Kind.SLIT && p.low && p.y+p.height()<s.floor+1.361f) continue;
            throw new AssertionError(g.title(false)+" tick "+g.ticks+" entered "+s.kind+
                    " near "+s.x+", "+s.z);
        }
    }

    private static void routes() {
        int chains=0;
        for(int i=0;i<Whiteout.COUNT;i++) {
            for(boolean walking : new boolean[]{false,true}) {
                int[] frames={0};
                Consumer<Alternative> frame=a -> {
                    Whiteout current=(Whiteout)a;
                    check(++frames[0]==a.ticks,"input recording skipped a tick");
                    clearOfWalls(current);
                    if(walking && a.ticks==Run.HZ) {
                        check(current.count()==0 && current.tool()==Magnet.SPARK
                                && current.magnet.catches==1,"lost starter did not recover");
                    }
                };
                Whiteout g=walking ? WhiteoutPilot.walk(i,frame) : WhiteoutPilot.play(i,frame);
                check(g.state==Run.State.CLEARED && g.open() && g.count()==g.total(),
                        "route incomplete on "+g.title(false));
                check(count(g,Cue.Kind.WIN)==1 && count(g,Cue.Kind.EXIT)==1
                        && count(g,Cue.Kind.BREAK)==g.total(),"award count is wrong");
                check(g.trace.splits.size()==g.total() && g.trace.position((float)g.time())!=null,
                        "missing splits or final trace point");
                boolean[] seen=new boolean[g.total()];
                float last=0;
                for(Trace.Split split : g.trace.splits) {
                    check(!seen[split.seal()] && split.time()>=last,"duplicate or unordered split");
                    seen[split.seal()]=true;
                    last=split.time();
                }
                if(walking) {
                    check(g.movement.leaps==0 && g.movement.jets==0 && g.movement.slides==0
                            && g.magnet.manualCatches==0,"walking route depended on special controls");
                } else {
                    check(g.time()<g.target(),"no S route on "+g.title(false));
                    check(count(g,Cue.Kind.CHARGED)==g.movement.leaps
                            && count(g,Cue.Kind.BOOST)==g.magnet.catches,"wrong sound mapping");
                    chains+=g.magnet.arcChains;
                }
            }
        }
        check(chains>0,"no route exercised ARC chaining");
    }

    private static void collisions(int attempts) {
        Random random=new Random(503);
        for(int run=0;run<attempts;run++) {
            Whiteout g=new Whiteout(run%Whiteout.COUNT);
            Commands c=new Commands();
            for(int i=0;i<1800 && !g.ended();i++) {
                if(i%60==0) {
                    c.forward=random.nextBoolean() ? 1 : 0;
                    c.strafe=random.nextInt(3)-1;
                }
                c.slide=i%200<43;
                c.jump=random.nextFloat()<.015;
                c.dash=random.nextFloat()<.019;
                c.heldJump=random.nextFloat()<.15;
                c.heldRight=random.nextBoolean();
                c.fire=random.nextFloat()<.09;
                c.grapple=random.nextFloat()<.005;
                g.player.look(random.nextFloat(-.09f,.09f),random.nextFloat(-.023f,.023f));
                g.advance(c);
                clearOfWalls(g);
                g.events.clear();
            }
        }
    }

    public static void verify() {
        clockAndDanger();
        combat();
        timber();
        aid();
        routes();
        collisions(48);
    }

    public static void main(String[] args) {
        verify();
        if(args.length>0 && args[0].equals("--stress")) collisions(6500);
        System.out.println("WHITEOUT passed. Six speed routes and six keyboard routes verified.");
    }
}
