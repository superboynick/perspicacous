package bell;

import bell.game.*;
import bell.render.Palette;
import java.util.List;

/** Shared race clock and presentation access for three independent simulations. */
public final class Session {
    public static final int BELL = 0, SNOW = 1, PORT = 2, DEPTHS = 3;
    public static boolean bellMode(int mode) { return mode==BELL || mode==DEPTHS; }
    public final Run bell;
    public final Alternative other;
    public final Runner player;
    public final int mode, index;
    public final Trace trace;
    public final List<Cue> events;
    public final Palette palette;

    public Session(Run run) {
        bell = run;
        other = null;
        mode = run.depth==null ? BELL : DEPTHS;
        index = run.stage.ordinal();
        player = run.player;
        trace = run.trace;
        events = run.events;
        palette = run.depth==null ? Palette.of(run.stage) : Palette.dungeon(run.stage);
    }

    public Session(int mode, Alternative game) {
        if (bellMode(mode)) throw new IllegalArgumentException("Use Session(Run) for the mountain stages.");
        other = game;
        bell = null;
        this.mode = mode;
        index = game.index;
        player = game.player;
        trace = game.trace;
        events = game.events;
        palette = game.palette();
    }

    public void step(Commands input) { if (bell != null) bell.step(input); else other.advance(input); }
    /** Wall-clock duration of the next 120 Hz simulation step, in ticks. */
    public double tickCost() {return mode==DEPTHS?bell.chainMoves.tickCost():1;}
    public void skipTime(double t) { if (bell != null) bell.skipTime(t); else other.skipTime(t); }
    public Run.State state() { return bell != null ? bell.state : other.state; }
    public boolean ended() { return bell != null ? bell.ended() : other.ended(); }
    public double time() { return bell != null ? bell.time() : other.time(); }
    public String title(boolean zh) { return bell==null ? other.title(zh) : bell.depth==null ? bell.stage.title(zh) : bell.depth.title(zh); }
    public String story(boolean zh) { return bell==null ? other.story(zh) : bell.depth==null ? bell.stage.line(zh) : bell.depth.line(zh); }
    public float width() { return bell != null ? bell.maze.width * Maze.CELL : other.width(); }
    public float depth() { return bell != null ? bell.maze.depth * Maze.CELL : other.depth(); }
    public int target() { return bell==null ? other.target() : bell.depth==null ? bell.stage.target : bell.depth.target; }
    public float roll() { return bell != null ? 0 : other.roll; }
    public int key() { return mode * 100 + index; }
    public String grade(double seconds) {
        if (seconds <= 0) return "-";
        if (mode==BELL) return bell.stage.grade(seconds);
        if (seconds <= target()) return "S";
        if (seconds <= target() * 1.30) return "A";
        if (seconds <= target() * 1.75) return "B";
        return "C";
    }
}
