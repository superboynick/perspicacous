package bell.workshop;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Stage;

import java.util.List;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Check all three resources, walking directions and recorded keyboard routes in every slot. */
public final class ChallengeChecks {
    private static final int[] WALK = {12, 31, 53}, OPEN = {4, 23, 43};
    private static final int[] GUIDE = {66, 577, 1278}, EXPERT = {26, 347, 442};
    // Physics ticks start at zero. Holding a key must not repeat a tap.
    private static final int[][] HOOK = {{}, {0, 128}, {0, 80, 220, 252}};
    private static final int[][] DASH = {{0}, {48, 200, 244, 288, 332}, {320, 366, 412}};

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static boolean tapped(int[] presses, int tick) {
        for (int t : presses) if (t == tick) return true;
        return false;
    }

    private static void keyboard(Commands input, int id, int tick) {
        boolean across = id == 1 && tick >= 200;
        require(input.forward == (id == 0 || across ? 0 : 1) && input.strafe == (across ? 1 : 0)
                && input.fire == (id != 2 && !across) && !input.slide && !input.jump
                && input.turn == (id == 1 && tick == 48)
                && input.transform == (id == 1 && tick == 200 || id == 2 && tick == 320)
                && input.grapple == tapped(HOOK[id], tick) && input.dash == tapped(DASH[id], tick)
                && (!input.dash || input.heldShift) && (!input.grapple || input.heldRight),
                "Unexpected keyboard action on challenge " + id + " at " + tick);
    }

    // Follow the walking path with WASD alone, without aiming, firing or using powers.
    private static void walk(Stage stage, String map, List<Maze.Point> path) {
        Run run = new Run(stage, new Maze(map));
        Commands keys = new Commands();
        for (int i = 1; i < path.size() && !run.ended(); i++) {
            Maze.Point goal = path.get(i);
            if (i + 1 < path.size()) {
                Maze.Point a = path.get(i - 1), b = path.get(i + 1);
                if (!a.equals(b) && (a.row() == b.row() || a.col() == b.col())) continue;
            }
            for (int frame = 0; frame < 600 && !run.ended(); frame++) {
                float dx = goal.x() - run.player.x, dz = goal.z() - run.player.z;
                keys.strafe = Math.abs(dx) < .6f ? 0 : Math.signum(dx);
                keys.forward = Math.abs(dz) < .6f ? 0 : Math.signum(-dz);
                if (!keys.active()) break;
                run.step(keys);
                run.step(keys);
                run.events.clear();
            }
        }
        require(run.state == Run.State.CLEARED && run.maze.revision == 0 && run.hitsTaken == 0, "Walk");
    }

    private static void race(int slot, int id, String map) {
        Stage stage = Stage.values()[slot];
        AutoRoute guide = AutoRoute.tryPlan(slot, map);
        require(guide != null && guide.ticks() == GUIDE[id], "Guide");
        Run demo = new Run(stage, new Maze(map));
        Commands keys = new Commands();
        for (int i = 0; i < guide.ticks(); i++) {
            guide.apply(demo, keys);
            demo.step(keys);
            demo.events.clear();
        }
        require(demo.state == Run.State.CLEARED && demo.trace.points.equals(guide.trace().points), "Demo");

        MapReplay shortcut = Challenges.expert(slot, id);
        require(shortcut != null && shortcut.ticks() == EXPERT[id] && shortcut.slot() == slot
                && shortcut.source().equals(map), "Missing shortcut");
        Run run = new Run(stage, new Maze(map));
        int parries = 0, rings = 0;
        for (int tick = 0; tick < shortcut.ticks(); tick++) {
            shortcut.apply(run, keys);
            keyboard(keys, id, tick);
            run.step(keys);
            for (Cue cue : run.events) {
                if (cue.kind() == Cue.Kind.PARRY) parries++;
                if (cue.kind() == Cue.Kind.GRAPPLE && run.player.pullY > 2.7f) rings++;
            }
            run.events.clear();
        }
        require(run.state == Run.State.CLEARED && run.ticks == shortcut.ticks() && run.ticks < demo.ticks
                && run.hitsTaken == 0 && run.dashes == DASH[id].length && run.grapples == HOOK[id].length,
                "Shortcut outcome");
        require(run.trace.points.equals(shortcut.trace().points)
                && run.trace.splits.equals(shortcut.trace().splits), "Shortcut ghost");
        switch (id) {
            case 0 -> require(run.shots == 2 && run.maze.revision == 1, "Shoot through the gate");
            case 1 -> require(run.trace.splits.get(0).seal() == 1 && run.maze.revision == 3
                    && run.changes == 1, "Right wing first");
            case 2 -> require(run.shots == 0 && run.maze.revision == 4 && rings == 2 && parries == 2
                    && run.changes == 1, "Two rings and two parries");
        }
    }

    private static void sample(String name,int id,int ticks,int shots,int dashes,int gates) throws IOException {
        String file=name+".mazerun";
        Path dir=Files.createTempDirectory("challenge-");
        Path path=dir.resolve(file);
        try(var stream=Challenges.class.getResourceAsStream("/challenges/"+file)){
            require(stream!=null,"Missing "+name);
            Files.copy(stream,path);
            MapReplay tape=MapReplay.load(path);
            require(tape.slot()==id && Challenges.find(tape.source())==id && tape.ticks()==ticks,name);
            Run end=tape.seek(ticks);
            require(end.state==Run.State.CLEARED && end.hitsTaken==0 && end.maze.revision==gates,name);
            if(shots>=0)require(end.shots==shots,name+" shots");
            if(dashes>=0)require(end.dashes==dashes,name+" dashes");
            if(id==1)require(end.trace.splits.get(0).seal()==(gates==0?0:1),name+" order");
            if(id==2)require(end.kills==2 && end.grapples==(ticks==671?2:4),name+" hook sequence");
        }finally{
            Files.deleteIfExists(path);
            Files.deleteIfExists(dir);
        }
    }

    public static void main(String[] args) throws IOException {
        require(Challenges.find(null) == -1 && Challenges.find("") == -1, "Unknown source");
        for (int id = 0; id < 3; id++) {
            String map = Challenges.source(id);
            require(Challenges.find(map) == id && Challenges.find(map.replace("\n", "\r\n")) == id
                    && Challenges.find(map.replaceFirst("\\.", "#")) == -1, "Challenge identity");
            var path = RoutePlan.solve(map, false);
            require(path.steps() == WALK[id] && RoutePlan.solve(map, true).steps() == OPEN[id], "Distance");
            for (Stage stage : Stage.values()) {
                walk(stage, map, path.path());
                race(stage.ordinal(), id, map);
            }
            System.out.printf("Challenge %d verified in all slots. Guide %d ticks, shortcut %d ticks.%n",
                    id + 1, GUIDE[id], EXPERT[id]);
        }
        sample("01-Keyhole",0,26,2,1,1);
        sample("01-OneShot",0,26,1,1,1);
        sample("02-Fork",1,347,-1,-1,3);
        sample("02-Intact",1,542,-1,-1,0);
        sample("02-OneDash",1,501,-1,1,3);
        sample("03-Skyline",2,442,0,3,4);
        sample("03-NoDash",2,526,0,0,4);
        sample("03-TwoHooks",2,671,0,0,4);
        System.out.println("All eight bundled .mazerun files passed.");
    }
}
