package bell;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Trace;

import java.util.ArrayList;
import java.util.function.Consumer;

/** Two independent simulations on one starting gun. Only the caller advances
 * the clock, so a menu, countdown or pause costs neither runner any time. */
final class TwinRace {
    private final Lane[] lanes = new Lane[2];
    private final TwinGhost[] ghosts = {new TwinGhost(), new TwinGhost()};
    private final Practice segment;
    private long ticks;
    private double skipped;

    /** A null source means live controls. Supply tapes verified by GuideRuns
     * or RaceExchange, or the winning tapes from a previous round. */
    TwinRace(int mode, int index, Tape left, Tape right) {
        this(mode, index, left, right, 0, 0);
    }

    /** Recreate the two starts exactly when watching a local round.
     * An ordinary .ctape starts at its first action, without a reaction delay. */
    TwinRace(int mode, int index, Tape left, Tape right, double leftDelay, double rightDelay) {
        segment = null;
        if (mode < 0 || mode >= Catalog.MODES || index < 0 || index >= Catalog.COUNTS[mode])
            throw new IllegalArgumentException("Unknown course");
        lanes[0] = new Lane(mode, index, left, leftDelay);
        lanes[1] = new Lane(mode, index, right, rightDelay);
    }

    /** A segment uses two fresh copies of ONE start state, with no recorder. */
    TwinRace(Practice from) {
        if (from.leg() == null) throw new IllegalArgumentException("Pick a timed segment");
        segment = from;
        lanes[0] = new Lane(from.restart());
        lanes[1] = new Lane(from.restart());
    }

    Session game(int side) { return lanes[side].game; }
    Trace ghost(int observer) { return ghosts[observer].view(game(observer), game(1 - observer)); }
    boolean live(int side) { return lanes[side].player == null; }
    Tape tape(int side) { return lanes[side].tape; }
    boolean cleared(int side) {
        return segment != null ? segment.reached(game(side)) : game(side).state() == Run.State.CLEARED;
    }
    boolean stopped(int side) { return game(side).ended() || segment != null && cleared(side); }
    boolean done() { return stopped(0) && stopped(1); }

    /** End time of a screening is known even before the first frame. */
    double duration() {
        if (done()) return Math.max(time(0), time(1));
        if (live(0) || live(1)) return Double.NaN;
        return Math.max(reaction(0) + tape(0).duration(), reaction(1) + tape(1).duration());
    }

    // Count whole steps rather than adding 1/120 on every frame. A recording
    // can finish part way through a clock step, for example after a short stall.
    private double clock() { return ticks / (double) Run.HZ + skipped; }
    double elapsed() { return done() ? duration() : clock(); }

    double reaction(int side) {
        return live(side) && game(side).state() == Run.State.READY ? clock() : lanes[side].delay;
    }

    double time(int side) {
        if (segment != null) return stopped(side) ? lanes[side].stoppedAt : clock();
        return game(side).ended() ? reaction(side) + game(side).time() : clock();
    }

    /** No sub-millisecond tiebreaker. The winner must match the two clocks
     * on the results screen even if the later input crossed in the same tick. */
    int winner() {
        if (!done()) return -2;
        boolean left = cleared(0);
        boolean right = cleared(1);
        if (!left) return right ? 1 : -3;
        if (!right) return 0;
        long a = Math.round(time(0) * 1000), b = Math.round(time(1) * 1000);
        return a == b ? -1 : a < b ? 0 : 1;
    }

    /** One 120 Hz step. Each live lane consumes its own command edges.
     * Drain and clear both sessions' event lists once per rendered frame. */
    void step(Commands left, Commands right) {
        if (done()) return;
        double start = clock();
        ticks++;
        double end = clock();
        for (int side = 0; side < 2; side++) {
            if (stopped(side)) continue;
            lanes[side].step(side == 0 ? left : right, start, end);
            if (segment != null && stopped(side)) lanes[side].stoppedAt = end;
        }
    }

    /** A slow frame cannot give a live runner a free lead over a recording.
     * Charge the lost time to live players and let recordings catch up. */
    void skip(double seconds) {
        if (done() || !(seconds > 0) || !Double.isFinite(skipped + seconds)) return;
        skipped += seconds;
        for (int side = 0; side < 2; side++) if (!stopped(side)) lanes[side].skip(seconds, clock());
    }

    /** Silently position two recordings on the common clock. After a rewind
     * reacquire both sessions to reset the cameras and transient effects. */
    void seek(double seconds) {
        if (live(0) || live(1)) throw new IllegalStateException("Cannot seek while playing");
        if (Double.isNaN(seconds)) return;
        skipped = Math.max(0, Math.min(seconds, duration()));
        ticks = 0;
        for (Lane lane : lanes) lane.seek(skipped);
    }

    private static final class Lane {
        private Session game;
        private Tape tape;
        private Tape.Player player;
        private double delay;
        private final Tape.Recorder recorder;
        private double stoppedAt;
        private final DashBuffer dash = new DashBuffer();
        private final ArrayList<Cue> cues = new ArrayList<>();
        private final Consumer<Session> collect = s -> {
            if (!s.events.isEmpty()) cues.addAll(s.events);
        };

        Lane(Session restored) {
            game = restored;
            recorder = null;
        }

        Lane(int mode, int index, Tape source, double delay) {
            recorder = source == null ? new Tape.Recorder() : null;
            if (delay < 0 || !Double.isFinite(delay) || source == null && delay != 0)
                throw new IllegalArgumentException("Invalid start delay");
            if (source == null) {
                game = Catalog.start(mode, index);
                return;
            }
            if (source.mode() != mode || source.index() != index || source.state() != Run.State.CLEARED)
                throw new IllegalArgumentException("Expected a clear of the selected course");
            tape = source;
            player = tape.player();
            game = player.session();
            this.delay = delay;
        }

        void step(Commands input, double start, double end) {
            if (game.ended()) return;
            if (player != null) {
                playTo(end);
                return;
            }
            if (game.state() == Run.State.READY && input.active()) delay = start;
            dash.before(game, input);
            if (recorder != null) recorder.capture(game, input);
            game.step(input);
            dash.after(game);
            if (recorder != null && game.state() == Run.State.CLEARED) tape = recorder.finish(game);
        }

        void skip(double seconds, double end) {
            if (game.ended()) return;
            if (player != null) {
                playTo(end);
                return;
            }
            dash.clear();
            if (recorder != null) recorder.skip(game, seconds);
            game.skipTime(seconds);
        }

        private void playTo(double end) {
            double progress = end - delay - player.time();
            if (progress <= 0) return;
            // Player.advance clears the session's events after every callback.
            // Preserve the preceding steps in this display frame as well.
            collect.accept(game);
            player.advance(progress, collect);
            if (!player.valid()) throw new IllegalStateException("Recording diverged");
            if (!cues.isEmpty()) {
                game.events.addAll(cues);
                cues.clear();
            }
        }

        void seek(double end) {
            double target = Math.max(0, Math.min(tape.duration(), end - delay));
            if (target < player.time()) {
                player = tape.player();
                game = player.session();
            }
            // Tape.Player.seek snaps checkpoint labels to the triggering frame.
            // A shared playhead needs the last tick actually due on each side.
            player.advance(target - player.time(), null);
            if (!player.valid()) throw new IllegalStateException("Recording diverged");
            game.events.clear();
        }
    }
}
