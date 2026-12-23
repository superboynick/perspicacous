package bell;

import bell.game.Run;
import bell.game.Runner;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Locale;

import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/** The default check is read-only. To deliberately rebuild the guide resources,
 * run bell.GuideChecks --generate from the project root on the test classpath. */
public final class GuideChecks {
    private GuideChecks() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void compare(Session expected, Session actual) {
        Runner a = expected.player, b = actual.player;
        if (expected.time() != actual.time() || expected.state() != actual.state()
                || a.x != b.x || a.y != b.y || a.z != b.z || a.vx != b.vx || a.vy != b.vy || a.vz != b.vz
                || a.yaw != b.yaw || a.pitch != b.pitch || a.hearts != b.hearts || a.charge != b.charge
                || a.demon != b.demon || !expected.events.equals(actual.events)
                || !expected.trace.splits.equals(actual.trace.splits)) {
            throw new AssertionError("Guide diverged on " + expected.title(false) + " at " + expected.time());
        }
    }

    /** Compare against the pilot itself, independently of the tape recorder. */
    private static void verifyRoute(Tape guide) {
        Tape.Player playback = guide.player();
        Session expected = DemoRuns.visit(guide.mode(), guide.index(), course -> {
            if (course.state() != Run.State.READY) {
                check(playback.step(), "Guide ended early");
                compare(course, playback.session());
            }
            course.events.clear();
        });
        check(playback.finished() && playback.valid() && expected.state() == Run.State.CLEARED,
                "Guide did not finish with the pilot");
        check(expected.grade(expected.time()).equals("S"), "Guide missed the target on " + expected.title(false));
        check(expected.trace.points.equals(playback.session().trace.points), "Guide trace changed");
        check(guide.matches(new RecordBook.Best(expected.time(), expected.trace)), "Guide timing changed");
        check(guide.player().time() == 0, "Shared playhead");
    }

    private static void invalid(byte[] bytes) throws IOException {
        check(Tape.read(null, 0) == null, "Missing stream");
        check(Tape.read(new ByteArrayInputStream(bytes), 1) == null, "Wrong course");
        check(Tape.read(new ByteArrayInputStream(bytes, 0, bytes.length - 1), 0) == null, "Truncated guide");
        bytes[bytes.length / 2] ^= 1;
        check(Tape.read(new ByteArrayInputStream(bytes), 0) == null, "Damaged guide");
        check(GuideRuns.get(-1, 0) == null && GuideRuns.get(Catalog.MODES, 0) == null
                && GuideRuns.best(0, -1) == null && GuideRuns.best(1, Catalog.COUNTS[1]) == null,
                "Missing course");
        check(GuideRuns.clock(-1,0).equals("--:--.---") && GuideRuns.clock(0,-1).equals("--:--.---"),
                "Invalid guide has a time");
    }

    public static void run() throws IOException {
        int totalBytes = 0, totalTicks = 0;
        long loadTime = 0, slowest = 0;
        for (int mode = 0; mode < Catalog.MODES; mode++) {
            for (int index = 0; index < Catalog.COUNTS[mode]; index++) {
                int key = mode * 100 + index;
                long start = System.nanoTime();
                String clock=GuideRuns.clock(mode,index);
                Tape guide = GuideRuns.get(mode, index);
                long elapsed = System.nanoTime() - start;
                loadTime += elapsed;
                slowest = Math.max(slowest, elapsed);
                check(guide != null && guide.key() == key, "Missing or obsolete guide " + key);
                check(GuideRuns.get(mode, index) == guide, "Guide was not cached");
                check(clock.equals(Catalog.time(guide.duration())) && clock.equals(GuideRuns.clock(mode,index)),
                        "Wrong demonstration time on course " + key);
                verifyRoute(guide);
                RecordBook.Best ghost = GuideRuns.best(mode, index);
                check(guide.matches(ghost), "Mismatch with guide ghost");
                ghost.trace().points.clear();
                ghost.trace().splits.clear();
                check(guide.matches(GuideRuns.best(mode, index)), "Caller changed cached trace");
                totalTicks += guide.ticks();
                try (InputStream in = GuideChecks.class.getResourceAsStream(GuideRuns.resource(key))) {
                    check(in != null, "Missing classpath asset " + key);
                    byte[] raw = in.readAllBytes();
                    totalBytes += raw.length;
                    if (key == 0) invalid(raw);
                }
            }
        }
        for(WellRoute route:WellRoute.values()) {
            int m=Session.DEPTHS;
            Tape tape=GuideRuns.get(m,0,route);
            check(tape!=null && tape.matches(GuideRuns.best(m,0,route)),route+" missing reference");
            check(Arrays.equals(tape.encoded(),DepthPilot.record(route).encoded()),"Regenerate "+route+" with --depths");
            check(GuideRuns.clock(m,0,route).equals(Catalog.time(tape.duration())),route+" clock");
            check(GuideRuns.get(Session.BELL,0,route)==GuideRuns.get(Session.BELL,0),"Other course changed");
        }
        System.out.println("Verified "+WellRoute.COUNT+" combat routes in The Well.");
        System.out.printf(Locale.ROOT, "Verified %d bundled guides, %d input ticks, %d bytes. "
                        + "Lookup and validation %.1f ms total, %.1f ms max.%n",
                Catalog.TOTAL, totalTicks, totalBytes, loadTime / 1e6, slowest / 1e6);
    }

    private static void generate(int first) throws IOException {
        Path resources = Path.of("src/main/resources");
        if (!Files.isDirectory(resources.resolve("maps"))) throw new IOException("Run at the project root");
        Path staging = Files.createTempDirectory("cutline-guide-builder-");
        try {
            // Use the normal recorder and loader in an empty staging folder.
            // Only publish the routes after every one passes a full replay.
            for (int m = first; m < Catalog.MODES; m++) for (int i = 0; i < Catalog.COUNTS[m]; i++) {
                Tape tape = TapeChecks.record(m, i);
                check(tape != null && tape.save(staging), "Could not serialize guide");
                Tape read = Tape.load(staging, tape.key());
                check(read != null, "Cannot load serialized guide");
                verifyRoute(read);
            }
            var alternatives=new EnumMap<WellRoute,byte[]>(WellRoute.class);
            for(WellRoute route:WellRoute.values())if(route!=WellRoute.DROP) {
                Tape take=DepthPilot.record(route);
                byte[] bytes=take.encoded();
                Tape read=Tape.read(new ByteArrayInputStream(bytes),take.key());
                check(read!=null,"Invalid alternate recording "+route);
                Tape.Player player=read.player();
                player.seek(read.duration());
                check(player.valid() && player.finished() && player.session().state()==Run.State.CLEARED,
                        "Unplayable alternate recording "+route);
                alternatives.put(route,bytes);
            }
            Path output = Files.createDirectories(resources.resolve("guides"));
            for(var item:alternatives.entrySet())
                Files.write(output.resolve(Path.of(item.getKey().resource()).getFileName()),item.getValue());
            for (int m = first; m < Catalog.MODES; m++) for (int i = 0; i < Catalog.COUNTS[m]; i++) {
                Path take = Tape.path(staging, m * 100 + i);
                Files.copy(take, output.resolve(Path.of(GuideRuns.resource(m * 100 + i)).getFileName()), REPLACE_EXISTING);
            }
            System.out.println("Wrote checked recordings to " + output);
        } finally {
            for (int m = 0; m < Catalog.MODES; m++) for (int i = 0; i < Catalog.COUNTS[m]; i++)
                Files.deleteIfExists(Tape.path(staging, m * 100 + i));
            Files.deleteIfExists(staging.resolve("replays"));
            Files.deleteIfExists(staging);
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 0) run();
        else if (args.length == 1 && args[0].equals("--generate")) generate(0);
        else if (args.length==1 && args[0].equals("--depths"))generate(Session.DEPTHS);
        else throw new IllegalArgumentException("Usage: bell.GuideChecks [--generate|--depths]");
    }
}
