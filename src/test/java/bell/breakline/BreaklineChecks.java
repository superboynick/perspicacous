package bell.breakline;

import bell.game.Commands;
import bell.game.Run;
import bell.game.Runner;

import static bell.breakline.BreaklinePilot.Pace.*;
import static bell.breakline.Course.*;
import static java.lang.Math.*;

/** Input-only regression checks. No renderer, native window or save data needed. */
public final class BreaklineChecks {
    private BreaklineChecks() {}

    public static void main(String[] args) {
        run();
        if (args.length>0 && args[0].equals("--jump-sweep")) {
            int samples=0;
            for (int index=0;index<Breakline.COUNT;index++) samples+=checkGaps(index,true);
            System.out.printf("Checked %d jump timings on all gaps with running, sliding and bursts.%n",samples);
        }
    }

    public static void run() {
        int variants=0, checkpoints=0;
        for (int index=0;index<Breakline.COUNT;index++) {
            Course course=Course.build(index);
            int all=0;
            for (int i=0;i<course.legs.size();i++)
                if (course.legs.get(i).detourA!=null) all |= 1<<i;
            // Each bit makes one independent choice of a dry bypass.
            for (int mask=all;;mask=(mask-1)&all) {
                checkRoute(index,mask,COAST);
                checkRoute(index,mask,SPRINT);
                variants++;
                if (mask==0) break;
            }
            checkRoute(index,0,KEYS);
            checkRestarts(index,false);
            checkRestarts(index,true);
            checkGaps(index,false);
            checkpoints+=course.legs.size();
        }
        checkMiss(false);
        checkMiss(true);
        checkPost();
        checkDismount(1);
        checkDismount(2);
        checkEdges();
        checkFirstJump(false);
        checkFirstJump(true);
        System.out.printf("Breakline passed %d route combinations at both speeds, %d keyboard runs, " +
                "%d checkpoint starts on both lines, 762 held jumps, missed gates, turns, drops and dismounts.%n",
                variants,Breakline.COUNT,checkpoints);
    }

    private static void require(Breakline r, boolean ok, String reason) {
        if (!ok) throw new AssertionError(r.title(false)+" at tick "+r.ticks+" after gate "+r.gates
                +" ("+r.player.x+", "+r.player.y+", "+r.player.z+") "+reason);
    }

    private static void checkRoute(int index,int mask,BreaklinePilot.Pace pace) {
        int[] previous={0,0};
        boolean[] crossing={false,false};
        Breakline r=BreaklinePilot.drive(index,mask,pace,frame->{
            Breakline game=(Breakline)frame;
            Runner p=game.player;
            require(game,++previous[0]==game.ticks,"lost tick");
            require(game,game.gates==previous[1] || game.gates==previous[1]+1,"skipped gate");
            previous[1]=game.gates;
            require(game,game.trace.splits.size()==game.gates,"wrong split count");
            require(game,game.markers.size()==(game.ended()?0:1),"stale target");
            require(game,Float.isFinite(p.x+p.y+p.z+p.speed+p.eye+game.roll+game.lead()),"non-finite pose");
            require(game,p.charge>=0 && p.charge<=1,"invalid charge");
            for(int i=0;i<game.gateCount();i++) {
                Span gate=game.course.legs.get(i).gate;
                if (p.eyeY()<gate.a.y() || p.y>gate.a.y()+4.8f) continue;
                float d=abs(gate.along(p.x,p.z)), side=abs(gate.side(p.x,p.z));
                if (d<.59f && abs(side-5.82f)<.69f)
                    require(game,false,"route intersects post "+(i+1)+" on mask "+mask+" "+pace);
            }
            if(index==4 && p.dist(90,127)<1.5f) {
                if (p.y<12 && game.grinding()) crossing[0]=true;
                if (p.y>26 && p.grounded) crossing[1]=true;
            }
        });
        require(r,r.state==Run.State.CLEARED && r.gates==r.gateCount(),"unfinished");
        require(r,r.falls==0 && r.resets==0,"route needed recovery");
        require(r,abs(r.lead()-(r.target()-r.time()))<.001,"wrong finish delta");
        int rails=0,walls=0,fans=0;
        for(int i=0;i<r.gateCount();i++) {
            require(r,r.trace.splits.get(i).seal()==i,"split sequence");
            Leg leg=r.course.legs.get(i);
            if ((mask&(1<<i))!=0) continue;
            if (leg.kind==Kind.RAIL) rails++;
            if (leg.kind==Kind.WALL) walls++;
            if (leg.kind==Kind.LIFT) fans++;
        }
        require(r,r.rides==rails && r.walls==walls && r.launches==fans,"wrong branch");
        if (index==4 && mask==0)
            require(r,crossing[0] && crossing[1],"the two levels of the viaduct did not stay separate");
        if (pace==SPRINT && mask==0) require(r,r.time()<=r.target(),"S line out of reach");
        if (pace==KEYS) require(r,r.dashes==0 && r.slides==0,"unexpected advanced input");
        int end=r.ticks;
        Commands after=new Commands();
        after.forward=1;
        after.transform=true;
        r.advance(after);
        require(r,r.ticks==end && r.state==Run.State.CLEARED,"finish is not final");
    }

    private static void checkRestarts(int index,boolean outer) {
        BreaklinePilot pilot=new BreaklinePilot(index,outer?-1:0,outer?COAST:KEYS);
        Breakline r=pilot.run;
        Commands input=new Commands();
        r.advance(input);
        require(r,r.ticks==0 && r.state==Run.State.READY,"idle starts the clock");
        turnTwice(r);
        require(r,r.ticks==0,"looking around starts the clock");
        for (int n=0;n<r.gateCount();n++) {
            Leg leg=r.course.legs.get(n);
            input.clear();
            input.transform=true;
            int before=r.ticks;
            r.advance(input);
            require(r,r.ticks==before+1 && !input.transform && r.resets==n+1,"manual recovery");
            checkSpawn(r,n);
            turnTwice(r);
            // Leave the slab in an open direction, then let the game recover.
            int falls=r.falls;
            r.player.look(openWater(r,leg)-r.player.yaw,0);
            input.forward=1;
            for (int i=0;i<3*Run.HZ && r.falls==falls;i++) r.advance(input);
            require(r,r.falls==falls+1,"no automatic fall recovery");
            checkSpawn(r,n);
            input.clear();
            for (int i=0;i<Run.HZ;i++) r.advance(input);
            checkSpawn(r,n);
            // Approach slowly from rest with brief taps, then release before running.
            for (int i=0;i<60;i++) {
                input.forward=i%12<5?1:0;
                r.advance(input);
            }
            require(r,r.player.speed<.01f && r.player.dist(leg.a.x(),leg.a.z())>.5f,"slow start");
            int start=r.ticks;
            while (!r.ended() && r.gates==n && r.ticks-start<10*Run.HZ) pilot.step();
            require(r,r.gates==n+1 && r.falls==falls+1,"stuck after checkpoint");
        }
        require(r,r.state==Run.State.CLEARED && r.dashes==0,"recovery run did not finish");
    }

    private static void turnTwice(Breakline r) {
        float yaw=r.player.yaw;
        Commands in=new Commands();
        for (int i=0;i<2;i++) {
            in.turn=true;
            r.advance(in);
            float error=(float)IEEEremainder(r.player.yaw-yaw-(i+1)*PI,2*PI);
            require(r,abs(error)<.0001f && !in.turn,"Q turn");
        }
    }

    private static void checkSpawn(Breakline r,int gate) {
        Leg leg=r.course.legs.get(gate);
        Runner p=r.player;
        require(r,r.gates==gate && r.trace.splits.size()==gate,"recovery changed gate order");
        require(r,p.dist(leg.a.x(),leg.a.z())<.001f && abs(p.y-leg.a.y())<.001f,"unsafe spawn");
        require(r,abs(p.yaw-leg.angle)<.001f && p.grounded && !p.low
                && !r.grinding() && !r.wallRunning() && p.speed==0 && p.charge>=Breakline.COST,
                "stale movement after recovery");
    }

    private static float openWater(Breakline r,Leg leg) {
        for(int i=0;i<=48;i++) {
            float a=leg.angle+(float)PI/2+i*(float)PI/48;
            boolean clear=true;
            for(float u=3;u<22;u+=.5f) {
                float x=leg.a.x()+u*(float)sin(a),z=leg.a.z()-u*(float)cos(a);
                if (r.gates>0) {
                    Span gate=r.course.legs.get(r.gates-1).gate;
                    if (hypot(gate.along(x,z),abs(gate.side(x,z))-5.82)<1.35) { clear=false; break; }
                }
                if(u>=8 && Float.isFinite(r.course.floor(x,z,leg.a.y()+1,.25f))) { clear=false; break; }
            }
            if (clear) return a;
        }
        throw new AssertionError("No open water at "+leg.a);
    }

    private static void checkPost() {
        Breakline r=new Breakline(0);
        Commands in=new Commands();
        in.forward=1;
        while(r.gates==0 && r.ticks<3*Run.HZ) r.advance(in);
        require(r,r.gates==1,"first gate");
        in.clear();
        in.transform=true;
        r.advance(in);
        in.strafe=1;
        for(int i=0;i<Run.HZ;i++) r.advance(in);
        float v=r.course.legs.get(0).gate.side(r.player.x,r.player.z);
        require(r,v>4.6f && v<5.1f && r.falls==0,"ran through a gate post");
        in.forward=1;
        in.strafe=-1;
        for (int i=0;i<Run.HZ/2;i++) r.advance(in);
        require(r,r.player.speed>10 && r.falls==0,"stuck at a gate post");
    }

    private static void checkMiss(boolean skipAhead) {
        Breakline r=new Breakline(0);
        Leg leg=r.course.legs.get(0);
        // Pass the first arch on its outer rim, then return to the centreline.
        float[][] rim={{13,4.5f},{19,5},{22,6.65f},{24.5f,7},{26.35f,6.58f},{27.7f,3},{27.7f,0}};
        for(float[] p:rim) walkTo(r,leg.x(p[0],p[1]),leg.z(p[0],p[1]),false);
        Commands in=new Commands();
        for(int i=0;i<24;i++) r.advance(in);
        require(r,r.falls==0 && r.gates==0 && r.panel(false).hint().contains("Missed"),"missed gate scored");
        if(skipAhead) {
            Point b=r.course.legs.get(1).b;
            walkTo(r,b.x(),b.z(),true);
            require(r,r.gates==0 && r.trace.splits.isEmpty() && r.falls==0,"out-of-order gate scored");
            in.transform=true;
            r.advance(in);
            checkSpawn(r,0);
        } else {
            r.player.look(leg.angle-r.player.yaw,0);
            in.turn=true;
            in.forward=1;
            for(int i=0;i<Run.HZ && r.gates==0;i++) r.advance(in);
            require(r,r.gates==1 && r.trace.splits.size()==1,"could not return through missed gate");
        }
    }

    private static void walkTo(Breakline r,float x,float z,boolean hop) {
        Commands in=new Commands();
        in.forward=1;
        in.heldJump=hop;
        Runner p=r.player;
        for (int i=0;i<5*Run.HZ && p.dist(x,z)>.62f;i++) {
            p.look((float)atan2(x-p.x,p.z-z)-p.yaw,0);
            r.advance(in);
        }
        require(r,p.dist(x,z)<.63f,"could not reach test waypoint");
    }

    private static void checkDismount(int index) {
        BreaklinePilot pilot=new BreaklinePilot(index,0,KEYS);
        Breakline r=pilot.run;
        while (r.ticks<5*Run.HZ && !r.wallRunning() && !r.grinding()) pilot.step();
        require(r,index==1?r.grinding():r.wallRunning(),"missing ride");
        for(int i=0;i<18;i++) pilot.step();
        Commands in=new Commands();
        in.forward=1;
        in.jump=true;
        r.advance(in);
        require(r,!r.wallRunning() && !r.grinding() && r.player.vy>8 && r.player.speed>15,"jump off");
        int gate=r.gates;
        in.transform=true;
        r.advance(in);
        checkSpawn(r,gate);
    }

    private static void checkEdges() {
        Breakline r=new Breakline(0);
        Commands in=new Commands();
        in.forward=1;
        in.grapple=true;
        r.advance(in);
        require(r,r.dashes==1 && r.player.speed>24 && !in.grapple,"right-click burst");
        while (r.player.grounded && r.ticks<5*Run.HZ) r.advance(in);
        require(r,!r.player.grounded && r.gates==1,"failed to reach gap");
        for(int i=0;i<6;i++) r.advance(in);
        in.fire=true;
        r.advance(in);
        require(r,r.jumps==1 && r.player.vy>9,"late jump buffer");
        while (r.gates==1 && r.ticks<8*Run.HZ) r.advance(in);
        require(r,r.gates==2 && r.falls==0 && r.jumps==1,"held mouse jump failed");
    }

    /** Walk straight from the title card. Press on every tick through the
     * coyote window. In particular, ticks 270..319 used to land in the sea. */
    private static void checkFirstJump(boolean mouse) {
        for (int press=0;press<=380;press++) {
            Breakline r=new Breakline(0);
            Commands in=new Commands();
            in.forward=1;
            while (r.gates<2 && r.ticks<5*Run.HZ && r.falls==0) {
                in.fire=mouse && r.ticks>=press;
                in.heldJump=!mouse && r.ticks>=press;
                in.jump=!mouse && r.ticks==press;
                r.advance(in);
            }
            require(r,r.gates==2 && r.falls==0,"missed first gap from press "+press);
            if (press>=270 && press<=319) require(r,r.jumps==1,"extra takeoff");
        }
        // A tap still launches immediately. Letting go cancels the carry.
        // Pressing again in midair cannot arm it a second time.
        Breakline r=new Breakline(0);
        Commands in=new Commands();
        in.forward=1;
        while (r.ticks<520 && r.falls==0) {
            int t=r.ticks;
            boolean held=t>=300 && t<306 || t>=335;
            in.fire=mouse && held;
            in.heldJump=!mouse && held;
            in.jump=!mouse && (t==300 || t==335);
            r.advance(in);
            if (t==300) require(r,r.player.vy>10 && !r.player.grounded,"tap was delayed");
        }
        require(r,r.falls==1 && r.jumps==1,"midair press gave a second jump");
    }

    /** Return to each real checkpoint between tries. The exhaustive sweep
     * tests every takeoff tick, from spawn until 14 ticks past the edge. */
    private static int checkGaps(int index, boolean full) {
        BreaklinePilot pilot=new BreaklinePilot(index,0,COAST);
        Breakline r=pilot.run;
        // -2 slides on approach. -1 runs. The other values are dash ticks.
        int[] approaches=full?new int[]{-2,-1,0,12,24,36,48,60,72,84,96,108,120,132}:new int[]{-2,-1,0,60,120};
        int samples=0;
        for (int gate=0;gate<r.gateCount();gate++) {
            Leg leg=r.course.legs.get(gate);
            if (leg.kind!=Kind.GAP) continue;
            int before=r.ticks;
            while (r.gates<gate && r.ticks-before<60*Run.HZ) pilot.step();
            require(r,r.gates==gate && r.falls==0,"did not reach gap");
            for (int burst:approaches) {
                int edge=attemptGap(r,leg,burst,-1);
                for (int press=0;press<=edge+14;press+=full?1:17) {
                    attemptGap(r,leg,burst,press);
                    samples++;
                }
            }
        }
        return samples;
    }

    /** A negative press measures the edge time without jumping. */
    private static int attemptGap(Breakline r, Leg leg, int burst, int press) {
        Commands in=new Commands();
        int gate=r.gates;
        r.events.clear();
        in.transform=true;
        r.advance(in);
        in.forward=1;
        for (int t=0;t<3*Run.HZ;t++) {
            in.dash=t==burst;
            in.slide=burst==-2 && t==29;
            in.jump=t==press;
            in.heldJump=press>=0 && t>=press;
            r.advance(in);
            if (r.falls!=0 || r.gates!=gate) break;
            float u=leg.along(r.player.x,r.player.z);
            if (press<0 && u>leg.entry+.23f) return t;
            // A late burst can clear the next arch while still in the air.
            // Stop above the far deck, before that gate.
            if (press>=0 && u>leg.exit+1 && r.player.y>=leg.b.y()) return t;
        }
        throw new AssertionError(r.title(false)+" gate "+gate+" burst "+burst+" press "+press);
    }
}
