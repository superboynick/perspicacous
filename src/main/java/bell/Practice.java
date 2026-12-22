package bell;

import bell.game.Trace;

/** A restart point reconstructed from the same inputs as the replay.
 * No access to the viewer, the live race or any score files is needed. */
public final class Practice {
    private final Tape tape;
    private final double from;
    private final Trace route;

    /** In the last quarter second, leave three seconds to retry the finish.
     * For a shorter recording that means starting at the beginning. */
    public Practice(Tape tape, double seconds) {
        if (tape == null || !Double.isFinite(seconds))
            throw new IllegalArgumentException("A recording and a finite playhead are required.");
        this.tape = tape;
        double start = seconds >= tape.duration() - .25 ? tape.duration() - 3 : seconds;
        Tape.Player player = tape.player();
        player.seek(Math.max(0, start));
        if (player.finished()) throw new IllegalArgumentException("Cannot practice from this recording.");
        // A playhead can be between steps or inside a recorded frame stall.
        // Only the time of the last simulated step belongs to the new run.
        from = player.session().time();
        player.seek(tape.duration());
        if (!player.valid() || !player.finished())
            throw new IllegalArgumentException("Recording no longer matches this course.");
        route = player.session().trace;
    }

    /** Each attempt owns its entire simulation, including cooldowns and AI.
     * A silent seek discards past cues but keeps all previous split times. */
    public Session restart() {
        Tape.Player player = tape.player();
        player.seek(from);
        if (player.finished() || player.session().time() != from)
            throw new IllegalStateException("The practice point could not be restored.");
        return player.session();
    }

    /** Absolute race time at the restart point. */
    public double from() { return from; }

    /** Original finish or loss time on that same clock. */
    public double target() { return tape.duration(); }

    /** Request once per practice. The returned lists belong to the caller. */
    public Trace reference() {
        Trace copy = new Trace();
        copy.points.addAll(route.points);
        copy.splits.addAll(route.splits);
        return copy;
    }
}
