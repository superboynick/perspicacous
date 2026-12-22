package bell.workshop;

import bell.Options;
import bell.game.Commands;
import bell.game.Cue;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Stage;

import java.util.Locale;

/** Exercise the bundled maps at 120 Hz and independently replay the 60 Hz controls. */
public final class PilotChecks {
    private static final float SCALE = new Options().radiansPerPixel();

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static int axis(float value) {
        require(value == -1 || value == 0 || value == 1, "Expected digital movement");
        return (int)value;
    }

    private static Run check(int slot, long seed) {
        Stage stage = Stage.values()[slot];
        String map = MazeMaker.create(slot, seed);
        Run run = new Run(stage, new Maze(map)), replay = new Run(stage, new Maze(map));
        AutoRoute route = AutoRoute.tryPlan(slot, map);
        Run watch = new Run(stage, new Maze(map));
        WorkshopPilot pilot = new WorkshopPilot(run);
        Commands input = new Commands(), echo = new Commands(), movie = new Commands();
        String name = "Workshop " + stage.id + " seed " + seed;
        require(route != null, name + " missing starter demo");
        Cue marker = new Cue(Cue.Kind.FOOT, 1, 2, 3);
        for (int tick = 0; !run.ended() && tick < WorkshopPilot.MAX_TICKS; tick++) {
            pilot.drive(input);
            if ((tick & 1) == 0) {
                replay.player.look(pilot.mouseX() * SCALE, -pilot.mouseY() * SCALE);
                echo.forward = axis(input.forward);
                echo.strafe = axis(input.strafe);
                echo.fire = input.fire;
                echo.grapple = !echo.heldRight && input.heldRight;
                echo.dash = !echo.heldShift && input.heldShift;
                echo.heldRight = input.heldRight;
                echo.heldShift = input.heldShift;
                echo.transform = input.transform;
            }
            if (slot == 0 && tick < 24)
                require(echo.heldRight && echo.fire && echo.forward == 0 && echo.strafe == 0
                        && replay.player.yaw == 0 && replay.player.pitch == 0, "F + G opener");
            // Applying a frame twice before stepping must be harmless. A UI
            // render may read the current controls while reviewing a pause.
            watch.events.add(marker);
            movie.slide = movie.jump = movie.turn = true;
            route.apply(watch, movie);
            route.apply(watch, movie);
            require(watch.ticks == tick && watch.events.size() == 1 && watch.events.get(0) == marker,
                    "Playback advanced time or cleared events");
            watch.events.clear();
            run.step(input);
            replay.step(echo);
            watch.step(movie);
            var p = run.player;
            var r = replay.player;
            if (run.ticks != tick + 1 || run.ticks != replay.ticks || run.state != replay.state
                    || p.x != r.x || p.y != r.y || p.z != r.z || p.yaw != r.yaw || p.pitch != r.pitch
                    || !run.events.equals(replay.events) || run.ticks != watch.ticks || run.state != watch.state
                    || p.x != watch.player.x || p.y != watch.player.y || p.z != watch.player.z
                    || p.yaw != watch.player.yaw || p.pitch != watch.player.pitch || !run.events.equals(watch.events))
                throw new AssertionError(name + " replay diverged at " + (tick + 1));
            run.events.clear();
            replay.events.clear();
            watch.events.clear();
        }
        require(run.state == Run.State.CLEARED && run.open(), name + " did not finish");
        require(run.trace.splits.size() == run.count && run.trace.splits.equals(replay.trace.splits)
                && run.trace.points.equals(replay.trace.points), name + " trace");
        require(route.ticks() == run.ticks && run.trace.points.equals(route.trace().points)
                && run.trace.splits.equals(route.trace().splits), name + " stored route");
        route.apply(watch, movie);
        require(!movie.active() && watch.ended(), name + " playback end");
        if (slot == 0) {
            require(Math.round(run.trace.splits.get(0).time() * Run.HZ) == 23, name + " first shot in range");
            require(run.maze.revision > 0, name + " wooden shortcut");
        }
        return run;
    }

    private static void longCourses() {
        // A long, connected corridor still has to respect the simulation budget.
        String wall = "#".repeat(41);
        String hall = "#" + ".".repeat(39) + "#";
        String right = "#".repeat(39) + ".#";
        String left = "#." + "#".repeat(39);
        var snake = new StringBuilder(wall + "\n");
        for (int row = 1; row < 40; row++)
            snake.append(row % 2 == 1 ? hall : row % 4 == 0 ? left : right).append('\n');
        snake.append(wall).append('\n');
        snake.setCharAt(43, '@');
        snake.setCharAt(44, 'S');
        snake.setCharAt(39 * 42 + 1, 'E');
        require(RoutePlan.solve(snake.toString(), true).steps() == 798, "Long course still connected");
        require(AutoRoute.tryPlan(0, snake.toString()) == null, "Long course exhausted the driver budget");
        // The shorter walk through 32 gates takes over two minutes. Opening
        // two passages to the parallel hall adds four cells and saves time.
        var gates = new StringBuilder(wall + "\n" + hall + "\n" + wall + "\n");
        gates.append("#@").append("%".repeat(32)).append(".....S#\n");
        for (int row = 4; row < 24; row++)
            gates.append(row % 2 == 1 ? hall : row % 4 == 0 ? right : left).append('\n');
        gates.append(wall).append('\n');
        gates.setCharAt(23 * 42 + 17, 'E');
        require(AutoRoute.tryPlan(0, gates.toString()) == null, "Gated course exceeded simulation limit");
        gates.setCharAt(2 * 42 + 1, '.');
        gates.setCharAt(2 * 42 + 39, '.');
        String detour = gates.toString();
        require(RoutePlan.solve(detour, false).steps() == RoutePlan.solve(detour, true).steps() + 4,
                "The bypass is a longer walk");
        AutoRoute route = AutoRoute.tryPlan(0, detour);
        require(route != null, "Missing faster bypass");
        Run replay = new Run(Stage.values()[0], new Maze(detour));
        Commands keys = new Commands();
        for (int i = 0; i < route.ticks(); i++) {
            route.apply(replay, keys);
            replay.step(keys);
            replay.events.clear();
        }
        require(replay.state == Run.State.CLEARED && replay.maze.revision == 0
                && replay.trace.points.equals(route.trace().points), "Replay must go around all 32 gates");
    }

    private static void failures() {
        String isolated = "#######\n#@....#\n#######\n#S...E#\n#.....#\n#.....#\n#######\n";
        require(AutoRoute.tryPlan(0, isolated) == null, "Unreachable objectives");
        require(AutoRoute.tryPlan(0, "") == null && AutoRoute.tryPlan(1, null) == null
                && AutoRoute.tryPlan(0, ".".repeat(5000)) == null, "Malformed drafts");
        String map = MazeMaker.create(0, 42L);
        require(AutoRoute.tryPlan(-1, map) == null && AutoRoute.tryPlan(6, map) == null, "Invalid slots");
        boolean wasInterrupted = Thread.currentThread().isInterrupted();
        try {
            Thread.currentThread().interrupt();
            require(AutoRoute.tryPlan(0, map) == null && Thread.currentThread().isInterrupted(),
                    "Cancellation must leave the interrupt flag set");
        } finally {
            if (!wasInterrupted) Thread.interrupted();
        }
    }

    public static void main(String[] args) {
        failures();
        longCourses();
        int total = 0;
        for (int slot = 0; slot < Stage.values().length; slot++) {
            long seed = WorkshopPilot.seed(slot);
            Run run = check(slot, seed);
            total += run.ticks;
            System.out.printf(Locale.ROOT, "Workshop %s seed %d  %d ticks  %.3f s  %d seals  "
                            + "%d gates  %d hooks  %d dashes  %d transformations  %d hits%n",
                    run.stage.id, seed, run.ticks, run.time(), run.count, run.maze.revision,
                    run.grapples, run.dashes, run.changes, run.hitsTaken);
        }
        System.out.println("Workshop starter maps and input replays verified over " + total + " steps.");
    }
}
