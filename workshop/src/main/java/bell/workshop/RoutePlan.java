package bell.workshop;

import bell.game.Maze;
import bell.game.Maze.Point;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Shortest four-neighbour walk from the spawn through all seals to the exit.
 * This measures tile distance, not racing time. A hook or shot can do better. */
public record RoutePlan(int steps, List<Point> path, List<Point> missing) {
    public RoutePlan {
        path = List.copyOf(path);
        missing = List.copyOf(missing);
    }

    public static RoutePlan solve(String source, boolean broken) {
        Maze maze = new Maze(source);
        int n = maze.seals.size();
        if (n > 8) throw new IllegalArgumentException("Workshop supports up to eight seals");
        // One tree per destination. Following its parent links walks toward that destination.
        int[] cells = new int[n + 2];
        for (int i = 0; i < n; i++) cells[i] = index(maze, maze.seals.get(i));
        int start = n, exit = n + 1;
        cells[start] = index(maze, maze.start);
        cells[exit] = index(maze, maze.exit);
        int[] queue = new int[maze.width * maze.depth];
        Tree spawn = new Tree(maze, cells[start], broken, queue);
        List<Point> missing = new ArrayList<>();
        for (int i = 0; i < n; i++)
            if (spawn.parent[cells[i]] == -1) missing.add(maze.seals.get(i));
        if (spawn.parent[cells[exit]] == -1) missing.add(maze.exit);
        if (!missing.isEmpty()) return new RoutePlan(-1, List.of(), missing);

        Tree[] trees = new Tree[cells.length];
        for (int i = 0; i < cells.length; i++)
            if (i != start) trees[i] = new Tree(maze, cells[i], broken, queue);

        // cost[mask][at] is the minimum remaining distance. Bit i is set
        // when seal i must still be visited. Clearing a bit reduces the mask.
        int all = (1 << n) - 1;
        int[][] cost = new int[all + 1][n + 1];
        int[][] next = new int[all + 1][n + 1];
        for (int at = 0; at <= n; at++) {
            cost[0][at] = trees[exit].distance[cells[at]];
            next[0][at] = exit;
        }
        for (int mask = 1; mask <= all; mask++) {
            for (int at = 0; at <= n; at++) {
                if ((mask & (1 << at)) != 0) continue;
                cost[mask][at] = Integer.MAX_VALUE;
                for (int i = 0; i < n; i++) {
                    int bit = 1 << i;
                    if ((mask & bit) == 0) continue;
                    int candidate = trees[i].distance[cells[at]] + cost[mask ^ bit][i];
                    if (candidate < cost[mask][at]) {
                        cost[mask][at] = candidate;
                        next[mask][at] = i;
                    }
                }
            }
        }

        List<Point> path = new ArrayList<>(cost[all][start] + 1);
        path.add(maze.start);
        int mask = all, at = start;
        while (at != exit) {
            int goal = next[mask][at];
            int cell = cells[at];
            while (cell != cells[goal]) {
                cell = trees[goal].parent[cell];
                path.add(new Point(cell % maze.width, cell / maze.width));
            }
            mask &= ~(1 << goal);
            at = goal;
        }
        return new RoutePlan(cost[all][start], path, List.of());
    }

    private static int index(Maze maze, Point p) {
        return p.row() * maze.width + p.col();
    }

    private static final class Tree {
        final int[] distance, parent;

        Tree(Maze maze, int root, boolean broken, int[] queue) {
            distance = new int[queue.length];
            parent = new int[queue.length];
            Arrays.fill(parent, -1);
            int[] offsets = {-maze.width, 1, maze.width, -1};
            int tail = 0;
            parent[root] = root;
            queue[tail++] = root;
            for (int head = 0; head < tail; head++) {
                int cell = queue[head];
                // Maze enforces a solid border. Only interior cells enter the queue.
                for (int offset : offsets) {
                    int neighbor = cell + offset;
                    if (parent[neighbor] != -1) continue;
                    char tile = maze.at(neighbor % maze.width, neighbor / maze.width);
                    if (Maze.walkable(tile) || (broken && tile == '%')) {
                        parent[neighbor] = cell;
                        distance[neighbor] = distance[cell] + 1;
                        queue[tail++] = neighbor;
                    }
                }
            }
        }
    }
}
