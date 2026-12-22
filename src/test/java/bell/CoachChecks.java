package bell;

import bell.breakline.Breakline;
import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Runner;

import java.util.Locale;

import static java.lang.Math.*;

/**
 * Six short keyboard drills that start at the same split as Tab + B.
 * Run against the game's classes and resources. No display, audio or save files.
 * Pass --events to see the cues during each example.
 */
public final class CoachChecks {
    private static final int HZ = Run.HZ;

    // All ticks use the original 120 Hz race clock, including the start point.
    // Move one action at a time. The window brackets one contiguous set of
    // input timings that beat the guide with this exact aim and movement.
    private record Drill(int course, int firstObjective, int start, int guideEnd,
                         int action, int end, int earliest, int latest) {}

    private static final Drill[] DRILLS = {
            new Drill(11,  1,    0,   51,   24,   24,   18,   50),
            new Drill(16,  3,  675, 1018,  688,  921,  676,  736),
            new Drill(21,  2,    1,   86,   20,   83,   15,   24),
            new Drill(26, 13, 1658, 1912, 1898, 1898, 1893, 1911),
            new Drill(31,  2,  172,  429,  260,  384,  207,  291),
            new Drill(36, 12, 2818, 3094, 2940, 3064, 2911, 3030)
    };

    private final Drill drill;
    private final Tape tape;
    private final Practice practice;

    private CoachChecks(Drill d) {
        drill = d;
        tape = GuideRuns.get(d.course / 10 - 1, d.course % 10 - 1);
        if (tape == null) throw new AssertionError("Missing guide for " + d.course);
        RaceSplits splits = new RaceSplits(tape, null, RaceSplits.Reference.NONE);
        RaceSplits.Row row = splits.rows.stream()
                .filter(r -> r.first() == d.firstObjective).findFirst().orElseThrow();
        practice = new Practice(tape, row.from(), row);
        if (round(practice.from() * HZ) != d.start || round(row.until() * HZ) != d.guideEnd)
            throw new AssertionError("Guide timing changed for " + d.course);
    }

    private static double progress(int tick, int low, int high) {
        return max(0, min(1, (tick - low) / (double) (high - low)));
    }

    // Positive yaw turns right from north. Positive pitch looks up. The
    // practice viewer lets players aim before the first clocked action.
    private static void face(Runner p, double yaw, double pitch) {
        p.look((float) (toRadians(yaw) - p.yaw), (float) (toRadians(pitch) - p.pitch));
    }

    private void input(Runner p, Commands c, int tick, int action) {
        c.clear();
        c.forward = 1;
        switch (drill.course) {
            case 11 -> {
                c.grapple = tick == 1;
                c.fire = tick == action;
            }
            case 16 -> {
                face(p, -4, 10 * (1 - progress(tick, 724, 754)));
                c.transform = tick == 676;
                c.grapple = tick == action;
                c.dash = tick == 795 || tick == 849 || tick == 903;
                c.fire = tick >= 907;
            }
            case 21 -> {
                face(p, -30, 3);
                c.grapple = tick == action;
                c.transform = tick == 46;
            }
            case 26 -> {
                double turn = progress(tick, 1870, 1894);
                face(p, 90 - 65 * turn, 4 * turn);
                c.dash = tick == 1690;
                c.fire = tick == action;
            }
            case 31 -> {
                c.dash = tick == 238;
                c.jump = tick == action;
                c.heldJump = tick >= action;
            }
            case 36 -> c.dash = tick == action;
            default -> throw new AssertionError(drill.course);
        }
    }

    // End on the same progress count as a player's practice session. Also
    // verify that the example solved the very same targets in the same order.
    private int play(int action, boolean showEvents) {
        Commands c = new Commands();
        Session s = practice.restart();
        DashBuffer dash = new DashBuffer();
        for (int tick = drill.start + 1; tick <= drill.guideEnd && !s.ended(); tick++) {
            s.events.clear();
            input(s.player, c, tick, action);
            dash.before(s, c);
            s.step(c);
            dash.after(s);
            if (showEvents) {
                for (Cue e : s.events) {
                    if (e.kind() != Cue.Kind.FOOT && e.kind() != Cue.Kind.IMPACT)
                        System.out.printf(Locale.ROOT, "    %4d %-8s speed %4.1f m/s%n",
                                tick, e.kind(), s.player.speed);
                }
            }
            if (s.other instanceof Breakline g && g.falls > 0) return -1;
            if (practice.reached(s)) {
                if (round(s.time() * HZ) != tick) throw new AssertionError("Clock drift");
                for (int i = drill.firstObjective - 1; i < practice.leg().number(); i++)
                    if (s.trace.splits.get(i).seal() != tape.splits().get(i).seal())
                        throw new AssertionError("Different target on " + drill.course);
                return tick;
            }
        }
        return -1;
    }

    private boolean faster(int tick) {
        int end = play(tick, false);
        return end > 0 && end < drill.guideEnd;
    }

    private void verify(boolean showEvents) {
        int end = play(drill.action, showEvents);
        if (end != drill.end || end >= drill.guideEnd)
            throw new AssertionError("Changed result on " + drill.course + " at " + end);
        int a = drill.action, b = a;
        while (a > drill.start + 1 && faster(a - 1)) a--;
        while (b < drill.guideEnd - 1 && faster(b + 1)) b++;
        if (a != drill.earliest || b != drill.latest)
            throw new AssertionError("Changed timing on " + drill.course + " at " + a + "-" + b);
        double elapsed = end / (double) HZ - practice.from();
        double guide = practice.leg().duration();
        System.out.printf(Locale.ROOT, "%d-%d  %02d  %s vs %s  %ss   action %d   range %d-%d%n",
                drill.course / 10, drill.course % 10, drill.firstObjective, Catalog.time(elapsed),
                Catalog.time(guide), Catalog.diff(elapsed - guide), drill.action, a, b);
    }

    static void run(boolean events) {
        for (Drill d : DRILLS) new CoachChecks(d).verify(events);
        System.out.println("Verified six practice shortcuts, their target IDs and input windows.");
    }

    public static void main(String[] args) {
        run(args.length > 0 && "--events".equals(args[0]));
    }
}
