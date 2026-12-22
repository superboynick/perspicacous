package bell.whiteout;

import bell.Alternative;
import bell.game.Commands;
import bell.game.Run;
import bell.game.Runner;
import bell.whiteout.Swarm.Drone;
import bell.whiteout.Valley.Solid;

import java.util.Arrays;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static java.lang.Math.*;

/**
 * A headless playthrough. The pilot can only turn its view and send ordinary
 * controls. A private walking graph is sampled from the oriented solids for
 * steering. The simulation itself never uses the graph or test waypoints.
 */
public final class WhiteoutPilot {
    private final Whiteout game;
    private final Commands c=new Commands();
    private final Runner p;
    private final Valley v;
    private final boolean walk;
    private final int cols,rows;
    private final boolean[] clear;
    private final int[] parent,queue;
    private final int[] edge;
    private int objective;
    private Drone focused;
    private float destX,destZ, yawRate;
    private float pathX,pathZ;
    private int nextPlan, change, reaction;

    private WhiteoutPilot(int index,boolean walk) {
        game=new Whiteout(index);
        this.walk=walk;
        p=game.player;
        v=game.valley;
        cols=(int)v.width;
        rows=(int)v.depth;
        clear=new boolean[cols*rows];
        parent=new int[clear.length];
        queue=new int[clear.length];
        edge=new int[]{-cols,1,-1,cols,-cols-1,-cols+1,cols-1,cols+1};
        for(int z=2;z<rows-1;z++) for(int x=2;x<cols-1;x++)
            clear[z*cols+x]=walkable(x,z,.93f);
        objective=-1;
    }

    private boolean walkable(float x,float z,float radius) {
        for(Solid s : v.solids) {
            if(s.kind==Valley.Kind.LOG || s.kind==Valley.Kind.CASE || s.kind==Valley.Kind.ARCH) continue;
            if(!walk && s.kind==Valley.Kind.SLIT) continue;
            if(s.gap(x,z)<radius) return false;
        }
        return true;
    }

    private int nearest(float x,float z) {
        int target=0;
        double best=Double.POSITIVE_INFINITY;
        for(int i=0;i<clear.length;i++) {
            if(!clear[i]) continue;
            float a=x-i%cols,b=z-i/cols;
            float distance=a*a+b*b;
            if(distance<best) {
                best=distance;
                target=i;
            }
        }
        return target;
    }

    private boolean line(int n) {
        float x=n%cols-p.x, z=n/cols-p.z;
        int steps=(int)ceil(hypot(x,z)*1.5);
        for(int i=1;i<=steps;i++) {
            if(!walkable(p.x+x*i/steps,p.z+z*i/steps,.68f)) return false;
        }
        return true;
    }

    private void route() {
        int start=nearest(p.x,p.z), end=nearest(destX,destZ);
        Arrays.fill(parent,-1);
        parent[start]=start; queue[0]=start;
        int tail=1;
        for(int head=0;head<tail && parent[end]<0;head++) {
            int here=queue[head];
            for(int d : edge) {
                int there=here+d;
                if(!clear[there] || parent[there]>=0) continue;
                parent[there]=here; queue[tail++]=there;
            }
        }
        if(parent[end]<0) throw new AssertionError("No route on "+game.title(false)+" to "+destX+","+destZ);
        int step=end;
        while(step!=start && (p.dist(step%cols,step/cols)>15 || !line(step))) {
            if(parent[step]==start) break;
            step=parent[step];
        }
        pathX=step%cols;
        pathZ=step/cols;
        nextPlan=game.ticks+9;
    }

    private static float angle(float x,float z) { return (float)atan2(x,-z); }
    private static float wrap(float a) { return (float)IEEEremainder(a,PI*2); }
    private static float clamp(float q,float r) { return max(-r,min(q,r)); }

    private Drone homeIn() {
        if(focused!=null && focused.alive() && game.magnet.visible(focused)
                && p.dist(focused.x,focused.z)<37) return focused;
        Drone result=null;
        float best=Float.MAX_VALUE;
        for(Drone d : game.swarm.drones) {
            if(!d.alive()) continue;
            float dist=p.dist(d.x,d.z);
            if(dist>33) continue;
            float delta=abs(wrap(angle(d.x-p.x,d.z-p.z)-p.yaw));
            if(delta>1.4f && d.id!=objective && dist>6) continue;
            float score=dist+delta*9+(d.id==objective?-7:0);
            if(score<best && game.magnet.visible(d)) {
                result=d; best=score;
            }
        }
        return result;
    }

    private void advance(BiConsumer<Alternative,Commands> beforeTick) {
        if(walk && game.ticks<Run.HZ) {
            // Discard the starter weapon away from the first encounter, turn
            // back and wait with empty hands. The game must recover on its own.
            c.clear();
            c.turn=game.ticks==0 || game.ticks==54;
            c.grapple=game.ticks==0;
            if(beforeTick!=null)beforeTick.accept(game,c);
            game.advance(c);
            return;
        }
        if(objective<0 || objective<game.total() && !game.swarm.drones.get(objective).alive()) {
            do objective++; while(objective<game.total() && !game.swarm.drones.get(objective).alive());
            change=game.ticks;
            nextPlan=game.ticks;
        }
        if(game.ticks-change>10*Run.HZ)
            throw new AssertionError("Stuck on "+game.title(false)+" objective "+objective+
                    " at "+p.x+","+p.y+","+p.z+" via "+pathX+","+pathZ);
        if(game.open()) {
            destX=v.endX; destZ=v.endZ;
        } else {
            Drone next=game.swarm.drones.get(objective);
            destX=next.x; destZ=next.z;
        }
        if(game.ticks>=nextPlan || p.dist(pathX,pathZ)<1.4f) route();

        float direction=angle(pathX-p.x,pathZ-p.z);
        float pitch=0, yaw=direction;
        Drone last=focused;
        focused=homeIn();
        if(focused!=last) reaction=game.ticks+33;
        if(focused!=null) {
            yaw=angle(focused.x-p.x,focused.z-p.z);
            pitch=(float)atan2(focused.y-p.eyeY(),max(1,p.dist(focused.x,focused.z)));
        }
        float desired=walk ? clamp(wrap(yaw-p.yaw)*.11f,.014f)
                : clamp(wrap(yaw-p.yaw)*.146f,.072f);
        yawRate+=clamp(desired-yawRate,walk ? .004f : .012f);
        p.look(yawRate,clamp((pitch-p.pitch)*.19f,.057f));
        c.clear();
        c.forward=(float)cos(direction-p.yaw);
        c.strafe=(float)sin(direction-p.yaw);
        if(!game.open() && p.dist(destX,destZ)<1.8f) c.strafe=c.forward=0;
        boolean crossing=game.movement.nearBeam(5.9f);
        if(walk) {
            // Eight keyboard directions, frequent pauses and a 275 ms delay
            // per new target. Shoot early, including some misses. No special
            // moves, item recall or manual throws after the opening discard.
            c.forward=abs(c.forward)>.383f ? signum(c.forward) : 0;
            c.strafe=abs(c.strafe)>.383f ? signum(c.strafe) : 0;
            if(game.ticks%108<42 && !crossing) c.forward=c.strafe=0;
            if(game.ticks>=reaction && focused!=null && game.magnet.recovery<=0) {
                c.fire=game.magnet.sight(false)!=null
                        || abs(wrap(yaw-p.yaw))<.32f && abs(p.pitch-pitch)<.13f;
            }
            if(beforeTick!=null)beforeTick.accept(game,c);
            game.advance(c);
            return;
        }
        c.slide=crossing;
        if(!crossing && !game.movement.nearBeam(16) && p.grounded && p.dist(pathX,pathZ)>10) {
            c.dash=p.dashCooldown<=0;
            c.jump=game.movement.spring()!=null;
        }
        if(focused!=null && game.magnet.recovery<=0) {
            Drone shot=game.magnet.sight(false);
            boolean shouldThrow=focused.hp>1 || game.magnet.ammo<=1 || game.disabled%3==1;
            boolean throwing=false;
            for(Magnet.Tool tool : game.magnet.tools)
                if(tool.thrown && tool.target==focused) throwing=true;
            if(!throwing && shouldThrow && game.magnet.mode!=0 && game.magnet.sight(true)==focused)
                c.grapple=true;
            else if(!throwing && shot==focused) c.fire=true;
            if(game.magnet.returning==null && game.magnet.mode==0) c.transform=true;
        }
        if(beforeTick!=null)beforeTick.accept(game,c);
        game.advance(c);
    }

    private static Whiteout play(int index, Consumer<Alternative> frame,boolean walk,
                                 BiConsumer<Alternative,Commands> beforeTick) {
        WhiteoutPilot pilot=new WhiteoutPilot(index,walk);
        while(!pilot.game.ended()) {
            pilot.advance(beforeTick);
            frame.accept(pilot.game);
        }
        return pilot.game;
    }

    public static Whiteout play(int index,BiConsumer<Alternative,Commands> beforeTick,Consumer<Alternative> frame) {
        return play(index,frame,false,beforeTick);
    }
    public static Whiteout play(int index,Consumer<Alternative> frame) { return play(index,frame,false,null); }
    public static Whiteout play(int index) { return play(index,frame -> frame.events.clear()); }
    static Whiteout walk(int index, Consumer<Alternative> frame) { return play(index,frame,true,null); }

    public static void main(String[] args) {
        boolean walk=args.length>0 && args[0].equals("--walk");
        for(int i=0;i<Whiteout.COUNT;i++) {
            Whiteout g=walk ? walk(i,f -> f.events.clear()) : play(i);
            System.out.printf("%s  %-7s  %6.3fs  %2d/%d  shots %d throws %d catches %d jets %d "+
                    "springs %d vaults %d slides %d gates %d hits %d%n",
                    g.title(false),g.state,g.time(),g.count(),g.total(),g.magnet.shots,g.magnet.throwsMade,
                    g.magnet.catches,g.movement.jets,g.movement.leaps,g.movement.vaults,g.movement.slides,
                    g.movement.tunnels,g.swarm.hitsTaken);
            if(g.state!=Run.State.CLEARED || g.trace.splits.size()!=g.total())
                throw new AssertionError("Pilot failed on "+g.title(false));
        }
    }
}
