package bell.net;

import bell.game.Trace;
import java.util.ArrayDeque;

/** Short presentation buffer. Never extrapolate physics across a retry or network gap. */
public final class LiveTrail {
    private final ArrayDeque<Trace.Sample> samples = new ArrayDeque<>(16);
    private int attempt;
    private boolean active;

    public void add(Trace.Sample p, int attempt) {
        if (p == null) return;
        if (!active || this.attempt != attempt) {
            samples.clear();
            this.attempt = attempt;
            active = true;
        }
        if (!samples.isEmpty()) {
            float last = samples.peekLast().time();
            if (p.time() < last) return;
            if (p.time() - last > 0.45f) samples.clear();
            if (p.time() == last) samples.removeLast();
        }
        samples.addLast(p);
        if (samples.size() > 16) samples.removeFirst();
    }

    public Trace.Sample at(float time) {
        if (samples.isEmpty()) return null;
        Trace.Sample first = samples.peekFirst(), last = samples.peekLast();
        if (time < first.time()) return null;
        if (time >= last.time()) {
            if (time - last.time() > 0.45f) return null;
            return new Trace.Sample(time, last.x(), last.y(), last.z(), last.yaw(), last.pose());
        }
        Trace.Sample a = first;
        for (Trace.Sample b : samples) {
            if (b.time() <= time) { a = b; continue; }
            float f = (time - a.time()) / (b.time() - a.time());
            float yaw = a.yaw() + (float) Math.IEEEremainder(b.yaw() - a.yaw(), Math.PI * 2) * f;
            return new Trace.Sample(time, a.x() + (b.x() - a.x()) * f, a.y() + (b.y() - a.y()) * f,
                    a.z() + (b.z() - a.z()) * f, yaw, f < 0.5f ? a.pose() : b.pose());
        }
        return null;
    }
    public void clear() { samples.clear(); active = false; }
}
