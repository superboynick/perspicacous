package bell.net;

import bell.game.Trace;

public class TrailGapTest {
    public static void run() {
        LiveTrail t = new LiveTrail();
        t.add(s(0, 4, 5, 6, 0), 1);
        Trace.Sample held = t.at(0.4f);
        check(held != null && held.time() == 0.4f && held.x() == 4 && held.y() == 5 && held.z() == 6,
                "lag hold");
        check(t.at(0.46f) == null, "hold limit");

        t = new LiveTrail();
        t.add(s(0, 1, 1, 1, 0), 1);
        t.add(s(0.5f, 9, 1, 1, 0), 1);
        check(t.at(0.25f) == null && t.at(0.5f).x() == 9, "gap clears trail");

        t = new LiveTrail();
        t.add(s(0, 1, 1, 1, 0), 1);
        t.add(s(0.1f, 2, 2, 2, 0), 2);
        check(t.at(0f) == null && t.at(0.1f).x() == 2, "attempt clears trail");

        t = new LiveTrail();
        t.add(s(0, 10, 10, 10, 3), 1);
        t.add(s(.4f, 20, 20, 30, -3), 1);
        Trace.Sample m = t.at(0.2f);
        check(m != null && m.x() == 15 && m.y() == 15 && m.z() == 20, "position lerp");
        check(Math.abs(m.yaw() - (float) Math.PI) < 1e-3f, "shortest yaw turn");
        check(t.at(1.5f) == null, "expired after end");
    }

    private static Trace.Sample s(float time, float x, float y, float z, float yaw) {
        return new Trace.Sample(time, x, y, z, yaw, 0);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
