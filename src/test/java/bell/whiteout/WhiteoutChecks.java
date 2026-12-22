package bell.whiteout;

import bell.Alternative;
import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Trace;
import bell.whiteout.Valley.Solid;

import java.util.Arrays;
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

    private static void secondThrow() {
        Whiteout g=new Whiteout(0);
        Commands c=new Commands();
        c.forward=1;
        c.grapple=true;
        ticks(g,c,75);
        check(g.secondThrow(true,"UP","K").contains("UP + K"),"rebound movement and throw");
        ticks(g,c,72);
        c.clear();
        check(g.secondThrow(false,"W","G").contains("left drone"),"second target after vault");
        for(int i=0;i<36;i++) {
            g.player.look(-2.75f/Run.HZ,0);
            g.advance(c);
        }
        check(g.secondThrow(false,"UP","K").contains("Press K"),"second target in throw cone");
        c.grapple=true;
        g.advance(c);
        check(g.secondThrow(false,"W","G")==null,"second throw ends the prompt");
        ticks(g,c,105);
        check(g.count()==2 && g.magnet.catches==2 && g.swarm.hitsTaken==0,"second throw and catch");
        g=new Whiteout(0);
        c.forward=1;
        c.grapple=true;
        ticks(g,c,210);
        check(g.secondThrow(true,"W","G")==null,"no prompt through cover");
    }

    private static void feedback() {
        CombatSight sight=new CombatSight();
        Whiteout g=new Whiteout(0);
        Commands c=new Commands();
        sight.scan(g,71,16/9f);
        check(sight.shot && sight.hurl,"first target should allow both actions");
        g.player.look(.18f,0);
        sight.scan(g,71,16/9f);
        check(!sight.shot && sight.hurl,"a throw has a wider cone");
        g.player.look(-.18f,0);
        check(g.events.isEmpty() && g.ticks==0 && g.magnet.ammo==3,"preview changed the game");
        c.grapple=true;
        ticks(g,c,10);
        sight.scan(g,71,16/9f);
        check(sight.state==CombatSight.State.THROWN && !sight.shot && !sight.hurl,"in-flight cue");
        ticks(g,c,45);
        sight.scan(g,71,16/9f);
        check(sight.state==CombatSight.State.INBOUND && g.magnet.takedowns==1,"return cue");
        ticks(g,c,45);
        sight.scan(g,71,16/9f);
        check(sight.state==CombatSight.State.LOADED && g.magnet.catches==1,"catch cue");

        g=new Whiteout(3);
        sight.scan(g,71,16/9f);
        check(!sight.shot && !sight.hurl,"aim cue should respect overhead timber");

        g=new Whiteout(0);
        c.turn=c.fire=true;
        ticks(g,c,62);
        c.clear();
        sight.scan(g,71,16/9f);
        check(sight.state==CombatSight.State.EMPTY && !sight.shot,"dry weapon cue");
        check(sight.danger>0 && sight.down>.9f,"the scout behind should be winding up");
        c.grapple=true;
        ticks(g,c,98);
        sight.scan(g,71,16/9f);
        check(sight.state==CombatSight.State.REISSUE,"glove reissue cue");
        ticks(g,c,8);
        sight.scan(g,71,16/9f);
        check(sight.danger>0 && !g.swarm.pulses.isEmpty(),"warning lost when the scout fired");
        c.strafe=1;
        ticks(g,c,25);
        sight.scan(g,71,16/9f);
        check(sight.danger==0,"stale warning after a dodge");
    }

    private static void threats() {
        CombatSight sight=new CombatSight();
        Whiteout g=new Whiteout(0);
        Runner p=g.player;
        Swarm.Drone ram=g.swarm.drones.get(2);
        ram.x=ram.aimX=p.x;
        ram.aimZ=p.z;
        ram.z=p.z-5;
        ram.y=p.eyeY();
        ram.charge=Swarm.RAM_TIME;
        g.magnet.mode=g.magnet.ammo=0;
        sight.scan(g,71,16/9f);
        check(sight.shot && !sight.hurl && sight.danger==0,"close pulse on visible ram");
        p.look((float)PI,0);
        sight.scan(g,71,16/9f);
        check(!sight.shot && sight.danger>0 && sight.down>.99f,"unseen ram");
        ram.charge=.02f;
        sight.scan(g,71,16/9f);
        check(sight.danger==0,"ram cannot reach the player");

        // A spread shot can still hit with one side pulse after a small dodge.
        Swarm.Drone heavy=new Swarm.Drone(9,new Valley.Nest(p.x,p.z-7,3,2.55f),g.valley);
        g.swarm.drones.add(heavy);
        heavy.y=heavy.aimY=p.eyeY();
        heavy.aimX=p.x+7*(float)tan(Swarm.SPREAD);
        heavy.aimZ=p.z;
        heavy.warn=.36f;
        sight.scan(g,71,16/9f);
        check(sight.danger>0,"ignored outer pulse");
        p.low=true;
        sight.scan(g,71,16/9f);
        check(sight.danger==0,"slide beneath outer pulse");

        g=new Whiteout(3);
        p=g.player;
        p.look((float)PI,0);
        Swarm.Drone scout=g.swarm.drones.get(0);
        scout.aimX=p.x;
        scout.aimY=p.eyeY();
        scout.aimZ=p.z;
        scout.warn=.1f;
        sight.scan(g,71,16/9f);
        check(sight.danger==0,"warning behind timber");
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
            if(p.y+p.height()<s.bottom+.001f) continue;
            throw new AssertionError(g.title(false)+" tick "+g.ticks+" entered "+s.kind+
                    " near "+s.x+", "+s.z);
        }
    }

    private static void guide(Whiteout g) {
        var shot=g.magnet.sight(false);
        var hurl=g.magnet.sight(true);
        var markers=g.guideMarkers();
        check(shot==g.magnet.sight(false) && hurl==g.magnet.sight(true),"guide changed the aim");
        check(!markers.isEmpty() && markers.size()<=3,"missing or excessive markers");
        if(g.open()) {
            check(markers.size()==1 && markers.get(0).label().equals("OUT")
                    && !markers.get(0).bearingOnly(),"missing exit");
            return;
        }
        int visible=0;
        float nearest=Float.MAX_VALUE, nearestVisible=Float.MAX_VALUE;
        for(var drone:g.swarm.drones) if(drone.alive()) {
            float distance=g.player.dist(drone.x,drone.z);
            if(g.magnet.visible(drone)) {
                visible++;
                nearestVisible=min(nearestVisible,distance);
            }
            nearest=min(nearest,distance);
        }
        check(markers.size()==max(1,min(3,visible)),"wrong number of visible targets");
        float previous=-1;
        for(var marker:markers) {
            var drone=g.swarm.drones.get(Integer.parseInt(marker.label())-1);
            check(drone.alive() && marker.x()==drone.x && marker.z()==drone.z,"stale guide");
            check(marker.bearingOnly()==(visible==0) && marker.bearingOnly()!=g.magnet.visible(drone),
                    "solid marker through cover");
            float distance=g.player.dist(drone.x,drone.z);
            check(distance>=previous,"markers out of order");
            if(previous<0)check(distance==(visible==0?nearest:nearestVisible),"guide missed nearest drone");
            previous=distance;
        }
    }

    private static void gateHints() {
        for (int i=0;i<Whiteout.COUNT;i++) {
            Whiteout g=new Whiteout(i);
            Runner p=g.player;
            Valley v=g.valley;
            for (var drone:g.swarm.drones) g.disable(drone,3,false);
            p.x=v.endX; p.z=v.endZ+7; p.y=v.ground(p.x,p.z);
            clearOfWalls(g);
            check(g.panel(false).hint().equals("Cross the green rescue gate")
                    && g.panel(true).hint().equals("穿过绿灯救援门"),"Wrong hint with a clear gate");
            if (i!=0) continue;
            // The chalet can hide the gate both beside the striped pine and against the wall.
            p.x=40; p.z=33; p.y=v.ground(p.x,p.z);
            clearOfWalls(g);
            check(g.panel(false).hint().contains("SPACE") && g.panel(true).hint().contains("空格"),
                    "Missing tree kick after the last drone");
            p.x=35.3f; p.z=30.7f; p.y=v.ground(p.x,p.z);
            clearOfWalls(g);
            check(g.panel(false).hint().isEmpty(),"Detour flashed during the last hit");
            p.hit=0;
            check(g.panel(false).hint().contains("TAB") && g.panel(true).hint().contains("地图"),
                    "Missing detour at the chalet");
            // A single pine covers the centre, leaving another lane into the gate.
            p.x=21; p.z=11; p.y=v.ground(p.x,p.z);
            clearOfWalls(g);
            check(!v.visible(p.x,p.eyeY(),p.z,v.endX,v.arch.floor+Runner.EYE,v.endZ)
                    && g.panel(false).hint().equals("Cross the green rescue gate"),
                    "Narrow obstruction hid the open side of the gate");
            guide(g);
        }
    }

    private static void routes() {
        int chains=0;
        CombatSight sight=new CombatSight();
        for(int i=0;i<Whiteout.COUNT;i++) {
            guide(new Whiteout(i));
            for(boolean walking : new boolean[]{false,true}) {
                int[] frames={0};
                Consumer<Alternative> frame=a -> {
                    Whiteout current=(Whiteout)a;
                    check(++frames[0]==a.ticks,"input recording skipped a tick");
                    clearOfWalls(current);
                    guide(current);
                    sight.scan(current,71,16/9f);
                    check(sight.danger>=0 && sight.danger<=1,"invalid danger meter");
                    if (sight.danger>0)
                        check(abs(hypot(sight.side,sight.down)-1)<.001,"invalid warning direction");
                    if(walking && a.ticks==Run.HZ) {
                        check(current.count()==0 && current.tool()==Magnet.SPARK
                                && current.magnet.catches==1,"lost starter did not recover");
                    }
                };
                Whiteout g=walking ? WhiteoutPilot.walk(i,frame) : WhiteoutPilot.play(i,frame);
                Whiteout plain=walking ? WhiteoutPilot.walk(i,a->{}) : WhiteoutPilot.play(i,a->{});
                check(g.trace.points.equals(plain.trace.points) && g.trace.splits.equals(plain.trace.splits)
                        && g.events.equals(plain.events),"guide changed the run");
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

    /** Flood the standing route, including the map edges. Low logs and aid
     * crates vault automatically. The slide passages are treated as walls. */
    private static void connected(Valley v) {
        final int resolution=10;
        int w=(int)(v.width-2)*resolution+3, h=(int)(v.depth-2)*resolution+3;
        boolean[] open=new boolean[w*h];
        for(int z=1;z<h-1;z++) Arrays.fill(open,z*w+1,z*w+w-1,true);
        for(Solid s : v.solids) {
            if(s.kind==Valley.Kind.LOG || s.kind==Valley.Kind.CASE || s.kind==Valley.Kind.ARCH) continue;
            float r=(float)hypot(s.halfX,s.halfZ)+1;
            int left=max(1,(int)((s.x-1-r)*resolution));
            int right=min(w-2,(int)((s.x+r)*resolution));
            int near=max(1,(int)((s.z-1-r)*resolution));
            int far=min(h-2,(int)((s.z+r)*resolution));
            for(int z=near;z<=far;z++) for(int x=left;x<=right;x++) {
                float px=1+(x-1)/(float)resolution,pz=1+(z-1)/(float)resolution;
                if(s.gap(px,pz)<.38f) open[z*w+x]=false;
            }
        }
        int[] queue=new int[open.length], steps={-w,w,-1,1};
        int start=(1+round((v.startZ-1)*resolution))*w+1+round((v.startX-1)*resolution);
        check(open[start],"invalid start on "+v.title);
        queue[0]=start;
        open[start]=false;
        int tail=1;
        for(int head=0;head<tail;head++) for(int step : steps) {
            int next=queue[head]+step;
            if(!open[next]) continue;
            open[next]=false;
            queue[tail++]=next;
        }
        for(boolean remaining : open) if(remaining) throw new AssertionError("isolated ground on "+v.title);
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
        secondThrow();
        feedback();
        threats();
        timber();
        aid();
        gateHints();
        for(int i=0;i<Whiteout.COUNT;i++) connected(Valley.map(i));
        routes();
        collisions(48);
    }

    public static void main(String[] args) {
        verify();
        if(args.length>0 && args[0].equals("--stress")) collisions(6500);
        System.out.println("WHITEOUT passed. Six speed routes and six keyboard routes verified.");
    }
}
