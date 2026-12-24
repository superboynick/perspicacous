package bell.net;

public record Board(int round, long start, int present, int online, int ready, int a, int b) {

    public Board {
        if (round < 0 || start < 0) throw new IllegalArgumentException("negative round/start");
        checkMask(present); checkMask(online); checkMask(ready);
        if ((online & ~present) != 0 || (ready & ~online) != 0)
            throw new IllegalArgumentException("online must be subset of present, ready of online");
        checkScore(a); checkScore(b);
    }

    private static void checkMask(int m) {
        if (m < 0 || m > 3) throw new IllegalArgumentException("mask out of range: " + m);
    }

    private static void checkScore(int v) {
        if (v == -2 || v == -1) return;
        // Zero only appears in a duel round, where the score is a kill count.
        if (v < 0 || v > 600000) throw new IllegalArgumentException("score out of range: " + v);
    }

    /** ROOM round start present online ready a b */
    public static Board parse(String[] f) {
        if (f == null || f.length != 8 || !"ROOM".equals(f[0]))
            throw new IllegalArgumentException("bad room frame");
        try {
            return new Board(Integer.parseInt(f[1]), Long.parseLong(f[2]),
                    Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5]),
                    Integer.parseInt(f[6]), Integer.parseInt(f[7]));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("bad number in room frame", e);
        }
    }

    /** -2 is still running, -1 retired, otherwise elapsed milliseconds. */
    public int finish(int seat) {
        if (seat == 0) return a;
        if (seat == 1) return b;
        throw new IllegalArgumentException("seat must be 0 or 1: " + seat);
    }

    /** Both seats have either crossed the exit or retired. */
    public boolean complete() {
        return a != -2 && b != -2;
    }

    public boolean ready(int seat) {
        return bit(ready, seat);
    }

    public boolean online(int seat) {
        return bit(online, seat);
    }

    private static boolean bit(int mask, int seat) {
        if (seat != 0 && seat != 1) throw new IllegalArgumentException("seat must be 0 or 1: " + seat);
        return (mask & (1 << seat)) != 0;
    }
}
