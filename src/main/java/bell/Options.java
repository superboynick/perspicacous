package bell;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/** Settings use a simple text file so they can be reset without erasing race records. */
public final class Options {
    public final KeyLayout keys = new KeyLayout();
    public static final int DEFAULT_SENSITIVITY = 33;
    private static final int MIN_SENSITIVITY = 0, MAX_SENSITIVITY = 100;
    public int sensitivity = DEFAULT_SENSITIVITY, fov = 71, motion = 65, music = 65, effects = 85, quality = 2;
    public boolean zh = Locale.getDefault().getLanguage().equals("zh");
    public boolean ghost = true, guide = true, vsync = false, fullscreen, showFps, invert;
    public int lastMode=Session.BELL, lastCourse;
    public boolean newProfile = true;

    // The entire slider spans 0 to the former minimum of 15%.
    public float radiansPerPixel() { return sensitivityPosition() * (15 * .0000205f); }
    public float sensitivityPosition() { return sensitivity / (float)MAX_SENSITIVITY; }

    void setSensitivityPosition(float position) {
        sensitivity = Math.round(Math.min(1, Math.max(0, position)) * MAX_SENSITIVITY);
    }

    void adjustSensitivity(int direction) {
        sensitivity = Math.max(MIN_SENSITIVITY, Math.min(MAX_SENSITIVITY, sensitivity + direction));
    }

    public float cameraMotion() { return motion * .01f; }

    public void load(Path directory) {
        keys.reset();
        Path path = directory.resolve("settings.properties");
        Properties p = new Properties();
        if (!Files.isRegularFile(path)) return;
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            // Old profiles bottomed out at 15, which was too fast even at minimum.
            // Preserve any finer value set by hand or in the short-lived low-speed build.
            if ("2".equals(p.getProperty("sensitivityScale"))) {
                sensitivity = get(p, "sensitivity", DEFAULT_SENSITIVITY, MIN_SENSITIVITY, MAX_SENSITIVITY);
            } else {
                int old = get(p, "sensitivity", 15, 0, 300);
                sensitivity = old < 15 ? Math.round(old * (100f / 15)) : DEFAULT_SENSITIVITY;
            }
            fov = get(p, "fov", 71, 55, 95);
            motion = get(p, "motion", 65, 0, 100);
            music = get(p, "music", 65, 0, 100);
            effects = get(p, "effects", 85, 0, 100);
            quality = get(p, "quality", 2, 0, 2);
            zh = get(p, "zh", zh);
            ghost = get(p, "ghost", true);
            guide = get(p, "guide", true);
            vsync = get(p, "vsync", false);
            fullscreen = get(p, "fullscreen", false);
            showFps = get(p, "showFps", false);
            invert = get(p, "invert", false);
            lastMode = get(p, "mode", Session.BELL, 0, 2);
            lastCourse = get(p, "course", 0, 0, 5);
            keys.load(p);
            newProfile = false;
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Could not open settings. " + e.getMessage());
        }
    }

    private static int get(Properties p, String key, int defaultValue, int low, int high) {
        try { return Math.max(low, Math.min(high, Integer.parseInt(p.getProperty(key, "")))); }
        catch (NumberFormatException ignored) { return defaultValue; }
    }
    private static boolean get(Properties p, String key, boolean fallback) {
        return Boolean.parseBoolean(p.getProperty(key, Boolean.toString(fallback)));
    }

    public boolean save(Path directory) {
        Properties p = new Properties();
        p.setProperty("sensitivityScale", "2");
        p.setProperty("sensitivity", "" + sensitivity);
        p.setProperty("fov", "" + fov);
        p.setProperty("motion", "" + motion);
        p.setProperty("music", "" + music);
        p.setProperty("effects", "" + effects);
        p.setProperty("quality", "" + quality);
        p.setProperty("zh", "" + zh);
        p.setProperty("ghost", "" + ghost);
        p.setProperty("guide", "" + guide);
        p.setProperty("vsync", "" + vsync);
        p.setProperty("fullscreen", "" + fullscreen);
        p.setProperty("showFps", "" + showFps);
        p.setProperty("invert", "" + invert);
        p.setProperty("mode", "" + lastMode);
        p.setProperty("course", "" + lastCourse);
        keys.save(p);
        try {
            Files.createDirectories(directory);
            try (OutputStream out = Files.newOutputStream(directory.resolve("settings.properties"))) {
                p.store(out, "CUTLINE");
            }
            return true;
        } catch (IOException e) {
            System.err.println("Cannot save settings. " + e.getMessage());
            return false;
        }
    }
}
