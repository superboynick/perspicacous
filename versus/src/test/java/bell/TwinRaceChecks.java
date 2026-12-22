package bell;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Trace;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Headless simultaneous races using real guide inputs. No score files. */
public final class TwinRaceChecks {
    private TwinRaceChecks() {}
    private static final double STEP = 1.0 / Run.HZ;

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static void same(double got, double wanted) {
        if (!(Math.abs(got - wanted) < 1e-9)) throw new AssertionError(got + " vs " + wanted);
    }

    /** Supply controls to an ordinary live runner. These guides use absolute
     * look angles and never press the separate instant-turn button. */
    private static final class Pilot {
        final Commands keys = new Commands();
        final Tape.Player guide;
        final Tape.InputTrack inputs;
        Pilot(Tape tape) {
            guide = tape.player();
            inputs = tape.inputs();
        }
        Commands next(Session game) {
            check(guide.step(), "Guide step");
            inputs.read(guide.tickNumber(), keys);
            check(!keys.turn, "Expected a guide without an instant turn");
            game.player.yaw = guide.session().player.yaw;
            game.player.pitch = guide.session().player.pitch;
            return keys;
        }
    }

    private static void sameGame(Session x, Session y) {
        check(x != y && x.player != y.player && x.trace != y.trace, "Shared simulation");
        same(x.time(), y.time());
        check(x.state() == y.state() && x.player.x == y.player.x && x.player.y == y.player.y
                && x.player.z == y.player.z && x.player.hearts == y.player.hearts
                && x.trace.splits.equals(y.trace.splits), "Different runs for identical controls");
    }

    private static void exchange(TwinRace race, int side, Path folder) throws IOException {
        Tape tape = race.tape(side);
        check(tape != null, "Missing clear");
        same(tape.duration(), race.time(side) - race.reaction(side));
        Path file = RaceExchange.export(tape, folder);
        try {
            RaceExchange.Rival rival = RaceExchange.read(file);
            check(Arrays.equals(rival.tape().encoded(), tape.encoded()), "Exported bytes");
            check(rival.best().trace().points.equals(race.game(side).trace.points), "Saved positions");
        } finally {
            Files.delete(file);
        }
    }

    private static Trace checkGhost(TwinRace race, int side) {
        Session eye = race.game(side), other = race.game(1 - side);
        Trace ghost = race.ghost(side);
        var points = ghost.points;
        check(ghost != eye.trace && ghost != other.trace && points.size() >= 2 && points.size() <= 12,
                "Short independent ghost trail");
        for (int i = 1; i < points.size(); i++)
            check(points.get(i).time() > points.get(i-1).time(), "Increasing display times");
        Trace.Sample end = points.get(points.size() - 1);
        check(end.time() == (float) eye.time() && end.x() == other.player.x && end.y() == other.player.y
                && end.z() == other.player.z && end.yaw() == other.player.yaw
                && end.grounded() == other.player.grounded && end.low() == other.player.low, "Other runner pose");
        return ghost;
    }

    private static void stride() {
        TwinRace race = new TwinRace(Session.BELL, 0, null, null);
        Commands a = new Commands(), b = new Commands();
        a.forward = 1;
        // An uninterrupted ground run. A rolling window must not reset the
        // walk cycle every sixth tick as the oldest position drops out.
        for (int i = 0; i < Run.HZ; i++) {
            race.step(a, b);
            var points = checkGhost(race, 1).points;
            double distance = 0;
            for (int j = 1; j < points.size(); j++) {
                Trace.Sample x = points.get(j-1), y = points.get(j);
                distance += Math.hypot(x.x() - y.x(), x.z() - y.z());
            }
            check(Math.abs(Math.IEEEremainder(distance - race.game(0).player.travel, 4.6)) < .0001,
                    "Interrupted stride");
        }
    }

    private static void oneLive(Tape guide) {
        int live = guide.index() % 2;
        TwinRace race = new TwinRace(guide.mode(), guide.index(),
                live == 0 ? null : guide, live == 0 ? guide : null);
        Session a = race.game(live), b = race.game(1-live);
        Pilot pilot = new Pilot(guide);
        check(race.live(live) && !race.live(1-live) && race.tape(live) == null
                && race.tape(1-live) == guide && Double.isNaN(race.duration()), "Live lineup");
        for (int i = 1; i <= guide.ticks(); i++) {
            Commands c = pilot.next(a);
            if (live == 0) race.step(c, null); else race.step(null, c);
            check(race.game(live) == a && race.game(1-live) == b, "Session changed mid-race");
            same(race.elapsed(), i * STEP);
            sameGame(a, b);
            check(a.events.equals(b.events), "Live and recorded events");
            if (i % 7 == 0) { a.events.clear(); b.events.clear(); }
        }
        check(race.done() && race.winner() == -1 && race.tape(live) != null, "Expected a draw");
        same(race.time(0), race.time(1));
    }

    private static void twoLive(Tape guide, Path folder) throws IOException {
        TwinRace race = new TwinRace(guide.mode(), guide.index(), null, null);
        Pilot left = new Pilot(guide), right = new Pilot(guide);
        Commands idle = new Commands();
        int lag = 13;
        race.skip(.023);
        for (int i = 0; i < guide.ticks() + lag; i++) {
            check(!race.done() && race.winner() == -2, "Premature verdict");
            if (i == 4) race.skip(.01);
            if (i == 40) { race.skip(.625); race.skip(.041); }
            if (i == guide.ticks()) race.skip(.02);
            Commands a = i < guide.ticks() ? left.next(race.game(0)) : null;
            Commands b = i < lag ? idle : right.next(race.game(1));
            race.step(a, b);
            checkGhost(race, 0);
            checkGhost(race, 1);
            if (i < lag) {
                same(race.reaction(1), race.elapsed());
                same(race.game(1).time(), 0);
            }
            race.game(0).events.clear();
            race.game(1).events.clear();
        }
        check(race.done() && race.winner() == 0, "Expected the first starter to win");
        same(race.reaction(0), .023);
        same(race.reaction(1), .033 + lag * STEP);
        same(race.time(0), .699 + guide.duration());
        same(race.time(1), .719 + guide.duration() + lag * STEP);
        same(race.elapsed(), race.time(1));
        race.step(null, null);
        race.skip(10);
        same(race.elapsed(), race.time(1));
        exchange(race, 0, folder);
        exchange(race, 1, folder);

        // A replay of the whole round must preserve both starts and every gap.
        TwinRace movie = new TwinRace(guide.mode(), guide.index(), race.tape(0), race.tape(1),
                race.reaction(0), race.reaction(1));
        same(movie.duration(), race.elapsed());
        movie.seek(Double.POSITIVE_INFINITY);
        check(movie.done() && movie.winner() == 0, "Missed replay finish");
        for (int side = 0; side < 2; side++) {
            sameGame(race.game(side), movie.game(side));
            check(race.time(side) == movie.time(side), "Finish precision");
            check(movie.game(side).events.isEmpty(), "Seek emitted effects");
        }
        movie.seek(movie.duration() - STEP);
        var tail = checkGhost(movie, 0).points;
        check(!movie.done() && movie.game(0).ended() && !movie.game(1).ended(), "Rewind one tick");
        movie.step(null, null);
        check(movie.winner() == 0 && movie.game(1).events.stream().anyMatch(e -> e.kind() == Cue.Kind.WIN),
                "Missing last tick");
        movie.seek(-1);
        same(movie.elapsed(), 0);
        movie.seek(.023 + STEP);
        same(movie.game(0).time(), STEP);
        same(movie.game(1).time(), 0);
        movie.seek(.033 + 40 * STEP + .3);
        same(movie.game(0).time(), 40 * STEP + .01);
        same(movie.game(1).time(), (40 - lag) * STEP);
        movie.seek(movie.duration() - STEP);
        check(tail.equals(checkGhost(movie, 0).points), "Seek changed ghost posture");
        movie.skip(1000);
        same(movie.elapsed(), race.elapsed());
    }

    private static void photoFinish() {
        Tape source = GuideRuns.get(Session.SNOW, 0);
        List<Cue> cues = new ArrayList<>();
        Tape.Player p = source.player();
        while (p.step()) cues.addAll(p.session().events);
        check(!cues.isEmpty() && p.valid(), "No reference events");
        for (double lag : new double[]{.00049, .00051, -.00051}) {
            TwinRace race = new TwinRace(Session.SNOW, 0, source, source,
                    Math.max(0, lag), Math.max(0, -lag));
            // Mix physics ticks with partial frames, then cross the finish
            // without draining effects until the entire rendering frame ends.
            race.skip(.36);
            race.step(null, null);
            race.skip(.0001);
            race.step(null, null);
            race.skip(20);
            int expected = lag < 0 ? 0 : lag > .0005 ? 1 : -1;
            check(race.winner() == expected, "Millisecond tie or winner");
            for (int i = 0; i < 2; i++) check(race.game(i).events.equals(cues), "Missing or repeated effects");
            race.seek(0);
            while (!race.done()) race.step(null, null);
            check(race.winner() == expected, "Different verdict at normal speed");
            same(race.elapsed(), source.duration() + Math.abs(lag));
        }
    }

    private static void failures() {
        Tape guide = GuideRuns.get(Session.SNOW, 0);
        for (int ghost = -1; ghost < 2; ghost++) {
            TwinRace race = new TwinRace(Session.SNOW, 0, ghost == 0 ? guide : null, ghost == 1 ? guide : null);
            Commands a = new Commands(), b = new Commands();
            a.jump = b.jump = true;
            for (int i = 0; !race.done() && i < 120 * Run.HZ; i++) {
                race.step(a, b);
                for (int side = 0; side < 2; side++) race.game(side).events.clear();
            }
            check(race.winner() == (ghost < 0 ? -3 : ghost), "Clear against a loss or two losses");
            for (int side = 0; side < 2; side++) if (side != ghost)
                check(race.game(side).state() == Run.State.LOST && race.tape(side) == null, "Exportable loss");
        }
    }

    private static void cooldowns() {
        int[] ready = {124, 163, 52};
        for (int m = 0; m < Catalog.MODES; m++) {
            for (boolean stalled : new boolean[]{false, true}) {
                TwinRace race = new TwinRace(m, 0, null, null);
                Commands a = new Commands(), b = new Commands();
                for (int i = 0; i < ready[m] + 10; i++) {
                    a.dash = i == 0 || i == ready[m] - 4;
                    b.dash = i == 0 || i == ready[m] - 8;
                    if (stalled && i == ready[m] - 3) race.skip(.75);
                    race.step(a, b);
                }
                for (int side = 0; side < 2; side++) {
                    long dashes = race.game(side).events.stream().filter(e -> e.kind() == Cue.Kind.DASH).count();
                    check(dashes == (side == 0 && !stalled ? 2 : 1), "Independent dash buffer");
                }
            }
        }
    }

    private static void longStart() {
        Tape tape = GuideRuns.get(Session.SNOW, 0);
        for (boolean before : new boolean[]{false, true}) {
            TwinRace race = new TwinRace(Session.SNOW, 0, null, tape);
            Pilot pilot = new Pilot(tape);
            for (int i = 0; i < tape.ticks(); i++) {
                if (i == (before ? 0 : 20)) {
                    race.skip(901);
                    check(race.game(1).ended() && !race.done(), "No time limit on live side");
                }
                race.step(pilot.next(race.game(0)), null);
            }
            check((race.tape(0) != null) == before, "Recorder limit counts only the run");
            check(race.winner() == 1, "Recording should win after a stall");
            same(race.time(0), tape.duration() + 901);
            same(race.time(1), tape.duration());
        }
    }

    public static void main(String[] args) throws IOException {
        Path folder = Files.createTempDirectory("twin-race-");
        try {
            for (int m = 0; m < Catalog.MODES; m++) {
                for (int i = 0; i < Catalog.COUNTS[m]; i++) {
                    Tape guide = GuideRuns.get(m, i);
                    check(guide != null, "Missing guide");
                    oneLive(guide);
                    twoLive(guide, folder);
                }
                System.out.println(Catalog.NAMES[m] + "  " + Catalog.COUNTS[m] + " races per pairing");
            }
            photoFinish();
            stride();
            failures();
            cooldowns();
            longStart();
            System.out.println("Dual-clock finishes, effects, exports, rewind, losses and stalls verified.");
        } finally {
            Files.delete(folder);
        }
    }
}
