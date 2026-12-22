package bell;

import bell.game.Run;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.CREATE_NEW;

/** A classmate's run stays in memory, separate from both players' personal records. */
public final class RaceExchange {
    private RaceExchange() {}

    public record Rival(Tape tape, RecordBook.Best best) {}

    private static final String EXTENSION = ".ctape";

    public static Rival read(Path path) throws IOException {
        if (path == null || path.getFileName() == null
                || !path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(EXTENSION)
                || !Files.isRegularFile(path, NOFOLLOW_LINKS))
            throw new IOException("Choose a single .ctape recording.");
        Tape tape;
        try (InputStream in = Files.newInputStream(path, NOFOLLOW_LINKS)) {
            tape = Tape.read(in);
        }
        return verify(tape);
    }

    /** The reader bounds both the byte count and the number of ticks.
     * Playing to the last tick validates all splits and the entire sampled route. */
    private static Rival verify(Tape tape) throws IOException {
        if (tape == null || tape.state() != Run.State.CLEARED)
            throw new IOException("Expected a complete race recording.");
        Tape.Player player = tape.player();
        player.seek(tape.duration());
        Session actual = player.session();
        if (!player.finished() || !player.valid() || actual.state() != Run.State.CLEARED)
            throw new IOException("The recording no longer matches this course.");
        return new Rival(tape, new RecordBook.Best(actual.time(), actual.trace));
    }

    public static String filename(Tape tape) {
        return Catalog.NAMES[tape.mode()].replace(' ', '-') + "-" + Catalog.number(tape.index() + 1)
                + "-" + Catalog.time(tape.duration()).replace(':', '-') + EXTENSION;
    }

    /** Export only a file that a second player can load. Each name is reserved
     * atomically, so even simultaneous exports cannot replace an existing file. */
    public static Path export(Tape tape, Path directory) throws IOException {
        if (directory == null || tape == null || tape.state() != Run.State.CLEARED)
            throw new IOException("Choose a finished race and an export directory.");
        byte[] bytes = tape.encoded();
        verify(Tape.read(new ByteArrayInputStream(bytes)));
        Path folder = Files.createDirectories(directory.toAbsolutePath());
        String name = filename(tape);
        String base = name.substring(0, name.length() - EXTENSION.length());
        for (int i = 1; i <= 1000; i++) {
            Path target = folder.resolve(i == 1 ? name : base + "-" + i + EXTENSION);
            OutputStream output;
            try {
                output = Files.newOutputStream(target, CREATE_NEW);
            } catch (FileAlreadyExistsException taken) {
                continue;
            }
            try (output) {
                output.write(bytes);
            } catch (IOException failed) {
                Files.deleteIfExists(target);
                throw failed;
            }
            return target;
        }
        throw new IOException("Too many copies of this race in the folder.");
    }
}
