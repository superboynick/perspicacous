package bell;

import bell.breakline.Breakline;
import bell.game.Commands;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Shade;
import bell.game.Trace;
import bell.whiteout.Whiteout;

import java.io.IOException;
import java.util.Arrays;

/** Exact comparisons with independent, uninterrupted playback. */
public final class PracticeChecks {
    private PracticeChecks() {}

    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
    }

    private static void same(Session expected, Session actual) {
        check(expected != actual && expected.player != actual.player && expected.trace != actual.trace
                && expected.events != actual.events, "Shared practice state");
        check(expected.key() == actual.key() && expected.time() == actual.time()
                && expected.state() == actual.state() && expected.roll() == actual.roll(), "Wrong tick");
        Runner a = expected.player, b = actual.player;
        check(a.x == b.x && a.y == b.y && a.z == b.z && a.yaw == b.yaw && a.pitch == b.pitch
                && a.vx == b.vx && a.vy == b.vy && a.vz == b.vz && a.grounded == b.grounded
                && a.low == b.low && a.hearts == b.hearts && a.demon == b.demon && a.charge == b.charge
                && a.dash == b.dash && a.dashCooldown == b.dashCooldown && a.pull == b.pull
                && a.pullCooldown == b.pullCooldown && a.gun == b.gun && a.slide == b.slide
                && a.slideCooldown == b.slideCooldown && a.jumpBuffer == b.jumpBuffer, "Runner diverged");
        check(expected.trace.points.equals(actual.trace.points)
                && expected.trace.splits.equals(actual.trace.splits), "Practice route changed");
        if (expected.bell != null) {
            Run left = expected.bell, right = actual.bell;
            check(Arrays.equals(left.taken, right.taken) && Arrays.equals(left.spent, right.spent)
                    && left.shades.size() == right.shades.size() && left.bolts.size() == right.bolts.size(),
                    "Maze state changed");
            for (int i=0; i<left.shades.size(); i++) {
                Shade x = left.shades.get(i), y = right.shades.get(i);
                check(x != y && x.x == y.x && x.z == y.z && x.cooldown == y.cooldown
                        && x.health == y.health && x.routeCell == y.routeCell, "Pursuit changed");
            }
        } else if (expected.other instanceof Whiteout left) {
            Whiteout right = (Whiteout)actual.other;
            check(left.count() == right.count() && left.tool() == right.tool()
                    && left.guideMarkers().equals(right.guideMarkers()), "Drone or loadout changed");
        } else {
            Breakline left = (Breakline)expected.other, right = (Breakline)actual.other;
            check(left.gates == right.gates && left.falls == right.falls
                    && left.grinding() == right.grinding() && left.wallRunning() == right.wallRunning(),
                    "Gate or attachment changed");
        }
    }

    private static void guide(Tape tape) {
        Tape.Player viewer = tape.player();
        for (int i=0; i<tape.ticks()/2; i++) check(viewer.step(), "Pilot stopped early");
        double playhead = viewer.time() + .5 / Run.HZ;
        Practice practice = new Practice(tape, playhead);
        check(practice.from() == viewer.time() && practice.target() == tape.duration(), "Fractional step");
        Session one = practice.restart();
        same(viewer.session(), one);
        check(one.events.isEmpty(), "Played a pre-takeover event");
        Commands input = new Commands();
        input.forward = 1;
        input.jump = input.dash = input.fire = true;
        one.step(input);
        one.player.look(.5f, .1f);
        one.trace.points.clear();
        one.trace.splits.clear();
        Trace ghost = practice.reference();
        check(tape.matches(new RecordBook.Best(practice.target(), ghost)), "Missing complete ghost");
        ghost.points.clear();
        ghost.splits.clear();
        Session two = practice.restart();
        same(viewer.session(), two);
        check(two.events.isEmpty() && viewer.time() == practice.from(), "Practice advanced the viewer");
        viewer.seek(tape.duration());
        check(viewer.valid() && viewer.session().trace.points.equals(practice.reference().points)
                && viewer.session().trace.splits.equals(practice.reference().splits), "Shared reference lists");
        // Split times are stored as floats. A rounded-down split must still include its tick.
        float first = tape.splits().get(0).time();
        Practice split = new Practice(tape, first);
        viewer.seek(first);
        same(viewer.session(), split.restart());
        check(!viewer.session().trace.splits.isEmpty(), "Rounded split skipped its objective");
    }

    private static Tape loss(boolean damaged) {
        Session run = Catalog.start(Session.SNOW, 0);
        Tape.Recorder recorder = new Tape.Recorder();
        Commands input = new Commands();
        for (int i=0; i<60*Run.HZ && !run.ended(); i++) {
            input.forward = i==0 ? 1 : 0;
            if (i==50) {
                recorder.skip(run, 2.25);
                run.skipTime(2.25);
            }
            recorder.capture(run, input);
            run.step(input);
            run.events.clear();
        }
        check(run.state() == Run.State.LOST, "Idle run should have been caught");
        if (damaged) run.trace.points.clear();
        Tape attempt = recorder.finish(run);
        check(attempt != null, "Missing failed attempt");
        return attempt;
    }

    private static void stalledLoss() {
        Tape tape = loss(false);
        double before = 50.0 / Run.HZ;
        Practice stall = new Practice(tape, before + 1);
        Session run = stall.restart();
        check(stall.from() == before && run.time() == before, "Charged a partial stall");
        run.step(new Commands());
        check(run.time() == 51.0 / Run.HZ, "Practice inherited a future stall");
        Practice after = new Practice(tape, 51.0 / Run.HZ + 2.25);
        check(after.from() == 51.0 / Run.HZ + 2.25 && after.restart().time() == after.from(),
                "A completed stall disappeared");
        Tape.Player viewer = tape.player();
        viewer.seek(tape.duration()-3);
        for (double at : new double[]{tape.duration()-.25, tape.duration(), tape.duration()+1}) {
            Practice finish = new Practice(tape, at);
            same(viewer.session(), finish.restart());
            check(finish.target() == tape.duration(), "Lost the original loss time");
        }
        check(new Practice(tape, tape.duration()-.26).from() > viewer.time(), "Rewound too soon");
        check(new Practice(tape, -1).restart().state() == Run.State.READY, "Practice before start");
        try {
            new Practice(loss(true), before);
            throw new AssertionError("Accepted a recording with an invalid final route");
        } catch (IllegalArgumentException expected) { }
    }

    private static void oldHarborJump() throws IOException {
        Tape original;
        try (var in = PracticeChecks.class.getResourceAsStream("/legacy/port-early-jump.ctape")) {
            original = Tape.read(in, 200);
        }
        check(original != null, "Missing legacy recording");
        Practice early = new Practice(original, 300.0 / Run.HZ);
        for (int attempt=0; attempt<2; attempt++) {
            Session run = early.restart();
            Commands in = new Commands();
            in.forward = 1;
            in.heldJump = in.jump = true;
            for (int i=300; i<485; i++) run.step(in);
            check(((Breakline)run.other).falls == 1, "Legacy practice lost original jump physics");
        }
        Session recovered = new Practice(original, 500.0 / Run.HZ).restart();
        check(((Breakline)recovered.other).falls == 1 && recovered.events.isEmpty(), "Missed a recovery");
    }

    public static void run() throws IOException {
        for (int m=0; m<Catalog.MODES; m++) for (int i=0; i<Catalog.COUNTS[m]; i++)
            guide(GuideRuns.get(m, i));
        stalledLoss();
        oldHarborJump();
        System.out.println("Verified " + Catalog.TOTAL + " practice routes, independent retries, stalls, losses and legacy jumps.");
    }

    public static void main(String[] args) throws IOException { run(); }
}
