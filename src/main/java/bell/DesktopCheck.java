package bell;

import bell.game.Commands;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.GL20;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** A self-test for a packaged copy. This path never touches the player's files
 * or pointer. Run CUTLINE.exe --check and inspect the process exit code. */
final class DesktopCheck extends Cutline {
    private boolean done;
    private DesktopCheck(Path test) { super(test,new Options(),true); }
    @Override protected void captureMouse(boolean capture) {}

    static void verify() throws IOException {
        Path root=Files.createTempDirectory("cutline-startup-");
        try {
            DesktopCheck check=new DesktopCheck(root);
            var config=Launcher.configuration(check,true,true);
            config.setWindowedMode(960,540);
            new Lwjgl3Application(check,config);
            if(!check.done) throw new IllegalStateException("Incomplete rendering check");
        } finally {
            Files.deleteIfExists(root.resolve("settings.properties"));
            Files.deleteIfExists(root);
        }
    }

    @Override public void render() {
        if(done) return;
        System.out.println("CUTLINE / "+Gdx.gl.glGetString(GL20.GL_RENDERER));
        options.zh=true;
        display(1/60f);
        for(int m=0;m<Catalog.MODES;m++) {
            options.zh=!options.zh;
            selectCampaign(m);
            display(1/60f);
            for(int i=0;i<Catalog.COUNTS[m];i++){
                start(m,i,false);
                display(1/60f);
                Commands input=new Commands();
                input.forward=1;
                input.jump=true;
                advance(.2,input);
                display(1/60f);
                int error=Gdx.gl.glGetError();
                if(error!=GL20.GL_NO_ERROR || game.time()<=0 || renderer.triangles()<20)
                    throw new IllegalStateException("Check failed at "+m+"/"+i+" with GL status "+error);
            }
        }
        System.out.println("OK / rendered "+Catalog.TOTAL+" courses");
        done=true;
        Gdx.app.exit();
    }
}
