package bell;

import bell.game.Run;
import bell.workshop.*;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Catch accidental use of a previously installed workshop JAR or its resources. */
public final class Origins {
    private static void origin(Class<?> type, Path expected) throws Exception {
        URL origin = type.getProtectionDomain().getCodeSource().getLocation();
        if (!Files.isSameFile(Path.of(origin.toURI()), expected))
            throw new AssertionError("Incorrect class path order for " + type.getName());
    }

    public static void main(String[] args) throws Exception {
        Path classes = Path.of(args[0]), resources = Path.of(args[1]), game = Path.of(args[2]);
        for (Class<?> type : List.of(Challenges.class, MapReplay.class, AutoRoute.class, WorkshopPilot.class,
                Draft.class, DraftStore.class, MazeMaker.class, RoutePlan.class, ChallengeProgress.class,
                WorkshopMaps.class, WorkshopRace.class, WorkshopReview.class))
            origin(type, classes);
        for (Class<?> type : List.of(Run.class, Controls.class, DashBuffer.class, Session.class))
            origin(type, game);
        int count = 0;
        try (var entries = Files.list(resources.resolve("challenges"))) {
            for (Path file : entries.toList()) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".maze") && !name.endsWith(".mazerun")) continue;
                URL actual = Challenges.class.getResource("/challenges/" + name);
                if (actual == null || !"file".equals(actual.getProtocol())
                        || !Files.isSameFile(file, Path.of(actual.toURI())))
                    throw new AssertionError("Incorrect resource path order for " + name);
                count++;
            }
        }
        if (count != 11) throw new AssertionError("Expected three maps and eight replays");
        System.out.println("Java " + Runtime.version() + " / fresh workshop classes, 11 source resources, release game JAR");
    }
}
