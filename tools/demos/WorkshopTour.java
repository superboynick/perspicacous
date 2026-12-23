package bell;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.workshop.Challenges;
import bell.workshop.MapReplay;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;

import java.io.*;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static com.badlogic.gdx.Input.Keys.*;
import static com.badlogic.gdx.graphics.GL20.*;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static org.lwjgl.glfw.GLFW.*;

/**
 * Drive the installed workshop with local inputs and record its own hidden GL
 * back buffer before swapping. No desktop video, physical input or audio device.
 */
public final class WorkshopTour extends Workshop {
    private static final int WIDTH=1600, HEIGHT=900, FPS=60, LENGTH=2400;
    private static final Set<Integer> STILLS=Set.of(45,130,200,234,326,418,496,575,670,710,717,751,866,
            962,1014,1070,1160,1300,1378,1416,1484,1548,1594,1650,1676,1737,1771,1819,1860,
            2002,2062,2089,2158,2205,2218,2248,2310);
    private final Path out,stills;
    private final ByteBuffer pixels=ByteBuffer.allocateDirect(WIDTH*HEIGHT*4);
    private final byte[] rgba=new byte[pixels.capacity()];
    private final Set<Integer> held=new LinkedHashSet<>(),edges=new HashSet<>();
    private final StringBuilder labels=new StringBuilder("frame\tseconds\tpage\ttick\tmark\n");
    private final StringBuilder frames=new StringBuilder("frame,seconds,page,slot,challenge,route,walk,open,mode,source,tick,keys,review_actions\n");
    private final StringBuilder sounds=new StringBuilder();
    private final StringBuilder cues=new StringBuilder("frame,seconds,run,tick,event,asset,gain,x,y,z\n");
    private final Commands shadowKeys=new Commands();
    private final Input local=localInput();
    private MapReplay tape;
    private Run shadow;
    private int f,feet,events,segment,x=1,y=1;
    private boolean left,clicked,finished;
    private Process encoder;
    private OutputStream pipe;
    private final boolean proof;

    private WorkshopTour(Path directory,boolean proof) throws IOException {
        super(directory.resolve("profile"),new Options(),true,true);
        this.proof=proof;
        out=directory;
        stills=Files.createDirectory(out.resolve("stills"));
        options.zh=true;
        options.quality=2;
    }

    public static void main(String[] args) throws IOException {
        if(args.length<1 || args.length>2 || args.length==2 && !args[1].equals("--proof"))
            throw new IllegalArgumentException("Use a fresh output directory and optional --proof");
        var app=new WorkshopTour(Files.createDirectory(Path.of(args[0]).toAbsolutePath()),args.length==2);
        var cfg=Launcher.configuration(app,true,true);
        cfg.setWindowedMode(WIDTH,HEIGHT);
        cfg.setInitialVisible(false);
        cfg.disableAudio(true);
        cfg.setResizable(false);
        new Lwjgl3Application(app,cfg);
        if(!app.finished)throw new IOException("Workshop capture interrupted");
    }

    @Override protected void captureMouse(boolean on) {}
    @Override public void focus(boolean on) {focused=true;}
    @Override void filesDropped(String[] files) {}

    private Input localInput(){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (proxy,method,args)->switch(method.getName()){
                case "getX" -> x;
                case "getY" -> y;
                case "isKeyPressed" -> held.contains((Integer)args[0]);
                case "isKeyJustPressed" -> edges.contains((Integer)args[0]);
                case "isButtonPressed" -> (Integer)args[0]==Input.Buttons.LEFT && left;
                case "isButtonJustPressed" -> (Integer)args[0]==Input.Buttons.LEFT && clicked;
                case "setInputProcessor" -> null;
                default -> throw new AssertionError("Unexpected device method " + method.getName());
            });
    }

    private void check(boolean ok,String message){
        if(!ok)throw new IllegalStateException(message+" | frame "+f+" | "+page+" | tick "+tick());
    }

    private void hiddenContext(){
        var gl=(Lwjgl3Graphics)Gdx.graphics;
        long window=gl.getWindow().getWindowHandle();
        check(glfwGetCurrentContext()==window && glfwGetWindowAttrib(window,GLFW_VISIBLE)==GLFW_FALSE,
                "Recording requires this app's hidden context");
        check(gl.getBackBufferWidth()==WIDTH && gl.getBackBufferHeight()==HEIGHT
                && gl.getWidth()==WIDTH && gl.getHeight()==HEIGHT,"Expected 1600 x 900");
    }

    @Override public void create(){
        hiddenContext();
        Input saved=Gdx.input;
        try{
            Gdx.input=local;
            super.create();
            if(proof)return;
            encoder=new ProcessBuilder("ffmpeg","-nostdin","-hide_banner","-loglevel","error","-n",
                    "-f","rawvideo","-pixel_format","rgba","-video_size",WIDTH+"x"+HEIGHT,
                    "-framerate","60","-i","pipe:0",
                    "-map","0:v","-an","-vf","vflip,format=bgr24","-c:v","libx264rgb",
                    "-threads","4","-preset","veryfast","-crf","0","-color_range","pc","-colorspace","rgb",
                    "-g","60","-fs","1250000000","-movflags","+faststart",out.resolve("master.mp4").toString(),
                    "-map","0:v","-an","-vf","vflip,scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv420p",
                    "-c:v","libx264","-threads","3","-preset","veryfast","-crf","14","-g","60",
                    "-color_range","tv","-colorspace","bt709","-color_trc","bt709","-color_primaries","bt709",
                    "-fs","180000000","-movflags","+faststart",out.resolve("preview.mp4").toString())
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            pipe=encoder.getOutputStream();
        }catch(IOException e){throw new UncheckedIOException(e);}
        finally{Gdx.input=saved;}
    }

    private int tick(){
        if(page==Page.REPLAY && review!=null)return review.tick();
        return (page==Page.PLAY || page==Page.RESULTS) && game!=null ? game.bell.ticks : 0;
    }

    private String seconds(){return String.format(Locale.ROOT,"%.6f",f/(double)FPS);}

    private void mark(String text){
        labels.append(f).append('\t').append(seconds()).append('\t').append(page)
                .append('\t').append(tick()).append('\t').append(text).append('\n');
        System.out.printf("%04d  %-8s  %4d  %s%n",f,page,tick(),text);
    }

    private void audio(String kind,String name,float gain){
        String suffix=kind.equals("fx")?".wav":".ogg";
        if(!kind.equals("end"))check(Gdx.files.internal("audio/"+name+suffix).exists(),"Missing "+name);
        sounds.append(f).append('\t').append(kind).append('\t').append(name).append('\t')
                .append(gain).append("\t0\n");
    }

    @Override void start(WorkshopRace.Mode kind){
        super.start(kind);
        segment++;
        tape=race.route;
        check(tape!=null && race.source==WorkshopRace.Source.EXPERT,"Select the expert");
        shadow=tape.seek(game.bell.ticks);
        audio("beat",Soundtrack.stageMusic(mode,level),.36f);
        audio("fx","ready",.46f);
    }

    // Only live race events are included. Replay and editor actions do not emit fake effects.
    @Override protected void drainEvents(){
        int index=0;
        while(shadow.ticks<game.bell.ticks){
            check(!shadow.ended(),"Mirror ended early");
            tape.apply(shadow,shadowKeys);
            shadow.step(shadowKeys);
            for(Cue cue:shadow.events){
                check(index<game.events.size() && game.events.get(index++).equals(cue),"Cue mismatch");
                String clip=Soundtrack.effect(cue,game,feet);
                if(cue.kind()==Cue.Kind.FOOT)feet++;
                float gain=Soundtrack.gain(cue.kind());
                audio("fx",clip,gain);
                cues.append(f).append(',').append(seconds()).append(',').append(segment).append(',')
                    .append(shadow.ticks).append(',').append(cue.kind()).append(',').append(clip).append(',')
                    .append(gain).append(',').append(cue.x()).append(',').append(cue.y()).append(',').append(cue.z()).append('\n');
                events++;
            }
            shadow.events.clear();
        }
        var p=game.player;
        check(index==game.events.size() && shadow.ticks==game.bell.ticks && p.x==shadow.player.x
                && p.y==shadow.player.y && p.z==shadow.player.z && p.yaw==shadow.player.yaw
                && p.pitch==shadow.player.pitch,"Race diverged from verified inputs");
        super.drainEvents();
    }
    private void hold(int... keys){
        Set<Integer> next=new LinkedHashSet<>();
        for(int key:keys)next.add(key);
        held.retainAll(next);
        for(int key:next)if(held.add(key))edges.add(key);
    }

    private void schedule(){
        edges.clear();
        clicked=f==192;
        left=f>=192 && f<198;
        if(f>=180 && f<202){
            x=Math.round(board.x0+9.5f*board.size);
            y=Math.round(board.z0+8.5f*board.size);
        }else{x=y=1;}
        if(f>=708 && f<721){hold(SHIFT_LEFT,F);return;}
        if(f>=1734 && f<1829){
            int i=f-1734;
            if(i<6)hold(W,G);
            else if(i>=34 && i<39)hold(W,E,SHIFT_LEFT);
            else if(i>=57 && i<62 || i>=80 && i<85)hold(W,SHIFT_LEFT);
            else hold(W);
            return;
        }
        switch(f){
            case 90 -> hold(TAB);
            case 278 -> hold(Z);
            case 360,1140 -> hold(J);
            case 480 -> hold(NUM_1);
            case 534,610,1250 -> hold(ENTER);
            case 810 -> hold(X);
            case 922,1350 -> hold(I);
            case 946,958 -> hold(DOWN);
            case 984 -> hold(SPACE);
            case 1100,1904,1940 -> hold(ESCAPE);
            case 1200 -> hold(NUM_3);
            case 1404,1458,1512,1566 -> hold(RIGHT_BRACKET);
            case 1620 -> hold(COMMA);
            case 1656 -> hold(B);
            case 1992 -> hold(V);
            default -> hold();
        }
    }

    private void moment(boolean expected,String action){check(expected,action);mark(action);}
    private void hook(int target,String action){
        moment(page==Page.REPLAY && tick()==target && (review.keys()&WorkshopReview.HOOK)!=0,action);
    }

    private void verify() throws IOException {
        switch(f){
            case 0 -> {
                audio("beat","cutline",.28f);
                moment(page==Page.HOME && slot.starter() && slot.walk.steps()==26 && slot.open.steps()==16,"Editor / walk 26");
            }
            case 90 -> moment(routeMode==2,"Tab / breakable route 16");
            case 180 -> moment(board.inside && board.col==9 && board.row==8,"Point at planks (9,8)");
            case 192 -> moment(dragging && slot.draft.at(9,8)=='#' && slot.open.steps()==26,"Paint wall / detour 26");
            case 198 -> moment(!dragging && slot.walk.steps()==26,"Release brush");
            case 278 -> moment(slot.starter() && slot.open.steps()==16,"Z / restore shortcut 16");
            case 360 -> moment(page==Page.CHALLENGE_LIST,"J / challenge gallery");
            case 480 -> moment(page==Page.COURSES,"1 / Keyhole confirmation");
            case 534 -> moment(page==Page.HOME && slot.source().equals(Challenges.source(0)),"Enter / import Keyhole");
            case 610 -> moment(page==Page.PLAY && race.mode==WorkshopRace.Mode.SOLO,"Enter / ready");
            case 708 -> moment(tick()==2 && game.bell.shots==1,"Shift + F / dash and fire");
            case 720 -> moment(page==Page.RESULTS && tick()==26 && game.bell.shots==2 && maps.goals.complete(0)
                    && race.completed!=null,"Keyhole clear / 26 ticks / new best");
            case 810 -> {
                Path file;
                try(var files=Files.list(home.resolve("exports"))){
                    file=files.filter(p->p.toString().endsWith(".mazerun")).findFirst().orElseThrow();
                }
                var exported=MapReplay.load(file);
                moment(noticeTime>0 && exported.ticks()==26 && exported.source().equals(slot.source()),
                        "X / export and verify the local run");
            }
            case 922 -> {
                audio("beat","menu",.28f);
                moment(page==Page.REPLAY && race.source==WorkshopRace.Source.LATEST,"I / review local recording");
            }
            case 946 -> moment(review.speed==1,"Down / half speed");
            case 958 -> moment(review.speed==0,"Down / quarter speed");
            case 984 -> moment(review.playing,"Space / play at one quarter speed");
            case 1035 -> moment(tick()==26 && !review.playing,"End of local review");
            case 1100 -> moment(page==Page.HOME,"Esc / return to editor");
            case 1140 -> moment(page==Page.CHALLENGE_LIST && maps.goals.complete(0),"J / first challenge marked");
            case 1200 -> moment(page==Page.COURSES,"3 / Skyline confirmation");
            case 1250 -> moment(page==Page.HOME && slot.source().equals(Challenges.source(2)),"Enter / import Skyline");
            case 1350 -> moment(page==Page.REPLAY && race.source==WorkshopRace.Source.EXPERT,"I / review expert");
            case 1404 -> hook(1,"] / first high ring");
            case 1458 -> hook(81,"] / second high ring");
            case 1512 -> hook(221,"] / first seal");
            case 1566 -> hook(253,"] / second seal");
            case 1620 -> moment(tick()==252,"Comma / one tick before fourth grapple");
            case 1656 -> moment(waitingForPractice() && tick()==252,"B / take over at 2.100 seconds");
            case 1734 -> moment(tick()==254 && !race.waiting,"W + G / grapple and resume");
            case 1768 -> moment(game.player.powered(),"E + Shift / transform and dash");
            case 1791,1814 -> mark("Shift / dash");
            case 1828 -> moment(page==Page.RESULTS && tick()==442 && game.bell.kills==2
                    && !maps.goals.complete(2) && race.completed==null && slot.best()==null,
                    "Practice clear / 442 ticks / no score or challenge mark");
            case 1904 -> {
                audio("beat","menu",.28f);
                moment(page==Page.REPLAY && tick()==252,"Esc / return to review");
            }
            case 1940 -> moment(page==Page.HOME,"Esc / editor");
            case 1992 -> moment(page==Page.PLAY && race.mode==WorkshopRace.Mode.DEMO,"V / full expert run");
            case 2035 -> moment(tick()==2,"First timed frame of full-speed expert run");
            case 2255 -> moment(page==Page.RESULTS && tick()==442 && game.bell.shots==0
                    && game.bell.kills==2 && game.bell.grapples==4 && game.bell.maze.revision==4
                    && game.trace.points.equals(tape.trace().points) && !maps.goals.complete(2) && slot.best()==null,
                    "Skyline clear / 442 ticks / four hooks and no shots");
        }
    }

    private void logFrame(){
        StringJoiner actions=new StringJoiner("+");
        for(int key:held)actions.add(key==COMMA?"Comma":Input.Keys.toString(key));
        if(left)actions.add("Brush");
        boolean live=page==Page.PLAY || page==Page.RESULTS;
        frames.append(f).append(',').append(seconds()).append(',').append(page).append(',')
                .append(level+1).append(',').append(Challenges.find(slot.source())+1).append(',')
                .append(routeMode).append(',').append(slot.walk.steps()).append(',').append(slot.open.steps())
                .append(',').append(live?race.mode:"").append(',').append(race.source==null?"":race.source)
                .append(',').append(tick()).append(',').append(actions).append(',')
                .append(page==Page.REPLAY?review.keys():0).append('\n');
    }

    private void writeFrame() throws IOException {
        if(proof && !STILLS.contains(f))return;
        hiddenContext();
        pixels.clear();
        Gdx.gl.glPixelStorei(GL_PACK_ALIGNMENT,1);
        Gdx.gl.glReadPixels(0,0,WIDTH,HEIGHT,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
        pixels.rewind().get(rgba);
        if(!proof)pipe.write(rgba);
        if(STILLS.contains(f)){
            Pixmap image=new Pixmap(WIDTH,HEIGHT,Pixmap.Format.RGBA8888);
            try{
                for(int i=3;i<rgba.length;i+=4)rgba[i]=(byte)255;
                image.getPixels().put(rgba).rewind();
                String file=String.format(Locale.ROOT,"%04d.png",f);
                PixmapIO.writePNG(Gdx.files.absolute(stills.resolve(file).toString()),image,2,true);
            }finally{image.dispose();}
        }
    }

    private void complete() throws IOException,InterruptedException {
        check(segment==3 && events>15 && f==LENGTH,"Incomplete run");
        if(pipe!=null){
            pipe.close();
            if(!encoder.waitFor(120,TimeUnit.SECONDS) || encoder.exitValue()!=0)
                throw new IOException("FFmpeg encoding failed");
        }
        mark("End / exclusive");
        audio("end","-",0);
        Files.writeString(out.resolve("master.tsv"),sounds,CREATE_NEW);
        Files.writeString(out.resolve("marks.tsv"),labels,CREATE_NEW);
        Files.writeString(out.resolve("frames.csv"),frames,CREATE_NEW);
        Files.writeString(out.resolve("events.csv"),cues,CREATE_NEW);
        System.out.println("Verified "+f+" frames, "+events+" game cues");
        finished=true;
        Gdx.app.exit();
    }

    @Override public void render(){
        if(finished)return;
        Input saved=Gdx.input;
        try{
            Gdx.input=local;
            schedule();
            frame(1d/FPS);
            verify();
            logFrame();
            writeFrame();
            check(Gdx.gl.glGetError()==GL_NO_ERROR,"OpenGL error");
            if(++f==LENGTH)complete();
        }catch(IOException exc){throw new UncheckedIOException(exc);}
        catch(InterruptedException exc){Thread.currentThread().interrupt();throw new IllegalStateException(exc);}
        finally{Gdx.input=saved;}
    }

    @Override public void dispose(){
        if(encoder!=null && encoder.isAlive())encoder.destroyForcibly();
        super.dispose();
    }
}
