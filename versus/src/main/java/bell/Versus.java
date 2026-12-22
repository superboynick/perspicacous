package bell;

import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

/** Run alongside CUTLINE. The game settings, personal bests and hand-made
 * workshop maps of an existing installation are never opened for writing. */
public final class Versus {
    private Versus(){}

    public static void main(String[] args) {
        if(Arrays.asList(args).contains("--check")){
            TwinCheck.check();
            return;
        }
        Path root=Path.of(System.getProperty("user.home"),".cutline","versus");
        Options options=defaults();
        options.load(root);
        // The two hotkey banks must stay independent of the solo remapping.
        options.keys.reset();
        boolean silent=false;
        for(String arg:args){
            if(arg.equals("--mute"))silent=true;
            if(arg.equals("--zh"))options.zh=true;
            if(arg.equals("--en"))options.zh=false;
            if(arg.equals("--windowed"))options.fullscreen=false;
        }
        TwinDesk app=new TwinDesk(root,options,silent);
        String[] incoming=Arrays.stream(args).filter(s->s.toLowerCase(Locale.ROOT).endsWith(".ctape"))
                .toArray(String[]::new);
        if(incoming.length>0)app.drop(incoming);
        new Lwjgl3Application(app,configuration(app,false,silent));
    }

    static Options defaults(){
        Options options=new Options();
        options.lastMode=Session.PORT;
        options.motion=45;
        options.quality=1;
        options.music=54;
        options.effects=76;
        return options;
    }

    static Lwjgl3ApplicationConfiguration configuration(TwinDesk app,boolean hidden,boolean silent){
        Lwjgl3ApplicationConfiguration c=new Lwjgl3ApplicationConfiguration();
        c.setTitle("CUTLINE   /   VERSUS");
        c.setWindowIcon("versus/icons/mark16.png","versus/icons/mark32.png","versus/icons/mark48.png",
                "versus/icons/mark64.png","versus/icons/mark128.png","versus/icons/mark256.png");
        c.setInitialVisible(!hidden);
        c.setWindowSizeLimits(800,450,-1,-1);
        c.setResizable(true);
        c.setWindowListener(new Lwjgl3WindowAdapter(){
            @Override public void focusLost(){app.focus(false);}
            @Override public void focusGained(){app.focus(true);}
            @Override public void filesDropped(String[] names){app.drop(names);}
        });
        Graphics.DisplayMode desktop=Lwjgl3ApplicationConfiguration.getDisplayMode();
        int width=Math.max(800,Launcher.windowWidth(desktop));
        if(!hidden&&app.options.fullscreen)c.setFullscreenMode(desktop);
        else c.setWindowedMode(width,width*9/16);
        c.useVsync(!hidden&&app.options.vsync);
        c.setForegroundFPS(hidden?0:240);
        c.setIdleFPS(30);
        c.disableAudio(silent);
        c.setAudioConfig(40,512,9);
        c.setBackBufferConfig(8,8,8,8,24,0,0);
        return c;
    }
}
