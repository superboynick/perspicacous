package bell;

import bell.game.Run;
import bell.workshop.Challenges;
import bell.workshop.MapReplay;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static bell.WorkshopRace.Mode.*;
import static bell.WorkshopRace.Source.*;
import static com.badlogic.gdx.Input.Keys.*;

/** Replay the eight human-readable input scripts through the actual workshop race.
 * Everything written by these test races stays in the caller's new output folder. */
public final class ChallengeRuns {
    private record Trial(int id, String file, int ticks, int award, String script) {}

    // Each group is the number of input frames at 60 Hz followed by the held keys.
    // X = Shift. < and > are the arrow keys. Pre-turning leaves the clock at zero.
    private static final Trial[] CASES = {
        new Trial(0,"01-Keyhole",26,1,"20:XF"),
        new Trial(0,"01-OneShot",26,1,"5:X 25:XF"),
        new Trial(1,"02-Fork",347,4,"34:> 24:WFG 40:QWXF 36:WGF 5:DEX 17:D 5:DX 17:D 5:DX 17:D 5:DX 100:D"),
        new Trial(1,"02-Intact",542,2,"34:< 24:WFG 40:QWXF 36:WGF 5:AEX 17:A 5:AX 17:A 5:AX 17:A 5:AX 7:A"
                + " 5:SX 17:S 5:SX 17:S 5:SX 17:S 5:SX 17:S 5:SX 100:S"),
        new Trial(1,"02-OneDash",501,4,"34:> 25:WFG 50:QWXF 45:WGF 165:DE"),
        new Trial(2,"03-Skyline",442,8,"5:WG 35:W 5:WG 65:W 6:WG 10:W 6:WG 28:W 5:WEX 18:W 5:WX 18:W 5:WX 100:W"),
        new Trial(2,"03-NoDash",526,8,"5:WG 35:W 5:WG 65:W 6:WG 10:W 6:WG 28:W 180:WE"),
        new Trial(2,"03-TwoHooks",671,8,"5:WG 35:W 5:WG 190:W 180:WE")
    };
    private static final int[] CODES = {W,A,S,D,SHIFT_LEFT,F,G,E,Q,RIGHT,LEFT};
    private static final String LABELS = "WASDXFGEQ><";
    private final Options settings = new Options();
    private int held, pressed;
    private int recordings, steps, expertFiles, sampleFiles, views, drills;

    private static void check(boolean condition, String what) {
        if (!condition) throw new AssertionError(what);
    }

    private int bit(int key) {
        for (int i=0;i<CODES.length;i++) if (key == CODES[i]) return 1 << i;
        return 0;
    }

    private Input keyboard() {
        return (Input) Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (object,method,args) -> switch (method.getName()) {
                case "isKeyPressed" -> (held & bit((int)args[0])) != 0;
                case "isKeyJustPressed" -> (pressed & bit((int)args[0])) != 0;
                case "isButtonPressed", "isButtonJustPressed" -> false;
                default -> throw new AssertionError(method.getName());
            });
    }

    private void play(WorkshopRace race, String script) {
        for (String part : script.split(" ")) {
            String[] block = part.split(":");
            int count = Integer.parseInt(block[0]), keys = 0;
            for (char letter : block[1].toCharArray()) {
                int index = LABELS.indexOf(letter);
                check(index >= 0,"Unknown key");
                keys |= 1 << index;
            }
            for (int frame=0;frame<count && !race.game.ended();frame++) {
                pressed = keys & ~held;
                held = keys;
                race.drive(1d / 60, settings);
                race.game.events.clear();
            }
        }
        held = pressed = 0;
        check(race.game.state() == Run.State.CLEARED,"Keyboard run did not finish");
    }

    private void timeline(MapReplay tape) {
        var review = new WorkshopReview(tape,0);
        check(review.nextAction(0) == 1,"First action");
        for (int tick=0;tick<=tape.ticks();tick++) {
            review.seek(tick);
            review.advance(0);
            Run expected = tape.seek(tick);
            Run actual = review.scene.bell;
            // A paused review shows the pre-aim at tick zero before any action.
            if (tick == 0) tape.apply(expected,new bell.game.Commands());
            check(!review.seeking() && actual.ticks == tick && expected.state == actual.state
                    && expected.player.x == actual.player.x && expected.player.y == actual.player.y
                    && expected.player.z == actual.player.z && expected.player.yaw == actual.player.yaw
                    && expected.player.pitch == actual.player.pitch && expected.count == actual.count
                    && expected.maze.revision == actual.maze.revision && expected.player.charge == actual.player.charge
                    && expected.trace.points.equals(actual.trace.points)
                    && expected.trace.splits.equals(actual.trace.splits),"Timeline divergence at " + tick);
            views++;
        }
        review.seek(0);
        review.advance(0);
        check(review.tick() == 0 && review.scene.bell.maze.revision == 0,"Rewind");
        review.jump(true,true);
        check(review.target == Math.round(tape.trace().splits.get(0).time() * Run.HZ),"First split");
    }

    private void drill(WorkshopRace race, WorkshopMaps.Slot slot, int id) {
        MapReplay selected = race.route;
        race.drillStart = new int[]{22,332,412}[id];
        var game = race.start(slot, DRILL);
        race.drive(.45,settings);
        check(race.waiting && game.bell.ticks == race.drillStart,"Aiming advanced practice time");
        play(race,new String[]{"10:F","20:DX","25:WX"}[id]);
        race.complete(slot);
        check(game.bell.ticks == selected.ticks() && game.trace.points.equals(selected.trace().points)
                && !race.record && race.completed == null && slot.best() == null,"Practice affected personal scores");
        drills++;
    }

    private void runSlot(Path base, Path references, int world) throws Exception {
        Path sandbox = base.resolve("world-" + (world + 1));
        var maps = new WorkshopMaps(sandbox);
        var slot = maps.select(world);
        check(maps.goals.count() == 0,"Test profile must start empty");
        int marks = 0;
        try (var race = new WorkshopRace(settings)) {
            for (Trial test : CASES) {
                int id = test.id();
                String text = Challenges.source(id);
                boolean first = slot.draft.replace(text);
                slot.refresh();
                race.request(slot,true);
                Integration.ready(race);
                var expert = race.get(EXPERT);
                check(expert != null && race.get(AUTO) != null && race.route == expert,"Route selection");
                if (first) {
                    timeline(expert);
                    drill(race,slot,id);
                    check(maps.goals.count() == Integer.bitCount(marks),"Practice earned a challenge");
                    if (id == 1) {
                        var slow = race.get(AUTO);
                        var attempt = new ChallengeProgress.Attempt(text);
                        check(attempt.evaluate(slow.seek(slow.ticks())) == 0,"Matching the guide should not win");
                    } else {
                        race.start(slot,SOLO);
                        play(race,id == 0 ? "25:WFX" : "5:WGF 35:W 5:WG 190:W 180:WE");
                        check(race.goal.evaluate(race.game.bell) == 0,"Disallowed actions earned a challenge");
                    }
                }
                race.start(slot,CHASE);
                play(race,test.script());
                race.complete(slot);
                var recorded = race.completed;
                check(recorded != null && recorded.ticks() == test.ticks() && race.game.bell.hitsTaken == 0,test.file());
                check(race.goal.award == test.award() && race.goal.saved,"Challenge award " + test.file());
                marks |= test.award();
                check(maps.goals.count() == Integer.bitCount(marks) && maps.goals.have(test.award()),"Challenge count");
                check(maps.goals.complete(1) == ((marks & 6) == 6),"Both fork orders required");
                check(race.get(LATEST) == recorded && slot.latest == recorded,"Latest run");
                Path saved = recorded.export(sandbox.resolve("replays"));
                if (world == id) {
                    check(Files.mismatch(saved,references.resolve(test.file() + ".mazerun")) == -1,"Bundled sample");
                    sampleFiles++;
                }
                if (first) {
                    check(Files.mismatch(saved,expert.export(sandbox.resolve("replays"))) == -1,"Expert inputs");
                    expertFiles++;
                }
                var loaded = race.read(saved).get(5, TimeUnit.SECONDS);
                check(loaded.trace().points.equals(recorded.trace().points)
                        && loaded.trace().splits.equals(recorded.trace().splits),"Reload");
                race.attach(slot,loaded);
                check(race.route == loaded && race.source == GUEST,"Guest route");
                race.request(slot);
                Integration.ready(race);
                check(race.route == loaded && race.choose(LATEST) && race.choose(AUTO)
                        && race.choose(EXPERT) && race.choose(GUEST),"Source switch");
                recordings++;
                steps += loaded.ticks();
            }
        }
        var restored = new ChallengeProgress(sandbox);
        check(restored.count() == 4 && restored.complete(0) && restored.complete(1) && restored.complete(2),
                "Challenge progress did not survive reload");
    }

    public static void main(String[] args) throws Exception {
        var checks = new ChallengeRuns();
        Input original = Gdx.input;
        try {
            Gdx.input = checks.keyboard();
            Path root = Files.createDirectory(Path.of(args[0]));
            for (int world=0;world<6;world++) checks.runSlot(root,Path.of(args[1]),world);
            check(checks.steps == 18486 && checks.recordings == 48 && checks.views == 4908
                    && checks.drills == 18 && checks.expertFiles == 18 && checks.sampleFiles == 8,"Totals");
            System.out.println("48 keyboard runs / 18,486 ticks / 18 expert and 8 sample files byte-identical");
            System.out.println("4 challenge marks restored in each of 6 test profiles / 18 drills / 4,908 timeline positions");
        } finally {
            Gdx.input = original;
        }
    }
}
