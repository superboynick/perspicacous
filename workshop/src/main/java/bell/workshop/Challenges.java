package bell.workshop;

import bell.game.Commands;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Three hand-built courses and their keyboard shortcuts. */
public final class Challenges {
    private Challenges() {}

    private static final String[] MAPS = {read("01-Keyhole"), read("02-Fork"), read("03-Skyline")};

    private static String read(String name) {
        String path = "/challenges/" + name + ".maze";
        try (InputStream in = Challenges.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing " + path);
            return new Draft(new String(in.readAllBytes(), StandardCharsets.US_ASCII)).source();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String source(int id) {
        if (id < 0 || id >= MAPS.length) throw new IllegalArgumentException("Unknown challenge");
        return MAPS[id];
    }

    public static int find(String source) {
        if (source == null || source.length() > Draft.MAX_BYTES) return -1;
        if (source.indexOf('\r') >= 0 || !source.endsWith("\n"))
            source = source.replace("\r\n", "\n").stripTrailing() + "\n";
        for (int id = 0; id < MAPS.length; id++) if (MAPS[id].equals(source)) return id;
        return -1;
    }

    // Each entry holds exactly the listed keys for this many frames at 60 Hz.
    private record Hold(int frames, String keys) {}

    private static final Hold[][] MOVES = {
        // Shoot through the door and the seal in a single dash.
        {new Hold(13, "Shift F")},

        // Hook right, turn around, hook left. Strafe north through three gates.
        {new Hold(24, "W F G"), new Hold(40, "W F Q Shift"), new Hold(36, "W F G"),
         new Hold(5, "D E Shift"), new Hold(17, "D"), new Hold(5, "D Shift"),
         new Hold(17, "D"), new Hold(5, "D Shift"), new Hold(17, "D"),
         new Hold(5, "D Shift"), new Hold(10, "D")},

        // Two high rings, then two seals. Transform and dash through the guards.
        {new Hold(5, "W G"), new Hold(35, "W"), new Hold(5, "W G"), new Hold(65, "W"),
         new Hold(6, "W G"), new Hold(10, "W"), new Hold(6, "W G"), new Hold(28, "W"),
         new Hold(5, "W E Shift"), new Hold(18, "W"), new Hold(5, "W Shift"),
         new Hold(18, "W"), new Hold(5, "W Shift"), new Hold(16, "W")}
    };

    private static void press(Commands input, String keys, String previous) {
        input.forward = keys.contains("W") ? 1 : 0;
        input.strafe = keys.contains("D") ? 1 : 0;
        input.fire = keys.contains("F");
        input.heldRight = keys.contains("G");
        input.heldShift = keys.contains("Shift");
        input.grapple = input.heldRight && !previous.contains("G");
        input.dash = input.heldShift && !previous.contains("Shift");
        input.turn = keys.contains("Q") && !previous.contains("Q");
        input.transform = keys.contains("E") && !previous.contains("E");
    }

    public static MapReplay expert(int slot, int id) {
        if (slot < 0 || slot >= Stage.values().length || id < 0 || id >= MAPS.length) return null;
        Run run = new Run(Stage.values()[slot], new Maze(MAPS[id]));
        MapReplay.Recorder recorder = new MapReplay.Recorder(slot, MAPS[id]);
        Commands input = new Commands();
        // Holding the right arrow before the first move does not start the clock.
        if (id == 1) for (int frame = 0; frame < 34; frame++) run.player.look((1f / 60) * 2.75f, 0);
        String previous = "";
        for (Hold part : MOVES[id]) {
            for (int frame = 0; frame < part.frames() && !run.ended(); frame++) {
                press(input, part.keys(), previous);
                previous = part.keys();
                // Run consumes one-shot actions on the first of the two physics steps.
                for (int tick = 0; tick < 2 && !run.ended(); tick++) {
                    recorder.capture(run, input);
                    run.step(input);
                    run.events.clear();
                }
            }
        }
        return run.state == Run.State.CLEARED ? recorder.finish(run) : null;
    }
}
