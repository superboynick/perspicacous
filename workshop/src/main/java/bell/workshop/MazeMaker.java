package bell.workshop;

import java.util.Arrays;
import java.util.Random;

/** Carve six families of connected courses out of solid blocks.
 * The seed controls room dimensions, links and the direction of travel. */
public final class MazeMaker {
    private final Random random;
    private final int sizeX, sizeZ;
    private final char[][] cells;

    public static String create(int slot, long seed) {
        int[] widths = {19, 23, 27, 29, 29, 33};
        int[] depths = {15, 21, 23, 27, 31, 33};
        if (slot < 0 || slot >= widths.length) throw new IllegalArgumentException("Invalid workshop slot");
        MazeMaker map = new MazeMaker(widths[slot], depths[slot], seed);
        switch (slot) {
            case 0 -> map.gardens();
            case 1 -> map.pines();
            case 2 -> map.market();
            case 3 -> map.furnace();
            case 4 -> map.terraces();
            case 5 -> map.eclipse();
        }
        return map.source(map.random.nextBoolean());
    }

    private MazeMaker(int width, int depth, long seed) {
        sizeX = width;
        sizeZ = depth;
        random = new Random(seed);
        cells = new char[depth][width];
        for (char[] row : cells) Arrays.fill(row, '#');
    }

    private int pick(int low, int high) {
        return low + random.nextInt(high - low + 1);
    }

    private void fill(int left, int top, int right, int bottom, char tile) {
        for (int row = top; row <= bottom; row++)
            Arrays.fill(cells[row], left, right + 1, tile);
    }

    private void open(int left, int top, int right, int bottom) {
        fill(left, top, right, bottom, '.');
    }

    private void put(int x, int z, char tile) {
        cells[z][x] = tile;
    }

    // Two gardens. Going around the divider adds twice the distance to the north bridge.
    private void gardens() {
        int a = pick(4, 6), b = pick(12, 14), bridge = pick(3, 5);
        open(a - 1, 1, a + 1, 13);
        open(b - 1, 1, b + 1, 13);
        open(1, 2, 17, bridge);
        open(1, bridge, 2, 12);
        open(16, bridge, 17, 12);
        open(1, 7, 8, 9);
        open(10, 7, 17, 9);
        open(1, 11, a, 12);
        open(b, 11, 17, 12);
        put(a, 12, '@');
        put(a, 8, 'S');
        put(b, 8, 'S');
        put(9, 8, '%');
        put(b, 2, 'E');
        put(a, bridge, 'g');
        put(pick(8, 10), bridge, '+');
        put(1, pick(7, 9), '+');
        put(17, pick(7, 9), 'g');
    }

    // Staggered groves. Two side passages go around a central wooden barrier.
    private void pines() {
        int a = pick(4, 6), b = pick(16, 18), c = pick(4, 7);
        int gate = pick(9, 13), gap = pick(14, 17);
        open(1, 2, 21, 4);
        open(c - 1, 1, c + 1, 2);
        open(1, 6, 21, 10);
        open(1, 12, 21, 15);
        open(c, 5, c + 1, 5);
        open(gap, 5, gap + 1, 5);
        open(1, 11, 2, 11);
        open(20, 11, 21, 11);
        open(a - 1, 15, a + 1, 19);
        open(a, 17, b + 1, 18);
        open(b, 15, b + 1, 18);
        fill(pick(3, 5), 7, 8, 7, '#');
        fill(11, 8, pick(12, 14), 8, '#');
        fill(pick(6, 8), 13, 8, 13, '#');
        fill(14, 13, pick(16, 18), 13, '#');
        put(a, 18, '@');
        put(a, 14, 'S');
        put(b, 9, 'S');
        put(c, 3, 'S');
        put(2, 3, 'E');
        put(b, 3, 'g');
        put(gate, 11, '%');
        put(10, 5, 'c');
        put(b, 11, 'v');
        put(2, 10, 'g');
        put(20, 13, 'g');
        put(pick(9, 13), 17, '+');
        put(c, 6, '+');
        put(19, 6, 'W');
    }

    // A district of stalls with cross streets and two narrow service alleys.
    private void market() {
        int left = pick(3, 4), right = pick(22, 23), middle = pick(9, 11);
        open(2, 2, 24, 4);
        open(1, middle - 1, 25, middle + 1);
        open(1, 15, 25, 17);
        for (int x : new int[]{left, 13, right}) {
            open(x - 1, 1, x + 1, 19);
            open(x - 2, 3, x + 2, 5);
            open(x - 2, 14, x + 2, 18);
        }
        open(11, 18, 15, 21);
        for (int x : new int[]{pick(7, 9), pick(17, 19)}) {
            open(x, 4, x, 15);
            put(x, 8, random.nextBoolean() ? 'c' : 'v');
            put(x, 6, '+');
            fill(x, 15, x, 17, '#');
            put(x, 16, '%');
            open(x - 1, 18, x + 1, 19);
            open(x + 1, 17, x + 1, 18);
        }
        put(13, 20, '@');
        put(13, 16, 'S');
        put(left, 16, 'S');
        put(left, 3, 'S');
        put(right, 3, 'S');
        put(13, middle, 'E');
        put(13, 3, 'g');
        put(right, middle, 'g');
        put(23, 16, '+');
        put(pick(15, 18), middle, 'W');
        put(left, 6, 'H');
    }

    private void ring(int left, int top, int right, int bottom, int thickness) {
        open(left, top, right, bottom);
        fill(left + thickness, top + thickness, right - thickness, bottom - thickness, '#');
    }

    // Concentric race belts with bridges to a raised furnace at the centre.
    private void furnace() {
        ring(1, 1, 27, 25, 3);
        ring(6, 6, 22, 20, 3);
        open(12, 11, 16, 15);
        int north = pick(8, 18), west = pick(7, 11), east = pick(14, 18);
        open(north, 3, north + 1, 6);
        open(3, west, 6, west + 1);
        open(22, east, 25, east + 1);
        open(13, 20, 15, 23);
        open(12, 8, 13, 11);
        open(16, 13, 20, 14);
        open(8, 13, 11, 13);
        put(10, 13, '%');
        open(14, 15, 14, 18);
        put(14, 17, 'c');
        open(7, 20, 7, 23);
        put(7, 21, '%');
        open(22, 7, 25, 7);
        put(23, 7, '%');
        open(21, 20, 21, 23);
        put(21, 22, 'v');
        put(14, 24, '@');
        put(14, 20, 'S');
        put(2, pick(15, 20), 'S');
        put(pick(4, 9), 2, 'S');
        put(26, pick(4, 8), 'S');
        put(21, pick(14, 17), 'S');
        put(14, 13, 'E');
        put(7, 7, 'g');
        put(21, 7, 'g');
        put(26, 19, 'g');
        put(26, 24, '+');
        put(7, 17, '+');
        put(13, 2, '+');
        put(7, 12, 'W');
        put(24, east, 'W');
        put(14, 7, 'H');

        // Some bridge positions make walking around the north side equally
        // short. Cut an extra door into the west belt on those layouts.
        String plan = source(false);
        if (RoutePlan.solve(plan, true).steps() == RoutePlan.solve(plan, false).steps()) {
            put(4, 19, '%');
            put(5, 19, '.');
        }
    }

    // Wide switchbacks. Alternate between the ramps, jump pads and high bridges.
    private void terraces() {
        int west = pick(3, 5), east = pick(23, 25);
        open(12, 25, 16, 29);
        for (int i = 0; i < 4; i++) {
            int z = 24 - i * 7;
            open(2, z - 1, 26, z + 1);
            open(west - 2, z - 2, west + 2, z + 2);
            open(east - 2, z - 2, east + 2, z + 2);
        }
        for (int i = 0; i < 3; i++) {
            int z = 24 - i * 7;
            int pad = pick(9, 19);
            if (i == 0 && pad == 14) pad++;
            int road = i == 1 ? pick(21, 24) : pick(4, 7);
            int shortcut = i == 1 ? west : east;
            open(road - 1, z - 6, road + 1, z - 1);
            open(shortcut, z - 6, shortcut, z - 1);
            put(shortcut, z - 4, '%');
            fill(pad, z - 5, pad, z - 2, '=');
            put(pad, z - 6, '^');
            put(pad, z - 1, '^');
            put(road, z - 4, '+');
        }
        put(14, 28, '@');
        put(14, 24, 'S');
        put(east, 24, 'S');
        put(east, 17, 'S');
        put(west, 17, 'S');
        put(west, 10, 'S');
        put(east, 3, 'S');
        put(14, 3, 'E');
        put(14, 17, 'g');
        put(14, 10, 'g');
        put(west, 3, 'g');
        put(east, 10, 'W');
        put(20, 16, 'W');
        put(west, 23, 'H');
        put(11, 2, 'H');
    }

    // Four hooked streets radiate from the bell tower. Rotate a local grid
    // to give each arm its own staggered bridges and door positions.
    private void arm(int rotation, int x0, int z0, int x1, int z1, char tile) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int dx = x, dz = z;
                for (int turn = 0; turn < rotation; turn++) {
                    int old = dx;
                    dx = -dz;
                    dz = old;
                }
                put(16 + dx, 16 + dz, tile);
            }
        }
    }

    private void eclipse() {
        for (int i = 0; i < 4; i++) {
            arm(i, -1, -14, 1, -1, '.');
            int bend = pick(5, 8), fork = pick(3, 5);
            arm(i, 2, -13, 13, -11, '.');
            arm(i, 11, -11, 13, -2, '.');
            arm(i, 2, -bend - 1, 7, -bend + 1, '.');
            arm(i, 6, -bend, 8, -2, '.');
            arm(i, 8, -bend, 10, -bend, '.');
            arm(i, 9, -bend, 9, -bend, '%');
            arm(i, fork, -10, fork, -bend - 2, '.');
            arm(i, fork, -10, fork, -10, i % 2 == 0 ? 'v' : 'c');
            arm(i, 5, -5, 5, -2, '.');
            arm(i, 12, -12, 12, -12, 'S');
            arm(i, 7, -bend, 7, -bend, i == 0 || i == 2 ? 'S' : 'W');
            arm(i, 12, -4, 12, -4, 'g');
            arm(i, 5, -12, 5, -12, '+');
        }
        open(13, 13, 19, 19);
        put(16, 28, '@');
        put(16, 24, 'S');
        put(16, 16, 'E');
        put(16, 4, 'H');
        put(5, 16, 'H');
        put(26, 16, 'H');
    }

    private String source(boolean mirror) {
        StringBuilder out = new StringBuilder((sizeX + 1) * sizeZ);
        for (char[] row : cells) {
            for (int x = 0; x < sizeX; x++) out.append(row[mirror ? sizeX - x - 1 : x]);
            out.append('\n');
        }
        return out.toString();
    }
}
