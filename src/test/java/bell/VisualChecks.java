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
    private boolean complete,menusChecked;
    private int world,stage;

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
                Files.deleteIfExists(home.resolve("times/"+Catalog.recordName(mode*100+i)+".bin"));
            Files.deleteIfExists(home.resolve("times"));
            Files.deleteIfExists(home.resolve("settings.properties"));
            Files.deleteIfExists(home.resolve(ScoreLock.FILE));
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
            mode=Session.DEPTHS;
            screen(Page.TITLE_SCREEN,0);
            shot(prefix+"title");
            if(menu.hit(210,594)!=0)throw new AssertionError("Dungeon unavailable");
            mode=1;
            screen(Page.HOME,1);
            age=1;
            shot(prefix+"home");
            if(menu.hit(800,450)!=1)throw new AssertionError("Home target missing");
            for(int i=0;i<Catalog.MODES;i++){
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

    /** Exercise odd and even viewport centres. A subpixel-size reticle can
     * vanish entirely when the aim point lies between four pixel centres. */
    private void smallReticles() {
        int quality=options.quality, checks=0;
        boolean guide=options.guide;
        options.guide=false;
        for(int m=0;m<Catalog.MODES;m++) {
            start(m,0,false);
            for(int q=0;q<3;q++) {
                options.quality=q;
                renderer.draw(game,options,null,0);
                for(int[] size:new int[][]{{720,405},{720,406},{721,406},{760,428},{960,540}}) {
                    int w=size[0],h=size[1];
                    canvas.resize(w,h);
                    Gdx.gl.glViewport(0,0,w,h);
                    Gdx.gl.glClearColor(0,0,0,1);
                    Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
                    canvas.begin();
                    hud.draw(this,renderer.camera,0);
                    canvas.end();
                    Pixmap pixels=Pixmap.createFromFrameBuffer(w/2-12,h/2-12,24,24);
                    int lit=0;
                    for(int x=-12;x<12;x++)for(int y=-12;y<12;y++){
                        int color=pixels.getPixel(x+12,y+12);
                        if(((color>>>16)&255)<224 || ((color>>>8)&255)<200)continue;
                        if(x>=-1 && x<=1 && y>=-1 && y<=1) lit|=1;
                        if(x>=2)lit|=2;
                        if(x<=-2)lit|=4;
                        if(y>=2)lit|=8;
                        if(y<=-2)lit|=16;
                    }
                    pixels.dispose();
                    if(lit!=31)throw new AssertionError("Reticle missing at "+w+"x"+h+" mode="+m+" quality="+q);
                    checks++;
                }
            }
        }
        Gdx.gl.glViewport(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        canvas.resize();
        options.quality=quality;
        options.guide=guide;
        System.out.println("Verified "+checks+" small-window reticles.");
    }

    /** The first drone is directly ahead. Pitching past it must show a
     * vertical arrow without leaving a false horizontal cue on either edge. */
    private void guideDirections(){
        int fov=options.fov,checks=0;
        boolean guide=options.guide;
        start(Session.SNOW,0,false);
        int target=game.other.guideMarkers().get(0).rgb();
        float[][] aims={{0,-1f},{0,1.1f},{1.52f,0},{-1.52f,0}};
        String[] sides={"up","down","left","right"};
        float[][] sample={{800,canvas.top+114},{800,canvas.bottom-264},
                {canvas.left+55,450},{canvas.right-55,450}};
        for(int degrees:new int[]{55,71,95}){
            options.fov=degrees;
            for(int i=0;i<aims.length;i++){
                game.player.yaw=aims[i][0];
                game.player.pitch=aims[i][1];
                renderer.draw(game,options,null,0);
                for(boolean visible:new boolean[]{true,false}){
                    options.guide=visible;
                    Gdx.gl.glClearColor(0,0,0,1);
                    Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
                    canvas.begin();
                    hud.draw(this,renderer.camera,0);
                    canvas.end();
                    for(int j=0;j<sample.length;j++){
                        int x=Math.round((sample[j][0]-canvas.left)*Gdx.graphics.getBackBufferWidth()/canvas.span);
                        int y=Math.round((canvas.bottom-sample[j][1])*Gdx.graphics.getBackBufferHeight()/canvas.height);
                        Pixmap pixels=Pixmap.createFromFrameBuffer(x-9,y-9,18,18);
                        int lit=0;
                        for(int u=0;u<18;u++)for(int v=0;v<18;v++){
                            int rgb=pixels.getPixel(u,v)>>>8;
                            if((rgb&0xfcfcfc)==(target&0xfcfcfc))lit++;
                        }
                        pixels.dispose();
                        if((lit>3)!=(visible && i==j))
                            throw new AssertionError("Arrow "+sides[j]+" looking for "+sides[i]+" fov="+degrees+
                                    " guide="+visible+" pixels="+lit);
                    }
                    checks++;
                }
                if(output!=null && degrees==71){
                    options.guide=true;
                    shot("bearing-"+sides[i]);
                }
            }
        }
        options.fov=fov;
        options.guide=guide;
        System.out.println("Verified "+checks+" off-screen directions and guide toggles.");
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
            tab=true;
            shot(id+"-map");
            tab=false;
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
        // Give the desktop backend a chance to swap and process native
        // messages between courses instead of monopolising one update.
        if(!menusChecked){
            System.out.println("OpenGL renderer: "+Gdx.gl.glGetString(GL20.GL_RENDERER));
            smallReticles();
            guideDirections();
            screens();
            menusChecked=true;
            return;
        }
        if(world<Catalog.MODES){
            course(world,stage);
            Gdx.gl.glFinish();
            if(++stage>=(all?Catalog.COUNTS[world]:1)){stage=0;world++;}
            return;
        }
        options.zh=true;
        mode=1;
        screen(Page.HOME,1);
        shot("completed");
        Gdx.gl.glFinish();
        if(scores.finished()!=(all?Catalog.TOTAL:Catalog.MODES)) throw new AssertionError("Missing results");
        System.out.println("Verified "+count+" views at "+Gdx.graphics.getWidth()+"x"+Gdx.graphics.getHeight());
        complete=true;
        Gdx.app.exit();
    }
}
