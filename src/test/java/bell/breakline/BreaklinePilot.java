package bell.breakline;

import bell.Alternative;
import bell.game.Commands;
import bell.game.Run;
import bell.game.Runner;
import bell.render.InkMesh;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static bell.breakline.Course.*;
import static bell.breakline.Course.Kind.*;
import static java.lang.Math.*;

/** Runs the production simulation using only look and advance. Retains all
 * flight arcs and collisions, including the elevated crossings on the last courses. */
public final class BreaklinePilot {
    enum Pace { SPRINT, KEYS, COAST }

    final Breakline run;
    private final Commands in = new Commands();
    private final int detours;
    private final Pace pace;
    private float yawRate;
    private int gate = -1, bend;

    BreaklinePilot(int index, int detours, Pace pace) {
        run = new Breakline(index);
        this.detours = detours;
        this.pace = pace;
    }

    public static Breakline play(int index, Consumer<Alternative> frame) {
        return drive(index, 0, Pace.SPRINT, frame);
    }

    public static Breakline play(int index, BiConsumer<Alternative,Commands> beforeTick, Consumer<Alternative> frame) {
        return drive(index, 0, Pace.SPRINT, frame, beforeTick);
    }

    public static Breakline coast(int index, BiConsumer<Alternative,Commands> beforeTick, Consumer<Alternative> frame) {
        return drive(index,-1,Pace.COAST,frame,beforeTick);
    }

    static Breakline drive(int index, int detours, Pace pace, Consumer<Alternative> frame) {
        return drive(index, detours, pace, frame, null);
    }

    private static Breakline drive(int index, int detours, Pace pace, Consumer<Alternative> frame,
                                  BiConsumer<Alternative,Commands> beforeTick) {
        BreaklinePilot pilot = new BreaklinePilot(index, detours, pace);
        Breakline run = pilot.run;
        while (!run.ended()) {
            if (run.ticks > 110 * Run.HZ || run.falls > 1) {
                throw new AssertionError("Course " + index + " stopped after gate " + run.gates
                        + " at " + run.player.x + ", " + run.player.y + ", " + run.player.z);
            }
            pilot.step(beforeTick);
            frame.accept(run);
        }
        return run;
    }

    private static float wrap(float a) { return (float)IEEEremainder(a, PI * 2); }
    private static float limit(float a, float n) { return min(n,max(-n,a)); }

    void step() { step(null); }

    private void step(BiConsumer<Alternative,Commands> beforeTick) {
        Runner p=run.player;
        Leg leg=run.course.legs.get(run.gates);
        if (gate!=run.gates) {
            gate=run.gates;
            bend=0;
        }
        Point goal=leg.b;
        if ((detours & (1<<gate))!=0 && leg.detourA!=null) {
            if (bend==0 && p.dist(leg.detourA.x(),leg.detourA.z())<1.55f) bend++;
            if (bend==1 && p.dist(leg.detourB.x(),leg.detourB.z())<1.55f) bend++;
            if (bend<2) goal=bend==0 ? leg.detourA : leg.detourB;
        }
        float distance=p.dist(goal.x(),goal.z());
        float heading=(float)atan2(goal.x()-p.x,p.z-goal.z());
        float yaw=heading;
        float approach=pace==Pace.KEYS ? 6 : 9;
        if (goal==leg.b && run.gates+1<run.gateCount() && distance<approach) {
            Leg next=run.course.legs.get(run.gates+1);
            yaw+=wrap(next.angle-heading)*(1-distance/approach);
        }
        in.clear();
        if (pace==Pace.KEYS) {
            // Plain W + held Space. Turn only with arrow-key sized increments.
            float turn=2.75f*Run.STEP;
            float difference=wrap(yaw-p.yaw);
            if (abs(difference)>turn*.5f) p.look(copySign(turn,difference),0);
            in.forward=1;
            in.jump=run.ticks==0;
            in.heldJump=true;
            if (beforeTick!=null) beforeTick.accept(run,in);
            run.advance(in);
            return;
        }
        float pitch=(float)atan2(goal.y()-p.y,max(8,distance))-.08f;
        yawRate+=limit(limit(wrap(yaw-p.yaw)*.14f,.058f)-yawRate,.006f);
        p.look(yawRate,limit((pitch-p.pitch)*.15f,.025f));

        float u=leg.along(p.x,p.z);
        in.forward=round((float)cos(heading-p.yaw));
        in.strafe=round((float)sin(heading-p.yaw));
        if (leg.kind==GAP && u>=leg.entry-1.64f && u<leg.entry) {
            in.jump=p.grounded;
            in.heldJump=true;
        }
        in.slide=leg.kind==LOW && u>leg.entry-2.3f && u<leg.exit+.45f;
        in.dash=pace==Pace.SPRINT && p.grounded && !p.low && p.charge>=Breakline.COST
                && p.dashCooldown<=0 && in.forward>.68f && distance>13 && u>1
                && (leg.kind==ROAD || leg.kind==GAP && u<leg.entry-9
                    || leg.kind==LOW && u<leg.entry-9 || leg.kind==LIFT && u<leg.entry-10);
        if (beforeTick!=null) beforeTick.accept(run,in);
        run.advance(in);
    }

    private static void checkMeshes(Breakline run) {
        InkMesh mesh = new InkMesh();
        int[] triangles = {0};
        Consumer<InkMesh> inspect = m -> {
            if (m.depth()!=0 || m.size()%3!=0) throw new AssertionError("Unbalanced mesh");
            triangles[0]+=m.size()/3;
            m.clear();
        };
        run.scenery(mesh,inspect);
        inspect.accept(mesh);
        int scenery=triangles[0];
        run.actors(mesh,1.25f);
        inspect.accept(mesh);
        int actors=triangles[0]-scenery;
        run.hands(mesh,1.25f,0,0);
        inspect.accept(mesh);
        System.out.printf("    triangles %d static / %d actors / %d hands%n",
                scenery,actors,triangles[0]-scenery-actors);
    }

    public static void main(String[] args) {
        for (int i=0;i<Breakline.COUNT;i++) {
            for (Pace pace : Pace.values()) {
                int[] frames={0};
                Breakline run=drive(i,pace==Pace.COAST ? -1 : 0,pace,frame -> {
                    if (frame.ticks!=++frames[0]) throw new AssertionError("Lost tick");
                });
                System.out.printf("%d %s %.3fs / %d s   %d gates, %d falls, %d jumps, %d dashes, " +
                                "%d rails, %d walls, %d fans, %d slides%n",i+1,
                        pace,run.time(),run.target(),run.gates,run.falls,
                        run.jumps,run.dashes,run.rides,run.walls,run.launches,run.slides);
                if (run.state!=Run.State.CLEARED || run.gates!=run.gateCount()
                        || run.trace.splits.size()!=run.gates || run.falls!=0)
                    throw new AssertionError(run.title(false) + " failed to finish cleanly");
                if (pace==Pace.SPRINT) checkMeshes(run);
            }
        }
    }
}
