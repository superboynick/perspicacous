package bell.game;

import java.util.ArrayList;
import java.util.Random;

import static bell.game.Cue.Kind.*;
import static bell.game.Maze.*;
import static java.lang.Math.*;

/** Walking, pursuit and obstacle tests. Drives the public inputs, never places
 * a live runner on a desired checkpoint or edits a pursuit or damage timer. */
public final class BellChecks {
    private BellChecks() {}
    private static final float TURN = (float) toRadians(96) / Run.HZ;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static int count(Run r, Cue.Kind kind) {
        int n = 0;
        for (Cue e : r.events) if (e.kind() == kind) n++;
        return n;
    }

    private static void step(Run r, Commands input) {
        Runner p = r.player;
        float x = p.x, z = p.z;
        r.step(input);
        check(p.dist(x, z) <= 35 * Run.STEP, "Sudden displacement");
        check(r.maze.floorAt(p.x, p.z, Runner.RADIUS) <= p.y + .004f, "Runner inside solid");
        if (r.maze.lowRoof(p.x, p.z, Runner.RADIUS))
            check(p.low && p.eyeY() < CEILING && p.y + p.height() <= CEILING, "Blocked ceiling");
        for (Shade s : r.shades) if (s.alive() && s.hunter) {
            check(r.maze.floorAt(s.x, s.z, Runner.RADIUS) == 0, "Pursuer inside solid");
            check(!r.maze.lowRoof(s.x, s.z, Runner.RADIUS), "Pursuer entered crawlspace");
        }
    }

    /** A cautious first pass follows the displayed route, with no precomputed
     * turns. Reconsider the keys at 10 Hz and pause 400 ms after each seal. */
    private static Run walk(Stage stage, boolean transform, boolean wrongTurn) {
        Run r = new Run(stage);
        Runner p = r.player;
        Commands input = new Commands();
        if (wrongTurn) {
            for (int i = 0; i < 240; i++) {
                p.look((float) PI / 240, 0);
                step(r, input);
            }
            check(r.time() == 0, "Looking around started the clock");
            input.forward = 1;
            for (int i = 0; i < 132; i++) step(r, input);
            check(p.speed < .01f && r.count == 0, "Missed the dead end");
        }
        int pause = 0, blocked = 0;
        float remaining = 0;
        for (int frame = 0; frame < Run.HZ * 150 && !r.ended(); frame++) {
            if (r.ticks % 12 == 0) {
                Point objective = r.nav.nearest(r);
                int mark = r.nav.hint(objective, p);
                check(mark >= 0, "Unreachable objective");
                float x = center(mark % r.maze.width), z = center(mark / r.maze.width);
                remaining = (float) IEEEremainder(atan2(x - p.x, p.z - z) - p.yaw, PI * 2);
                input.clear();
                if (pause <= 0 && abs(remaining) < .24f) input.forward = 1;
                input.transform = transform && pause <= 0 && p.charge >= 1;
            }
            float turn = max(-TURN, min(TURN, remaining));
            p.look(turn, 0);
            remaining -= turn;
            int seals = r.count;
            step(r, input);
            pause = r.count > seals ? 48 : pause - 1;
            blocked = input.forward > 0 && p.speed < .25f ? blocked + 1 : 0;
            check(blocked < Run.HZ / 2, "Repeatedly directed into an obstacle");
            check(p.y == 0 && !p.low && p.grounded, "Ground guide took a shortcut");
        }
        check(r.state == Run.State.CLEARED && r.open(), "Walking route failed on " + stage);
        check(r.trace.splits.size() == r.taken.length && count(r, WIN) == 1, "Walking splits");
        check(r.hitsTaken == count(r, HURT) && r.player.hearts > 0, "Damage events");
        check((r.changes > 0) == transform && count(r, DEMON) == r.changes, "Transformation");
        check(r.grapples + r.slides + r.dashes + r.shots + r.jumps == 0, "Unintended ability");
        return r;
    }

    private static void waitForHunters(Stage stage) {
        Run r = new Run(stage);
        Commands in = new Commands();
        in.forward = 1;
        step(r, in);
        in.clear();
        for (int i = 0; !r.ended() && i < 50 * Run.HZ; i++) step(r, in);
        if (r.maze.hunters.isEmpty()) {
            check(!r.ended() && r.hitsTaken == 0, "Introduction should allow a safe look around");
            return;
        }
        check(r.state == Run.State.LOST && r.player.hearts == 0, "Lost pursuer on " + stage);
        check(count(r, HUNT) > 0 && count(r, HURT) == 3 && count(r, DEATH) == 1, "Hunt warnings");
        int tick = r.ticks, events = r.events.size();
        in.fire = in.dash = in.transform = true;
        r.step(in);
        check(r.ticks == tick && r.events.size() == events && r.shots == 0, "Death did not freeze input");
    }

    private static Run lane(String cells) {
        StringBuilder source = new StringBuilder("#########\n");
        for (char c : cells.toCharArray()) source.append("#...").append(c).append("...#\n");
        return new Run(Stage.THRESHOLD, new Maze(source + "#########\n"));
    }

    /** Two distant hunters take opposite blind corners into the same
     * one-cell approach. The runner waits against the wall at its end. */
    private static void narrowPursuit(Stage stage) {
        String track = """
                ###############
                #H....###....H#
                #####.###.#####
                #.....###.....#
                #.###########.#
                #.............#
                #######.#######
                #######.#######
                #######@#######
                #######.#######
                #######S#######
                #######E#######
                ###############
                """;
        Run r = new Run(stage, new Maze(track)), replay = new Run(stage, new Maze(track));
        Commands in = new Commands();
        Shade a = r.shades.get(0), b = r.shades.get(1);
        float closest = Float.POSITIVE_INFINITY;
        for (int tick = 0; tick < 30 * Run.HZ && !r.ended(); tick++) {
            float ax = a.x, az = a.z, bx = b.x, bz = b.z;
            boolean windingA = a.windup > 0, windingB = b.windup > 0;
            in.strafe = tick < 35 ? 1 : 0;
            step(r, in);
            replay.step(in);
            check(hypot(a.x - ax, a.z - az) <= 8 * Run.STEP && hypot(b.x - bx, b.z - bz) <= 8 * Run.STEP,
                    "Crowding added speed");
            check(!windingA || a.x == ax && a.z == az, "First hunter moved during the telegraph");
            check(!windingB || b.x == bx && b.z == bz, "Second hunter moved during the telegraph");
            for (int i = 0; i < r.shades.size(); i++) {
                Shade first = r.shades.get(i), second = replay.shades.get(i);
                check(first.x == second.x && first.z == second.z && first.windup == second.windup,
                        "Pursuit was not repeatable");
            }
            closest = min(closest, (float) hypot(a.x - b.x, a.z - b.z));
        }
        check(closest > .70f && closest < 1, "Hunters overlapped or failed to converge");
        check(r.state == Run.State.LOST && r.hitsTaken == 3 && replay.events.equals(r.events),
                "Narrow pursuit broke damage or event order");
    }

    private static void enemies() {
        Commands in = new Commands();
        Run r = lane("ESW%@.");
        in.forward = 1;
        for (int t = 0; t < 4 * Run.HZ; t++) step(r, in);
        check(count(r, STRIKE) == 0 && r.aim(false) == null, "Watcher saw through a gate");
        in.clear();
        in.fire = true;
        step(r, in);
        in.clear();
        for (int t = 0; t < 2 * Run.HZ; t++) step(r, in);
        check(r.maze.revision == 1 && count(r, STRIKE) == 1 && r.hitsTaken == 1, "Opened line of fire");

        r = lane("EW..SS@.");
        in.forward = 1;
        for (int i = 0; r.count < 2 && i < Run.HZ; i++) step(r, in);
        check(r.player.charge == 1, "Uncharged after two seals");
        in.clear();
        in.transform = true;
        for (int i = 0; i < 5 * Run.HZ; i++) step(r, in);
        check(r.player.powered() && count(r, STRIKE) >= 2 && r.hitsTaken == 0, "Demon immunity");
        for (int i = 0; i < 3 * Run.HZ; i++) step(r, in);
        check(!r.player.powered() && r.hitsTaken > 0, "Immunity persisted after transformation");

        r = lane("EHSS@.");
        in.clear();
        in.forward = 1;
        for (int i = 0; i < 3 * Run.HZ && !r.ended(); i++) {
            in.transform = r.player.charge == 1;
            step(r, in);
        }
        check(r.open() && r.state == Run.State.CLEARED && count(r, PARRY) == 1
                && r.kills == 1 && r.hitsTaken == 0, "Demon did not clear a charging hunter");
    }

    private static void obstacles() {
        Commands in = new Commands();
        in.forward = 1;
        Run r = lane("ES==^@.");
        for (int t = 0; !r.player.onPad && t < Run.HZ; t++) step(r, in);
        check(r.player.onPad && r.player.vy > 0, "Pad did not launch");
        in.clear();
        for (int i = 0; i < 2 * Run.HZ; i++) step(r, in);
        check(r.player.grounded && r.player.onPad && count(r, BOOST) == 1, "Pad repeat");
        int exit = r.nav.hint(r.nav.nearest(r), r.player);
        check(exit >= 0 && walkable(r.maze.at(exit % r.maze.width, exit / r.maze.width)),
                "No guidance off a spent pad");

        for (String track : new String[]{"ES==^@.", "ESc@.", "ESv@."}) {
            r = lane(track);
            in.clear();
            in.forward = 1;
            in.jump = track.contains("v");
            in.slide = track.contains("c");
            boolean crossed = false;
            for (int i = 0; i < 6 * Run.HZ && !r.ended(); i++) {
                step(r, in);
                if (i == 26) in.slide = false;
                if (r.ended()) break;
                Runner p = r.player;
                if (p.y > 0 || p.low) {
                    int mark = r.nav.hint(r.nav.nearest(r), p);
                    check(mark >= 0, "No guidance over an obstacle");
                    check(r.nav.hintY(mark) > top(r.maze.at(mark % r.maze.width, mark / r.maze.width)),
                            "Marker buried in a platform");
                    crossed |= !walkable(r.maze.at(p.x, p.z));
                }
            }
            check(crossed && r.state == Run.State.CLEARED, "Obstacle blocked " + track);
        }
    }

    /** Static geometry only. Compare the continuous clearance check with
     * independent, closely spaced samples towards the indicated turn. */
    private static int routes(Stage stage, boolean stress) {
        Maze m = stage.maze();
        Navigation nav = new Navigation(m);
        var goals = new ArrayList<>(m.seals);
        goals.add(m.exit);
        Random rng = new Random(964139);
        int checks = 0;
        for (int row = 1; row < m.depth - 1; row++) for (int col = 1; col < m.width - 1; col++) {
            if (!walkable(m.at(col, row))) continue;
            for (int i = 0; i < (stress ? 100 : goals.size()); i++) {
                float x = center(col), z = center(row);
                if (stress) {
                    x += (rng.nextFloat() - .5f) * CELL;
                    z += (rng.nextFloat() - .5f) * CELL;
                    if (m.floorAt(x, z, Runner.RADIUS) > 0 || m.lowRoof(x, z, Runner.RADIUS)) continue;
                }
                Point goal = goals.get(stress ? rng.nextInt(goals.size()) : i);
                if (goal.col() == col && goal.row() == row) continue;
                Runner start = new Runner(x, z);
                nav.update(x, z);
                int hint = nav.hint(goal, start);
                check(hint >= 0, "No pedestrian guidance");
                float tx = center(hint % m.width), tz = center(hint / m.width);
                check(start.dist(tx, tz) > .1f, "No progress towards target");
                check(m.visible(x, start.eyeY(), z, tx, nav.hintY(hint), tz), "Invisible walking marker");
                int n = (int) ceil(start.dist(tx, tz) / .05f);
                for (int j = 1; j <= n; j++) {
                    float px = x + (tx - x) * j / n, pz = z + (tz - z) * j / n;
                    check(m.floorAt(px, pz, Runner.RADIUS) == 0 && !m.lowRoof(px, pz, Runner.RADIUS)
                            && m.at(px, pz) != '^', "Guidance steered into an obstacle");
                }
                checks++;
            }
        }
        return checks;
    }

    private static void verify(boolean verbose, boolean stress) {
        enemies();
        obstacles();
        int checks = 0;
        for (Stage stage : Stage.values()) {
            checks += routes(stage, false);
            if (stress) checks += routes(stage, true);
            waitForHunters(stage);
            narrowPursuit(stage);
            for (boolean wrongTurn : new boolean[]{false, true}) {
                for (boolean transform : new boolean[]{false, true}) {
                    Run r = walk(stage, transform, wrongTurn);
                    if (verbose) System.out.printf("%s %-8s %-3s  %6.3fs   %d hits   %2d alerts   %d changes%n",
                            stage.id, wrongTurn ? "detour" : "direct", transform ? "W+E" : "W",
                            r.time(), r.hitsTaken, count(r, HUNT), r.changes);
                }
            }
        }
        System.out.printf("Last Bell passed 24 guided walks, 6 idle starts, 6 narrow pursuits and %,d walking hints.%n", checks);
    }

    public static void verify() { verify(false, false); }
    public static void main(String[] args) { verify(true, args.length > 0 && args[0].equals("--stress")); }
}
