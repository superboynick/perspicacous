package bell;

import bell.game.Run;
import bell.game.Trace;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static bell.TwinSet.Event.*;
import static java.lang.Math.*;

/**
 * Standalone check of all ordered replay pairings on each course, with
 * independent clocks derived directly from each tape's input index.
 * Run against the game and VERSUS JARs. No application window or saves.
 */
public final class CheckAllPairs {
    private static final int[] RATES = {30, 60, 120, 144, 165, 240, 360};
    private final Random random = new Random(120105L);
    private long runs, frames, probes, seeks, stalls, poses, ticks, draws;
    private int maxPoints, selectable, mirrors, relayPairs;
    private String context = "";

    private void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(context + " " + message);
    }

    private void close(double actual, double expected) {
        if (!(abs(actual - expected) < 1e-8)) throw new AssertionError(context + " " + actual + " vs " + expected);
    }

    private static int due(Tape.InputTrack track, double seconds) {
        int low = 0, high = track.ticks();
        while (low < high) {
            int mid = (low + high + 1) / 2;
            if (track.timeAt(mid) <= seconds + 1e-9) low = mid;
            else high = mid - 1;
        }
        return low;
    }

    private void verify(TwinRace race, double clock, boolean seeking, boolean pose) {
        for (int side = 0; side < 2; side++) {
            Session game = race.game(side);
            Tape tape = race.tape(side);
            int expected = due(tape.inputs(), clock - race.reaction(side));
            int actual = game.bell == null ? game.other.ticks : game.bell.ticks;
            if (expected != actual) throw new AssertionError(context + " tick " + actual
                    + " vs " + expected + " side " + side + " clock " + clock);
            close(race.time(side), min(clock, race.reaction(side) + tape.duration()));
            close(game.time(), tape.inputs().timeAt(expected));
            if (seeking) check(game.events.isEmpty(), "Seek replayed effects");
            game.events.clear();
            probes++;
            if (pose) {
                List<Trace.Sample> points = race.ghost(side).points;
                var runner = race.game(1 - side).player;
                var end = points.get(points.size() - 1);
                check(end.time() == (float) game.time() && end.x() == runner.x && end.y() == runner.y
                        && end.z() == runner.z && end.grounded() == runner.grounded && end.low() == runner.low,
                        "Ghost feet or posture");
                maxPoints = max(maxPoints, points.size());
                for (int j = 1; j < points.size(); j++)
                    check(points.get(j).time() > points.get(j-1).time(), "Display time went backwards");
                poses++;
            }
        }
    }

    private void race(TwinSet.Line left, TwinSet.Line right, int trial) {
        Tape a = left.tape(), b = right.tape();
        double u = trial % 2 == 0 ? 0 : random.nextDouble() * .19;
        double v = trial % 3 == 0 ? 0 : random.nextDouble() * .313;
        TwinRace race = new TwinRace(a.mode(), a.index(), a, b, u, v);
        double limit = max(a.duration() + u, b.duration() + v);
        double skipped = 0, phase = 0;
        long whole = 0;
        int frame = 0;
        while (!race.done()) {
            frame++;
            frames++;
            phase += Run.HZ / (double) RATES[trial];
            if (frame == 20 || frame % 997 == 0 || frame == 23 && trial > 3) {
                double gap = (random.nextInt(443) + 1) / 1000.0;
                skipped += gap;
                race.skip(gap);
                stalls++;
            }
            while (phase + 1e-10 >= 1 && !race.done()) {
                race.step(null, null);
                whole++;
                phase--;
            }
            if (frame % 17 == 0 || race.done())
                verify(race, whole / (double) Run.HZ + skipped, false, frame % 51 == 0);
            check(frame <= 1 + ceil((limit + 1) * RATES[trial]), "Race did not end");
        }
        ticks += whole;
        close(race.elapsed(), limit);
        check(race.time(0) == a.duration() + u && race.time(1) == b.duration() + v, "Changed finish time");
        long gap = round((a.duration() + u) * 1000) - round((b.duration() + v) * 1000);
        int win = gap == 0 ? -1 : gap > 0 ? 1 : 0;
        if (win < 0) draws++;
        check(win == race.winner(), "Wrong winner");

        TwinResult result = new TwinResult(race, WATCH, new String[]{left.tag(),right.tag()});
        check(result.winner == win && result.replayable() && !result.pending(), "Review result");
        check(result.splits.get(result.splits.size() - 1).gap() == gap, "Finish split");
        TwinRace review = result.replay();
        for (int j = 0; j < 8; j++) {
            double target = switch (j) {
                case 0 -> limit - 1.0 / Run.HZ;
                case 1 -> u + a.inputs().timeAt(a.ticks() / 2);
                case 2 -> v + b.inputs().timeAt(b.ticks() / 3) - 2e-9;
                case 3 -> v + b.inputs().timeAt(b.ticks() / 3);
                case 4 -> 0;
                case 5 -> limit;
                default -> random.nextDouble() * limit;
            };
            review.seek(target);
            verify(review, target, true, true);
            seeks++;
            review.step(null, null);
            verify(review, target + 1.0 / Run.HZ, false, true);
        }
        review.seek(limit);
        check(win == review.winner(), "Winner changed after rewind");
        runs++;
    }

    private void select(TwinSet set, TwinSet.Line a, TwinSet.Line b) {
        int n = set.count();
        for (int i = 0; i < n && set.selected() != b; i++) set.cycle(1);
        // Walking the left selector past the right recording should leave
        // the right camera in place. Check wraparound in both directions.
        for (int i = 0; i < n && set.heat(WATCH).a() != a; i++) set.cycleLeft(-1);
        check(set.heat(WATCH).equals(new TwinSet.Pair(a,b)), "Cannot select the two recordings");
        for (int direction : new int[]{-1, 1}) {
            int index = set.lines().indexOf(a);
            for (int i = 0; i < n - 1; i++) {
                index = floorMod(index + direction, n);
                if (set.lines().get(index) == b) index = floorMod(index + direction, n);
                set.cycleLeft(direction);
                check(set.heat(WATCH).equals(new TwinSet.Pair(set.lines().get(index), b)),
                        "Left recording displaced the right one");
            }
            check(set.heat(WATCH).equals(new TwinSet.Pair(a, b)), "The selector did not wrap");
        }
        check(set.heat(CHASE).equals(new TwinSet.Pair(null,b)), "Chase did not leave P1 available");
        check(set.heat(PAIR).equals(new TwinSet.Pair(null,null)), "Local players replaced by recordings");
        set.swap();
        check(set.heat(WATCH).equals(new TwinSet.Pair(b,a)), "Swap");
        set.swap();
        check(set.heat(WATCH).equals(new TwinSet.Pair(a,b)), "Restore");
    }

    private void all(PrintWriter rows) {
        rows.println("course,left,right,selectable,left_ms,right_ms,gap_ms,draws,rates,frames,stalls,seeks,probes");
        TwinSet set = new TwinSet();
        int lines = 0;
        for (int m = 0; m < Catalog.MODES; m++) {
            for (int i = 0; i < Catalog.COUNTS[m]; i++) {
                String course = (m + 1) + "-" + (i + 1);
                set.select(m, i);
                List<TwinSet.Line> options = set.lines();
                context = course;
                check(options.size() == set.count(), "Roster size");
                check(set.heat(WATCH).a().tag().equals("PUSH") && set.selected().tag().equals("ROOKIE"),
                        "Unexpected default match");
                lines += options.size();
                for (var a : options) for (var b : options) {
                    context = course + " " + a.tag() + " vs " + b.tag();
                    if (a != b) {
                        select(set, a, b);
                        selectable++;
                    } else mirrors++;
                    long msA = round(a.tape().duration() * 1000), msB = round(b.tape().duration() * 1000);
                    if (a.tag().equals("ROOKIE") && b.tag().equals("PUSH")
                            || a.tag().equals("PUSH") && b.tag().equals("ROOKIE")) {
                        check((msA < msB) == a.tag().equals("PUSH") && msA != msB, "Relay order");
                        relayPairs++;
                    }
                    long f = frames, s = stalls, z = seeks, p = probes, d = draws;
                    for (int trial = 0; trial < RATES.length; trial++) race(a, b, trial);
                    rows.printf("%s,%s,%s,%s,%d,%d,%d,%d,%d,%d,%d,%d,%d%n", course, a.tag(), b.tag(),
                            a != b, msA, msB, msA - msB, draws - d, RATES.length, frames - f,
                            stalls - s, seeks - z, probes - p);
                }
                rows.flush();
                System.out.printf("course=%s recordings=%d cumulative_runs=%d%n", course, options.size(), runs);
            }
        }
        check(lines == 89 && selectable == 376 && mirrors == 89 && relayPairs == 36, "Roster changed");
        check(runs == 3255 && maxPoints <= 12 && !rows.checkError(), "Missing trials or write error");
        System.out.printf("lines=%d selectable=%d same=%d relayPairs=%d runs=%d frames=%d ticks=%d "
                        + "probes=%d poses=%d maxPoints=%d stalls=%d seeks=%d draws=%d%n",
                lines, selectable, mirrors, relayPairs, runs, frames, ticks, probes, poses, maxPoints, stalls, seeks, draws);
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("Expected an output file for pair results");
        try (var file = new PrintWriter(Files.newBufferedWriter(Path.of(args[0])))) {
            new CheckAllPairs().all(file);
        }
    }
}
