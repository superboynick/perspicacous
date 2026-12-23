package bell;

import bell.game.Cue;
import bell.game.Run;
import bell.render.CameraOffset;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;

import static bell.Session.*;
import static com.badlogic.gdx.graphics.GL20.*;

/**
 * Offline 60 fps capture. The same pilots used for testing send ordinary
 * commands. Their tapes are played through the shipping game renderer and HUD.
 * No desktop recording, mouse capture, audio device or user profile is used.
 */
public final class Showreel extends Cutline {
    private record Clip(int world,int course,int start,int end,int slowStart,int slowEnd) {
        int frames(){return course<0?end:(end-start+slowEnd-slowStart)/2;}
        boolean slow(int tick){return tick>=slowStart && tick<slowEnd;}
    }
    private static Clip shot(int world,int course,int start,int end){
        return new Clip(world,course,start,end,0,0);
    }
    private static Clip chapter(int world){return shot(world,-1,0,96);}
    private static final Clip[] EDIT={
        shot(SNOW,3,1430,1802),
        chapter(SNOW),
        new Clip(SNOW,1,0,264,56,186),
        new Clip(SNOW,0,250,610,406,566),
        new Clip(SNOW,2,350,732,418,514),
        shot(SNOW,4,52,420),
        chapter(BELL),
        shot(BELL,4,0,504),
        shot(BELL,2,420,736),
        shot(BELL,5,1376,1876),
        shot(BELL,3,2012,2372),
        chapter(PORT),
        shot(PORT,2,1420,1920),
        shot(PORT,5,544,1244),
        shot(PORT,0,760,1360),
        shot(SNOW,3,1012,1364),
        shot(SNOW,4,1554,1962),
        shot(SNOW,5,1398,1866),
        shot(SNOW,5,1964,2324),
        shot(-1,-1,0,192)
    };

    private final Path movie, sheet;
    private static final int READY_FRAMES=90,RESULT_FRAMES=150;
    private final Clip trial;
    private final int totalFrames;
    private final CameraOffset eye=new CameraOffset();
    private final StringBuilder score=new StringBuilder();
    private final HashMap<Integer,Tape> tapes=new HashMap<>();
    private final int w,h;
    private final boolean draft;
    private Process encoder;
    private OutputStream stream;
    private FrameBuffer output;
    private ByteBuffer image;
    private byte[] pixels;
    private int clip,frame,at,tick,feet;
    private Tape.Player take;
    private ReelCards cards;
    private boolean complete;

    private Showreel(Path folder,int width,String course) {
        super(folder.resolve("profile"),new Options(),true);
        movie=folder.resolve("cutline.mp4");
        sheet=folder.resolve("cutline.tsv");
        w=width; h=width*9/16;
        draft=w<1440;
        options.quality=draft?1:2;
        options.zh=true;
        if(course==null){
            trial=null;
            totalFrames=4080;
        }else{
            Tape guide;
            if(course.startsWith("well-")){
                String name=course.substring("well-".length()).toUpperCase(java.util.Locale.ROOT);
                guide=DepthPilot.record(WellRoute.valueOf(name));
            }else{
                if(!course.matches("[1-3]-[1-6]|4-1"))
                    throw new IllegalArgumentException("Use world-course or well-route, e.g. 2-5 or well-fists");
                guide=GuideRuns.get(course.charAt(0)-'1',course.charAt(2)-'1');
            }
            if(guide==null)throw new IllegalArgumentException("Unavailable demonstration "+course);
            tapes.put(guide.key(),guide);
            trial=shot(guide.mode(),guide.index(),0,guide.ticks());
            int frames=(guide.ticks()+1)/2;
            if(guide.mode()==DEPTHS){
                // Include the same variable-duration impact ticks as the live game.
                Tape.Player timer=guide.player();
                frames=0;
                while(!timer.finished()){timer.watch(1./60,null,null);frames++;}
                if(!timer.valid())throw new AssertionError("Invalid demonstration "+course);
            }
            totalFrames=READY_FRAMES+frames+RESULT_FRAMES;
        }
    }

    public static void main(String[] args)throws IOException {
        Path folder=Path.of(args.length>0?args[0]:"build/reel").toAbsolutePath();
        Files.createDirectories(folder);
        int width=args.length>1?Integer.parseInt(args[1]):1920;
        if(width<736 || width%32!=0 || width>3840)
            throw new IllegalArgumentException("Use a width from 736 through 3840, divisible by 32.");
        Showreel reel=new Showreel(folder,width,args.length>2?args[2]:null);
        if(Files.exists(reel.movie)||Files.exists(reel.sheet))
            throw new IOException("Use a fresh output directory for each take.");
        var config=Launcher.configuration(reel,true,true);
        config.setWindowedMode(960,540);
        int cap=Integer.getInteger("cutline.captureFps",0);
        if(cap>0)config.setForegroundFPS(cap);
        new Lwjgl3Application(reel,config);
        if(!reel.complete)throw new IOException("Capture stopped before the last frame.");
    }

    @Override protected void captureMouse(boolean capture){}

    @Override public void resize(int width,int height) {
        if(canvas!=null)canvas.resize(w,h);
    }

    @Override public void create(){
        super.create();
        output=new FrameBuffer(Pixmap.Format.RGBA8888,w,h,false);
        canvas.resize(w,h);
        cards=new ReelCards(canvas);
        pixels=new byte[w*h*4];
        image=ByteBuffer.allocateDirect(pixels.length);
        try {
            encoder=new ProcessBuilder("ffmpeg","-loglevel","error","-n","-f","rawvideo",
                    "-pixel_format","rgba","-video_size",w+"x"+h,"-framerate","60","-i","pipe:0",
                    "-vf","vflip,scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv420p",
                    "-color_range","tv","-colorspace","bt709","-color_primaries","bt709","-color_trc","bt709",
                    "-c:v","libx264","-threads","4","-preset",draft?"veryfast":"fast",
                    "-crf",draft?"21":"17","-movflags","+faststart",movie.toString())
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            stream=encoder.getOutputStream();
        } catch(IOException e){throw new UncheckedIOException(e);}
    }

    private void sound(String type,String file,float gain,double seconds){
        score.append(frame).append('\t').append(type).append('\t').append(file)
                .append('\t').append(gain).append('\t').append(seconds).append('\n');
    }

    private void open(Clip cut){
        if(trial!=null){
            sound("beat",Soundtrack.stageMusic(cut.world,cut.course),.80f,0);
            sound("fx","ready",.65f,0);
        }else if(frame==0)sound("beat","avalanche",.81f,24*60./175);
        if(cut.course<0) {
            if(cut.world==SNOW) sound("fx","ready",.64f,0);
            if(cut.world==BELL){
                sound("beat","fury",.78f,32*60./168);
                sound("fx","bell",.55f,0);
            } else if(cut.world==PORT){
                sound("beat","redline",.84f,32*60./180);
                sound("fx","port_boost",.58f,0);
            } else if(cut.world==-1) {
                sound("cut","-",0,0);
                sound("fx","bell",.44f,0);
            }
            return;
        }
        if(clip>0 && EDIT[clip-1].world==PORT && cut.world==SNOW)
            sound("beat","avalanche",.85f,128*60./175);
        mode=cut.world;
        level=cut.course;
        Tape tape=tapes.computeIfAbsent(mode*100+level,key->TapeChecks.record(mode,level));
        if(cut.end>tape.ticks())throw new AssertionError("Clip exceeds course duration");
        take=tape.player();
        tick=Math.max(0,cut.start-72);
        take.seek(tick/(double)Run.HZ);
        game=take.session();
        age=clock=(float)game.time();
        page=Page.PLAY;
        renderer.seek(game,options);
        eye.reset();
        hud.reset();
        while(tick<cut.start){
            step(false);
            step(false);
            display(2*Run.STEP);
        }
    }

    private void step(boolean audible) {
        eye.beforeTick(game.player);
        if(!take.step())throw new AssertionError("Invalid input tape");
        eye.sample(game.player,0);
        afterStep(audible);
    }

    private void afterStep(boolean audible) {
        tick++;
        for(Cue cue:game.events){
            if(audible) {
                String id=Soundtrack.effect(cue,game,feet);
                if(cue.kind()==Cue.Kind.FOOT)feet++;
                if(!Gdx.files.internal("audio/"+id+".wav").exists())id=Soundtrack.name(0,cue.kind());
                if(mode==DEPTHS){
                    score.append(frame).append("\tfx\t").append(id).append('\t')
                            .append(Soundtrack.gain(cue,game.player)).append("\t0\t")
                            .append(Soundtrack.pan(cue,game.player)).append('\n');
                }else sound("fx",id,Soundtrack.gain(cue.kind()),0);
            }
        }
        drainEvents();
    }

    private void writeFrame() throws IOException {
        image.clear();
        Gdx.gl.glPixelStorei(GL_PACK_ALIGNMENT,1);
        Gdx.gl.glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,image);
        if(Gdx.gl.glGetError()!=GL_NO_ERROR)throw new IOException("OpenGL error at frame "+frame);
        image.rewind().get(pixels);
        stream.write(pixels);
    }

    @Override protected void display(float dt){
        age+=dt;
        clock+=dt;
        renderer.draw(game,options,null,dt,eye,output);
        output.begin();
        canvas.begin();
        if(page==Page.RESULTS)menu.draw(this);
        else hud.draw(this,renderer.camera,dt);
        canvas.end();
        output.end();
    }

    /** Run a whole guide in order, followed by the game's normal result
     * screen. Only the new capture directory can receive a score file. */
    private void drawTrial(){
        if(frame==0)open(trial);
        if(frame>=READY_FRAMES){
            if(!take.finished()){
                if(mode==DEPTHS) {
                    take.watch(1./60,s->eye.beforeTick(s.player),s->afterStep(true));
                    eye.sample(game.player,(take.time()-game.time())*Run.HZ);
                }else{
                    step(true);
                    if(!take.finished())step(true);
                }
            }else if(page==Page.PLAY){
                if(!take.valid() || tick!=trial.end || game.state()!=Run.State.CLEARED)
                    throw new AssertionError("Guide failed before the finish");
                if(mode==DEPTHS)finish(tapes.get(game.key()));
                else finish();
            }
        }
        display(1f/60f);
        output.begin();
    }

    private void drawEdit(){
        Clip cut=EDIT[clip];
        if(at==0){
            System.out.println("Take "+(clip+1)+" at frame "+frame);
            open(cut);
        }
        if(cut.course<0){
            output.begin();
            if(cut.world<0)cards.title(at,cut.frames());
            else cards.world(cut.world,at);
        } else {
            boolean slow=cut.slow(tick);
            step(true);
            if(!slow)step(true);
            display((slow?1:2)*Run.STEP);
            output.begin();
            if(slow)cards.halfSpeed();
        }
    }

    @Override public void render() {
        if(complete)return;
        if(trial==null)drawEdit();
        else drawTrial();
        try {
            writeFrame();
            output.end();
            frame++;
            if(trial==null && ++at==EDIT[clip].frames()){
                if(EDIT[clip].course>=0 && tick!=EDIT[clip].end)throw new AssertionError("Misaligned cut");
                clip++;
                at=0;
            }
            if(trial==null?clip==EDIT.length:frame==totalFrames){
                stream.close();
                if(encoder.waitFor()!=0)throw new IOException("FFmpeg failed");
                if(frame!=totalFrames || trial!=null && page!=Page.RESULTS)
                    throw new AssertionError("Check edit lengths");
                sound("end","-",0,0);
                Files.writeString(sheet,score);
                System.out.println("Captured "+frame+" frames to "+movie);
                complete=true;
                Gdx.app.exit();
            }
        } catch(IOException e){throw new UncheckedIOException(e);}
        catch(InterruptedException e){
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Override public void dispose(){
        if(encoder!=null && encoder.isAlive())encoder.destroy();
        if(output!=null)output.dispose();
        super.dispose();
    }
}
