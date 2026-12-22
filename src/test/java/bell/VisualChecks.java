package bell;

import bell.game.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import java.io.IOException;
import java.nio.file.*;

/** Real OpenGL render checks. Never opens a visible window, grabs the mouse, writes
 * the player's records, plays audio or needs desktop automation. */
public final class VisualChecks extends Cutline {
    private final Path output;
    private final boolean all;
    private int count;
    private boolean complete;

    private VisualChecks(Path profile,Path output,boolean all){
        super(profile,new Options(),true);
        this.output=output;
        this.all=all;
    }
    @Override protected void captureMouse(boolean capture) {}

    public static void main(String[] args) throws IOException {
        Path output=args.length>0?Path.of(args[0]):null;
        if(output!=null) Files.createDirectories(output);
        int w=args.length>1?Integer.parseInt(args[1]):1440;
        int h=args.length>2?Integer.parseInt(args[2]):810;
        Path home=Files.createTempDirectory("cutline-preview");
        try {
            VisualChecks test=new VisualChecks(home,output,args.length<4||!args[3].equals("--quick"));
            var config=Launcher.configuration(test,true,true);
            config.setWindowedMode(w,h);
            new Lwjgl3Application(test,config);
            if(!test.complete) throw new AssertionError("Premature exit");
        } finally {
            for(int mode=0;mode<Catalog.MODES;mode++) for(int i=0;i<Catalog.COUNTS[mode];i++)
                Files.deleteIfExists(home.resolve("times/race-"+(mode*100+i)+".bin"));
            Files.deleteIfExists(home.resolve("times"));
            Files.deleteIfExists(home.resolve("settings.properties"));
            Files.deleteIfExists(home);
        }
    }

    private void shot(String name) {
        display(1/60f);
        int err=Gdx.gl.glGetError();
        if(err!=GL20.GL_NO_ERROR) throw new AssertionError("GL error "+err+" at "+name);
        if(output!=null) {
            int w=Gdx.graphics.getBackBufferWidth(),h=Gdx.graphics.getBackBufferHeight();
            Pixmap pixmap=Pixmap.createFromFrameBuffer(0,0,w,h);
            PixmapIO.writePNG(Gdx.files.absolute(output.resolve(name+".png").toAbsolutePath().toString()),pixmap,2,true);
            pixmap.dispose();
        }
        count++;
    }

    private void screens(){
        for(int locale=0;locale<2;locale++){
            options.zh=locale==0;
            String prefix=(options.zh?"zh-":"en-");
            mode=1;
            screen(Page.HOME,1);
            age=1;
            shot(prefix+"home");
            if(menu.hit(800,450)!=1)throw new AssertionError("Home target missing");
            for(int i=0;i<3;i++){
                selectCampaign(i);
                age=1;
                shot(prefix+"courses-"+i);
                screen(Page.HELP,0);
                shot(prefix+"help-"+i);
            }
            screen(Page.SETTINGS,0);
            shot(prefix+"settings");
            screen(Page.QUIT,0);
            shot(prefix+"quit");
        }
    }

    private void course(int m,int i) {
        options.zh=i%2==0;
        String id="race-"+m+(i+1);
        start(m,i,false);
        age=1;
        shot(id+"-start");
        if(i==0){
            pauseGame();
            shot(id+"-pause");
            resumeGame();
            if(m==0){
                tab=true;
                shot(id+"-map");
                tab=false;
            }
        }
        DemoRuns.visit(m,i,s->{
            game=s;
            int tick=s.bell==null?s.other.ticks:s.bell.ticks;
            drainEvents();
            if(tick%6==0){
                if(tick==210 || (all && tick==612))shot(id+"-t"+tick);
                else if(all || tick<230) display(6*Run.STEP);
            }
        });
        if(game.state()!=Run.State.CLEARED)throw new AssertionError("Unfinished "+id);
        finish();
        age=1;
        shot(id+"-clear");
        start(m,i,true);
        if(previous==null || previous.time()<=0) throw new AssertionError("No PB on retry");
        Commands movement=new Commands();
        movement.forward=1;
        advance(.25,movement);
        if(Math.abs(game.time()-.25)>1e-6) throw new AssertionError("Race clock");
        if(i==0) shot(id+"-retry");
    }

    @Override public void render() {
        if(complete)return;
        System.out.println("OpenGL renderer: "+Gdx.gl.glGetString(GL20.GL_RENDERER));
        screens();
        for(int m=0;m<3;m++) for(int i=0;i<(all?Catalog.COUNTS[m]:1);i++) course(m,i);
        options.zh=true;
        mode=1;
        screen(Page.HOME,1);
        shot("completed");
        if(scores.finished()!=(all?Catalog.TOTAL:3)) throw new AssertionError("Missing results");
        System.out.println("Verified "+count+" views at "+Gdx.graphics.getWidth()+"x"+Gdx.graphics.getHeight());
        complete=true;
        Gdx.app.exit();
    }
}
