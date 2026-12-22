package bell;

import bell.game.Aim;
import bell.game.Commands;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Stage;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static java.lang.Math.*;

/** Runs the same control loop as a player. Each line follows landmarks from the map. */
public final class RoutePilot {
    private record Mark(int col, int row, boolean fire) {
        float x() { return Maze.center(col); }
        float z() { return Maze.center(row); }
        boolean matches(Aim.Target target) {
            return target != null && abs(target.x() - x()) < 1 && abs(target.z() - z()) < 1;
        }
    }

    private static Mark go(int x, int z) { return new Mark(x, z, false); }
    private static Mark shoot(int x, int z) { return new Mark(x, z, true); }

    // go visits a tile (grappling toward a seal or ring). shoot breaks a seal
    // or wooden gate at range, so the turn can start as soon as it breaks.
    private static Mark[] line(Stage stage) {
        return switch (stage) {
            case THRESHOLD -> new Mark[] {
                    go(13,14), go(13,11), go(21,11), go(21,7), shoot(23,7),
                    go(13,7), shoot(3,7), go(5,5), go(8,4), go(8,2), go(13,2)
            };
            case SNOW -> new Mark[] {
                    go(8,17), go(8,11), go(8,7), go(4,7), shoot(3,5),
                    go(4,4), go(6,3), go(6,2), go(14,2), go(22,2), shoot(25,4),
                    go(22,5), go(22,10), go(24,10), go(24,12), shoot(24,18),
                    go(24,14), go(19,14), go(17,12), go(14,12), go(14,10)
            };
            case MARKET -> new Mark[] {
                    go(15,19), shoot(9,19), shoot(3,19), go(5,19), go(5,17), go(5,12),
                    go(4,11), go(4,5), shoot(5,3), go(5,5), shoot(9,5), go(15,5),
                    go(15,6), go(17,6), go(18,6), go(18,7), shoot(19,7), shoot(26,5),
                    go(27,7), go(28,8), shoot(28,15), go(28,13), go(26,13),
                    go(26,11), go(19,11), go(13,11)
            };
            case FOUNDRY -> new Mark[] {
                    go(16,22), go(10,22), go(9,21), shoot(3,20), go(4,20),
                    go(4,14), go(3,13), go(2,13), go(2,9), go(6,8), go(6,7),
                    go(7,7), go(8,5), go(19,5), shoot(21,3), go(17,5), go(17,8),
                    shoot(16,10), go(19,10), go(20,11), go(23,12), go(25,12),
                    shoot(29,12), go(25,12), go(23,12), go(23,15), go(20,17),
                    go(19,18), go(16,18)
            };
            case BLOOM -> new Mark[] {
                    go(23,28), go(26,26), go(27,26), go(27,21), go(26,20), shoot(27,17),
                    go(26,15), go(27,14), go(27,9), go(25,9), go(25,4), go(18,4),
                    go(18,6), go(16,6), go(16,11), shoot(15,14), go(16,12), go(12,12),
                    go(12,9), go(9,9), go(9,7), shoot(7,4), go(5,7), go(5,13),
                    shoot(3,15), go(5,19), shoot(5,20), go(5,23), go(6,23), shoot(5,27),
                    go(6,28), go(9,28), go(15,28), go(15,27)
            };
            case ECLIPSE -> new Mark[] {
                    go(19,25), go(16,24), go(16,22), go(12,21), go(4,21), shoot(3,23),
                    go(4,18), go(4,7), shoot(3,7), go(5,6), go(8,6), go(8,10),
                    shoot(11,11), go(8,8), go(16,8), go(17,7), go(18,7), shoot(19,3),
                    go(24,5), go(25,6), go(33,6), go(35,7), go(34,9), go(34,16),
                    shoot(35,23), go(28,21), shoot(28,19), go(28,17), shoot(27,16),
                    go(26,16), go(24,16), go(20,16), go(19,17)
            };
        };
    }

    private final Run run;
    private final Runner player;
    private final Mark[] line;
    private final Commands input = new Commands();
    private int index, started;
    private float yawRate;

    private RoutePilot(Stage stage) {
        run = new Run(stage);
        player = run.player;
        line = line(stage);
    }

    public static Run play(Stage stage) {
        return play(stage, frame -> {});
    }

    /** The consumer gets the live run once per completed tick, including the final one. */
    public static Run play(Stage stage, Consumer<Run> frame) {
        return play(stage, null, frame);
    }

    /** The optional input observer sees each command before edge consumption. */
    public static Run play(Stage stage, BiConsumer<Run,Commands> beforeTick, Consumer<Run> frame) {
        RoutePilot pilot = new RoutePilot(stage);
        while (!pilot.run.ended()) {
            pilot.advance(beforeTick);
            frame.accept(pilot.run);
        }
        return pilot.run;
    }

    private boolean reached(Mark m) {
        char tile = run.maze.at(m.col, m.row);
        if (tile == 'S') return run.taken[run.maze.seals.indexOf(new Maze.Point(m.col, m.row))];
        if (m.fire) return tile != '%';
        if (tile == 'g' && player.pull <= 0 && player.dist(m.x(), m.z()) < 3.5f) return true;
        return player.dist(m.x(), m.z()) < 1.12f;
    }

    private static float angle(float dx, float dz) { return (float)atan2(dx, -dz); }
    private static float wrap(double angle) { return (float)IEEEremainder(angle, PI * 2); }
    private static float limit(float amount, float cap) { return max(-cap, min(cap, amount)); }

    private void advance(BiConsumer<Run,Commands> beforeTick) {
        while (index + 1 < line.length && reached(line[index])) {
            index++;
            started = run.ticks;
        }
        Mark goal = line[index];
        if (run.ticks - started > 6 * Run.HZ)
            throw new AssertionError(run.stage + " stuck at " + player.x + "," + player.z + " aiming at " + goal);
        char tile = run.maze.at(goal.col, goal.row);
        float distance = player.dist(goal.x(), goal.z());
        float heading = angle(goal.x() - player.x, goal.z() - player.z);
        float yaw = heading, pitch = 0;
        boolean tether = !goal.fire && (tile == 'S' || tile == 'g');
        boolean target = goal.fire || tether;
        if (target && player.pull <= 0 && (tile != 'g' || distance > 5)) {
            float height = tile == 'g' ? Aim.RING_Y : Aim.SEAL_Y;
            pitch = (float)atan2(height - player.eyeY(), max(distance, 1f));
        } else if (index + 1 < line.length && distance < 6.5f) {
            Mark next = line[index + 1];
            float nextYaw = angle(next.x() - goal.x(), next.z() - goal.z());
            yaw += wrap(nextYaw - yaw) * (1 - distance / 6.5f);
        }
        // Turn the camera gradually. Rotate the same desired ground direction into
        // local forward and strafe axes so looking ahead does not bend the route.
        float desiredRate = limit(wrap(yaw - player.yaw) * .14f, .065f);
        yawRate += limit(desiredRate - yawRate, .0075f);
        player.look(yawRate, limit((pitch - player.pitch) * .18f, .038f));
        input.clear();
        float relative = heading - player.yaw;
        input.forward = (float)cos(relative);
        input.strafe = (float)sin(relative);
        input.transform = player.charge >= 1 && !player.powered();

        Aim.Target sight = run.aim(false);
        if (sight != null && sight.type() == Aim.Type.SHADE) input.fire = true;
        if (goal.fire && goal.matches(sight) && sight.type() == Aim.Type.SEAL) input.fire = true;
        if (tile == '%' && abs(wrap(heading - player.yaw)) < .03f) input.fire = true;
        if (tether && distance > 4 && player.pull <= 0) input.grapple = goal.matches(run.aim(true));
        input.jump = tile == 'v' && distance < 5.1f && player.grounded;
        input.slide = tile == 'c' && distance < 5;
        input.dash = !tether && input.forward > .6f && distance > (goal.fire ? 20 : 13)
                && player.pull <= 0 && player.grounded
                && !player.low && player.slide <= 0 && player.dashCooldown <= 0;
        // A dash onto a launch pad can reach the ledge before gaining height.
        for (int d = 0; input.dash && d < 10; d++) {
            if (run.maze.at(player.x + d * (float)sin(heading), player.z - d * (float)cos(heading)) == '^')
                input.dash = false;
        }
        if (beforeTick != null) beforeTick.accept(run, input);
        run.step(input);
    }

    public static void main(String[] args) {
        for (Stage stage : Stage.values()) {
            Run run = play(stage);
            System.out.printf("%s %s %.3f s %s  seals %d, hits %d, kills %d, shots %d, " +
                            "grapples %d, jumps %d, slides %d, dashes %d, changes %d%n",
                    stage.id, run.state, run.time(), stage.grade(run.time()), run.count,
                    run.hitsTaken, run.kills, run.shots, run.grapples, run.jumps,
                    run.slides, run.dashes, run.changes);
            if (run.state != Run.State.CLEARED || !run.open() || run.trace.splits.size() != run.count)
                throw new AssertionError(stage + " did not complete with every split");
        }
    }
}
