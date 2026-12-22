package bell;

import bell.game.Cue;
import bell.game.Run;
import bell.render.CameraOffset;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.BufferUtils;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

import static com.badlogic.gdx.graphics.GL20.*;
import static bell.KeyRun.*;
import static org.lwjgl.glfw.GLFW.*;

/** Build a film from four released game replays. No desktop or audio is recorded. */
public final class KeysOnly extends Cutline {
    static final int WIDTH=1920,HEIGHT=1080,VW=1536,VH=864;
    private static final Set<Integer> STILLS=Set.of(0,95,155,252,340,448,761,1132,1432,1624,
            1740,1969,2035,2130,2402,2781,2908,3059,3060,3165,3339,3722,4000,4103,4394,4978,
            5116,5279,5280,5494,5705,5823,5920);
    private final CameraOffset eye=new CameraOffset();
    private final Path out;
    private final boolean proof;
    private final KeyRun[] shots=new KeyRun[ORDER.length];
    private final StringBuilder sounds=new StringBuilder();
    private final StringBuilder log=new StringBuilder("frame,world,step,advance,held,x,y,z,yaw,progress\n");
    private final StringBuilder hits=new StringBuilder("frame,world,step,event\n");
    private final ByteBuffer pixels=ByteBuffer.allocateDirect(WIDTH*HEIGHT*4);
    private final byte[] buffer=new byte[pixels.capacity()];
    private SpriteBatch batch;
    private KeyPanel labels;
    private FrameBuffer scene,film;
    private int frames,feet,id;
    private boolean complete;
    private Process encode;
    private OutputStream stream;

    private KeysOnly(Path folder,Path out,boolean proof)throws IOException{
        super(out.resolve("profile"),new Options(),true);
        this.out=out;
        this.proof=proof;
        for(int i=0;i<shots.length;i++)shots[i]=new KeyRun(folder,i);
        options.zh=true;
        options.quality=2;
        page=Page.PLAY;
        mode=ORDER[0]; level=0;
        game=shots[0].replay.session();
    }

    public static void main(String[] args)throws IOException{
        Locale.setDefault(Locale.ROOT);
        if(args.length!=2 && (args.length!=3 || !args[2].equals("--proof")))
            throw new IllegalArgumentException("KeysOnly LESSONS NEW_DIRECTORY [--proof]");
        var app=new KeysOnly(Path.of(args[0]).toAbsolutePath(),
                Files.createDirectory(Path.of(args[1]).toAbsolutePath()),args.length==3);
        var cfg=Launcher.configuration(app,true,true);
        cfg.setWindowedMode(960,540);
        cfg.setInitialVisible(false);
        cfg.disableAudio(true);
        new Lwjgl3Application(app,cfg);
        require(app.complete && app.frames==6000,"Interrupted capture");
        require(BufferUtils.getAllocatedBytesUnsafe()==0,"Undisposed native buffers");
        System.out.println("6000 frames verified. No OpenGL errors or tracked native buffers left.");
    }
    @Override protected void captureMouse(boolean enabled){}
    @Override public void resize(int w,int h){if(canvas!=null)canvas.resize(WIDTH,HEIGHT);}
    @Override public void create(){
        super.create();
        long window=((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle();
        require(glfwGetWindowAttrib(window,GLFW_VISIBLE)==GLFW_FALSE,"Window must be hidden");
        scene=new FrameBuffer(Pixmap.Format.RGBA8888,VW,VH,false);
        film=new FrameBuffer(Pixmap.Format.RGBA8888,WIDTH,HEIGHT,false);
        batch=new SpriteBatch();
        batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0,0,WIDTH,HEIGHT));
        batch.disableBlending();
        labels=new KeyPanel(canvas);
        try{
            Files.createDirectory(out.resolve("stills"));
            if(!proof){
                encode=new ProcessBuilder("ffmpeg","-v","error","-n","-f","rawvideo","-pix_fmt","rgba",
                    "-video_size",WIDTH+"x"+HEIGHT,"-framerate","60","-i","pipe:0",
                    "-vf","vflip,scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv420p",
                    "-color_range","tv","-colorspace","bt709","-color_primaries","bt709","-color_trc","bt709",
                    "-c:v","libx264","-threads","4","-preset","fast","-crf","17","-maxrate","7100k","-bufsize","14200k",
                    "-g","120","-force_key_frames","0,29,51,88","-movflags","+faststart",
                    out.resolve("master.mp4").toString()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
                stream=encode.getOutputStream();
            }
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    private void audio(String kind,String file,float gain){
        sounds.append(frames).append('\t').append(kind).append('\t').append(file)
                .append('\t').append(gain).append('\t').append(kind.equals("beat")&&id==3?12:0).append('\n');
    }
    private void start(KeyRun shot){
        mode=shot.mode;
        game=shot.replay.session();
        level=0;
        feet=0;
        age=clock=0;
        hud.reset();
        eye.reset();
        renderer.seek(game,options);
        audio("beat",Soundtrack.stageMusic(mode,level),.48f);
    }
    private void simulate(KeyRun shot,int local){
        int from=shot.replay.tickNumber();
        while(shot.replay.tickNumber()<shot.time[local]){
            eye.beforeTick(game.player);
            shot.playStep(local);
            for(Cue cue:game.events){
                String name=Soundtrack.effect(cue,game,feet);
                if(cue.kind()==Cue.Kind.FOOT)feet++;
                if(!Gdx.files.internal("audio/"+name+".wav").exists())name=Soundtrack.name(0,cue.kind());
                audio("fx",name,Soundtrack.gain(cue.kind()));
                hits.append(frames).append(',').append(mode+1).append(',').append(shot.replay.tickNumber())
                    .append(',').append(cue.kind()).append('\n');
            }
            drainEvents();
        }
        int tick=shot.time[local];
        int change=tick-from;
        require(change==shot.advance(local) && change>=0 && change<=2,"Rate");
        if(local==0 || change>0){
            float dt=change*Run.STEP;
            age+=dt;
            clock+=dt;
            eye.sample(game.player,0);
            renderer.draw(game,options,null,dt,eye,scene);
            scene.begin();
            canvas.resize(VW,VH);canvas.begin();
            hud.draw(this,renderer.camera,dt);
            canvas.end();scene.end();
        }
        var p=game.player;
        log.append(frames).append(',').append(mode+1).append(',').append(tick).append(',').append(change)
            .append(',').append(shot.forFrame(local)==0?"-":shot.names[tick]).append(',')
            .append(p.x).append(',').append(p.y).append(',').append(p.z).append(',').append(p.yaw)
            .append(',').append(shot.count).append('\n');
    }
    private void composite(KeyRun shot,int local)throws IOException{
        film.begin();
        Gdx.gl.glClearColor(.045f,.045f,.08f,1);
        Gdx.gl.glClear(GL_COLOR_BUFFER_BIT);
        batch.begin();
        batch.draw(scene.getColorBufferTexture(),0,HEIGHT-VH,VW,VH,0,0,1,1);
        batch.end();
        canvas.resize(WIDTH,HEIGHT);
        labels.paint(shot,local);
        if(STILLS.contains(frames)){
            Pixmap shotImage=Pixmap.createFromFrameBuffer(0,0,WIDTH,HEIGHT);
            Path dest=out.resolve("stills/"+frames+".png");
            try{PixmapIO.writePNG(Gdx.files.absolute(dest.toString()),shotImage,2,true);}
            finally{shotImage.dispose();}
        }
        if(!proof){
            pixels.clear();
            Gdx.gl.glPixelStorei(GL_PACK_ALIGNMENT,1);
            Gdx.gl.glReadPixels(0,0,WIDTH,HEIGHT,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
            pixels.rewind().get(buffer);
            stream.write(buffer);
        }
        film.end();
        require(Gdx.gl.glGetError()==GL_NO_ERROR,"OpenGL at "+frames);
    }
    @Override public void render(){
        if(complete)return;
        try{
            KeyRun shot=shots[id];
            int local=frames-shot.offset;
            if(local==0)start(shot);
            simulate(shot,local);
            composite(shot,local);
            if(++frames!=END[id])return;
            shot.verify();
            if(++id<shots.length)return;
            if(!proof){
                stream.close();
                require(encode.waitFor()==0,"Encoding failed");
            }
            audio("end","-",0);
            Files.writeString(out.resolve("audio.tsv"),sounds);
            Files.writeString(out.resolve("frames.csv"),log);
            Files.writeString(out.resolve("events.csv"),hits);
            complete=true;
            Gdx.app.exit();
        }catch(InterruptedException ex){
            Thread.currentThread().interrupt();throw new IllegalStateException("Encoding interrupted",ex);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    @Override public void dispose(){
        if(encode!=null&&encode.isAlive())encode.destroy();
        if(batch!=null)batch.dispose();
        if(film!=null)film.dispose();
        if(scene!=null)scene.dispose();
        super.dispose();
    }
}
