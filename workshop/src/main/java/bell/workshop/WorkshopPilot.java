package bell.workshop;

import bell.game.Aim;
import bell.game.Commands;
import bell.game.Maze;
import bell.game.Maze.Point;
import bell.game.Run;
import bell.game.Runner;

import java.util.ArrayList;
import java.util.List;

import static java.lang.Math.*;

/**
 * Automatic driver for Workshop maps. Take the planned walk one straight
 * at a time. All turns are integral mouse deltas and all axes are digital.
 * Give each fresh Run its own driver and call drive before every Run.step.
 */
public final class WorkshopPilot {
    // Fixed angular increment independent of mouse settings. The planner runs
    // independently of the user's settings and desktop input subsystem.
    private static final float SENSITIVITY = 100 * .0000205f;
    static final int MAX_TICKS = 120 * Run.HZ;

    public static final class NoRoute extends IllegalStateException {
        private static final long serialVersionUID = 1L;
        private NoRoute(String reason) { super(reason); }
    }

    private final Run run;
    private final Runner player;
    private final List<Point> turns = new ArrayList<>();
    private final boolean twoKeys;
    private int next, since, horizontal, vertical, yawRate;
    private int forward, side;
    private boolean fire, hook, dash;

    public static long seed(int slot) {
        if (slot < 0 || slot >= 6) throw new IllegalArgumentException("Unknown slot");
        return 42L;
    }

    private static String text(Maze maze) {
        StringBuilder source = new StringBuilder();
        for (int z = 0; z < maze.depth; z++) {
            for (int x = 0; x < maze.width; x++) source.append(maze.at(x, z));
            source.append('\n');
        }
        return source.toString();
    }

    public WorkshopPilot(Run run) {
        this(run, RoutePlan.solve(text(run.maze), true));
    }

    WorkshopPilot(Run run, RoutePlan plan) {
        this.run = run;
        player = run.player;
        Maze maze = run.maze;
        List<Point> route = plan.path();
        if (route.isEmpty()) throw new NoRoute("No walking route");
        // Keep the elbows and objects that need a shot, but not every floor tile.
        for (int i = 1; i + 1 < route.size(); i++) {
            Point a = route.get(i - 1), b = route.get(i), c = route.get(i + 1);
            char tile = maze.at(b.col(), b.row());
            if (tile == '%' || tile == 'S' || a.equals(c) || a.col() != c.col() && a.row() != c.row())
                turns.add(b);
        }
        turns.add(maze.exit);
        Point front = new Point(maze.start.col(), maze.start.row() - 4);
        twoKeys = run.stage.ordinal() == 0 && front.equals(turns.get(0)) && maze.seals.contains(front);
    }

    public int mouseX() { return horizontal; }
    public int mouseY() { return vertical; }

    private static float wrap(double angle) {
        return (float) IEEEremainder(angle, 2 * PI);
    }

    private static int clamp(int value, int limit) {
        return max(-limit, min(limit, value));
    }

    private void steer(Point target, Commands input) {
        float dx = target.x() - player.x, dz = target.z() - player.z;
        float heading = (float) atan2(dx, -dz);
        float range = player.dist(target.x(), target.z());
        char tile = run.maze.at(target.col(), target.row());
        boolean seal = tile == 'S' && !run.taken[run.maze.seals.indexOf(target)];
        float pitch = seal ? (float) atan2(Aim.SEAL_Y - player.eyeY(), max(range, 1f)) : 0;

        int desired = clamp(round(wrap(heading - player.yaw) * .32f / SENSITIVITY), 50);
        yawRate += clamp(desired - yawRate, 12);
        horizontal = yawRate;
        vertical = clamp(round((player.pitch - pitch) * .28f / SENSITIVITY), 18);
        player.look(horizontal * SENSITIVITY, -vertical * SENSITIVITY);
        // The nearest of the eight WASD directions also allows strafing through a turn.
        double direction = round(wrap(heading - player.yaw) / (PI / 4)) * (PI / 4);
        forward = (int) round(cos(direction));
        side = (int) round(sin(direction));
        Aim.Target sight = run.aim(false);
        fire = sight != null || tile == '%' && abs(wrap(heading - player.yaw)) < .07f;
        Aim.Target anchor = seal ? run.aim(true) : null;
        hook = !hook && anchor != null && anchor.x() == target.x() && anchor.z() == target.z()
                && range > 5 && player.pull <= 0 && player.pullCooldown <= 0;
        dash = !dash && !hook && range >= 11 && player.pull <= 0 && player.dashCooldown <= 0
                && abs(wrap(heading - player.yaw)) < .065f;
        input.grapple = hook;
        input.dash = dash;
        input.transform = player.charge >= 1 && !player.powered();
    }

    public void drive(Commands input) {
        input.clear();
        horizontal = vertical = 0;
        if (run.ended()) return;
        if (run.ticks >= MAX_TICKS) throw new NoRoute("Workshop demonstration exceeded two minutes");
        if (run.ticks - since > 16 * Run.HZ)
            throw new NoRoute("Stuck on " + run.stage + " at " + player.x + "," + player.z
                    + " heading for " + turns.get(next));
        if (twoKeys && run.ticks < 24) {
            input.grapple = run.ticks == 0;
            input.heldRight = input.fire = true;
            return;
        }
        // One input poll per two physics ticks. Edges occur on the first tick only.
        if ((run.ticks & 1) == 0) {
            while (next + 1 < turns.size()) {
                Point point = turns.get(next);
                if (player.dist(point.x(), point.z()) >= 1.15f) break;
                next++;
                since = run.ticks;
            }
            steer(turns.get(next), input);
        }
        input.forward = forward;
        input.strafe = side;
        input.fire = fire;
        input.heldRight = hook;
        input.heldShift = dash;
    }
}
