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
    public int sensitivity = 100, fov = 71, motion = 65, music = 65, effects = 85, quality = 2;
    public boolean zh = Locale.getDefault().getLanguage().equals("zh");
    public boolean ghost = true, guide = true, vsync = false, fullscreen, showFps, invert;
    public int lastMode=Session.SNOW, lastCourse;
    public boolean newProfile = true;

    public float radiansPerPixel() { return sensitivity * .0000205f; }
    public float cameraMotion() { return motion * .01f; }

    public void load(Path directory) {
        keys.reset();
        Path path = directory.resolve("settings.properties");
        Properties p = new Properties();
        if (!Files.isRegularFile(path)) return;
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            sensitivity = get(p, "sensitivity", 100, 15, 300);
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
            lastMode = get(p, "mode", Session.SNOW, 0, 2);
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
