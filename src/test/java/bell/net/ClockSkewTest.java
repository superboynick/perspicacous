package bell.net;

public final class ClockSkewTest {
    public static void run() {
        LinkClock clock = new LinkClock();
        final long base = 10_000L, truth = 2_200L;
        long[][] net = {
            {40, 50}, {30, 40}, {70, 90}, {100, 50}, {55, 45},
            {120, 70}, {80, 150}, {90, 40}, {210, 120}, {65, 100}
        };
        for (int i = 0; i < net.length; i++) {
            long sent = base + i * 1_000L;
            long up = net[i][0], down = net[i][1];
            clock.sample(sent, sent + up + down, sent + truth + up);
        }
        if (clock.ping() != 100) throw new AssertionError("recent-8 minimum RTT");
        long go = base + net.length * 1_000L;
        long allowed = clock.ping() / 2L;
        long got = clock.serverTime(go);
        if (Math.abs(got - (go + truth)) > allowed) {
            throw new AssertionError("GO skew: " + (got - (go + truth)));
        }
        long beforePing = clock.ping(), beforeGo = got;
        clock.sample(go, go + 2_001L, go + truth + 10L);
        clock.sample(go, go - 1L, go + truth);
        if (clock.ping() != beforePing || clock.serverTime(go) != beforeGo) {
            throw new AssertionError("invalid RTT polluted clock");
        }
    }
}
