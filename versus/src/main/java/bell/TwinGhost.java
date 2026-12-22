package bell;

import bell.game.Run;
import bell.game.Trace;
import bell.game.Trace.Sample;

import java.util.List;

/**
 * GhostRunner samples a finished route at the observer's local clock. Here
 * the other runner is live, with a different clock and a 20 Hz trail. Give
 * the renderer a short moving window ending exactly at the other runner's
 * feet. The race traces and replay files never see these display samples.
 */
final class TwinGhost {
    private static final int TAIL = 6; // 250 ms covers the renderer's pose smoothing.
    private static final float STRIDE = 4.6f, MAX_CADENCE = 2.65f;
    private int first;
    private Sample anchor;
    private float cycles;

    Trace view(Session observer, Session runner) {
        float head = (float) observer.time(), now = (float) runner.time();
        // The renderer caches by trace identity and length. Each moving window
        // needs a fresh identity even when only one side is being displayed.
        Trace result = new Trace();
        List<Sample> route = runner.trace.points;
        if (runner.state() != Run.State.RACING || route.isEmpty()) {
            stand(result, head, runner);
            return result;
        }

        int start = Math.max(0, route.size() - TAIL);
        // Keep the last footfall when a takeoff still affects the first pose.
        if (!route.get(start).grounded()) {
            for (int i = start - 1; i >= 0 && route.get(start).time() - route.get(i).time() < .1f; i--) {
                if (route.get(i).grounded()) { start = i; break; }
            }
        }
        advance(route, start);
        if (cycles > 0) {
            // A stride advances one cycle per 4.6 grounded metres. Encode the
            // fractional cycle already travelled in an unseen lead-in, with
            // enough space for the approach to a jump to leave it unaffected.
            float t = head - (now - anchor.time()) - .25f;
            float distance = (cycles % 1) * STRIDE;
            int standing = route.get(0).pose();
            result.points.add(new Sample(t - .5f, anchor.x() - distance, anchor.y(), anchor.z(), 0, standing));
            result.points.add(new Sample(t, anchor.x(), anchor.y(), anchor.z(), 0, standing));
        }
        for (int i = start; i < route.size(); i++) {
            Sample s = route.get(i);
            float t = head - (now - s.time());
            if (t < head) result.points.add(new Sample(t, s.x(), s.y(), s.z(), s.yaw(), s.pose()));
        }
        result.sample(0, head, runner.player, true);
        int n = result.points.size();
        if (n < 2 || speed(result.points.get(n - 2), result.points.get(n - 1)) < 0)
            stand(result, head, runner); // A gate recovery teleports to the new position.
        return result;
    }

    private static void stand(Trace result, float time, Session runner) {
        result.points.clear();
        result.sample(0, time - .05f, runner.player, true);
        result.sample(1, time, runner.player, true);
    }

    // Carry the gait of the discarded prefix. A backward seek or a thinned
    // trace replaces the anchor, so rebuild once from the new samples.
    private void advance(List<Sample> route, int start) {
        if (first > start || anchor != route.get(first)) {
            first = 0;
            cycles = 0;
            anchor = route.get(0);
        }
        while (first < start) {
            Sample next = route.get(first + 1);
            float speed = speed(anchor, next);
            if (speed < 0) cycles = 0;
            else if (speed > 0 && !next.sliding()) {
                float ground = 1 - .5f * (air(route, first) + air(route, first + 1));
                cycles += (next.time() - anchor.time()) * Math.min(speed / STRIDE, MAX_CADENCE) * ground;
            }
            first++;
            anchor = next;
        }
    }

    /** Match GhostRunner's teleport test and takeoff/landing blend. */
    private static float speed(Sample a, Sample b) {
        float dt = b.time() - a.time();
        float d = (float) Math.hypot(b.x() - a.x(), b.z() - a.z());
        return dt <= 0 || d > 37 * dt + .04f || Math.abs(b.y() - a.y()) > 39 * dt + .04f ? -1 : d / dt;
    }

    private static float air(List<Sample> route, int i) {
        if (route.get(i).grounded()) return 0;
        float blend = 1;
        for (int dir = -1; dir <= 1; dir += 2) {
            for (int j = i + dir; j >= 0 && j < route.size(); j += dir) {
                float dt = Math.abs(route.get(j).time() - route.get(i).time());
                int a = Math.min(j, j - dir);
                if (dt >= .1f || speed(route.get(a), route.get(a + 1)) < 0) break;
                if (route.get(j).grounded()) {
                    blend = Math.min(blend, 10 * dt);
                    break;
                }
            }
        }
        return blend;
    }
}
