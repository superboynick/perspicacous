package bell;

import bell.game.Run;
import bell.game.Trace;
import bell.game.Trace.Sample;

import java.io.PrintWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static java.lang.Math.*;

/**
 * Compare the short live silhouette trajectory against the complete route
 * through the same physics tick. This uses the game's actual gait index for
 * both calculations. The private fields belong to CUTLINE's own renderer.
 */
public final class GhostLab {
    private final Constructor<?> track;
    private final Field phase, air, low, speed;
    private int checked, teleports, still, longest;
    private double maxPhase, maxAir, maxLow, maxSpeed;

    private GhostLab() throws ReflectiveOperationException {
        Class<?> type = Class.forName("bell.render.GhostRunner$Track");
        track = type.getDeclaredConstructor(Trace.class, Session.class);
        track.setAccessible(true);
        phase = metric(type, "phase");
        air = metric(type, "air");
        low = metric(type, "low");
        speed = metric(type, "speed");
    }

    private static Field metric(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static float last(Object index, Field metric) throws IllegalAccessException {
        float[] values = (float[]) metric.get(index);
        return values[values.length - 1];
    }

    private void verify(TwinRace race, int side) throws ReflectiveOperationException {
        Session viewer = race.game(side), model = race.game(1 - side);
        Trace display = race.ghost(side);
        int count = display.points.size();
        longest = max(longest, count);
        if (count < 2 || count > 12) throw new AssertionError("Wrong window size " + count);
        Sample end = display.points.get(count - 1);
        if (end.x() != model.player.x || end.y() != model.player.y || end.z() != model.player.z
                || end.yaw() != model.player.yaw || end.time() != (float) viewer.time()
                || end.grounded() != model.player.grounded || end.low() != model.player.low)
            throw new AssertionError("Foot position, clock or stance changed");
        Object shortPath = track.newInstance(display, viewer);
        if (model.state() != Run.State.RACING) {
            if (last(shortPath, speed) != 0) throw new AssertionError("Moving stationary runner");
            still++;
            return;
        }

        // Add the exact 120 Hz endpoint to an independent copy of all 20 Hz
        // route samples. Never insert observer time into the stored trajectory.
        Trace full = new Trace();
        full.points.addAll(model.trace.points);
        full.sample(0, (float) model.time(), model.player, true);
        if (full.points.size() < 2) throw new AssertionError("No full-length reference");
        Object reference = track.newInstance(full, model);
        if (last(reference, speed) < 0) {
            if (last(shortPath, speed) != 0) throw new AssertionError("Moved across a teleport");
            teleports++;
            return;
        }

        // Whole cycles can be discarded. A short route retains the fractional
        // part of the step, takeoff, landing and crouch. Two local float clocks
        // give a small rounding difference in the speed derivative.
        double dp = abs(IEEEremainder(last(reference, phase) - last(shortPath, phase), 1));
        double da = abs(last(reference, air) - last(shortPath, air));
        double dl = abs(last(reference, low) - last(shortPath, low));
        double ds = abs(last(reference, speed) - last(shortPath, speed));
        if (!(dp < .001 && da < .001 && dl < .001 && ds < .03))
            throw new AssertionError("Divergence on course " + model.key() + " in view " + side
                    + " at " + model.time() + ", phase " + dp + ", air " + da + ", low " + dl + ", speed " + ds);
        maxPhase = max(dp, maxPhase);
        maxAir = max(da, maxAir);
        maxLow = max(dl, maxLow);
        maxSpeed = max(ds, maxSpeed);
        checked++;
    }

    private void race(Tape a, Tape b) throws ReflectiveOperationException {
        TwinRace race = new TwinRace(a.mode(), a.index(), a, b, .008, .412);
        while (!race.done()) {
            race.step(null, null);
            for (int side = 0; side < 2; side++) {
                verify(race, side);
                race.game(side).events.clear();
            }
        }
        for (int i = 0; i < 10; i++) {
            race.seek(race.duration() * (.98 - i * .097));
            verify(race, 0);
            verify(race, 1);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected a CSV destination");
        TwinSet set = new TwinSet();
        int pairs = 0, lines = 0, checked = 0, teleports = 0, still = 0, maxPoints = 0;
        double phase = 0, air = 0, low = 0, speed = 0;
        try (var rows = new PrintWriter(Files.newBufferedWriter(Path.of(args[0])))) {
            rows.println("course,left,right,compared,teleports,standing,max_points,max_phase,max_air,max_low,max_speed");
            for (int m = 0; m < Catalog.MODES; m++) {
                for (int i = 0; i < Catalog.COUNTS[m]; i++) {
                    set.select(m, i);
                    var roster = set.lines();
                    lines += roster.size();
                    for (var a : roster) for (var b : roster) {
                        GhostLab lab = new GhostLab();
                        lab.race(a.tape(), b.tape());
                        checked += lab.checked;
                        teleports += lab.teleports;
                        still += lab.still;
                        phase = max(phase, lab.maxPhase);
                        air = max(air, lab.maxAir);
                        low = max(low, lab.maxLow);
                        speed = max(speed, lab.maxSpeed);
                        maxPoints = max(maxPoints, lab.longest);
                        rows.printf(Locale.ROOT,"%d-%d,%s,%s,%d,%d,%d,%d,%.9f,%.9f,%.9f,%.9f%n",
                                m+1, i+1, a.tag(), b.tag(), lab.checked, lab.teleports, lab.still, lab.longest,
                                lab.maxPhase, lab.maxAir, lab.maxLow, lab.maxSpeed);
                        pairs++;
                    }
                    rows.flush();
                    System.out.printf("course=%d-%d cumulative_pairs=%d%n", m+1, i+1, pairs);
                }
            }
            if (rows.checkError() || pairs != 465 || lines != 89) throw new AssertionError("Incomplete report");
        }
        System.out.printf(Locale.ROOT,"lines=%d pairs=%d compared=%d teleports=%d standing=%d points=%d "
                + "phase=%.9f air=%.9f low=%.9f speed=%.9f%n",
                lines, pairs, checked, teleports, still, maxPoints, phase, air, low, speed);
    }
}
