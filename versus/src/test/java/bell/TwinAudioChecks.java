package bell;

import bell.game.Cue;
import bell.game.Run;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Capture the actual play calls and lifecycle of silent test voices. */
public final class TwinAudioChecks {
    private TwinAudioChecks() {}
    private record Voice(String id, float gain, float pitch, float pan) {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    private static void same(float actual, float expected) {
        check(Math.abs(actual - expected) < .0001f, actual + " vs " + expected);
    }

    private static final class Meter implements TwinAudio.Clips {
        final Set<String> loaded = new HashSet<>(), alive = new HashSet<>(), active = new HashSet<>();
        final List<Voice> voices = new ArrayList<>();
        int opened, stopped, closed, effects;
        float volume;
        String music;

        @Override public Sound sound(String id) {
            if (getClass().getResource("/audio/" + id + ".wav") == null) return null;
            check(loaded.add(id), "Decoded twice " + id);
            alive.add(id);
            return (Sound) Proxy.newProxyInstance(Sound.class.getClassLoader(), new Class<?>[]{Sound.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "hashCode" -> id.hashCode();
                        case "equals" -> proxy == args[0];
                        case "play" -> {
                            check(alive.contains(id), "Played a disposed effect");
                            float gain = (float) args[0], pitch = (float) args[1], pan = (float) args[2];
                            check(gain > 0 && gain <= 1 && pitch > .9f && pitch < 1.1f
                                    && Math.abs(pan) <= 1, "Out of range voice");
                            voices.add(new Voice(id, gain, pitch, pan));
                            active.add(id);
                            yield (long) ++effects;
                        }
                        case "stop" -> { check(active.remove(id), "Repeated stop " + id); yield null; }
                        case "dispose" -> {
                            check(!active.contains(id) && alive.remove(id), "Still playing or already disposed");
                            yield null;
                        }
                        default -> throw new AssertionError(method);
                    });
        }

        @Override public Music music(String id) {
            check(music == null && opened == closed, "Two simultaneous streams");
            check(getClass().getResource("/audio/" + id + ".ogg") != null, "Missing loop");
            opened++;
            music = id;
            return (Music) Proxy.newProxyInstance(Music.class.getClassLoader(), new Class<?>[]{Music.class},
                    (proxy, method, args) -> {
                        check(id.equals(music), "Stale stream");
                        switch (method.getName()) {
                            case "setLooping" -> check((boolean) args[0], "Loop disabled");
                            case "setVolume" -> {
                                volume = (float) args[0];
                                check(volume >= 0 && volume <= .701f, "Music mix");
                            }
                            case "play" -> same(volume, 0);
                            case "stop" -> stopped++;
                            case "dispose" -> { music = null; check(++closed == stopped, "Stream stop"); }
                            default -> throw new AssertionError(method);
                        }
                        return null;
                    });
        }

        Voice last() { return voices.get(voices.size() - 1); }
    }

    private static void placement(TwinAudio audio, Meter meter) {
        Session s = Catalog.start(Session.SNOW, 0);
        Cue foot = new Cue(Cue.Kind.FOOT, 0, 0, 0), shot = new Cue(Cue.Kind.FIRE, 0, 0, 0);
        audio.ui("ready");
        meter.voices.clear();
        for (int side = 0; side < 2; side++) {
            audio.emit(foot, s, side);
            audio.emit(shot, s, side);
            audio.emit(shot, s, side);
        }
        check(meter.voices.size() == 4, "Duplicate attack or missing player");
        check(meter.voices.get(0).id.equals("snow_foot1") && meter.voices.get(2).id.equals("snow_foot3"),
                "Staggered boot samples");
        for (int i = 0; i < 4; i++) same(meter.voices.get(i).pan, i < 2 ? -.5f : .5f);
        Voice a = meter.voices.get(1), b = meter.voices.get(3);
        check(a.id.equals(b.id) && a.pitch < 1 && b.pitch > 1, "Shared sample with distinct pitches");
        same(a.gain, b.gain);
        audio.emit(new Cue(Cue.Kind.WIN, 0, 0, 0), s, 1);
        check(meter.active.contains("snow_fire") && meter.active.contains("snow_win"), "Clipped tails");
        for (int side = -1; side <= 1; side++) {
            for (int facing = 0; facing < 8; facing++) {
                s.player.yaw = (float) (Math.PI * facing / 4);
                for (float offset : new float[]{-30, -8, 8, 30}) {
                    audio.volume(.016f, false, true);
                    float x = s.player.x + offset * (float) Math.cos(s.player.yaw);
                    float z = s.player.z + offset * (float) Math.sin(s.player.yaw);
                    audio.emit(new Cue(Cue.Kind.STRIKE, x, 0, z), s, side);
                    float seat = side == -1 ? 0 : side == 0 ? -.5f : .5f;
                    same(meter.last().pan, seat + Math.signum(offset) * (side == -1 ? .76f : .39f));
                    same(meter.last().gain, .41f * (side == -1 ? 1 : .63f) * Math.min(1, 13 / Math.abs(offset)));
                }
            }
        }
    }

    private static void focus(TwinAudio audio, Options opts, Meter meter) {
        audio.menu();
        audio.menu();
        check(meter.opened == 1 && meter.music.equals("cutline"), "Reopened menu loop");
        audio.volume(3, false, true);
        same(meter.volume, .70f);
        audio.volume(3, true, true);
        same(meter.volume, .29f);
        audio.ui("bell");
        int before = meter.effects;
        audio.volume(0, true, false);
        audio.ui("ui");
        same(meter.volume, 0);
        check(meter.active.isEmpty() && meter.effects == before, "Background sound");
        audio.volume(1, false, true);
        audio.ui("ui");
        check(meter.effects == before + 1, "No sound after focus");
        opts.music = opts.effects = 0;
        audio.volume(0, false, true);
        audio.ui("ui");
        check(meter.active.isEmpty() && meter.effects == before + 1, "Muted voice");
        same(meter.volume, 0);
        opts.music = opts.effects = 100;
    }

    private static void guides(TwinAudio audio, Meter meter) {
        for (int m = 0; m < Catalog.MODES; m++) {
            for (int i = 0; i < Catalog.COUNTS[m]; i++) {
                Tape guide = GuideRuns.get(m, i);
                audio.stage(m, i);
                check(meter.music.equals(Soundtrack.stageMusic(m, i)), "Wrong course loop");
                for (int steps : new int[]{1, 2, 4, 30, guide.ticks()}) {
                    audio.ui("ready");
                    meter.voices.clear();
                    Tape.Player p = guide.player();
                    while (p.step()) {
                        for (Cue cue : p.session().events) {
                            audio.emit(cue, p.session(), 0);
                            audio.emit(cue, p.session(), 1);
                        }
                        if (p.tickNumber() % steps == 0) audio.volume(steps / (float) Run.HZ, false, true);
                    }
                    String win = Soundtrack.name(m, Cue.Kind.WIN);
                    check(meter.voices.stream().filter(v -> v.id.equals(win)).count() == 2, "Missed result");
                    if (steps == guide.ticks()) check(meter.voices.size() <= 16, "Stall overloaded output");
                    audio.stopEffects();
                    check(meter.active.isEmpty(), "Seek left previous sounds");
                }
            }
        }
    }

    public static void main(String[] args) {
        Options opts = new Options();
        opts.music = opts.effects = 100;
        TwinAudio muted = new TwinAudio(opts, false);
        muted.menu();
        muted.stage(0, 0);
        muted.ui("confirm");
        muted.dispose();
        Meter meter = new Meter();
        TwinAudio audio = new TwinAudio(opts, meter);
        check(meter.loaded.size() == 72, "Incomplete effects bank");
        placement(audio, meter);
        focus(audio, opts, meter);
        guides(audio, meter);
        audio.dispose();
        audio.dispose();
        check(meter.opened == 8 && meter.closed == meter.opened && meter.alive.isEmpty(), "Unreleased audio");
        System.out.println(meter.effects + " silent voices, 72 single-load samples, 8 streams and 90 dual runs verified.");
    }
}
