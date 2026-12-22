package bell;

import bell.game.*;
import bell.render.InkMesh;
import bell.render.Palette;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Shared output contract for the standalone forest and city games.
 * Physics, levels, objectives, drawing and HUD content live with each game. */
public abstract class Alternative {
    public final int index;
    public final Runner player = new Runner(0, 0);
    public final List<Cue> events = new ArrayList<>();
    public final Trace trace = new Trace();
    public final List<Marker> markers = new ArrayList<>(); // latest optional HUD waypoints
    public Run.State state = Run.State.READY;
    public int ticks;
    public float roll; // camera bank in degrees
    private double skipped;

    public record Marker(float x, float y, float z, int rgb, String label, boolean bearingOnly) {
        public Marker(float x,float y,float z,int rgb,String label) {
            this(x,y,z,rgb,label,false);
        }
    }
    /** Worlds with line-of-sight checks can prepare these on demand. */
    public List<Marker> guideMarkers() { return markers; }
    public record Panel(String objective, String progress, String ability, float charge,
                        String weapon, String hint, int accent) {}

    protected Alternative(int index) { this.index = index; }
    public abstract String title(boolean zh);
    public abstract String story(boolean zh);
    public abstract int target(); // S time, whole seconds
    public abstract Palette palette();
    // [0, width] [0, depth] bounds for camera shadow coverage and post-run maps
    public abstract float width();
    public abstract float depth();
    public abstract Panel panel(boolean zh);
    // Command mapping: WASD, Space = jump, LMB = fire, RMB = grapple, Shift = dash,
    // Ctrl or C = slide, Q = turn, E = transform. Name by intent in panel/help.
    // advance() owns time, Q, input edges and recording. simulate() owns the rules.
    protected abstract void simulate(Commands input, float dt);

    /** Emit static world-space geometry once, in chunks. 'flush' copies mesh
     * immediately to GPU and clears it for reuse. Last batch flushed by caller. */
    public abstract void scenery(InkMesh m, Consumer<InkMesh> flush);
    /** Dynamic world, visible actors, level items, effects intrinsic to mechanics. */
    public abstract void actors(InkMesh m, float time);
    /** Camera space, Y up, -Z forward, vertical FOV 66°, near plane 0.015. */
    public abstract void hands(InkMesh m, float time, float swayX, float swayY);

    public final double time() { return ticks / (double) Run.HZ + skipped; }
    public final void skipTime(double t) { if (state == Run.State.RACING && t > 0) skipped += t; }
    public final boolean ended() { return state == Run.State.CLEARED || state == Run.State.LOST; }
    public final void advance(Commands input) {
        if (ended()) return;
        if (input.turn) player.look((float)Math.PI, 0);
        if (state == Run.State.READY && !input.active()) {
            input.consumeEdges();
            return;
        }
        if (ticks == 0) trace.sample(0, 0, player, true);
        state = Run.State.RACING;
        ticks++;
        simulate(input, Run.STEP);
        input.consumeEdges();
        trace.sample(ticks, (float)time(), player, ended());
    }

    protected final void sound(Cue.Kind kind) { cue(kind, player.x, player.y + 1, player.z); }
    protected final void cue(Cue.Kind kind, float x, float y, float z) { events.add(new Cue(kind,x,y,z)); }
}
