package bell.net;

public final class LinkClockTest {
    public static void run() {
        LinkClock c = new LinkClock();
        check(!c.synced() && c.ping() == -1);
        c.sample(0, 2000, 5000); c.sample(1000, 3001, 5000); c.sample(1000, 999, 5000);
        check(c.synced() && c.ping() == 2000 && c.serverTime(2000) == 6000);
        c.sample(1000, 1000, 5000);
        check(c.ping() == 0 && c.serverTime(1000) == 5000);
        for (int i = 0; i < 8; i++) c.sample(2000, 2100, 9000);
        check(c.ping() == 100 && c.serverTime(2000) == 8950);
        c.sample(3000, 3050, 12000);
        check(c.ping() == 50 && c.serverTime(3000) == 11975);
    }
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
}
