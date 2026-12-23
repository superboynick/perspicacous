package bell;

import bell.game.Run;
import bell.game.Trace;

import java.io.IOException;
import java.io.InputStream;

/** Bundled demonstration routes. No player profile or personal score file
 * participates in loading, validating or watching these recordings. */
public final class GuideRuns {
    private GuideRuns() {}

    private record Guide(Tape tape, Trace route, String clock) {}
    private static final Guide MISSING = new Guide(null, null, "--:--.---");
    private static final Guide[][] cache = new Guide[Catalog.MODES][];
    private static final Guide[] well = new Guide[WellRoute.COUNT];

    static {
        for (int m = 0; m < cache.length; m++) cache[m] = new Guide[Catalog.COUNTS[m]];
    }

    static String resource(int key) { return "/guides/race-" + key + ".ctape"; }

    /** The menu reads just the selected tape. Playback and racing verify the full route. */
    public static String clock(int mode, int index) {
        return clock(mode,index,WellRoute.DROP);
    }

    public static String clock(int mode,int index,WellRoute route){
        return guide(mode,index,route,false).clock();
    }

    /** Each caller can create its own independent playhead via tape.player(). */
    public static Tape get(int mode, int index) {
        return get(mode,index,WellRoute.DROP);
    }

    public static Tape get(int mode,int index,WellRoute route){
        return guide(mode,index,route,true).tape();
    }

    /** Request once per race. The small route lists belong to the caller.
     * Trace.Sample and Trace.Split themselves are immutable records. */
    public static RecordBook.Best best(int mode, int index) {
        return best(mode,index,WellRoute.DROP);
    }

    public static RecordBook.Best best(int mode,int index,WellRoute route){
        Guide guide = guide(mode,index,route,true);
        if (guide == MISSING) return null;
        Trace copy = new Trace();
        copy.points.addAll(guide.route().points);
        copy.splits.addAll(guide.route().splits);
        return new RecordBook.Best(guide.tape().duration(), copy);
    }

    private static synchronized Guide guide(int mode,int index,WellRoute route,boolean verify) {
        if (mode < 0 || mode >= cache.length || index < 0 || index >= cache[mode].length) return MISSING;
        boolean choice=WellRoute.available(mode,index);
        Guide[] courses=choice?well:cache[mode];
        int slot=choice?route.ordinal():index;
        if(courses[slot]==null){
            int key=mode*100+index;
            courses[slot]=load(key,choice?route.resource():resource(key));
        }
        Guide guide=courses[slot];
        if(verify && guide!=MISSING && guide.route()==null)courses[slot]=verified(guide);
        return courses[slot];
    }

    private static Guide verified(Guide guide) {
        // Reject obsolete inputs even if their file is structurally sound.
        // The last tick checks the entire route and every checkpoint.
        Tape.Player pilot = guide.tape().player();
        pilot.seek(guide.tape().duration());
        Session run = pilot.session();
        if (!pilot.valid() || !pilot.finished() || run.state() != Run.State.CLEARED) return MISSING;
        return new Guide(guide.tape(), run.trace, guide.clock());
    }

    private static Guide load(int key,String path) {
        try (InputStream in = GuideRuns.class.getResourceAsStream(path)) {
            Tape tape = Tape.read(in, key);
            return tape == null ? MISSING : new Guide(tape, null, Catalog.time(tape.duration()));
        } catch (IOException ignored) {
            return MISSING;
        }
    }
}
