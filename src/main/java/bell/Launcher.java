package bell;

import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.Graphics;

import java.nio.file.Path;

/** Windows, Linux and macOS desktop entry point. */
public final class Launcher {
    private Launcher() {}
    public static void main(String[] args) {
        Path home=Path.of(System.getProperty("user.home"),".cutline");
        Options settings=new Options();
        settings.load(home);
        boolean silent=false;
        for(String arg:args) {
            if (arg.equals("--mute")) silent=true;
            if (arg.equals("--windowed")) settings.fullscreen=false;
            if (arg.equals("--zh")) settings.zh=true;
            if (arg.equals("--en")) settings.zh=false;
        }
        Cutline app=new Cutline(home,settings,silent);
        new Lwjgl3Application(app,configuration(app,false,silent));
    }

    public static Lwjgl3ApplicationConfiguration configuration(Cutline app,boolean hidden,boolean silent) {
        Lwjgl3ApplicationConfiguration config=new Lwjgl3ApplicationConfiguration();
        config.setTitle("CUTLINE  /  Three races against time");
        config.setWindowSizeLimits(720,405,-1,-1);
        config.setResizable(true);
        config.setInitialVisible(!hidden);
        config.setWindowListener(new Lwjgl3WindowAdapter() {
            @Override public void focusLost() { app.focus(false); }
            @Override public void focusGained() { app.focus(true); }
        });
        Graphics.DisplayMode desktop=Lwjgl3ApplicationConfiguration.getDisplayMode();
        int width=windowWidth(desktop);
        if(!hidden && app.options.fullscreen) config.setFullscreenMode(desktop);
        else config.setWindowedMode(width,width*9/16);
        config.useVsync(!hidden && app.options.vsync);
        config.setForegroundFPS(hidden ? 0 : 240);
        config.setIdleFPS(30);
        config.disableAudio(silent);
        config.setAudioConfig(32,512,9);
        config.setBackBufferConfig(8,8,8,8,24,0,0);
        return config;
    }

    static int windowWidth(Graphics.DisplayMode mode) {
        int width=Math.min(1600,Math.min(mode.width-96,(mode.height-116)*16/9));
        return Math.max(720,width/16*16);
    }
}
