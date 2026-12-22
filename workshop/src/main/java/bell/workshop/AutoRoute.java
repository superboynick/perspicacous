package bell.workshop;

import bell.game.Commands;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Stage;
import bell.game.Trace;

import java.util.ArrayList;

/** A successful, fully simulated route through one custom map. */
public final class AutoRoute {
    private static final long BUDGET_NANOS = 500_000_000L;

    /** Store the resolved controls going into physics, before edges are consumed. */
    private record Step(float yaw, float pitch, float forward, float strafe, boolean fire,
                        boolean grapple, boolean dash, boolean transform, boolean heldRight, boolean heldShift) {
        Step(Run run, Commands in) {
            this(run.player.yaw, run.player.pitch, in.forward, in.strafe, in.fire, in.grapple,
                    in.dash, in.transform, in.heldRight, in.heldShift);
        }
    }

    private final Step[] steps;
    private final Trace trace;

    private AutoRoute(ArrayList<Step> steps, Trace trace) {
        this.steps = steps.toArray(Step[]::new);
        this.trace = trace;
    }

    public int ticks() { return steps.length; }

    /** Read-only convention, as for an opponent's recorded route. */
    public Trace trace() { return trace; }

    /**
     * Load one input on a fresh copy of the same map. The caller owns stepping
     * and event delivery. Rewinding only requires starting a fresh Run.
     */
    public void apply(Run run, Commands input) {
        input.clear();
        if (run.ended() || run.ticks < 0 || run.ticks >= steps.length) return;
        Step step = steps[run.ticks];
        run.player.yaw = step.yaw;
        run.player.pitch = step.pitch;
        input.forward = step.forward;
        input.strafe = step.strafe;
        input.fire = step.fire;
        input.grapple = step.grapple;
        input.dash = step.dash;
        input.transform = step.transform;
        input.heldRight = step.heldRight;
        input.heldShift = step.heldShift;
    }

    private static boolean cancelled(long start) {
        return Thread.currentThread().isInterrupted() || System.nanoTime() - start >= BUDGET_NANOS;
    }

    /**
     * Compute on a worker using only local simulation state. A missing route
     * means this driver could not finish within its budget. A player may be
     * able to jump, slide, fight or use a different order to clear this map.
     */
    public static AutoRoute tryPlan(int slot, String source) {
        long start = System.nanoTime();
        if (slot < 0 || slot >= Stage.values().length || cancelled(start)) return null;
        String map;
        try {
            map = new Draft(source).source();
        } catch (IllegalArgumentException malformed) {
            return null;
        }
        // Try the shortest walk with breakable doors. If that route fails in
        // combat, a longer walk around the doors may avoid an ambush.
        RoutePlan route = RoutePlan.solve(map, true);
        if (route.path().isEmpty() || cancelled(start)) return null;
        AutoRoute result = simulate(start, slot, map, route);
        if (result != null || map.indexOf('%') < 0 || cancelled(start)) return result;
        RoutePlan intact = RoutePlan.solve(map, false);
        if (intact.path().isEmpty() || intact.path().equals(route.path()) || cancelled(start)) return null;
        return simulate(start, slot, map, intact);
    }

    private static AutoRoute simulate(long start, int slot, String source, RoutePlan route) {
        Run run = new Run(Stage.values()[slot], new Maze(source));
        WorkshopPilot pilot = new WorkshopPilot(run, route);
        Commands input = new Commands();
        ArrayList<Step> steps = new ArrayList<>();
        try {
            while (!run.ended() && steps.size() < WorkshopPilot.MAX_TICKS) {
                if ((steps.size() & 15) == 0 && cancelled(start)) return null;
                pilot.drive(input);
                steps.add(new Step(run, input));
                run.step(input);
                run.events.clear();
                if (run.ticks != steps.size()) return null;
            }
        } catch (WorkshopPilot.NoRoute stalled) {
            return null;
        }
        if (run.state != Run.State.CLEARED || !run.open() || cancelled(start)) return null;
        return new AutoRoute(steps, run.trace);
    }
}
