package bell.net;
import bell.game.Trace;

public final class LiveTrailTest {
    public static void run() {
        LiveTrail t = new LiveTrail();
        t.add(s(0, 0, 0, 0, 0), 1);
        t.add(s(.4f, 10, 20, 30, 0), 1);
        pos(t.at(.2f), 5, 10, 15);
        t.add(s(.4f, 20, 20, 30, 0), 1);
        pos(t.at(.3f), 15, 15, 22.5f);
        pos(t.at(.4f), 20, 20, 30);
        pos(t.at(.8f), 20, 20, 30);
        t.clear(); nil(t.at(.1f));
        t.add(s(2, 20, 0, 0, 0), 7);
        t.add(s(2.4f, 24, 0, 0, 0), 7);
        t.add(s(.5f, 9, 0, 0, 0), 8);
        pos(t.at(.9f), 9, 0, 0);
        t.add(s(0, 0, 0, 0, 3f), 9);
        t.add(s(.4f, 4, 0, 0, -3f), 9);
        Trace.Sample m = t.at(.2f);
        pos(m, 2, 0, 0); angle(m.yaw(), (float) Math.PI);
        t.clear();
        t.add(s(0, 0, 0, 0, 0), 10);
        t.add(s(.5f, 50, 0, 0, 0), 10);
        nil(t.at(.25f));
        t.clear(); nil(t.at(1f));
    }
    private static Trace.Sample s(float t, float x, float y, float z, float yaw) { return new Trace.Sample(t, x, y, z, yaw); }
    private static void pos(Trace.Sample p, float x, float y, float z) { if (p == null) throw new AssertionError(); near(p.x(), x); near(p.y(), y); near(p.z(), z); }
    private static void near(float a, float b) { if (Math.abs(a - b) > 1e-4f) throw new AssertionError(a + " != " + b); }
    private static void angle(float a, float b) { near((float) Math.IEEEremainder(a - b, Math.PI * 2), 0); }
    private static void nil(Trace.Sample p) { if (p != null) throw new AssertionError(); }
}
