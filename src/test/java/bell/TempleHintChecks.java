package bell;

import bell.game.Aim;
import bell.game.Commands;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Stage;

import static java.lang.Math.atan2;

/** The hook can see a seal even when a vault is needed to reach it. */
public final class TempleHintChecks {
    private TempleHintChecks() {}

    public static void run() {
        for (Stage stage : Stage.values()) checkGuide(stage);
        jumpThenHook();
        shootOverWall();
        slidePastCorner();
    }

    private static Tape.Player guide(Stage stage) {
        Tape tape = GuideRuns.get(Session.BELL, stage.ordinal());
        if (tape == null) throw new AssertionError("Missing temple guide " + stage);
        return tape.player();
    }

    private static void checkGuide(Stage stage) {
        Tape.Player replay = guide(stage);
        Run race = replay.session().bell;
        if (Aim.hint(race) != Aim.Hint.HOOK) throw new AssertionError("Missing first hook on " + stage);
        while (!replay.finished()) {
            Aim.Hint action = Aim.hint(race);
            if (action == Aim.Hint.JUMP || action == Aim.Hint.BREAK)
                throw new AssertionError(stage + " unexpected wall warning at " + race.ticks);
            replay.step();
        }
        if (!replay.valid() || race.state != Run.State.CLEARED || race.time() > stage.target)
            throw new AssertionError("Incomplete S route on " + stage);
    }

    /** Leave the guide just north of the three low walls. Look at the
     * central seal instead of turning towards it halfway through the jump. */
    private static Run approach() {
        Tape.Player replay = guide(Stage.FOUNDRY);
        Run race = replay.session().bell;
        Runner p = race.player;
        while (!replay.finished() && (race.count < 4 || p.z < 27.5f)) replay.step();
        float x = Maze.center(16), z = Maze.center(10);
        p.look((float) atan2(x - p.x, p.z - z) - p.yaw,
                (float) atan2(Aim.SEAL_Y - p.eyeY(), p.dist(x, z)) - p.pitch);
        Aim.Target hook = race.aim(true);
        if (hook == null || hook.x() != x || hook.z() != z || Aim.hint(race) != Aim.Hint.JUMP)
            throw new AssertionError("Expected a visible seal and a jump prompt");
        return race;
    }

    private static void jumpThenHook() {
        Run race = approach();
        Commands keys = new Commands();
        keys.forward = 1;
        keys.jump = true;
        int start = race.ticks;
        do {
            race.step(keys);
            if (Aim.hint(race) == Aim.Hint.JUMP) throw new AssertionError("Double jump prompt");
        } while (Aim.hint(race) != Aim.Hint.HOOK && race.ticks - start < Run.HZ / 3);
        if (Aim.hint(race) != Aim.Hint.HOOK) throw new AssertionError("No hook offered above wall");
        keys.grapple = true;
        for (int i = 0; i < Run.HZ && race.count == 4; i++) race.step(keys);
        if (race.count != 5 || race.player.z < 36) throw new AssertionError("Hook caught on wall");
    }

    private static void shootOverWall() {
        Run race = approach();
        Commands keys = new Commands();
        keys.forward = 1;
        for (int i = 0; i < Run.HZ && Aim.hint(race) != Aim.Hint.BREAK; i++) race.step(keys);
        if (Aim.hint(race) != Aim.Hint.BREAK) throw new AssertionError("Missing short-range strike");
        keys.fire = true;
        race.step(keys);
        if (race.count != 5 || race.player.z >= 32) throw new AssertionError("Strike failed over wall");
    }

    /** The west approach to the central seal in Petal Heights, isolated.
     * The direct ray clips the wall, but the hook slides along its north face. */
    private static void slidePastCorner() {
        Run race = new Run(Stage.BLOOM, new Maze("""
                ########
                #@....E#
                #..v.S.#
                ########
                """));
        race.player.look((float) atan2(16, -4), 0);
        if (Aim.hint(race) != Aim.Hint.HOOK) throw new AssertionError("Suppressed a clear side pull");
        Commands keys = new Commands();
        keys.grapple = true;
        for (int i = 0; i < Run.HZ && !race.open(); i++) race.step(keys);
        if (!race.open()) throw new AssertionError("Hook failed to round the corner");
    }
}
