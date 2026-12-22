package bell;

import bell.breakline.Breakline;
import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Runner;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Locale;
import java.util.StringJoiner;

/**
 * Rebuild all challenge tapes from the 60 Hz CSVs using ordinary controls.
 * No game window, device, personal profile or network access is needed.
 * Optional second argument writes a new file for the offline viewer.
 */
public final class VerifyRivals {
    private static final String HEADER = "frame,dx,dy,W,A,S,D,space,shift,C,E,Q,left,right";
    private static final int HZ = 60;
    private static final int[] KEY = {Input.Keys.W, Input.Keys.A, Input.Keys.S, Input.Keys.D,
            Input.Keys.SPACE, Input.Keys.SHIFT_LEFT, Input.Keys.C, Input.Keys.E, Input.Keys.Q,
            -1, -1, Input.Keys.LEFT, Input.Keys.RIGHT};
    private final Options defaults = new Options();
    private int held, pressed;
    private long steps, frames, presses, splits;

    private static int key(int code) {
        if (code >= 0) for (int i = 0; i < KEY.length; i++) if (KEY[i] == code) return 1 << i;
        return 0;
    }

    private static int button(int code) {
        return code == Input.Buttons.LEFT ? 1 << 9 : code == Input.Buttons.RIGHT ? 1 << 10 : 0;
    }

    private Input keyboard() {
        return (Input) Proxy.newProxyInstance(Input.class.getClassLoader(), new Class<?>[]{Input.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isKeyPressed" -> (held & key((int)args[0])) != 0;
                    case "isKeyJustPressed" -> (pressed & key((int)args[0])) != 0;
                    case "isButtonPressed" -> (held & button((int)args[0])) != 0;
                    case "isButtonJustPressed" -> (pressed & button((int)args[0])) != 0;
                    default -> throw new AssertionError("Unexpected device method " + method.getName());
                });
    }

    private static void require(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    // Centimetres, radians x 10,000 and horizontal cm/s. The initial state is tick zero.
    private static String point(Runner p) {
        return "[" + Math.round(p.x * 100) + "," + Math.round(p.y * 100) + "," + Math.round(p.z * 100)
                + "," + Math.round(p.yaw * 10000) + "," + Math.round(p.pitch * 10000)
                + "," + Math.round(Math.hypot(p.vx, p.vz) * 100) + "]";
    }

    private static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n") + "\"";
    }

    private String verify(Path source, int world, int course, boolean arrows) throws IOException {
        String id = world + "-" + course + (arrows ? "-keys" : "");
        Path file = source.resolve("ghosts").resolve(id + ".ctape");
        var imported = RaceExchange.read(file);
        Tape expected = imported.tape();
        Tape.Player replay = expected.player();
        Session game = Catalog.start(world - 1, course - 1);
        require(expected.key() == game.key() && expected.matches(imported.best()), id + " course");
        var rows = Files.readAllLines(source.resolve("frames").resolve(id + ".csv"));
        int count = rows.size() - 1;
        String header = HEADER + (arrows ? ",lookLeft,lookRight" : "");
        require(count == (expected.ticks() + 1) / 2 && rows.get(0).equals(header), id + " rows");

        held = pressed = 0;
        Controls controls = new Controls(defaults.keys);
        controls.resetActions(true);
        DashBuffer dash = new DashBuffer();
        Tape.Recorder recorder = new Tape.Recorder();
        // Tape.Player previews the first aim at tick 0. Use its facing for
        // the map, keeping the untouched spawn facing for the CSV simulation.
        StringJoiner points = new StringJoiner(",", "[", "]").add(point(replay.session().player));
        StringJoiner inputs = new StringJoiner(",", "[", "]");
        StringJoiner events = new StringJoiner(",", "[", "]");
        StringJoiner legs = new StringJoiner(",", "[", "]");
        int tick = 0, downs = 0;
        float scale = defaults.radiansPerPixel();
        double turnPeak = 0;
        for (int frame = 0; frame < count; frame++) {
            String[] parts = rows.get(frame + 1).split(",", -1);
            require(!game.ended() && parts.length == (arrows ? 16 : 14)
                    && Integer.parseInt(parts[0]) == frame, id + " frame " + frame);
            int dx = Integer.parseInt(parts[1]), dy = Integer.parseInt(parts[2]), next = 0;
            for (int i = 3; i < parts.length; i++) {
                require(parts[i].equals("0") || parts[i].equals("1"), id + " binary input");
                if (parts[i].equals("1")) next |= 1 << (i - 3);
            }
            require((next & 5) != 5 && (next & 10) != 10 && (next & 6144) != 6144, id + " opposites");
            if (arrows) {
                int allowed = key(Input.Keys.W) | key(Input.Keys.SPACE) | key(Input.Keys.SHIFT_LEFT)
                        | key(Input.Keys.LEFT) | key(Input.Keys.RIGHT);
                require(dx == 0 && dy == 0 && (next & ~allowed) == 0
                        && (next == held || frame % 12 == 0), id + " keyboard-only");
            }
            pressed = next & ~held;
            held = next;
            downs += Integer.bitCount(pressed);
            inputs.add("[" + dx + "," + dy + "," + held + "]");
            turnPeak = Math.max(turnPeak, Math.toDegrees(Math.hypot(dx, dy) * scale * HZ));
            game.player.look(dx * scale, -dy * scale);
            controls.read(game, defaults, 1f / HZ);
            for (int sub = 0; sub < 2 && !game.ended(); sub++) {
                game.events.clear();
                Commands action = controls.input;
                dash.before(game, action);
                recorder.capture(game, action);
                game.step(action);
                dash.after(game);
                controls.consumed();
                tick++;
                require(replay.step() && replay.valid() && replay.tickNumber() == tick
                        && game.time() == tick / (double)Run.HZ, id + " clock " + tick);
                Runner p = game.player, r = replay.session().player;
                require(p.x == r.x && p.y == r.y && p.z == r.z && p.yaw == r.yaw && p.pitch == r.pitch
                        && game.events.equals(replay.session().events), id + " state " + tick);
                require(p.hearts == 3 && (game.bell == null || game.bell.hitsTaken == 0)
                        && (!(game.other instanceof Breakline b) || b.falls == 0), id + " damage or fall");
                points.add(point(p));
                for (Cue e : game.events) {
                    require(e.kind() != Cue.Kind.HURT && e.kind() != Cue.Kind.DEATH, id + " hit");
                    if (e.kind() != Cue.Kind.FOOT && e.kind() != Cue.Kind.IMPACT)
                        events.add("[" + tick + "," + quote(e.kind().name()) + ","
                                + Math.round(e.x() * 100) + "," + Math.round(e.z() * 100) + "]");
                }
            }
        }
        require(game.state() == Run.State.CLEARED && game.grade(game.time()).equals("S")
                && replay.finished() && tick == expected.ticks(), id + " result");
        byte[] rebuilt = recorder.finish(game).encoded();
        require(Arrays.equals(rebuilt, expected.encoded()) && Arrays.equals(rebuilt, Files.readAllBytes(file)),
                id + " byte comparison");
        for (var leg : new RaceSplits(expected, null, RaceSplits.Reference.NONE).rows) {
            legs.add("[" + Math.round(leg.until() * Run.HZ) + "," + leg.first() + "," + leg.number()
                    + "," + quote(leg.event().name()) + "]");
        }
        steps += tick;
        frames += count;
        presses += downs;
        splits += expected.splits().size();
        System.out.printf(Locale.ROOT, "%-9s %4d frames %4d ticks %6.3f /%2ds  S  %2d downs  %6.2f deg/s (mouse)%n",
                id, count, tick, game.time(), game.target(), downs, turnPeak);
        return quote(id) + ":{\"zh\":" + quote(game.title(true)) + ",\"en\":" + quote(game.title(false))
                + ",\"target\":" + game.target() + ",\"ticks\":" + tick + ",\"presses\":" + downs
                + ",\"legs\":" + legs + ",\"events\":" + events + ",\"input\":" + inputs
                + ",\"pos\":" + points + "}";
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 1 || args.length > 2 || Run.HZ != HZ * 2)
            throw new IllegalArgumentException("Use a challenge directory and optional new output file");
        VerifyRivals check = new VerifyRivals();
        StringJoiner data = new StringJoiner(",\n", "window.RACES={\n", "\n};\n");
        Input old = Gdx.input;
        try {
            Gdx.input = check.keyboard();
            for (int set = 1; set <= 4; set++)
                for (int i = 1; i <= 6; i++)
                    data.add(check.verify(Path.of(args[0]), Math.min(set, 3), i, set == 4));
        } finally {
            Gdx.input = old;
        }
        if (args.length == 2) Files.writeString(Path.of(args[1]), data.toString(), StandardOpenOption.CREATE_NEW);
        System.out.printf(Locale.ROOT, "Verified 24 S clears, %d frames, %d ticks, %.3fs, %d downs, %d objectives.%n",
                check.frames, check.steps, check.steps / (double)Run.HZ, check.presses, check.splits);
    }
}
