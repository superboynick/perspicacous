package bell.breakline;

import bell.game.Commands;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Trace;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Input-driven routes for two independent race clients. No renderer, sockets or saves. */
public final class NetworkPilot {
    private NetworkPilot() {}

    private record Route(List<Trace.Sample> points, List<Trace.Split> splits) {}
    private static final Route[][] routes = new Route[Breakline.COUNT][2];

    private static synchronized Route route(int course, boolean fast) {
        Objects.checkIndex(course, Breakline.COUNT);
        int slot = fast ? 1 : 0;
        if (routes[course][slot] == null) {
            BreaklinePilot pilot = new BreaklinePilot(course, fast ? 0 : -1,
                    fast ? BreaklinePilot.Pace.SPRINT : BreaklinePilot.Pace.COAST);
            Breakline game = pilot.run;
            game.allowShortcuts();
            while (!game.ended() && game.ticks < 110 * Run.HZ && game.falls == 0) pilot.step();
            if (game.state != Run.State.CLEARED || game.gates != game.gateCount()
                    || game.falls != 0 || game.resets != 0 || game.trace.splits.size() != game.gates)
                throw new AssertionError("Incomplete Breakline route " + course + ", fast=" + fast);
            List<Trace.Sample> points = List.copyOf(game.trace.points);
            if (points.get(0).time() != 0 || points.get(points.size()-1).time() != (float)game.time())
                throw new AssertionError("Missing start or finish sample");
            routes[course][slot] = new Route(points, List.copyOf(game.trace.splits));
        }
        return routes[course][slot];
    }

    /** Immutable 20 Hz samples including the exact finish, indexed by zero-based course. */
    public static List<Trace.Sample> run(int course, boolean fast) {
        return route(course, fast).points();
    }

    /** Gate times come from the simulation's 120 Hz splits, independent of the pose stream. */
    public static int gates(int course, float seconds, boolean fast) {
        int count = 0;
        for (Trace.Split split : route(course, fast).splits()) {
            if (!(seconds >= split.time())) break;
            count++;
        }
        return count;
    }

    private static Breakline shortcut(boolean online, float distance) {
        BreaklinePilot pilot = new BreaklinePilot(3, 0, BreaklinePilot.Pace.SPRINT);
        Breakline game = pilot.run;
        if (online) game.allowShortcuts();
        while (game.gates < 2 && game.ticks < 10 * Run.HZ) pilot.step();
        Runner p = game.player;
        Course.Point finish = game.course.legs.get(game.gateCount()-1).b;
        Commands input = new Commands();
        input.forward = 1;
        boolean jumped = false;
        for (int i = 0; i < 3 * Run.HZ && !game.ended() && game.falls == 0; i++) {
            float remaining = p.dist(finish.x(), finish.z());
            p.look((float)Math.atan2(finish.x() - p.x, p.z - finish.z()) - p.yaw, 0);
            if (!jumped && remaining <= distance) {
                jumped = true;
                input.jump = true;
            }
            input.dash = jumped && p.dashCooldown <= 0;
            game.advance(input);
            if (!online && remaining < 1) break;
        }
        return game;
    }

    private static void checkShortcuts() {
        // Hammerhead's second hub faces the rear of the finish platform.
        // Look across open water, jump and burst twice. No position edits.
        Breakline online = shortcut(true, 21);
        if (online.state != Run.State.CLEARED || online.falls != 0 || online.gates != 10
                || online.trace.splits.size() != 3 || online.trace.splits.get(2).seal() != 9)
            throw new AssertionError("The final gate should accept a direct jump from gate 2");
        Breakline solo = shortcut(false, 21);
        if (solo.ended() || solo.gates != 2 || solo.falls != 0 || solo.player.dist(34, 101) > 1.5f)
            throw new AssertionError("The solo course must require all gates");
        System.out.printf(Locale.ROOT, "Hammerhead 1 -> 2 -> 10 in %.3fs, solo rejected%n", online.time());

        // Isolate checkpoint selection on every course, including the upper viaduct.
        for (int course = 0; course < Breakline.COUNT; course++) {
            Breakline game = new Breakline(course);
            game.allowShortcuts();
            Commands command = new Commands();
            for (int i = 1; i < game.gateCount() - 1; i += 2) {
                Course.Leg leg = game.course.legs.get(i);
                Course.Point gate = leg.gate.a;
                game.player.x = gate.x(); game.player.y = gate.y(); game.player.z = gate.z();
                command.forward = 1;
                game.advance(command);
                if (game.gates != i + 1 || game.ended() || game.trace.splits.size() != (i + 1) / 2)
                    throw new AssertionError("Skipped gate counted as crossed");
                command.transform = true;
                game.advance(command);
                if (game.player.dist(leg.b.x(), leg.b.z()) > .01f || game.player.y != leg.b.y())
                    throw new AssertionError("Reset selected an unvisited checkpoint");
            }
        }
    }

    public static void main(String[] args) {
        checkShortcuts();
        for (int i = 0; i < Breakline.COUNT; i++) {
            for (boolean fast : new boolean[]{true, false}) {
                List<Trace.Sample> points = run(i, fast);
                float x = 0, y = 0, z = 0, previous = -1;
                for (Trace.Sample p : points) {
                    if (!(p.time() > previous) || !Float.isFinite(p.x() + p.y() + p.z() + p.yaw())
                            || !Trace.Sample.validPose(p.pose()))
                        throw new AssertionError("Invalid pose at " + p.time());
                    x = Math.max(x, Math.abs(p.x()));
                    y = Math.max(y, Math.abs(p.y()));
                    z = Math.max(z, Math.abs(p.z()));
                    previous = p.time();
                }
                for (Trace.Split split : route(i, fast).splits()) {
                    if (gates(i, Math.nextDown(split.time()), fast) != split.seal()
                            || gates(i, split.time(), fast) != split.seal() + 1)
                        throw new AssertionError("Incorrect gate transition " + split.seal());
                }
                int count = gates(i, previous, fast);
                if (count != route(i, fast).splits().size())
                    throw new AssertionError("Missing final gate");
                System.out.printf(Locale.ROOT,
                        "course=%d fast=%b finish=%.3fs gates=%d samples=%d maxAbsXYZ=(%.3f, %.3f, %.3f)%n",
                        i, fast, previous, count, points.size(), x, y, z);
            }
        }
    }
}
