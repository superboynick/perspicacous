package bell;

import bell.breakline.Breakline;
import bell.game.Commands;
import bell.game.Run;
import bell.game.Runner;

import static java.lang.Math.*;

/** Exercise the same navigation hints shown while racing and watching a guide. */
public final class PortHintChecks {
    private PortHintChecks() {}

    public static void run() {
        missedCorner();
        for (int i = 0; i < Breakline.COUNT; i++) checkGuide(i);
    }

    private static Tape.Player guide(int index) {
        Tape tape = GuideRuns.get(Session.PORT, index);
        if (tape == null) throw new AssertionError("Missing Breakline guide " + index);
        return tape.player();
    }

    private static void checkGuide(int index) {
        Tape.Player replay = guide(index);
        Breakline race = (Breakline) replay.session().other;
        while (!replay.finished()) {
            boolean riding = race.grinding() || race.wallRunning();
            replay.step();
            String hint = race.panel(false).hint();
            if (hint.contains("Missed") || riding && hint.contains("side path"))
                throw new AssertionError(race.title(false) + " at tick " + race.ticks + ": " + hint);
        }
        if (!replay.valid() || race.state != Run.State.CLEARED || race.time() > race.target())
            throw new AssertionError("Incomplete S route on " + race.title(false));
    }

    private static void missedCorner() {
        Tape.Player replay = guide(3);
        Breakline race = (Breakline) replay.session().other;
        Runner p = race.player;
        // Leave the Hammerhead guide just before gate 06. Turn west inside
        // its left post and join the next bridge without passing the arch.
        while (!replay.finished() && (race.gates < 5 || p.z > 38.2f)) replay.step();
        Commands keys = new Commands();
        keys.forward = 1;
        keys.heldJump = true;
        for (int i = 0; i < 4 * Run.HZ && p.x > 100; i++) {
            double yaw = p.x > 129.5 ? -PI / 2 : atan2(-7, p.z - 32);
            p.look((float) max(-.175, min(.175, yaw - p.yaw)), 0);
            race.advance(keys);
            if (p.x < 122 && !race.panel(false).hint().contains("Missed"))
                throw new AssertionError("Gate 06 skipped but still prompted to turn at x=" + p.x);
        }
        if (p.x > 100 || race.gates != 5 || race.falls > 0 || !race.panel(true).hint().contains("错过"))
            throw new AssertionError("Expected a missed gate warning at the next arch");
        keys.transform = true;
        race.advance(keys);
        // Wait out the temporary recovery message that masks route hints.
        keys.clear();
        for (int i = 0; i < Run.HZ; i++) race.advance(keys);
        if (race.gates != 5 || race.resets != 1 || race.panel(false).hint().contains("Missed"))
            throw new AssertionError("Missed gate warning survived reset");
    }
}
