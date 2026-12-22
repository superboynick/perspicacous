import java.io.File;
import java.io.FileNotFoundException;
import java.util.Locale;
import java.util.Scanner;

/** Compare the real Lift Pass hit logs. One row per hit, two columns per row. */
public class VersusLab {
    static final int DRONE = 0;
    static final int TICK = 1;
    static final int HZ = 120;

    public static void main(String[] args) throws FileNotFoundException {
        int from = 2;  // Third hit. Try 0 and 2 for the first three hits.
        int to = 4;    // Fifth hit.

        int[][] push = hits("Push");
        int[][] rookie = hits("Rookie");
        if (from < 0 || from >= to || to >= push.length) {
            System.out.println("Choose two hit indexes with 0 <= from < to <= 4.");
            return;
        }

        System.out.println("WHITEOUT 2-1 / Lift Pass     Hit indexes " + from + " to " + to);
        int fast = show("Push", push, from, to);
        int easy = show("Rookie", rookie, from, to);
        int difference = easy - fast;
        System.out.printf(Locale.ROOT, "Rookie - Push    %d ticks    %.3f s%n",
                difference, (double) difference / HZ);
    }

    static int show(String name, int[][] route, int from, int to) {
        System.out.print(name + "    " + route[from][DRONE]);
        for (int i = from + 1; i <= to; i++) {
            System.out.print(" -> " + route[i][DRONE]);
        }
        int start = route[from][TICK];
        int end = route[to][TICK];
        int elapsed = end - start;
        System.out.printf(Locale.ROOT, "    %d - %d = %d ticks    %.3f s%n",
                end, start, elapsed, (double) elapsed / HZ);
        return elapsed;
    }

    static int[][] hits(String name) throws FileNotFoundException {
        File log = new File("versus/src/main/resources/versus/Relay/Splits.tsv");
        int[][] route = new int[5][2];
        int count = 0;
        try (Scanner input = new Scanner(log, "UTF-8")) {
            input.nextLine();  // Column headings
            while (input.hasNextLine()) {
                String[] row = input.nextLine().split("\t");
                if (row[0].equals(name) && row[1].equals("2-1")) {
                    // Hit numbers in the file start at 1. Array indexes start at 0.
                    int index = Integer.parseInt(row[2]) - 1;
                    route[index][DRONE] = Integer.parseInt(row[3]);
                    route[index][TICK] = Integer.parseInt(row[4]);
                    count++;
                }
            }
        }
        if (count != route.length) throw new IllegalStateException("Expected five hits for " + name);
        return route;
    }
}
