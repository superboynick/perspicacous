package bell.game;

import static java.lang.Math.*;

/** A forgiving cone only helps when the central target is unobstructed. */
public final class Aim {
    private Aim() {}
    public enum Type { SEAL, RING, SHADE }
    public enum Hint { NONE, HOOK, BREAK_OR_HOOK, BREAK, JUMP }
    public record Target(Type type, int id, float x, float y, float z, float distance) {}
    public static final float SEAL_Y = 1.65f, RING_Y = 3.8f;
    public static final float SHOT_RANGE = 11, ROPE_RANGE = 22;

    /** Advice only. Keep the same targets for player input and recorded runs. */
    public static Hint hint(Run run) {
        Runner p = run.player;
        if (p.pullCooldown > 0 || p.pull > 0) return Hint.NONE;
        Target hook = run.aim(true);
        if (hook == null) return Hint.NONE;
        Target shot = run.aim(false);
        boolean canBreak = shot != null && shot.type() == Type.SEAL;
        if (hook.type() == Type.SEAL) {
            float wall = run.nav.lowWallDistance(p, hook);
            if (Float.isFinite(wall)) {
                if (canBreak) return Hint.BREAK;
                // A normal jump clears the lip for about half a second.
                return p.grounded && wall <= Runner.SPEED * .5f ? Hint.JUMP : Hint.NONE;
            }
        }
        return canBreak ? Hint.BREAK_OR_HOOK : Hint.HOOK;
    }

    static Target pick(Run run, boolean tether) {
        Runner p = run.player;
        Maze maze = run.maze;
        float fx = p.fx(), fy = p.fy(), fz = p.fz();
        float best = Float.MAX_VALUE;
        Target found = null;
        int first = maze.seals.size();
        int end = first + (tether ? maze.rings.size() : run.shades.size());
        for (int i = 0; i < end; i++) {
            boolean seal = i < first;
            Type type;
            float x, y, z, radius, range;
            int id = seal ? i : i - first;
            if (seal || tether) {
                if (seal && run.taken[i]) continue;
                Maze.Point pt = seal ? maze.seals.get(i) : maze.rings.get(id);
                type = seal ? Type.SEAL : Type.RING;
                x = pt.x(); z = pt.z(); y = seal ? SEAL_Y : RING_Y;
                radius = seal ? .84f : 1;
                range = tether ? ROPE_RANGE : SHOT_RANGE;
            } else {
                Shade shade = run.shades.get(id);
                if (!shade.alive()) continue;
                type = Type.SHADE;
                x = shade.x; z = shade.z; y = shade.eye();
                radius = shade.hunter ? .93f : .83f;
                range = 55;
            }
            float dx = x - p.x, dy = y - p.eyeY(), dz = z - p.z;
            float d2 = dx * dx + dy * dy + dz * dz;
            if (d2 > range * range) continue;
            float along = dx * fx + dy * fy + dz * fz;
            if (along < (tether ? 1.2f : .02f)) continue;
            float off = max(0, d2 - along * along);
            float limit = radius + along * (tether ? .118f : .040f);
            if (off > limit * limit) continue;
            float score = off / (limit * limit) + along * (tether ? .012f : .027f);
            if (score >= best || !maze.visible(p.x, p.eyeY(), p.z, x, y, z)) continue;
            best = score;
            found = new Target(type, id, x, y, z, (float)sqrt(d2));
        }
        return found;
    }
}
