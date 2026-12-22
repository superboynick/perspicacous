package bell;

import bell.game.Cue;
import bell.game.Run;
import bell.render.CameraOffset;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.EnumSet;

import static bell.Session.*;
import static bell.OpeningInput.*;
import static com.badlogic.gdx.graphics.GL20.*;

/** Silent film capture. Only the release game's own framebuffers are read. */
public final class FirstMoves extends Cutline {
    static final int[] START={0,480,1080,2100};
    static final int TURN=568, STRAIGHT=932, STOP=944;
    private static final int WIDTH=1600, HEIGHT=900;

    private final Path out;
    private final StringBuilder events=new StringBuilder();
    private final StringBuilder frames=new StringBuilder("frame,world,tick,mask,advance,score\n");
    private final ByteBuffer raw=ByteBuffer.allocateDirect(WIDTH*HEIGHT*4);
    private final byte[] bytes=new byte[raw.capacity()];
    private final CameraOffset eye=new CameraOffset();
    private final EnumSet<Cue.Kind> seen=EnumSet.noneOf(Cue.Kind.class);
    private final OpeningInput keys;
    private Process ffmpeg;
    private OutputStream pipe;
    private FrameBuffer scene, film;
    private SpriteBatch composite;
    private MovesLayout layout;
    private int frame, tick, feet;
    private boolean done;

    private FirstMoves(Path out) {
        super(out.resolve("profile"),new Options(),true);
        this.out=out;
        options.zh=true;
        options.quality=2;
        page=Page.PLAY;
        mode=level=0;
        keys=new OpeningInput(options);
    }

    public static void main(String[] args) throws IOException {
        if(args.length!=1)throw new IllegalArgumentException("Use a new output directory");
        var app=new FirstMoves(Files.createDirectory(Path.of(args[0]).toAbsolutePath()));
        var cfg=Launcher.configuration(app,true,true);
        cfg.setWindowedMode(960,540);
        new Lwjgl3Application(app,cfg);
        if(!app.done)throw new IOException("Capture interrupted");
    }

    @Override protected void captureMouse(boolean capture) {}

    @Override public void resize(int w,int h) {
        if(canvas!=null)canvas.resize(WIDTH,HEIGHT);
    }

    @Override public void create() {
        super.create();
        scene=new FrameBuffer(Pixmap.Format.RGBA8888,1280,720,false);
        film=new FrameBuffer(Pixmap.Format.RGBA8888,WIDTH,HEIGHT,false);
        composite=new SpriteBatch();
        composite.setProjectionMatrix(new Matrix4().setToOrtho2D(0,0,WIDTH,HEIGHT));
        composite.disableBlending();
        layout=new MovesLayout(canvas);
        canvas.resize(WIDTH,HEIGHT);
        try {
            ffmpeg=new ProcessBuilder("ffmpeg","-v","error","-n","-f","rawvideo",
                    "-pixel_format","rgba","-video_size",WIDTH+"x"+HEIGHT,"-framerate","60","-i","pipe:0",
                    "-vf","vflip,scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv420p",
                    "-color_range","tv","-colorspace","bt709","-color_primaries","bt709","-color_trc","bt709",
                    "-c:v","libx264","-threads","4","-preset","veryfast","-crf","14","-movflags","+faststart",
                    out.resolve("master.mp4").toString()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            pipe=ffmpeg.getOutputStream();
        } catch(IOException error){throw new UncheckedIOException(error);}
    }

    private void audio(String kind,String name,float gain){
        events.append(frame).append('\t').append(kind).append('\t').append(name)
                .append('\t').append(gain).append("\t0\n");
    }

    private void start(){
        tick=feet=0;
        age=clock=0;
        game=Catalog.start(mode,0);
        seen.clear();
        eye.reset();
        hud.reset();
        renderer.seek(game,options);
        keys.reset();
        audio("beat",Soundtrack.stageMusic(mode,level),.45f);
    }

    // The clock is the sum of real simulation steps. Pauses repeat a texture.
    static int timeAt(int mode,int f){
        int t=f-120;
        if(t<0)return 0;
        if(mode==BELL) return t<200 ? Math.min(23,1+t/4) : Math.min(118,24+t-200);
        if(mode==SNOW){
            if(t<140)return Math.min(41,1+t/2);
            if(t<260)return Math.min(66,42+(t-140)/2);
            return Math.min(178,67+(t-260)/2);
        }
        if(t<380)return Math.min(550,2*(t+1));
        if(t<660)return Math.min(914,552+2*(t-380));
        if(t<720)return Math.min(934,916+2*(t-660));
        return Math.min(1112,936+2*(t-720));
    }

    private int mask(){
        if(mode==BELL)return tick<24?F|G:0;
        if(mode==SNOW)return tick<148?W|G:0;
        if(tick<TURN)return W|SPACE;
        if(tick<STRAIGHT)return W|D;
        return tick<STOP?W:0;
    }

    private void step(){
        if((tick&1)==0)keys.read(game,mask(),2);
        eye.beforeTick(game.player);
        keys.step(game);
        tick++;
        if(Math.round(game.time()*120)!=tick || game.ended())throw new AssertionError("Clock "+tick);
        for(Cue cue:game.events){
            var kind=cue.kind();
            String clip=Soundtrack.effect(cue,game,feet);
            if(kind==Cue.Kind.FOOT)feet++;
            if(!Gdx.files.internal("audio/"+clip+".wav").exists())clip=Soundtrack.name(0,kind);
            audio("fx",clip,Soundtrack.gain(kind));
            if(seen.add(kind))System.out.printf("World %d  frame %d  step %d  %s%n",mode+1,frame,tick,kind);
        }
        drainEvents();
    }

    private void verify(){
        int[] expected=switch(mode){
            case BELL->new int[]{23};
            case SNOW->new int[]{41};
            default->new int[]{234,549,913};
        };
        var splits=game.trace.splits;
        if(splits.size()!=expected.length)throw new AssertionError("Objective count");
        for(int i=0;i<splits.size();i++)
            if(Math.round(splits.get(i).time()*120)!=expected[i])throw new AssertionError(splits.toString());
        if(mode==BELL && (game.bell.shots!=2 || game.bell.grapples!=1))throw new AssertionError("Hook");
        if(mode==SNOW && !seen.containsAll(EnumSet.of(Cue.Kind.BOOST,Cue.Kind.JUMP,Cue.Kind.LAND)))
            throw new AssertionError("Vault");
        if(mode==PORT && (!game.player.grounded || game.player.speed>.01f))throw new AssertionError("Braking");
    }

    @Override public void render(){
        if(done)return;
        int local=frame-START[mode];
        if(local==0)start();
        int before=tick, target=timeAt(mode,local);
        while(tick<target)step();
        if(tick!=target)throw new AssertionError("Schedule");
        int advance=tick-before;
        if(local==0 || advance>0){
            float dt=advance*Run.STEP;
            eye.sample(game.player,0);
            age+=dt;
            clock+=dt;
            renderer.draw(game,options,null,dt,eye,scene);
            scene.begin();
            canvas.resize(1280,720);
            canvas.begin();
            hud.draw(this,renderer.camera,dt);
            canvas.end();
            scene.end();
        }
        frames.append(frame).append(',').append(mode+1).append(',').append(tick).append(',')
                .append(keys.held()).append(',').append(advance).append(',').append(game.trace.splits.size()).append('\n');
        film.begin();
        Gdx.gl.glClearColor(.06f,.06f,.1f,1);
        Gdx.gl.glClear(GL_COLOR_BUFFER_BIT);
        composite.begin();
        composite.draw(scene.getColorBufferTexture(),0,180,1280,720,0,0,1,1);
        composite.end();
        canvas.resize(WIDTH,HEIGHT);
        layout.draw(mode,local,tick,keys.held());
        raw.clear();
        Gdx.gl.glPixelStorei(GL_PACK_ALIGNMENT,1);
        Gdx.gl.glReadPixels(0,0,WIDTH,HEIGHT,GL_RGBA,GL_UNSIGNED_BYTE,raw);
        film.end();
        if(Gdx.gl.glGetError()!=GL_NO_ERROR)throw new AssertionError("OpenGL "+frame);
        raw.rewind().get(bytes);
        try {
            pipe.write(bytes);
            if(++frame!=START[mode+1])return;
            verify();
            if(++mode<3)return;
            pipe.close();
            if(ffmpeg.waitFor()!=0)throw new IOException("FFmpeg failed");
            audio("end","-",0);
            Files.writeString(out.resolve("master.tsv"),events,StandardOpenOption.CREATE_NEW);
            Files.writeString(out.resolve("frames.csv"),frames,StandardOpenOption.CREATE_NEW);
            System.out.println("Verified "+frame+" frames");
            done=true;
            Gdx.app.exit();
        }catch(IOException error){throw new UncheckedIOException(error);}
        catch(InterruptedException error){Thread.currentThread().interrupt();throw new IllegalStateException(error);}
    }

    @Override public void dispose(){
        if(scene!=null)scene.dispose();
        if(film!=null)film.dispose();
        if(composite!=null)composite.dispose();
        if(ffmpeg!=null && ffmpeg.isAlive())ffmpeg.destroy();
        super.dispose();
    }
}
