package bell.net;

import bell.game.Trace;

public record Echo(int round, int attempt, int gates, Trace.Sample sample) {
    public static Echo parse(String[] f) {
        if (f == null || f.length != 10 || !"S".equals(f[0])) throw invalid();
        int round = integer(f[1]), elapsed = integer(f[2]), attempt = integer(f[3]),
                gates = integer(f[4]), pose = integer(f[5]);
        if (round < 1 || elapsed < 0 || elapsed > 600_000 || attempt < 1 || attempt > 9_999
                || gates < 0 || gates > 15 || !Trace.Sample.validPose(pose)) throw invalid();
        float x = number(f[6]), y = number(f[7]), z = number(f[8]), yaw = number(f[9]);
        if (Math.abs(x) >= 256f || Math.abs(y) >= 256f || Math.abs(z) >= 256f
                || Math.abs(yaw) >= 10_000f) throw invalid();
        return new Echo(round, attempt, gates,
                new Trace.Sample(elapsed / 1000f, x, y, z, yaw, pose));
    }

    private static int integer(String s) {
        try { return Integer.parseInt(s); } catch (RuntimeException e) { throw invalid(); }
    }

    private static float number(String s) {
        try {
            float v = Float.parseFloat(s);
            if (!Float.isFinite(v)) throw invalid();
            return v;
        } catch (NullPointerException | NumberFormatException e) { throw invalid(); }
    }

    private static IllegalArgumentException invalid() { return new IllegalArgumentException("invalid echo"); }
}
