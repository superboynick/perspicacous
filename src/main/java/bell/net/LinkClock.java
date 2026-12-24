package bell.net;

/** Lowest-latency offset in the eight most recent room-clock samples. */
public final class LinkClock {
    private static final int N = 8;
    private final long[] rtts = new long[N];
    private final long[] offsets = new long[N];
    private int count;
    private int next;
    private long offset;
    private int bestRtt = -1;

    public void clear() {
        count = next = 0;
        bestRtt = -1;
        offset = 0;
    }

    public void sample(long sent, long received, long server) {
        if (received < sent) return;
        long rtt = received - sent;
        if (rtt < 0 || rtt > 2000) return;
        rtts[next] = rtt;
        offsets[next] = server - received + rtt / 2;
        next = (next + 1) % N;
        if (count < N) count++;
        int best = 0;
        for (int i = 1; i < count; i++) {
            if (rtts[i] < rtts[best]) best = i;
        }
        offset = offsets[best];
        bestRtt = (int) rtts[best];
    }

    public long serverTime(long localNow) {
        return localNow + offset;
    }

    public boolean synced() {
        return count > 0;
    }

    public int ping() {
        return bestRtt;
    }
}
