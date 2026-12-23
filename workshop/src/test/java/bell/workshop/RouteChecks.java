package bell.workshop;

import bell.game.Commands;
import bell.game.Maze;
import bell.game.Maze.Point;
import bell.game.Run;
import bell.game.Stage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/** Cross-check the planner against an independent search over (tile, collected seals).
 * No graphics context or audio device needed. */
public final class RouteChecks {
    private static final int[] CLOSED = {26, 47, 63, 95, 115, 142};
    private static final int[] BROKEN = {16, 39, 59, 91, 79, 120};

    private static void check(boolean condition, String problem) {
        if (!condition) throw new AssertionError(problem);
    }

    private static int index(Maze m, Point p) {
        return p.row() * m.width + p.col();
    }

    private static boolean open(Maze m, int cell, boolean broken) {
        char c = m.at(cell % m.width, cell / m.width);
        return Maze.walkable(c) || (broken && c == '%');
    }

    // Each state occupies one slot in a flat array. The first time this BFS
    // reaches the exit carrying all seals, it has the shortest possible walk.
    private static int reference(Maze m, boolean broken, List<Point> missing) {
        int n = m.width * m.depth, combinations = 1 << m.seals.size();
        int[] seal = new int[n];
        for (int i = 0; i < m.seals.size(); i++) seal[index(m, m.seals.get(i))] = 1 << i;
        int[] moves = {1, -1, m.width, -m.width};
        int[] queue = new int[n * combinations], distance = new int[queue.length];
        Arrays.fill(distance, -1);
        int tail = 0, exit = index(m, m.exit), seen = 0;
        boolean atExit = false;
        int origin = index(m, m.start);
        queue[tail++] = origin;
        distance[origin] = 0;
        for (int head = 0; head < tail; head++) {
            int state = queue[head], cell = state % n, collected = state / n;
            seen |= collected;
            if (cell == exit) {
                atExit = true;
                if (collected == combinations - 1) return distance[state];
            }
            for (int move : moves) {
                int near = cell + move;
                if (!open(m, near, broken)) continue;
                int candidate = (collected | seal[near]) * n + near;
                if (distance[candidate] >= 0) continue;
                distance[candidate] = distance[state] + 1;
                queue[tail++] = candidate;
            }
        }
        for (Point p : m.seals) if ((seen & seal[index(m, p)]) == 0) missing.add(p);
        if (!atExit) missing.add(m.exit);
        return -1;
    }

    private static int verify(String source, boolean broken) {
        var maze = new Maze(source);
        var plan = RoutePlan.solve(source, broken);
        List<Point> missing = new ArrayList<>();
        int expected = reference(maze, broken, missing);
        check(expected == plan.steps(), "Distance mismatch\n" + source);
        check(missing.equals(plan.missing()), "Wrong unreachable objectives\n" + source);
        List<Point> route = plan.path();
        if (expected < 0) {
            check(route.isEmpty(), "Disconnected plan has a route");
            return -1;
        }
        check(route.size() == expected + 1, "Wrong number of cells");
        check(route.get(0).equals(maze.start) && route.get(expected).equals(maze.exit), "Endpoints");
        check(route.containsAll(maze.seals), "Skipped a seal");
        for (int i = 1; i < route.size(); i++) {
            Point p = route.get(i - 1), q = route.get(i);
            check(Math.abs(p.col() - q.col()) + Math.abs(p.row() - q.row()) == 1, "Skipped tile");
            check(open(maze, index(maze, q), broken), "Walked through a barrier");
        }
        return expected;
    }

    private static void cases() {
        String line = "########\r\n#@.%S.E#\r\n########\r\n";
        check(verify(line, false) == -1 && verify(line, true) == 5, "Breakable gate");
        for (char obstruction : new char[]{'#', '^', 'v', '=', 'c'}) {
            String blocked = line.replace('%', obstruction);
            check(verify(blocked, true) == -1, "Unexpected shortcut through " + obstruction);
        }
        // The exit is reachable but one seal is not.
        check(verify("#########\n#@.E.S#S#\n#########", false) == -1, "Missing seal");
        // The seal is reachable but a single board blocks the exit.
        String exitOnly = "#########\n#@S.%E..#\n#########";
        check(verify(exitOnly, false) == -1 && verify(exitOnly, true) == 4, "Blocked exit");
        check(RoutePlan.solve(exitOnly, false).missing().equals(List.of(new Point(5, 1))),
                "Only the exit should be marked unreachable");
        // The runner crosses the exit before returning to it.
        check(verify("#########\n#S.E@..S#\n#########", false) == 11, "Revisit exit");
        for (Stage stage : Stage.values()) {
            var map = stage.maze();
            StringBuilder s = new StringBuilder();
            for (int z = 0; z < map.depth; z++) {
                for (int x = 0; x < map.width; x++) s.append(map.at(x, z));
                s.append('\n');
            }
            int walk = verify(s.toString(), false), shot = verify(s.toString(), true);
            check(walk > 0 && shot > 0 && shot <= walk, stage.title);
        }
    }

    // Include arbitrary drafts with loops, isolated pockets and ties between routes.
    private static void drafts() {
        Random random = new Random(7391);
        String tiles = ".........###%vc^=g+WH";
        for (int test = 0; test < 128; test++) {
            int side = test == 127 ? 41 : 11;
            char[][] grid = new char[side][side];
            for (char[] row : grid) Arrays.fill(row, '#');
            for (int z = 1; z < side - 1; z++) {
                for (int x = 1; x < side - 1; x++) {
                    grid[z][x] = tiles.charAt(random.nextInt(tiles.length()));
                }
            }
            grid[1][1] = '@';
            grid[side - 2][side - 2] = 'E';
            for (int i = 0; i < test % 8 + 1;) {
                int x = 1 + random.nextInt(side - 2), z = 1 + random.nextInt(side - 2);
                if ("@ES".indexOf(grid[z][x]) >= 0) continue;
                grid[z][x] = 'S';
                i++;
            }
            StringBuilder s = new StringBuilder();
            for (char[] row : grid) s.append(row).append('\n');
            verify(s.toString(), false);
            verify(s.toString(), true);
        }
    }

    private static void generated(int slot, long seed) {
        String source = MazeMaker.create(slot, seed);
        check(source.equals(MazeMaker.create(slot, seed)), "Seed repeatability");
        check(source.endsWith("\n") && !source.contains("\r"), "Line endings");
        Maze maze = new Maze(source);
        check(maze.width >= 7 && maze.width <= 41 && maze.depth >= 7 && maze.depth <= 41, "Size");
        check(maze.seals.size() == slot + 2 && maze.watchers.size() + maze.hunters.size() <= 16, "Objects");
        int walk = verify(source, false), shot = verify(source, true);
        check(walk > shot && shot > 0, "Gate shortcut " + slot + " seed " + seed);
        if (seed == 42) check(walk == CLOSED[slot] && shot == BROKEN[slot], "Starter distances");
        int x = maze.start.col(), z = maze.start.row();
        for (int n = 1; n < 4; n++) check(maze.at(x, z - n) == '.', "Obstructed start");
        check(maze.at(x, z - 4) == 'S', "First seal");
        Run run = new Run(Stage.values()[slot], maze);
        Commands keys = new Commands();
        keys.grapple = keys.fire = true;
        for (int i = 0; i < 23; i++) run.step(keys);
        check(run.count == 1 && run.shots == 2 && run.grapples == 1 && run.hitsTaken == 0
                && Math.round(run.trace.splits.get(0).time() * 120) == 23, "Opening");
    }

    public static void main(String[] args) {
        cases();
        drafts();
        for (int slot = 0; slot < 6; slot++) {
            var layouts = new HashSet<String>();
            for (int seed = 0; seed < 64; seed++) {
                generated(slot, seed);
                layouts.add(MazeMaker.create(slot, seed).replaceAll("[^#%]", "."));
            }
            check(layouts.size() >= 12, "Not enough variations in slot " + slot);
            generated(slot, Long.MIN_VALUE);
            generated(slot, Long.MAX_VALUE);
        }
        System.out.println("Workshop routes passed. 6 campaign maps, 128 drafts, 396 generated mazes.");
    }
}
