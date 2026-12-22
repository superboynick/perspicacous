package bell.workshop;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Locale;
import java.util.Objects;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;
import static java.nio.file.StandardOpenOption.*;

/** Six independent workshop slots. Imports are read-only and exports always get a new name. */
public final class DraftStore {
    public static final int SLOTS = 6;
    private final Path root;

    public static final class ConflictException extends IOException {
        private static final long serialVersionUID = 1L;
        private ConflictException(String message) { super(message); }
        private ConflictException(String message, Exception cause) { super(message, cause); }
    }

    public DraftStore(Path root) { this.root = root.toAbsolutePath().normalize(); }
    public Path folder() { return root; }

    private static String name(int slot) {
        if (slot < 0 || slot >= SLOTS) throw new IllegalArgumentException("Unknown workshop slot");
        return "slot-" + (slot + 1);
    }

    private static void directory(Path path) throws IOException {
        if (!Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS).isDirectory())
            throw new IOException("Expected a workshop folder");
    }

    private static String validate(String source) throws IOException {
        try {
            return new Draft(source).source();
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid workshop map. " + e.getMessage(), e);
        }
    }

    /** Both the advertised size and the actual read are bounded. */
    public static String read(Path file) throws IOException {
        String filename = file.getFileName() == null ? "" : file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!filename.endsWith(".txt") && !filename.endsWith(".maze"))
            throw new IOException("Choose a .txt or .maze map");
        BasicFileAttributes attrs = Files.readAttributes(file, BasicFileAttributes.class, NOFOLLOW_LINKS);
        if (!attrs.isRegularFile()) throw new IOException("Choose a regular map file");
        if (attrs.size() > Draft.MAX_BYTES) throw new IOException("Map exceeds 4 KiB");
        byte[] bytes;
        try (InputStream in = Files.newInputStream(file, READ, NOFOLLOW_LINKS)) {
            bytes = in.readNBytes(Draft.MAX_BYTES + 1);
        }
        if (bytes.length > Draft.MAX_BYTES) throw new IOException("Map exceeds 4 KiB");
        return validate(new String(bytes, UTF_8));
    }

    /** Missing slots are empty. Corrupt or unreadable slots must not be mistaken for empty ones. */
    public String load(int slot) throws IOException {
        Path path = root.resolve(name(slot) + ".txt");
        try {
            directory(root);
            return read(path);
        } catch (NoSuchFileException absent) {
            return null;
        }
    }

    /**
     * Expected is the canonical source returned by load, or null for an empty slot.
     * All windows use a stable sibling lock so replacing the map cannot drop the lock.
     * On a filesystem without atomic rename the caller can export a separate copy.
     */
    public void save(int slot, String expected, String source) throws IOException {
        String base = name(slot);
        String text = validate(source);
        Files.createDirectories(root);
        directory(root);
        Path temp = Files.createTempFile(root, base + "-", ".tmp");
        boolean installed = false;
        try {
            write(temp, text);
            try (FileChannel channel = FileChannel.open(root.resolve(base + ".lock"), CREATE, WRITE, NOFOLLOW_LINKS);
                 FileLock lock = channel.tryLock()) {
                if (lock == null) throw new ConflictException("Another window is saving this slot");
                installed = install(slot, expected, text, temp, root.resolve(base + ".txt"));
            } catch (OverlappingFileLockException busy) {
                throw new ConflictException("Another window is saving this slot", busy);
            }
        } finally {
            if (!installed) Files.deleteIfExists(temp);
        }
    }

    // A reader can briefly prevent a rename on Windows. Keep the slot lock
    // and recheck the expected text before every attempt, even after a delay.
    private boolean install(int slot, String expected, String text, Path temp, Path destination) throws IOException {
        for (int attempt = 0; ; attempt++) {
            String current;
            try { current = load(slot); }
            catch (IOException e) { throw new ConflictException("Cannot verify the saved map", e); }
            // Another window already installed this exact layout. Keep its file
            // and let the caller clean up the unused temporary copy.
            if (text.equals(current)) return false;
            if (!Objects.equals(expected, current))
                throw new ConflictException("Map changed on disk. Export a copy or reload the slot.");
            try {
                Files.move(temp, destination, ATOMIC_MOVE, REPLACE_EXISTING);
                return true;
            } catch (AccessDeniedException busy) {
                if (attempt == 4) throw busy;
                try { Thread.sleep(2L << attempt); }
                catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Save interrupted", stop);
                }
            }
        }
    }

    /** The filesystem reserves a unique file name even if two windows export at once. */
    public Path export(int slot, String source) throws IOException {
        return copy(slot,source,"CUTLINE-");
    }

    public Path backup(int slot, String source) throws IOException {
        return copy(slot,source,"Backup-");
    }

    // A student may have exported this exact map in a previous session or
    // moved an earlier backup elsewhere. Trust only the contents still on disk.
    private static Path matchingCopy(Path exports, String base, String text) {
        try (var files = Files.newDirectoryStream(exports, "*-" + base + "-*.txt")) {
            for (Path path : files) {
                String name = path.getFileName().toString();
                if (!name.startsWith("Backup-" + base + "-") && !name.startsWith("CUTLINE-" + base + "-")) continue;
                try {
                    if (text.equals(read(path))) return path;
                } catch (IOException | SecurityException ignored) { /* Try the next copy. */ }
            }
        } catch (IOException | DirectoryIteratorException | SecurityException unavailable) {
            // The folder may still permit a new backup.
        }
        return null;
    }

    private Path copy(int slot, String source, String prefix) throws IOException {
        String base = name(slot);
        String text = validate(source);
        Files.createDirectories(root);
        directory(root);
        Path exports = Files.createDirectories(root.resolve("exports"));
        directory(exports);
        if (prefix.equals("Backup-")) {
            Path previous = matchingCopy(exports, base, text);
            if (previous != null) return previous;
        }
        Path file = Files.createTempFile(exports, prefix + base + "-", ".txt");
        try {
            write(file, text);
            return file;
        } catch (IOException failed) {
            Files.deleteIfExists(file);
            throw failed;
        }
    }

    private static void write(Path newFile, String text) throws IOException {
        try (FileChannel out = FileChannel.open(newFile, WRITE, NOFOLLOW_LINKS)) {
            ByteBuffer bytes = UTF_8.encode(text);
            while (bytes.hasRemaining()) out.write(bytes);
            out.force(true);
        }
    }
}
