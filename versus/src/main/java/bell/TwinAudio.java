package bell;

import bell.game.Cue;
import bell.game.Runner;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** One music stream and one copy of each short sound for both players.
 * Soundtrack supplies the same event mapping, instrument levels and score
 * selection as in the solo game. Each play can have its own pan and pitch. */
final class TwinAudio implements Disposable {
    interface Clips {
        Sound sound(String id);
        Music music(String id);
    }

    private static final Clips DESKTOP = new Clips() {
        public Sound sound(String id) {
            var file = Gdx.files.internal("audio/" + id + ".wav");
            return file.exists() ? Gdx.audio.newSound(file) : null;
        }
        public Music music(String id) {
            var file = Gdx.files.internal("audio/" + id + ".ogg");
            if (!file.exists()) file = Gdx.files.internal("audio/menu.ogg");
            return Gdx.audio.newMusic(file);
        }
    };

    private final Options options;
    private final Map<String, Sound> sounds = new HashMap<>();
    private final Set<Sound> active = new HashSet<>();
    private final int[] feet = {0, 2}, seen = new int[2];
    private Clips clips;
    private Music music;
    private String current = "";
    private float mix;
    private boolean focused = true;

    TwinAudio(Options options, boolean enabled) {
        this(options, enabled ? DESKTOP : null);
    }

    /** A test can supply silent voices without opening a sound device. */
    TwinAudio(Options options, Clips clips) {
        this.options = options;
        this.clips = clips;
        if (clips == null) return;
        try {
            for (int mode = 0; mode < Catalog.MODES; mode++) {
                for (Cue.Kind kind : Cue.Kind.values()) {
                    String name = Soundtrack.name(mode, kind);
                    if (kind == Cue.Kind.FOOT) {
                        for (int i = 1; i <= 4; i++) load(name + i);
                    } else load(name);
                }
            }
            for (String id : new String[]{"confirm", "ready", "restart", "bell", "ui",
                    "snow_fire0", "snow_fire2", "snow_fire3"}) load(id);
        } catch (RuntimeException failed) {
            dispose();
            System.err.println("Audio output unavailable. " + failed.getMessage());
        }
    }

    private void load(String id) {
        if (sounds.containsKey(id)) return;
        Sound clip = clips.sound(id);
        if (clip != null) sounds.put(id, clip);
    }

    void menu() { loop("cutline"); }
    void stage(int mode, int level) { loop(Soundtrack.stageMusic(mode, level)); }

    private void loop(String id) {
        if (clips == null || current.equals(id)) return;
        closeMusic();
        try {
            music = clips.music(id);
            music.setLooping(true);
            music.setVolume(0);
            music.play();
            current = id;
        } catch (RuntimeException failed) {
            closeMusic();
            System.err.println("Cannot start music. " + failed.getMessage());
        }
    }

    /** Called once after each display frame's events. */
    void volume(float dt, boolean soft, boolean focused) {
        this.focused = focused;
        seen[0] = seen[1] = 0;
        if (!focused || options.effects <= 0) stopEffects();
        if (music == null) return;
        float target = (soft ? .29f : .70f) * options.music * .01f;
        if (!focused || target <= 0) mix = 0;
        else if (dt > 0) mix += (target - mix) * (1 - (float) Math.exp(-7 * dt));
        music.setVolume(mix);
    }

    /** Only a shared transition such as a pause, seek or retry stops all
     * voices. One player's finish must leave the other player's sounds alone. */
    void stopEffects() {
        for (Sound sound : active) sound.stop();
        active.clear();
        seen[0] = seen[1] = 0;
    }

    void ui(String id) {
        if (id.equals("ready") || id.equals("restart")) {
            stopEffects();
            feet[0] = 0;
            feet[1] = 2;
        }
        play(id, id.equals("ui") ? .34f : .46f, 1, 0);
    }

    private void play(String id, float gain, float pitch, float pan) {
        if (!focused || options.effects <= 0) return;
        Sound sound = sounds.get(id);
        if (sound != null && sound.play(gain * options.effects * .01f, pitch, pan) >= 0)
            active.add(sound);
    }

    /** Pass 0/1 for the two screens. In a solo chase send only the live
     * player's cues with side -1 to restore the full stereo field. */
    void emit(Cue cue, Session game, int side) {
        if (clips == null || !focused || options.effects <= 0) return;
        Cue.Kind kind = cue.kind();
        int lane = Math.max(0, side);
        String id = Soundtrack.effect(cue, game, feet[lane]);
        if (kind == Cue.Kind.FOOT) feet[lane] = (feet[lane] + 1) % 4;
        if (!sounds.containsKey(id)) id = kind == Cue.Kind.FOOT ? "foot1" : Soundtrack.name(0, kind);

        // Two simultaneous hits or many ticks after a stall should not stack
        // identical transients. Apply this limit separately to each player.
        int bit = 1 << kind.ordinal();
        if ((seen[lane] & bit) != 0) return;
        int count = Integer.bitCount(seen[lane]);
        if (count >= 5 && kind != Cue.Kind.WIN && kind != Cue.Kind.DEATH && kind != Cue.Kind.HURT) return;
        seen[lane] |= bit;

        float bias = side < 0 ? 0 : side == 0 ? -.50f : .50f;
        float gain = Soundtrack.gain(kind) * (side < 0 ? 1 : .63f);
        float pan = bias;
        switch (kind) {
            case HUNT, HURT, STRIKE, IMPACT, BREAK -> {
                Runner ear = game.player;
                float dx = cue.x() - ear.x, dz = cue.z() - ear.z;
                float distance = Math.max(1, (float) Math.hypot(dx, dz));
                float bearing = (float) (dx * Math.cos(ear.yaw) + dz * Math.sin(ear.yaw)) / distance;
                pan += bearing * (side < 0 ? .76f : .39f);
                gain *= Math.min(1, 13 / distance);
            }
            default -> { }
        }
        // Slightly different attacks and staggered boot samples separate two
        // simultaneous actions. Keep the musical bells and victory chords in tune.
        float pitch = switch (kind) {
            case FOOT, FIRE, HIT, IMPACT, BREAK -> 1 + bias * .044f;
            default -> 1;
        };
        play(id, gain, pitch, pan);
    }

    private void closeMusic() {
        if (music != null) {
            music.stop();
            music.dispose();
            music = null;
        }
        current = "";
        mix = 0;
    }

    @Override public void dispose() {
        clips = null;
        stopEffects();
        closeMusic();
        for (Sound sound : sounds.values()) sound.dispose();
        sounds.clear();
    }
}
