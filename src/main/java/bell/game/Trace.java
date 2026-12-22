package bell.game;

import java.util.ArrayList;
import java.util.List;

/** Positions for the post-run route and personal-best ghost, sampled at 20 Hz. */
public final class Trace {
    public record Sample(float time, float x, float y, float z, float yaw) {}
    public record Split(int seal, float time, float x, float z) {}
    public final List<Sample> points = new ArrayList<>();
    public final List<Split> splits = new ArrayList<>();
    public static final int MAX_SAMPLES = 36_000;
    private int interval = 6;

    public void sample(int tick, float time, Runner p, boolean force) {
        if (!force && tick % interval != 0) return;
        if (points.size() >= MAX_SAMPLES) {
            // Thin unusually long practice runs instead of growing without limit.
            for (int i = 0; i < points.size() / 2; i++) points.set(i, points.get(i * 2));
            points.subList(points.size() / 2, points.size()).clear();
            interval *= 2;
        }
        if (!points.isEmpty() && time == points.get(points.size() - 1).time()) points.remove(points.size() - 1);
        points.add(new Sample(time, p.x, p.y, p.z, p.yaw));
    }

    public Sample position(float t) {
        if (points.isEmpty() || t > points.get(points.size() - 1).time) return null;
        int a = 0, b = points.size() - 1;
        while (b - a > 1) {
            int m = (a + b) >>> 1;
            if (points.get(m).time <= t) a = m;
            else b = m;
        }
        Sample p = points.get(a), q = points.get(b);
        float f = q.time <= p.time ? 0 : Math.max(0, (t - p.time) / (q.time - p.time));
        float dyaw = (float)Math.IEEEremainder(q.yaw - p.yaw, Math.PI * 2);
        return new Sample(t, p.x + (q.x - p.x) * f, p.y + (q.y - p.y) * f,
                p.z + (q.z - p.z) * f, p.yaw + dyaw * f);
    }
}
