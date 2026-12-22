package bell.workshop;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Stage;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.zip.CRC32;

/** No window or profile. Exercise the real game and only use files in a new temporary folder. */
public final class ReplayChecks {
    private static final String LANE = """
            #######
            ###E###
            ###.###
            ###.###
            ###S###
            ###.###
            ###.###
            ###@###
            #######
            """;
    private static final int LIMIT = 180 * Run.HZ;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Run start(int slot, String source) {
        return new Run(Stage.values()[slot], new Maze(source));
    }

    private static void sameRun(Run a, Run b) {
        check(a.ticks == b.ticks && a.time() == b.time() && a.state == b.state
                && a.player.x == b.player.x && a.player.y == b.player.y && a.player.z == b.player.z
                && a.player.yaw == b.player.yaw && a.player.pitch == b.player.pitch
                && a.player.vx == b.player.vx && a.player.vy == b.player.vy && a.player.vz == b.player.vz
                && a.shots == b.shots && a.grapples == b.grapples && a.changes == b.changes
                && a.maze.revision == b.maze.revision && Arrays.equals(a.taken, b.taken)
                && a.trace.points.equals(b.trace.points) && a.trace.splits.equals(b.trace.splits),
                "Different simulations at tick " + a.ticks);
    }

    private static MapReplay guides(Path folder) throws IOException {
        MapReplay first = null;
        for (int slot = 0; slot < 6; slot++) {
            String source = MazeMaker.create(slot, 42L);
            AutoRoute guide = AutoRoute.tryPlan(slot, source);
            check(guide != null, "Missing starter guide " + slot);
            MapReplay original = MapReplay.fromGuide(slot, source, guide);
            check(original != null, "Guide recording " + slot);
            Path file = original.export(folder);
            MapReplay replay = MapReplay.load(file);
            check(replay.slot() == slot && source.equals(replay.source()) && replay.ticks() == guide.ticks(),
                    "Guide metadata");
            check(guide.trace().points.equals(replay.trace().points)
                    && guide.trace().splits.equals(replay.trace().splits), "Guide trace");
            Run a = start(slot, source), b = replay.seek(Integer.MIN_VALUE);
            Commands x = new Commands(), y = new Commands();
            for (int tick = 1; tick <= replay.ticks(); tick++) {
                guide.apply(a, x);
                replay.apply(b, y);
                a.step(x);
                b.step(y);
                check(a.events.equals(b.events), "Guide events");
                a.events.clear();
                b.events.clear();
                if (tick == replay.ticks() / 2 || tick == replay.ticks()) {
                    sameRun(a, b);
                    Run seek = replay.seek(tick);
                    sameRun(a, seek);
                    check(seek.events.isEmpty(), "Seek leaked events");
                }
            }
            check(b.state == Run.State.CLEARED, "Lost imported guide");
            if (slot == 0) {
                first = replay;
                check(b.maze.revision > 0 && replay.seek(0).maze.revision == 0, "Broken plank persisted");
                check(MapReplay.fromGuide(slot, LANE, guide) == null, "Wrong guide course");
            }
        }
        return first;
    }

    private record Input(float forward, float strafe, boolean fire, boolean slide, boolean jump, boolean dash,
                         boolean grapple, boolean turn, boolean transform, boolean heldJump,
                         boolean heldRight, boolean heldShift) {
        Input(Commands c) {
            this(c.forward, c.strafe, c.fire, c.slide, c.jump, c.dash, c.grapple, c.turn, c.transform,
                    c.heldJump, c.heldRight, c.heldShift);
        }
    }

    private record Frame(float yaw, float pitch, Input input, List<Cue> events) {}

    private static void controls(Path folder) throws IOException {
        Run run = start(0, LANE);
        var recorder = new MapReplay.Recorder(0, "\ufeff" + LANE.replace("\n", "\r\n"));
        Commands cmd = new Commands();
        run.player.look(0, -.12f);
        cmd.turn = true;
        recorder.capture(run, cmd);
        run.step(cmd);
        check(run.ticks == 0 && Math.abs(run.player.yaw) > 3, "Free pre-race turn");
        check(recorder.finish(run) == null, "Ready run exported");

        // Hold an analogue strafe into a solid wall. A Q edge on the first timed
        // step restores the north-facing view. Reuse each poll for two steps.
        var frames = new ArrayList<Frame>();
        while (!run.ended() && run.ticks < 1000) {
            int tick = run.ticks;
            if (tick % 2 == 0) {
                cmd.clear();
                cmd.turn = tick == 0;
                cmd.strafe = tick < 120 ? .875f : (14 - run.player.x) * .25f;
                cmd.forward = tick < 120 ? -0.0f : .625f;
                cmd.dash = tick == 6;
                cmd.heldShift = tick >= 6 && tick < 24;
                cmd.jump = tick == 26;
                cmd.heldJump = tick >= 26 && tick < 40;
                cmd.slide = tick == 110;
                cmd.transform = tick == 62;
                cmd.grapple = tick == 134;
                cmd.heldRight = tick >= 134 && tick < 152;
                cmd.fire = tick == 48 || tick >= 160;
                if (tick == 120) run.player.look(0, .12f);
            }
            float yaw = run.player.yaw, pitch = run.player.pitch;
            Input input = new Input(cmd);
            recorder.capture(run, cmd);
            check(input.equals(new Input(cmd)), "Recorder consumed an input");
            run.step(cmd);
            frames.add(new Frame(yaw, pitch, input, List.copyOf(run.events)));
            run.events.clear();
            if (run.ticks == 100) check(run.player.x > 15.6f && run.player.x < 16, "Wall collision");
        }
        check(run.state == Run.State.CLEARED && run.shots > 0 && run.dashes > 0
                && run.jumps > 0 && run.slides > 0, "Manual attempt");
        MapReplay original = recorder.finish(run);
        check(original != null && original.ticks() == frames.size() && original.source().equals(LANE),
                "Manual recording");
        check(recorder.finish(run) == null, "Recorder reused");
        Path a = original.export(folder), b = original.export(folder);
        check(!a.equals(b) && Files.mismatch(a, b) == -1, "Overwrote a replay");
        MapReplay replay = MapReplay.load(a);
        Run player = replay.seek(0);
        for (int i = 0; i < frames.size(); i++) {
            Frame expected = frames.get(i);
            replay.read(i + 1, cmd);
            check(expected.input.equals(new Input(cmd)), "Input " + i);
            replay.apply(player, cmd);
            replay.apply(player, cmd);
            check(expected.input.equals(new Input(cmd)) && player.ticks == i && expected.yaw == player.player.yaw
                    && expected.pitch == player.player.pitch, "View or buttons " + i);
            player.step(cmd);
            check(expected.events.equals(player.events), "Effects " + i);
            player.events.clear();
            if (i % 37 == 0) sameRun(player, replay.seek(i + 1));
        }
        sameRun(run, player);
        sameRun(run, replay.seek(Integer.MAX_VALUE));
        Input neutral = new Input(new Commands());
        for (int tick : new int[]{-1, 0, frames.size() + 1, Integer.MAX_VALUE}) {
            cmd.fire = cmd.turn = cmd.heldJump = cmd.slide = true;
            cmd.forward = 1;
            replay.read(tick, cmd);
            check(neutral.equals(new Input(cmd)), "Non-neutral missing frame");
        }
        cmd.fire = true;
        replay.apply(player, cmd);
        check(neutral.equals(new Input(cmd)), "Input after finish");
    }

    private enum Failure { SKIP, DUPLICATE, AXIS, OTHER_RUN, MISSING, OTHER_SLOT, OTHER_MAP, VIEW, LATE_SKIP }

    private static void unavailable(MapReplay original) {
        check(MapReplay.fromGuide(0, LANE, null) == null, "Absent guide");
        for (Failure scenario : Failure.values()) {
            Run run = start(0, original.source());
            String source = scenario == Failure.OTHER_MAP ? original.source().replace('g', '.') : original.source();
            var recorder = new MapReplay.Recorder(scenario == Failure.OTHER_SLOT ? 1 : 0, source);
            Commands input = new Commands();
            for (int i = 0; i < original.ticks(); i++) {
                original.apply(run, input);
                if (i == 5) {
                    switch (scenario) {
                        case SKIP -> run.skipTime(.25);
                        case DUPLICATE -> recorder.capture(run, input);
                        case AXIS -> input.strafe = Float.NaN;
                        case VIEW -> run.player.look(.25f, 0);
                        default -> { }
                    }
                }
                if (i == 5 && scenario == Failure.OTHER_RUN) recorder.capture(original.seek(i), input);
                else if (i != 5 || scenario != Failure.MISSING) recorder.capture(run, input);
                if (i + 1 == original.ticks() && scenario == Failure.LATE_SKIP) run.skipTime(.2);
                original.apply(run, input);
                run.step(input);
                run.events.clear();
            }
            check(run.state == Run.State.CLEARED, "Recorder affected the race");
            check(recorder.finish(run) == null, "Invalid recording " + scenario);
        }
        String ambush = LANE.replace("###@###", "##H@H##");
        Run run = start(0, ambush);
        var recorder = new MapReplay.Recorder(0, ambush);
        Commands input = new Commands();
        input.transform = true;
        for (int i = 0; !run.ended() && i < 2000; i++) {
            recorder.capture(run, input);
            run.step(input);
            run.events.clear();
        }
        check(run.state == Run.State.LOST && recorder.finish(run) == null, "Lost attempt shared");
    }

    private static void reject(Path file) {
        try { MapReplay.load(file); }
        catch (IOException expected) { return; }
        throw new AssertionError("Accepted invalid file " + file);
    }

    /** Recompute CRC so structural and simulation checks are tested independently. */
    private static void invalid(Path file, byte[] bytes) throws IOException {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, bytes.length - 4);
        ByteBuffer.wrap(bytes).putInt(bytes.length - 4, (int)crc.getValue());
        Files.write(file, bytes);
        reject(file);
    }

    private static void damaged(Path folder, MapReplay replay) throws IOException {
        Path file = replay.export(folder);
        byte[] base = Files.readAllBytes(file);
        int frame = 12 + replay.source().length();
        check(base.length == frame + 18 * replay.ticks() + 4, "Unexpected byte count");
        reject(Files.write(folder.resolve("wrong.txt"), base));
        reject(Files.createDirectory(folder.resolve("not-file.mazerun")));
        reject(Files.write(file, new byte[390_539]));
        for (int size : new int[]{0, 4, 15, 16, frame, base.length - 1})
            reject(Files.write(file, Arrays.copyOf(base, size)));
        byte[] corrupt = base.clone();
        corrupt[frame + 1] ^= 1;
        reject(Files.write(file, corrupt));
        for (int pos : new int[]{0, 4, 5, 6, 8, 10, 12, frame - 1, frame}) {
            corrupt = base.clone();
            corrupt[pos] = (byte)0xff;
            invalid(file, corrupt);
        }
        corrupt = base.clone();
        corrupt[frame - 1] = ' '; // Input would normalize into the same map.
        invalid(file, corrupt);
        for (int pos : new int[]{2, 6, 10, 14})
            for (float value : new float[]{Float.NaN, Float.POSITIVE_INFINITY, -10f}) {
                corrupt = base.clone();
                ByteBuffer.wrap(corrupt).putFloat(frame + pos, value);
                invalid(file, corrupt);
            }
        corrupt = base.clone();
        Arrays.fill(corrupt, frame, frame + 18, (byte)0);
        invalid(file, corrupt);
        for (int diff : new int[]{-1, 1}) {
            corrupt = Arrays.copyOf(base, base.length + 18 * diff);
            ByteBuffer.wrap(corrupt).putShort(10, (short)(replay.ticks() + diff));
            if (diff > 0) Arrays.fill(corrupt, base.length - 4, corrupt.length, (byte)0);
            invalid(file, corrupt);
        }
    }

    private static MapReplay longRun(String source, int wait) {
        Run run = start(0, source);
        var recorder = new MapReplay.Recorder(0, source);
        Commands input = new Commands();
        for (int i = 0; !run.ended() && i < LIMIT + 1000; i++) {
            input.transform = i == 0 && wait > 0;
            input.forward = i >= wait ? 1 : 0;
            recorder.capture(run, input);
            run.step(input);
            run.events.clear();
        }
        check(run.state == Run.State.CLEARED, "Long lane did not finish");
        return recorder.finish(run);
    }

    private static void duration(Path folder) throws IOException {
        StringBuilder text = new StringBuilder(("#".repeat(41) + "\n").repeat(41));
        for (int z = 1; z < 40; z++) text.setCharAt(z * 42 + 1, '.');
        text.setCharAt(39 * 42 + 1, '@');
        text.setCharAt(35 * 42 + 1, 'S');
        text.setCharAt(43, 'E');
        String source = text.toString();
        int wait = LIMIT - longRun(source, 0).ticks();
        MapReplay maximum = longRun(source, wait);
        check(maximum != null && maximum.ticks() == LIMIT, "Exact duration rejected");
        Path file = maximum.export(folder);
        check(Files.size(file) == 390_538 && MapReplay.load(file).ticks() == LIMIT, "Maximum replay");
        check(longRun(source, wait + 1) == null, "Over-limit replay");
    }

    public static void main(String[] args) throws IOException {
        Path temp = Files.createTempDirectory("cutline-replay-");
        try {
            MapReplay guide = guides(temp);
            controls(temp);
            unavailable(guide);
            damaged(temp, guide);
            duration(temp);
            System.out.println("MapReplay OK / six guides, live inputs, invalid files, 180 s boundary");
        } finally {
            try (var files = Files.walk(temp)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }
}
