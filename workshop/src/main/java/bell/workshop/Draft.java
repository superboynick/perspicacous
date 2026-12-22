package bell.workshop;

import bell.game.Maze;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * An editable Last Bell map. Each snapshot uses the same row-major text that
 * the game loads. The maximum snapshot occupies 41 rows of 42 characters.
 * A stroke can change many cells but only adds one snapshot to the history.
 */
public final class Draft {
    public static final int MIN_SIZE = 7, MAX_SIZE = 41, MAX_SEALS = 8, MAX_ENEMIES = 16;
    public static final int MAX_OBJECTS = 32, MAX_OBSTACLES = 128, HISTORY = 64;
    public static final String TILES = "#.@ESHWg+%^vc=";
    static final int MAX_BYTES = 4096;

    public enum Issue {
        NONE, BOUNDARY, UNKNOWN_TILE, MARKER, LAST_SEAL, SEAL_LIMIT, ENEMY_LIMIT, OBJECT_LIMIT
    }

    private static final class Grid {
        final String text;
        final int width, height, layout;
        final boolean generated;
        final int[] counts = new int[128];

        Grid(String text, int width, int height, int layout, boolean generated) {
            this.text = text;
            this.width = width;
            this.height = height;
            this.layout = layout;
            this.generated = generated;
            for (int i = 0; i < text.length(); i++) {
                char tile = text.charAt(i);
                if (tile != '\n') counts[tile]++;
            }
        }

        static Grid parse(String input, int layout, boolean generated) {
            if (input == null || input.length() > MAX_BYTES)
                throw new IllegalArgumentException("Expected a small text map");
            if (input.startsWith("\ufeff")) input = input.substring(1);
            String[] rows = input.stripTrailing().split("\\R", -1);
            int width = rows[0].length();
            if (width < MIN_SIZE || width > MAX_SIZE || rows.length < MIN_SIZE || rows.length > MAX_SIZE)
                throw new IllegalArgumentException("Map dimensions must be 7 to 41 cells");
            String text = String.join("\n", rows) + "\n";
            // Share tile spelling, boundary, rectangularity and objective rules
            // with the actual race, including the exact placement of @ and E.
            Maze map = new Maze(text);
            Grid grid = new Grid(text, map.width, map.depth, layout, generated);
            for (int i = 0; i < TILES.length(); i++) {
                char tile = TILES.charAt(i);
                if (grid.counts[tile] > limit(tile))
                    throw new IllegalArgumentException("Too many tiles of type " + tile);
            }
            if (grid.counts['W'] + grid.counts['H'] > MAX_ENEMIES)
                throw new IllegalArgumentException("At most 16 enemies");
            return grid;
        }
    }

    private final Deque<Grid> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private Grid grid, stroke;
    private int revision;
    private Issue issue = Issue.NONE;

    public Draft(String source) { grid = Grid.parse(source, 0, false); }
    public String source() { return grid.text; }
    public boolean generated() { return grid.generated; }
    public int width() { return grid.width; }
    public int height() { return grid.height; }
    public int revision() { return revision; }
    public Issue issue() { return issue; }
    public int count(char tile) { return tile < grid.counts.length ? grid.counts[tile] : 0; }

    public char at(int x, int z) {
        if (x < 0 || x >= width() || z < 0 || z >= height()) return '#';
        return grid.text.charAt(z * (width() + 1) + x);
    }

    /** Per-tile cap. Watchers and hunters additionally share MAX_ENEMIES. */
    public static int limit(char tile) {
        return switch (tile) {
            case '@', 'E' -> 1;
            case 'S' -> MAX_SEALS;
            case 'W', 'H' -> MAX_ENEMIES;
            case 'g', '%', '+', '^' -> MAX_OBJECTS;
            case 'v', 'c', '=' -> MAX_OBSTACLES;
            case '.', '#' -> MAX_SIZE * MAX_SIZE;
            default -> 0;
        };
    }

    public void begin() {
        if (stroke == null) stroke = grid;
        issue = Issue.NONE;
    }

    private boolean changed() { return stroke != null && !stroke.text.equals(grid.text); }
    public boolean canUndo() { return changed() || !undo.isEmpty(); }
    public boolean canRedo() { return !changed() && !redo.isEmpty(); }

    /** Only a whole-map replacement starts a new layout. A brush stroke keeps its layout. */
    public boolean switchesLayout(boolean forward) {
        Grid target = (forward ? redo : undo).peek();
        return !changed() && target != null && target.layout != grid.layout;
    }

    public void finish() {
        if (changed()) {
            if (undo.size() == HISTORY) undo.removeLast();
            undo.push(stroke);
            redo.clear();
        }
        stroke = null;
    }

    private boolean reject(Issue reason) { issue = reason; return false; }

    /**
     * Paint an interior cell. Selecting @ or E moves its existing marker.
     * Painting the same tile twice is a normal no-op with issue NONE.
     */
    public boolean paint(int x, int z, char tile) {
        issue = Issue.NONE;
        if (x <= 0 || x >= width() - 1 || z <= 0 || z >= height() - 1)
            return reject(Issue.BOUNDARY);
        if (TILES.indexOf(tile) < 0) return reject(Issue.UNKNOWN_TILE);
        char old = at(x, z);
        if (old == tile) return false;
        if (old == '@' || old == 'E') return reject(Issue.MARKER);
        if (old == 'S' && count('S') == 1) return reject(Issue.LAST_SEAL);
        if (tile == 'S' && count('S') == MAX_SEALS) return reject(Issue.SEAL_LIMIT);
        if ((tile == 'W' || tile == 'H') && old != 'W' && old != 'H'
                && count('W') + count('H') == MAX_ENEMIES) return reject(Issue.ENEMY_LIMIT);

        char[] cells = grid.text.toCharArray();
        if (tile == '@' || tile == 'E') cells[grid.text.indexOf(tile)] = '.';
        else if (count(tile) == limit(tile)) return reject(Issue.OBJECT_LIMIT);
        cells[z * (width() + 1) + x] = tile;
        boolean single = stroke == null;
        if (single) begin();
        grid = new Grid(new String(cells), width(), height(), grid.layout, false);
        revision++;
        if (single) finish();
        return true;
    }

    /** A moving marker previews one destination. Never erase cells along the drag. */
    public void dragMarker(int x, int z, char tile) {
        if (stroke == null || (tile != '@' && tile != 'E')) throw new IllegalStateException("Marker drag");
        Grid previous = grid;
        grid = stroke;
        // Returning to the origin or hovering over an invalid target cancels the preview.
        if (!paint(x, z, tile) && previous != grid) revision++;
    }

    public boolean replace(String source) { return replace(source, false); }

    /** Parsing happens before any change to the current map or its history. */
    public boolean replace(String source, boolean generated) {
        Grid next = Grid.parse(source, revision + 1, generated);
        finish();
        issue = Issue.NONE;
        if (grid.text.equals(next.text)) return false;
        begin();
        grid = next;
        revision++;
        finish();
        return true;
    }

    public boolean undo() { return restore(undo, redo); }
    public boolean redo() { return restore(redo, undo); }

    private boolean restore(Deque<Grid> from, Deque<Grid> to) {
        finish();
        issue = Issue.NONE;
        if (from.isEmpty()) return false;
        to.push(grid);
        grid = from.pop();
        revision++;
        return true;
    }
}
