import bell.game.Maze;
import bell.game.Run;
import bell.game.Stage;

/** Trace two shortest paths on the game's own Night Market map. */
public class MazeLab {
    public static void main(String[] args) {
        Run game = new Run(Stage.MARKET);
        Maze.Point start = game.maze.seals.get(4);
        Maze.Point goal = game.maze.seals.get(3);
        game.nav.update(start.x(), start.z());
        int before = game.nav.steps(goal);
        char[][] closed = draw(game, start, goal);

        game.breakGate(9, 19);  // Try column 8 instead of 9.
        int cached = game.nav.steps(goal);
        game.nav.update(start.x(), start.z());
        int after = game.nav.steps(goal);
        char[][] open = draw(game, start, goal);

        System.out.println("Before                             After");
        for (int row = 0; row < closed.length; row++) {
            System.out.println(new String(closed[row]) + "    " + new String(open[row]));
        }
        System.out.println("A = start    B = goal    * = path    % = gate");
        System.out.println("Steps   " + before + " -> " + cached + " (cached) -> " + after);
        System.out.println("Distance saved   " + (before - after) * Maze.CELL + " m");
    }

    static char[][] draw(Run game, Maze.Point start, Maze.Point goal) {
        Maze maze = game.maze;
        char[][] grid = new char[maze.depth][maze.width];
        for (int row = 0; row < maze.depth; row++) {
            for (int col = 0; col < maze.width; col++) {
                grid[row][col] = maze.at(col, row);
            }
        }
        // Each predecessor is one tile closer to the origin of the search.
        int cell = game.nav.index(goal.x(), goal.z());
        while (cell >= 0 && game.nav.next(cell) != cell) {
            grid[cell / maze.width][cell % maze.width] = '*';
            cell = game.nav.next(cell);
        }
        grid[start.row()][start.col()] = 'A';
        grid[goal.row()][goal.col()] = 'B';
        return grid;
    }
}
