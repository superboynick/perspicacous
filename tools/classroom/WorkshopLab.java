import bell.game.Commands;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Stage;
import bell.workshop.Draft;
import bell.workshop.MazeMaker;
import bell.workshop.RoutePlan;

/** Run the two experiments from docs/WORKSHOP-LAB.md on a fresh map. */
public class WorkshopLab {
    public static void main(String[] args) {
        String map = MazeMaker.create(0, 42L);
        Draft draft = new Draft(map);
        System.out.println("Grid edit          Steps with gates intact -> broken");
        paths("Original", map);

        // Each edit starts from the same plan. Coordinates are (column, row).
        edit(draft, 9, 7, '.');
        edit(draft, 9, 8, '#');
        edit(draft, 9, 8, '.');

        System.out.println("\nTick / shots / seals    (" + Run.HZ + " ticks per second)");
        shoot(map, true);
        shoot(map, false);
    }

    static void edit(Draft draft, int col, int row, char tile) {
        char before = draft.at(col, row);
        draft.paint(col, row, tile);
        String label = "(" + col + "," + row + ")  " + before + " -> " + draft.at(col, row);
        paths(label, draft.source());
        draft.undo();
    }

    static void paths(String label, String map) {
        int walk = RoutePlan.solve(map, false).steps();
        int broken = RoutePlan.solve(map, true).steps();
        System.out.printf("%-19s%d -> %d%n", label, walk, broken);
    }

    static void shoot(String map, boolean hook) {
        Run run = new Run(Stage.THRESHOLD, new Maze(map));
        Commands keys = new Commands();
        keys.grapple = hook;  // Consumed on the first tick.
        keys.fire = true;     // Held for the whole trial.
        System.out.println(hook ? "Hook + fire" : "Fire only");
        for (int tick = 1; tick <= 23; tick++) {
            run.step(keys);
            if (tick >= 22) {
                System.out.println("#" + tick + " " + run.shots + " " + run.count);
            }
        }
    }
}
