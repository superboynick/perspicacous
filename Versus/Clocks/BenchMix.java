package bell;

import bell.game.Cue;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;

import java.io.IOException;
import java.io.PrintWriter;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Capture VERSUS event parameters without a display, mixer or audio device.
 * The offline mixer receives the game resources from this exact classpath. */
public final class BenchMix implements TwinAudio.Clips {
    private final Set<String> loaded = new HashSet<>();
    private final PrintWriter rows;
    private String scenario, song, win;
    private int count, frame, side, finishes;

    private BenchMix(PrintWriter rows) { this.rows = rows; }

    public Music music(String id) {
        throw new AssertionError("The streaming loop is added offline");
    }

    public Sound sound(String id) {
        if (getClass().getResource("/audio/" + id + ".wav") == null) return null;
        if (!loaded.add(id)) throw new AssertionError("Repeated sample " + id);
        return (Sound) Proxy.newProxyInstance(Sound.class.getClassLoader(), new Class<?>[]{Sound.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "hashCode" -> id.hashCode();
                    case "equals" -> proxy == args[0];
                    case "stop", "dispose" -> null;
                    case "play" -> {
                        float gain = (float) args[0], pitch = (float) args[1], pan = (float) args[2];
                        if (side == 0 && pan >= 0 || side == 1 && pan <= 0 || side < 0 && pan != 0)
                            throw new AssertionError("Incorrect channel for " + id);
                        if (!(gain > 0 && gain <= 1 && pitch > .9 && pitch < 1.1 && Math.abs(pan) <= 1))
                            throw new AssertionError("Invalid playback parameters for " + id);
                        if (id.equals(win)) finishes++;
                        rows.printf(Locale.ROOT,"%s\t%s\t%d\t%d\t%s\t%.9f\t%.9f\t%.9f%n",
                                scenario, song, frame, side, id, gain, pitch, pan);
                        yield (long) ++count;
                    }
                    default -> throw new AssertionError(method);
                });
    }

    private void race(TwinAudio audio, TwinSet.Line a, TwinSet.Line b, String speed) {
        int mode = a.tape().mode(), level = a.tape().index();
        song = Soundtrack.stageMusic(mode, level);
        win = Soundtrack.name(mode, Cue.Kind.WIN);
        scenario = (mode + 1) + "-" + (level + 1) + "-" + a.tag() + "-" + b.tag() + "-" + speed;
        TwinRace race = new TwinRace(mode, level, a.tape(), b.tape());
        int steps = switch (speed) {
            case "double" -> 4;
            case "burst" -> 30;
            default -> 2;
        };
        frame = 0;
        side = -1;
        finishes = 0;
        audio.ui("ready");
        while (!race.done()) {
            if (speed.equals("stall")) race.skip(race.duration());
            else for (int k = 0; k < steps; k++) race.step(null, null);
            for (side = 0; side < 2; side++) {
                Session game = race.game(side);
                for (Cue cue : game.events) audio.emit(cue, game, side);
                game.events.clear();
            }
            audio.volume(steps / 120f, false, true);
            frame += speed.equals("burst") ? 15 : 1;
        }
        if (finishes != 2) throw new AssertionError("Lost finish chord " + scenario);
    }

    private void copy(Path folder, String name) throws IOException {
        try (var stream = getClass().getResourceAsStream("/audio/" + name)) {
            if (stream == null) throw new IOException("Missing audio resource " + name);
            Files.copy(stream, folder.resolve(name));
        }
    }

    private void measure(Path out) throws IOException {
        TwinSet set = new TwinSet();
        Options options = new Options();
        options.effects = options.music = 100;
        TwinAudio audio = new TwinAudio(options, this);
        int normal = 0, relay = 0;
        Set<String> music = new HashSet<>();
        for (int m = 0; m < Catalog.MODES; m++) {
            for (int level = 0; level < Catalog.COUNTS[m]; level++) {
                set.select(m, level);
                var lines = set.lines();
                for (var a : lines) for (var b : lines) {
                    race(audio, a, b, "normal");
                    normal++;
                    music.add(song);
                    if (a.tag().equals("ROOKIE") && b.tag().equals("PUSH")
                            || a.tag().equals("PUSH") && b.tag().equals("ROOKIE")) {
                        relay++;
                        race(audio, a, b, "double");
                        race(audio, a, b, "burst");
                        race(audio, a, b, "stall");
                    }
                }
                rows.flush();
            }
        }
        audio.dispose();
        if (normal != 465 || relay != 36 || loaded.size() != 72 || music.size() != 7 || rows.checkError())
            throw new AssertionError("Unexpected roster, incomplete audio bank or write error");
        Path bank = Files.createDirectory(out.resolve("audio"));
        for (String id : loaded) copy(bank, id + ".wav");
        for (String id : music) copy(bank, id + ".ogg");
        System.out.printf("normal=%d relayBothWays=%d stress=%d voices=%d samples=%d music=%d%n",
                normal, relay, 3 * relay, count, loaded.size(), music.size());
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("Expected a new output directory");
        Path out = Files.createDirectory(Path.of(args[0]));
        try (var rows = new PrintWriter(Files.newBufferedWriter(out.resolve("mix.tsv")))) {
            new BenchMix(rows).measure(out);
        }
    }
}
