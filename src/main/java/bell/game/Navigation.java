package bell.game;

import java.util.Arrays;

import static bell.game.Maze.*;
import static java.lang.Math.*;

/**
 * A single breadth-first search from the runner serves both the pursuers
 * and the optional next-turn hint. The queue holds flattened grid indices.
 */
public final class Navigation {
    private final int[] parent, dist, queue;
    private final int width, depth;
    private final Maze maze;
    private int origin = -1, revision = -1;

    public Navigation(Maze maze) {
        this.maze = maze;
        width = maze.width;
        depth = maze.depth;
        parent = new int[width * depth];
        dist = new int[parent.length];
        queue = new int[parent.length];
    }

    private void push(int next, int previous, int tail) {
        queue[tail] = next;
        parent[next] = previous;
        dist[next] = dist[previous] + 1;
    }

    public void update(float x, float z) {
        int col = tile(x), row = tile(z), start = row * width + col;
        if (origin == start && revision == maze.revision) return;
        origin = start;
        revision = maze.revision;
        Arrays.fill(parent, -1);
        Arrays.fill(dist, Integer.MAX_VALUE);
        parent[start] = start;
        dist[start] = 0;
        queue[0] = start;
        int tail = 1;
        for (int head = 0; head < tail; head++) {
            int p = queue[head];
            for (int side = 0; side < 4; side++) {
                int n = p + (side == 0 ? -width : side == 1 ? 1 : side == 2 ? width : -1);
                if (n < 0 || n >= width * depth || parent[n] != -1) continue;
                char c = maze.at(n % width, n / width);
                if (walkable(c) || (!walkable(maze.at(p % width, p / width)) && c != '#' && c != '%'))
                    push(n, p, tail++);
            }
        }
    }

    public int index(float x, float z) { return tile(z) * width + tile(x); }
    public int next(int cell) { return cell < 0 || cell >= parent.length ? -1 : parent[cell]; }
    public int steps(Point p) { return dist[p.row() * width + p.col()]; }

    public Point nearest(Run run) {
        if (run.open()) return maze.exit;
        int best = Integer.MAX_VALUE;
        Point result = null;
        for (int i = 0; i < maze.seals.size(); i++) {
            if (run.taken[i]) continue;
            Point p = maze.seals.get(i);
            if (result == null || steps(p) < best) {
                best = steps(p);
                result = p;
            }
        }
        return result;
    }

    /** Find the furthest visible point a few cells along the walking route. */
    public int hint(Point p, Runner runner) {
        int n = p.row() * width + p.col();
        while (n >= 0 && dist[n] > 4) n = next(n);
        while (n >= 0 && n != origin) {
            if (maze.visible(runner.x, runner.eyeY(), runner.z,
                    center(n % width), .5f, center(n / width))) return n;
            n = next(n);
        }
        return n;
    }
}
