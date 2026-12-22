package bell;

import bell.game.Run;
import bell.game.Trace;

import java.io.IOException;
import java.io.InputStream;

/** Bundled demonstration routes. No player profile or personal score file
 * participates in loading, validating or watching these recordings. */
public final class GuideRuns {
    private GuideRuns() {}

    private record Guide(Tape tape, Trace route) {}
    private static final Guide MISSING = new Guide(null, null);
    private static final Guide[][] cache = new Guide[Catalog.MODES][];

    static {
        for (int m = 0; m < cache.length; m++) cache[m] = new Guide[Catalog.COUNTS[m]];
    }

    static String resource(int key) { return "/guides/race-" + key + ".ctape"; }

    /** Each caller can create its own independent playhead via tape.player(). */
    public static Tape get(int mode, int index) {
        return guide(mode, index).tape();
    }

    /** Request once per race. The small route lists belong to the caller.
     * Trace.Sample and Trace.Split themselves are immutable records. */
    public static RecordBook.Best best(int mode, int index) {
        Guide guide = guide(mode, index);
        if (guide == MISSING) return null;
        Trace copy = new Trace();
        copy.points.addAll(guide.route().points);
        copy.splits.addAll(guide.route().splits);
        return new RecordBook.Best(guide.tape().duration(), copy);
    }

    private static synchronized Guide guide(int mode, int index) {
        if (mode < 0 || mode >= cache.length || index < 0 || index >= cache[mode].length) return MISSING;
        if (cache[mode][index] == null) cache[mode][index] = load(mode * 100 + index);
        return cache[mode][index];
    }

    private static Guide load(int key) {
        try (InputStream in = GuideRuns.class.getResourceAsStream(resource(key))) {
            Tape tape = Tape.read(in, key);
            if (tape == null) return MISSING;
            // Reject obsolete inputs even if their file is structurally sound.
            // The last tick checks the entire route and every checkpoint.
            Tape.Player pilot = tape.player();
            pilot.seek(tape.duration());
            Session run = pilot.session();
            if (!pilot.valid() || !pilot.finished() || run.state() != Run.State.CLEARED) return MISSING;
            return new Guide(tape, run.trace);
        } catch (IOException ignored) {
            return MISSING;
        }
    }
}
