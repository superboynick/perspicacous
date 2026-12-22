package bell.workshop;

import bell.game.Maze;
import bell.game.Stage;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static bell.workshop.Draft.Issue.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardOpenOption.WRITE;

/** Headless edit, import and save checks. All files live in a private temporary folder. */
public final class DraftChecks {
    private static final String SAMPLE = """
            #######
            #@....#
            #..S..#
            #.....#
            #.....#
            #....E#
            #######
            """;
    private static final String OTHER = SAMPLE.replace("#@....#", "#@.g..#");

    @FunctionalInterface private interface Task { void run() throws IOException; }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void fails(Class<? extends Exception> expected, Task task) {
        try { task.run(); }
        catch (Exception e) {
            if (expected.isInstance(e)) return;
            throw new AssertionError(e);
        }
        throw new AssertionError("Expected " + expected.getSimpleName());
    }

    private static void verify(Draft draft) {
        String source = draft.source();
        Maze maze = new Maze(source);
        check(source.length() == draft.height() * (draft.width() + 1) && source.endsWith("\n"));
        check(maze.width == draft.width() && maze.depth == draft.height());
        int[] counts = new int[128];
        for (int z = 0; z < maze.depth; z++)
            for (int x = 0; x < maze.width; x++) {
                char tile = maze.at(x, z);
                check(draft.at(x, z) == tile);
                counts[tile]++;
            }
        for (char tile : Draft.TILES.toCharArray()) check(draft.count(tile) == counts[tile]);
    }

    private static void editing() {
        Draft d = new Draft("\ufeff" + SAMPLE.replace("\n", "\r\n"));
        check(d.source().equals(SAMPLE) && d.revision() == 0 && !d.canUndo() && !d.canRedo());
        check(!d.paint(0, 0, '.') && d.issue() == BOUNDARY && d.at(-1, 1) == '#');
        check(!d.paint(1, 1, '.') && d.issue() == MARKER);
        check(!d.paint(5, 5, '@') && d.issue() == MARKER);
        check(!d.paint(3, 2, 'E') && d.issue() == LAST_SEAL);
        check(!d.paint(3, 2, '?') && d.issue() == UNKNOWN_TILE);
        check(!d.paint(3, 2, 'S') && d.issue() == NONE && d.revision() == 0);
        d.begin();
        check(d.paint(2, 1, '@') && d.at(1, 1) == '.');
        check(d.paint(4, 5, 'E') && d.at(5, 5) == '.');
        check(d.paint(3, 4, 'S') && d.paint(3, 2, '#'));
        check(d.revision() == 4 && d.canUndo());
        String moved = d.source();
        verify(d);
        d.finish();
        check(d.undo() && d.source().equals(SAMPLE) && !d.canUndo() && d.canRedo());
        d.begin();
        check(d.paint(2, 2, '+') && d.paint(2, 2, '.'));
        d.finish();
        check(d.canRedo() && d.redo() && d.source().equals(moved));
        check(d.undo() && d.replace(OTHER) && !d.canRedo() && !d.replace(OTHER.stripTrailing()));
        check(d.undo() && d.source().equals(SAMPLE) && d.redo());
        for (String bad : new String[]{null, "", "\u0085", "\u0085\u0085", "###\n#@#\n###", SAMPLE.substring(1),
                SAMPLE.replace('@', '.'), SAMPLE.replace('S', '.'), SAMPLE.replace('S', '?'),
                SAMPLE.replace('E', '@'), SAMPLE.replace('#', '.'), "#".repeat(5000)}) {
            fails(IllegalArgumentException.class, () -> d.replace(bad));
            check(d.source().equals(OTHER) && d.canUndo() && !d.canRedo());
        }
        for (int i = 0; i < Draft.HISTORY + 4; i++) check(d.paint(2, 2, i % 2 == 0 ? 'g' : '.'));
        for (int i = 0; i < Draft.HISTORY; i++) check(d.undo());
        check(!d.undo());
        for (int i = 0; i < Draft.HISTORY; i++) check(d.redo());
        check(!d.redo() && d.source().equals(OTHER));
    }

    private static String largeMap() {
        String border = "#".repeat(41) + "\n";
        return border + "#@SE" + ".".repeat(36) + "#\n" + ("#" + ".".repeat(39) + "#\n").repeat(38) + border;
    }

    private static void replacements() {
        Draft d = new Draft(SAMPLE);
        check(d.replace(OTHER, true) && d.generated() && d.switchesLayout(false));
        check(d.paint(2, 1, '^') && !d.generated() && !d.switchesLayout(false));
        check(d.undo() && d.generated() && d.switchesLayout(false) && !d.switchesLayout(true));
        check(d.undo() && !d.generated() && d.switchesLayout(true));
        check(d.redo() && d.generated() && d.redo() && !d.generated());
        check(d.undo() && d.replace(SAMPLE) && d.switchesLayout(false) && !d.canRedo());
        d.begin();
        d.dragMarker(3, 3, '@');
        check(d.at(3, 3) == '@' && !d.switchesLayout(false));
        d.dragMarker(5, 5, '@');
        check(d.issue() == MARKER && d.source().equals(SAMPLE));
        d.dragMarker(3, 2, '@');
        check(d.issue() == LAST_SEAL && d.source().equals(SAMPLE));
        d.dragMarker(0, 2, '@');
        check(d.issue() == BOUNDARY && d.source().equals(SAMPLE));
        d.finish();
        check(d.switchesLayout(false) && d.undo() && d.generated());
    }

    private static void limits() {
        for (char tile : "SHWg^%+cv=".toCharArray()) {
            Draft d = new Draft(largeMap());
            int cap = Draft.limit(tile);
            for (int i = d.count(tile); i < cap; i++) check(d.paint(1 + i % 39, 2 + i / 39, tile));
            check(!d.paint(39, 39, tile));
            check(d.issue() == (tile == 'S' ? SEAL_LIMIT : tile == 'H' || tile == 'W' ? ENEMY_LIMIT : OBJECT_LIMIT));
            if (tile == 'H') {
                check(d.paint(1, 2, 'W') && d.count('W') == 1);
                check(!d.paint(39, 39, 'W') && d.issue() == ENEMY_LIMIT);
            }
            verify(d);
            String oversized = d.source().replaceFirst("\\.", Character.toString(tile));
            fails(IllegalArgumentException.class, () -> new Draft(oversized));
        }
        fails(IllegalArgumentException.class, () -> new Draft(largeMap().replace("\n", "#\n")));
    }

    private static void originalMaps() throws IOException {
        Random random = new Random(238409);
        for (Stage stage : Stage.values()) {
            String source;
            try (var in = Stage.class.getResourceAsStream("/maps/" + stage.id + ".txt")) {
                if (in == null) throw new IOException("Missing original map " + stage.id);
                source = new String(in.readAllBytes(), UTF_8);
            }
            Draft d = new Draft(SAMPLE);
            check(d.replace(source) && d.undo() && d.source().equals(SAMPLE) && d.redo());
            verify(d);
            for (int stroke = 0; stroke < 120; stroke++) {
                String before = d.source();
                d.begin();
                for (int i = 0; i < 24; i++)
                    d.paint(random.nextInt(d.width()), random.nextInt(d.height()),
                            Draft.TILES.charAt(random.nextInt(Draft.TILES.length())));
                d.finish();
                String after = d.source();
                verify(d);
                if (!before.equals(after)) {
                    check(d.undo() && d.source().equals(before));
                    check(d.redo() && d.source().equals(after));
                }
            }
        }
    }

    private static void files(Path root) throws IOException {
        DraftStore store = new DraftStore(root);
        check(store.folder().equals(root) && store.load(0) == null && !Files.exists(root));
        fails(IllegalArgumentException.class, () -> store.load(-1));
        fails(IllegalArgumentException.class, () -> store.save(6, null, SAMPLE));
        for (int i = 0; i < 6; i++) {
            store.save(i, null, SAMPLE.replace("\n", "\r\n"));
            check(store.load(i).equals(SAMPLE));
        }
        Path slot = root.resolve("slot-1.txt");
        check(Files.readString(slot).equals(SAMPLE));
        store.save(0, null, SAMPLE);
        check(store.load(0).equals(SAMPLE));
        fails(IOException.class, () -> store.save(0, SAMPLE, "broken"));
        fails(DraftStore.ConflictException.class, () -> store.save(0, null, OTHER));
        check(store.load(0).equals(SAMPLE));
        store.save(0, SAMPLE, OTHER);
        store.save(0, SAMPLE, OTHER);
        fails(DraftStore.ConflictException.class, () -> store.save(0, SAMPLE, SAMPLE));
        check(store.load(0).equals(OTHER));
        try (var channel = FileChannel.open(root.resolve("slot-1.lock"), WRITE);
             var lock = channel.lock()) {
            check(lock.isValid());
            fails(DraftStore.ConflictException.class, () -> store.save(0, OTHER, SAMPLE));
        }
        check(store.load(0).equals(OTHER));
        Files.writeString(slot, "damaged");
        fails(IOException.class, () -> store.load(0));
        fails(DraftStore.ConflictException.class, () -> store.save(0, OTHER, SAMPLE));
        check(Files.readString(slot).equals("damaged"));
        Files.delete(slot);
        fails(DraftStore.ConflictException.class, () -> store.save(0, OTHER, SAMPLE));
        check(store.load(0) == null);
        Path exported = store.export(0, OTHER);
        Path second = store.export(0, SAMPLE);
        check(!exported.equals(second) && exported.getParent().equals(root.resolve("exports")));
        check(DraftStore.read(exported).equals(OTHER) && DraftStore.read(second).equals(SAMPLE));
        check(store.backup(0, OTHER).equals(exported));
        Path own = store.backup(1, OTHER);
        check(!own.equals(exported) && new DraftStore(root).backup(1, OTHER).equals(own));
        Files.writeString(own, SAMPLE);
        Path fresh = store.backup(1, OTHER);
        check(!fresh.equals(own) && DraftStore.read(own).equals(SAMPLE) && DraftStore.read(fresh).equals(OTHER));
        check(DraftStore.read(Files.writeString(root.resolve("input.MaZe"), "\ufeff" + OTHER)).equals(OTHER));
        fails(IOException.class, () -> DraftStore.read(Files.writeString(root.resolve("bad.png"), SAMPLE)));
        fails(IOException.class, () -> DraftStore.read(Files.createDirectory(root.resolve("folder.txt"))));
        fails(IOException.class, () -> DraftStore.read(Files.writeString(root.resolve("big.txt"), SAMPLE + "\n".repeat(4096))));
        try (var files = Files.list(root)) {
            check(files.noneMatch(p -> p.toString().endsWith(".tmp")));
        }
    }

    private static void competingWindows(Path root) throws Exception {
        var workers = Executors.newFixedThreadPool(2);
        try {
            for (int i = 0; i < 12; i++) {
                var start = new CountDownLatch(1);
                var dir = root.resolve("race-" + i);
                var first = workers.submit(() -> saveOnce(dir, start, SAMPLE));
                var second = workers.submit(() -> saveOnce(dir, start, OTHER));
                start.countDown();
                boolean firstWon = first.get();
                check(firstWon != second.get());
                check(new DraftStore(dir).load(0).equals(firstWon ? SAMPLE : OTHER));
            }
        } finally { workers.shutdownNow(); }
    }

    private static boolean saveOnce(Path dir, CountDownLatch start, String source) throws Exception {
        start.await();
        try { new DraftStore(dir).save(0, null, source); return true; }
        catch (DraftStore.ConflictException expected) { return false; }
    }

    public static void main(String[] args) throws Exception {
        editing();
        replacements();
        limits();
        originalMaps();
        Path dir = Files.createTempDirectory("cutline-drafts-").toAbsolutePath().normalize();
        try {
            files(dir.resolve("maze \u8bfe\u5802"));
            competingWindows(dir);
        } finally {
            try (var all = Files.walk(dir)) {
                for (Path path : all.sorted(Comparator.reverseOrder()).toList())
                    if (path.startsWith(dir)) Files.deleteIfExists(path);
            }
        }
        System.out.println("Workshop drafts passed six original maps, 720 strokes and twelve pairs of competing saves.");
    }
}
