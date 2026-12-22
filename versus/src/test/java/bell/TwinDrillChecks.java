package bell;

import bell.game.Commands;
import bell.game.Run;

import java.nio.ByteBuffer;
import java.util.List;

/** Rerun every leg in the roster with the real live-player code. Validate
 * the clock and identity of the finish against the original input track. */
public final class TwinDrillChecks {
    private TwinDrillChecks() {}
    private static int routes, legs, combined, frames;
    private static String context;

    private static void check(boolean valid, String what) {
        if (!valid) throw new AssertionError(context + " " + what);
    }

    private static boolean same(double a, double b) {
        return Math.abs(a - b) < 1e-8;
    }

    private static void compare(Session live, Session expected) {
        var a = live.player;
        var b = expected.player;
        check(a != b && live.trace != expected.trace && live.events != expected.events,
                "shared mutable state");
        check(live.state() == expected.state() && same(live.time(), expected.time())
                && a.x == b.x && a.y == b.y && a.z == b.z && a.yaw == b.yaw && a.pitch == b.pitch
                && a.vx == b.vx && a.vy == b.vy && a.vz == b.vz && a.hearts == b.hearts
                && a.grounded == b.grounded && a.demon == b.demon && a.gun == b.gun
                && a.dashCooldown == b.dashCooldown && a.charge == b.charge
                && live.trace.splits.equals(expected.trace.splits), "state diverged");
    }

    /** Read the absolute look angles before the simulation applies any
     * instant turn or rail steering. The public input index supplies keys. */
    private static void play(Tape tape, Tape other, int side) {
        double delay = (side + 1) * .037;
        var recording = new TwinRace(tape.mode(), tape.index(),
                side == 0 ? tape : other, side == 1 ? tape : other, delay, delay);
        Tape.Player pilot = tape.player();
        Tape.InputTrack track = tape.inputs();
        ByteBuffer bytes = ByteBuffer.wrap(tape.encoded());
        bytes.position(36 + 16 * tape.splits().size());
        List<RaceSplits.Row> rows = new RaceSplits(tape, null, RaceSplits.Reference.NONE).rows;
        Commands left = new Commands(), right = new Commands();
        for (RaceSplits.Row row : rows) {
            context += " #" + row.number();
            double until = TwinDrill.actual(tape, row.until());
            recording.seek(delay + until);
            TwinDrill drill = new TwinDrill(recording, side);
            check(drill.seed.leg().equals(row), "exact split chose wrong leg");
            check(!drill.target(false).isBlank() && !drill.target(true).isBlank(), "label");
            TwinRace race = new TwinRace(drill.seed);
            check(!race.done() && race.live(0) && race.live(1) && race.elapsed() == 0, "start");
            compare(race.game(0), race.game(1));
            compare(race.game(0), pilot.session());
            check(same(drill.seed.from(), pilot.time()), "start time");
            do {
                check(!race.done(), "early finish");
                while (bytes.getShort() == 1024) race.skip(bytes.getDouble());
                float yaw = bytes.getFloat(), pitch = bytes.getFloat();
                bytes.position(bytes.position() + 8);
                for (int i = 0; i < 2; i++) {
                    race.game(i).player.yaw = yaw;
                    race.game(i).player.pitch = pitch;
                }
                check(pilot.step(), "independent reference");
                track.read(pilot.tickNumber(), left);
                track.read(pilot.tickNumber(), right);
                race.step(left, right);
                for (int i = 0; i < 2; i++) {
                    compare(race.game(i), pilot.session());
                    race.game(i).events.clear();
                    check(race.tape(i) == null, "partial recording");
                }
                frames++;
            } while (pilot.time() + 1e-9 < until);
            check(same(pilot.time(), until) && race.done() && race.winner() == -1, "tie");
            check(same(race.time(0), drill.goal) && same(race.time(1), drill.goal)
                    && same(drill.goal, until - drill.seed.from()), "relative time");
            race.skip(.75);
            race.step(null, null);
            check(same(race.elapsed(), drill.goal) && same(recording.time(side), delay + until),
                    "stopped clocks");
            if (!pilot.finished()) {
                recording.seek(delay + track.timeAt(pilot.tickNumber() + 1));
                check(new TwinDrill(recording, side).seed.leg().from() == row.until(),
                        "one tick after checkpoint");
            }
            if (row.number() > row.first()) combined++;
            legs++;
        }
        check(pilot.finished() && pilot.valid() && bytes.remaining() == 4, "whole replay");
        routes++;
    }

    public static void main(String[] args) {
        TwinSet set = new TwinSet();
        for (int world = 0; world < Catalog.MODES; world++) {
            for (int index = 0; index < Catalog.COUNTS[world]; index++) {
                set.select(world, index);
                List<TwinSet.Line> options = set.lines();
                for (int i = 0; i < options.size(); i++) {
                    Tape tape = options.get(i).tape();
                    context = tape.key() + " " + options.get(i).tag();
                    play(tape, options.get((i + 1) % options.size()).tape(), routes % 2);
                }
            }
        }
        check(routes >= 89 && combined > 0, "missing route coverage");
        System.out.printf("TwinDrillChecks %d recordings, %d legs, %d combined, %d paired ticks at %d Hz%n",
                routes, legs, combined, frames, Run.HZ);
    }
}
