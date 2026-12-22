package bell;

import bell.breakline.Breakline;
import bell.breakline.BreaklinePilot;
import bell.game.Commands;
import bell.game.Run;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.zip.CRC32;

/** Exchange two players' files in a disposable directory. No application or network. */
public final class RaceExchangeChecks {
    private RaceExchangeChecks() {}

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void reject(Path path) {
        try {
            RaceExchange.read(path);
            throw new AssertionError("Accepted invalid import " + path);
        } catch (IOException expected) { }
    }

    private static void rejectExport(Path directory, Tape tape) {
        try {
            RaceExchange.export(tape, directory);
            throw new AssertionError("Exported an invalid recording");
        } catch (IOException expected) { }
        check(!Files.exists(directory), "Failed export changed the destination");
    }

    private static void courses(Path folder) throws IOException {
        for (int world = 0; world < Catalog.MODES; world++) {
            for (int i = 0; i < Catalog.COUNTS[world]; i++) {
                Tape own = TapeChecks.record(world, i);
                Path file = RaceExchange.export(own, folder);
                String name = file.getFileName().toString();
                check(file.isAbsolute() && file.getParent().equals(folder), "Wrong export directory");
                check(name.equals(RaceExchange.filename(own))
                        && name.matches("[A-Z-]+-[0-9]{2}-[0-9]{2}-[0-9]{2}\\.[0-9]{3}\\.ctape"), "Filename " + name);
                RaceExchange.Rival rival = RaceExchange.read(file);
                check(own.matches(rival.best()) && rival.tape().key() == own.key(), "Wrong course or route");
                Tape.Player replay = rival.tape().player();
                replay.seek(own.duration());
                check(replay.valid() && replay.finished()
                        && replay.session().trace.points.equals(rival.best().trace().points), "Replay diverged");
                check(Arrays.equals(own.encoded(), Files.readAllBytes(file)), "Export changed recording data");
                rival.best().trace().points.clear();
                check(own.matches(RaceExchange.read(file).best()), "Shared mutable route between readers");
            }
        }
    }

    private static void collisions(Path folder) throws IOException {
        Tape tape = TapeChecks.record(Session.SNOW, 0);
        Path first = Files.write(folder.resolve(RaceExchange.filename(tape)), new byte[]{1, 2, 3});
        Path second = RaceExchange.export(tape, folder);
        Path third = RaceExchange.export(tape, folder);
        check(second.getFileName().toString().endsWith("-2.ctape")
                && third.getFileName().toString().endsWith("-3.ctape"), "Duplicate name");
        check(Arrays.equals(Files.readAllBytes(first), new byte[]{1, 2, 3}), "Overwrote existing file");
        check(Files.mismatch(second, third) == -1, "Copy changed recording data");
        Path renamed = Files.copy(second, folder.resolve("我的路线 1.CTAPE"));
        check(RaceExchange.read(renamed).tape().key() == 100, "Course inferred from filename");
    }

    private static void legacy(Path folder) throws IOException {
        try (InputStream in = RaceExchangeChecks.class.getResourceAsStream("/legacy/port-early-jump.ctape")) {
            check(in != null, "Missing legacy fixture");
            Path path = Files.write(folder.resolve("old.ctape"), in.readAllBytes());
            RaceExchange.Rival old = RaceExchange.read(path);
            Path copy = RaceExchange.export(old.tape(), folder);
            check(Files.mismatch(path, copy) == -1, "Legacy recording changed");
            Tape.Player player = RaceExchange.read(copy).tape().player();
            player.seek(old.tape().duration());
            check(player.valid() && ((Breakline)player.session().other).falls == 1, "Old jump rules lost");
        }
    }

    private static void fullDuration(Path folder) throws IOException {
        // Charge the remaining time as a recorded stall. Physics still runs every real input.
        double delay = 900 - TapeChecks.record(Session.PORT, 0).duration();
        Tape.Recorder recorder = new Tape.Recorder();
        Session[] lap = {null};
        BreaklinePilot.play(0, (run, input) -> {
            if (lap[0] == null) lap[0] = new Session(Session.PORT, run);
            if (run.ticks == 10) {
                recorder.skip(lap[0], delay);
                lap[0].skipTime(delay);
            }
            recorder.capture(lap[0], input);
        }, run -> run.events.clear());
        Path exported = RaceExchange.export(recorder.finish(lap[0]), folder);
        check(RaceExchange.read(exported).best().time() == 900, "Rejected a full 15-minute run");
    }

    private static Tape lost() {
        Session race = Catalog.start(Session.SNOW, 0);
        Tape.Recorder recorder = new Tape.Recorder();
        Commands input = new Commands();
        input.forward = 1;
        for (int i = 0; i < 20 * Run.HZ && !race.ended(); i++) {
            recorder.capture(race, input);
            race.step(input);
            race.events.clear();
            input.clear();
        }
        Tape tape = recorder.finish(race);
        check(tape != null && tape.state() == Run.State.LOST, "Expected a failed run");
        return tape;
    }

    /** Keep the checksum valid so the tests also exercise the parser and the simulation. */
    private static byte[] seal(ByteBuffer b) {
        CRC32 crc = new CRC32();
        int end = b.capacity() - 4;
        crc.update(b.array(), 0, end);
        return b.putInt(end, (int)crc.getValue()).array();
    }

    private static void invalid(Path folder) throws IOException {
        Path path = folder.resolve("bad.ctape");
        Path destination = folder.resolve("should-stay-empty");
        byte[] good = TapeChecks.record(Session.PORT, 1).encoded();
        reject(null);
        reject(path);
        reject(Files.createDirectory(folder.resolve("folder.ctape")));
        reject(Files.write(folder.resolve("not-a-recording.txt"), good));
        reject(Files.write(path, new byte[0]));
        reject(Files.write(path, new byte[3_100_000]));
        reject(Files.write(path, Arrays.copyOf(good, good.length - 1)));
        reject(Files.write(path, seal(ByteBuffer.wrap(Arrays.copyOf(good, good.length + 1)))));
        byte[] corrupt = good.clone();
        corrupt[good.length / 2] ^= 1;
        reject(Files.write(path, corrupt));
        int first = 36 + 16 * ByteBuffer.wrap(good).getInt(32);
        for (int offset : new int[]{0, 4, 8, 12, 16, 20, 32, 36, 40, first + 2, first + 10})
            reject(Files.write(path, seal(ByteBuffer.wrap(good.clone()).putInt(offset, 0x7fc00000))));
        for (int key : new int[]{-1, 6, 106, 300})
            reject(Files.write(path, seal(ByteBuffer.wrap(good.clone()).putInt(12, key))));
        reject(Files.write(path, seal(ByteBuffer.wrap(good.clone()).putShort(first, (short)0x8000))));
        reject(Files.write(path, seal(ByteBuffer.wrap(good.clone()).putDouble(20, 900.01))));
        reject(Files.write(path, seal(ByteBuffer.wrap(good.clone()).putInt(16, 900 * Run.HZ + 1))));
        rejectExport(destination, null);
        rejectExport(destination, lost());
        for (int offset : new int[]{28, 44}) {
            ByteBuffer b = ByteBuffer.wrap(good.clone());
            byte[] changed = seal(b.putInt(offset, b.getInt(offset) ^ 1));
            Tape readable = Tape.read(new ByteArrayInputStream(changed));
            check(readable != null, "Expected a structurally valid route mismatch");
            reject(Files.write(path, changed));
            rejectExport(destination, readable);
            check(Arrays.equals(Files.readAllBytes(path), changed), "Rejected import changed its source");
        }
    }

    public static void run() throws IOException {
        Path root = Files.createTempDirectory("cutline-share-").toAbsolutePath();
        try {
            Path folder = root.resolve("班级 路线");
            courses(folder);
            collisions(Files.createDirectory(root.resolve("duplicates")));
            legacy(folder);
            fullDuration(folder);
            invalid(folder);
            check(!Files.exists(root.resolve("replays")) && !Files.exists(root.resolve("times"))
                    && !Files.exists(folder.resolve("replays")) && !Files.exists(folder.resolve("times")),
                    "Exchange wrote personal records");
        } finally {
            try (var files = Files.walk(root)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
        System.out.println("Verified " + Catalog.TOTAL + " offline race exchanges, collisions, legacy jumps and invalid files.");
    }

    public static void main(String[] args) throws IOException { run(); }
}
