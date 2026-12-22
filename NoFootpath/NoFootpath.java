package bell;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.workshop.MapReplay;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;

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
 * The game owns every 1600 x 900 frame. The separate graphics track illustrates
 * measurements outside it and adds BFS dots to the original board.
 * All user actions here are virtual events delivered to the in-process editor.
 */
public final class NoFootpath extends Workshop {
    static final int FPS=60, COUNT=3600, WIDTH=1600, HEIGHT=900;
    private static final Set<Integer> STILLS=Set.of(
        0,8,59,81,100,119,150,185,263,320,392,458,527,610,690,728,857,988,995,
        1124,1232,1312,1359,1468,1564,1620,1660,1709,1718,1790,1805,1840,1882,
        1900,1931,1948,1972,2010,2048,2072,2087,2144,2210,2277,2317,2378,2429,
        2430,2436,2485,2540,2595,2645,2741,2772,2800,2850,2942,3011,3112,3168,3291,
        3320,3394,3437,3464,3472,3510,3567,3599);
    private static final int[] KEY_CODES={W,A,S,D,F,G,C,SHIFT_LEFT,E,SPACE};
    private static final String[] SEEDS={"3-321","3-992","5-373","5-732"};
    private static final int[] ERASE_X={9,9,15,9}, ERASE_Z={15,8,23,23};
    private static final int[] WALK_STEPS={79,65,123,133}, BREAK_STEPS={75,61,85,95};
    private static final int[] ALTERNATIVE={2005,1435,2091,2536};
    final Path out, runs;
    private final boolean proof;
    private final Path stills;
    private final ByteBuffer pixels=ByteBuffer.allocateDirect(WIDTH*HEIGHT*4);
    private final byte[] rgba=new byte[pixels.capacity()];
    private final Set<Integer> held=new LinkedHashSet<>(),edges=new HashSet<>();
    private final StringBuilder labels=new StringBuilder("frame\tsecond\tmap\tpage\ttick\tlabel\n");
    private final StringBuilder frames=new StringBuilder("frame,map,page,mode,tick,clock_rate,route,walk,broken,keys,x,y,z,yaw,pitch,seals\n");
    private final StringBuilder audio=new StringBuilder();
    private final StringBuilder effects=new StringBuilder("frame,map,tick,event,asset,gain,x,y,z\n");
    private final Commands shadowKeys=new Commands();
    private final Input local=inputProxy();
    private final String[][] keyRows;
    private final Margin art;
    private MapReplay tape;
    private Run shadow;
    int f, dx, dz;
    String label="";
    private int stepSound,cues,practiceFrame=-1, x=1, y=1;
    private boolean right,click,finished,record;
    private Process encoder;
    private OutputStream pipe;
    double speed;
    int keyMask;
    String editorKey="";

    NoFootpath(Path dest,Path bank,boolean proof)throws IOException {
        super(dest.resolve("profile"),new Options(),true,true);
        this.proof=proof;
        out=dest;runs=bank;
        stills=Files.createDirectory(out.resolve("stills"));
        Files.createDirectory(out.resolve("sound"));
        options.zh=true;
        options.quality=2;
        keyRows=Files.readAllLines(runs.resolve("3-321-keys.csv")).stream().skip(1).map(s->s.split(",")).toArray(String[][]::new);
        art=new Margin(this,runs);
    }
    public static void main(String...args)throws IOException {
        if(args.length<2||args.length>3||args.length==3&&!args[2].equals("--proof"))
            throw new IllegalArgumentException("new-output-folder FourRoutes/runs [--proof]");
        var app=new NoFootpath(Files.createDirectory(Path.of(args[0]).toAbsolutePath()),
                Path.of(args[1]).toAbsolutePath(),args.length==3);
        var cfg=Launcher.configuration(app,true,true);
        cfg.setWindowedMode(WIDTH,HEIGHT);
        cfg.setInitialVisible(false);cfg.disableAudio(true);cfg.setResizable(false);
        new Lwjgl3Application(app,cfg);
        if(!app.finished)throw new IOException("Footage was interrupted");
    }
    @Override protected void captureMouse(boolean on) {}
    @Override public void focus(boolean on){focused=true;}
    @Override void filesDropped(String[] files){}
    private Input inputProxy(){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (p,m,args)->switch(m.getName()){
                case "getX" -> x;
                case "getY" -> y;
                case "isKeyPressed" -> held.contains((Integer)args[0]);
                case "isKeyJustPressed" -> edges.contains((Integer)args[0]);
                case "isButtonPressed" -> right&&(Integer)args[0]==Input.Buttons.RIGHT;
                case "isButtonJustPressed" -> click&&(Integer)args[0]==Input.Buttons.RIGHT;
                case "setInputProcessor" -> null;
                default -> throw new AssertionError("No physical input permitted: "+m.getName());
            });
    }
    int tick(){
        if(page==Page.REPLAY&&review!=null)return review.tick();
        if((page==Page.PLAY||page==Page.RESULTS)&&game!=null)return game.bell.ticks;
        return 0;
    }
    void require(boolean ok,String text){
        if(!ok)throw new IllegalStateException(text+" at f="+f+" "+label+" "+page+" t="+tick());
    }
    private void hiddenContext(){
        var gl=(Lwjgl3Graphics)Gdx.graphics;
        long window=gl.getWindow().getWindowHandle();
        require(glfwGetCurrentContext()==window&&glfwGetWindowAttrib(window,GLFW_VISIBLE)==GLFW_FALSE,
                "Require hidden OpenGL context");
        require(gl.getBackBufferWidth()==WIDTH&&gl.getBackBufferHeight()==HEIGHT
                &&gl.getWidth()==WIDTH&&gl.getHeight()==HEIGHT,"Unexpected viewport");
    }
    @Override public void create(){
        hiddenContext();
        Input saved=Gdx.input;
        try{
            Gdx.input=local;
            super.create();
            if(proof)return;
            String filter="scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv420p,"
                    +"addroi=x=0:y=0:w=272:h=144:qoffset=-2/7,"
                    +"addroi=x=608:y=0:w=368:h=96:qoffset=-1/4,"
                    +"addroi=x=1600:y=0:w=320:h=900:qoffset=-1/7,"
                    +"addroi=x=0:y=900:w=1920:h=180:qoffset=-1/7,"
                    +"setparams=range=tv:color_primaries=bt709:color_trc=bt709:colorspace=bt709";
            encoder=new ProcessBuilder("ffmpeg","-v","error","-nostdin","-n","-filter_threads","1",
                    "-f","rawvideo","-pixel_format","bgr24","-framerate","60","-video_size","1920x1080",
                    "-i","pipe:0","-map","0:v","-an","-vf",filter,"-c:v","libx264","-threads","4",
                    "-preset","medium","-crf","16","-maxrate","7700k","-bufsize","10800k",
                    "-g","60","-force_key_frames","0,3,12,18,24,30,34.5,45,48,51,54,57",
                    "-pix_fmt","yuv420p","-bsf:v","h264_metadata=colour_primaries=1:transfer_characteristics=1:matrix_coefficients=1",
                    "-color_range","tv","-colorspace","bt709","-color_primaries","bt709","-color_trc","bt709",
                    "-movflags","+faststart",out.resolve("picture.mp4").toString())
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            pipe=encoder.getOutputStream();
        }catch(IOException failure){throw new UncheckedIOException(failure);}
        finally{Gdx.input=saved;}
    }
    private void mark(String what){
        labels.append(f).append('\t').append(String.format(Locale.ROOT,"%.6f",f/(double)FPS)).append('\t')
            .append(label).append('\t').append(page).append('\t').append(tick()).append('\t').append(what).append('\n');
        System.out.printf("%04d  %s  %-7s  #%04d  %s%n",f,label,page,tick(),what);
    }
    private void audio(String kind,String name,float gain){
        String suffix=kind.equals("fx")?".wav":".ogg";
        if(!kind.equals("end")){
            var clip=Gdx.files.internal("audio/"+name+suffix);
            require(clip.exists(),"Missing "+name);
            Path sample=out.resolve("sound").resolve(name+suffix);
            try{
                if(!Files.exists(sample))Files.write(sample,clip.readBytes(),CREATE_NEW);
            }catch(IOException e){throw new UncheckedIOException(e);}
        }
        audio.append(f).append('\t').append(kind).append('\t').append(name).append('\t')
            .append(gain).append("\t0\n");
    }
    private void controls(int... keys){
        edges.clear();
        Set<Integer> next=new LinkedHashSet<>();
        for(int k:keys)next.add(k);
        held.retainAll(next);
        for(int k:next)if(held.add(k))edges.add(k);
    }
    private void step(double elapsed){
        frame(elapsed);
        require(Gdx.gl.glGetError()==GL_NO_ERROR,"OpenGL error");
        edges.clear();
        click=false;
    }
    private void tap(int k){controls(k);step(1./FPS);controls();}
    private void idle(){controls();step(1./FPS);}
    private void editorReady(){
        long end=System.nanoTime()+12_000_000_000L;
        do{step(.06);}while((rebuilding||race.planning())&&System.nanoTime()<end);
        require(!rebuilding&&!race.planning()&&page==Page.HOME,"Waiting for editor");
    }
    private void readyBoard(String name) {
        record=false;right=click=false;x=y=1;
        if(page==Page.RESULTS)tap(ESCAPE);
        if(page==Page.PLAY)tap(BACKSPACE);
        if(page==Page.REPLAY)tap(ESCAPE);
        editorReady();
        if(!name.equals(label)||race.source!=WorkshopRace.Source.GUEST){
            super.filesDropped(new String[]{runs.resolve(name+".mazerun").toString()});
            long end=System.nanoTime()+12_000_000_000L;
            do{idle();}while(page==Page.HOME&&System.nanoTime()<end);
            require(page==Page.COURSES&&incoming!=null,"Replay rejected");
            tap(ENTER);
            editorReady();
        }
        label=name;tape=race.route;
        require(tape!=null&&race.source==WorkshopRace.Source.GUEST&&tape.ticks()==art.ticks(label)
            &&tape.source().equals(slot.source())&&slot.open.steps()==-1&&slot.open.missing().size()==1,"Original imported map");
        if(f>=720&&routeMode!=2){for(int i=0;i<3&&routeMode!=2;i++)tap(TAB);}
        // Let the editor finish showing its temporary import message before each cut.
        for(int i=0;i<120&&noticeTime>0;i++)step(.06);
        require(noticeTime<=0,"Import notice still visible");
        shadow=null;
    }
    private void demo(int before){
        record=false;
        tap(V);
        require(page==Page.PLAY&&race.mode==WorkshopRace.Mode.DEMO,"Start guest preview");
        for(int i=0;i<12;i++)step(.06);
        require(tick()==0,"Demo lead-in");
        while(tick()<before)step(Math.min(24,before-tick())/120.);
        require(tick()==before,"Demo seek");
        shadow=tape.seek(before);record=true;
    }
    private void live(double rate){
        speed=rate;
        keyMask=0;
        record=true;
        step(rate/FPS);
        require(shadow.ticks==tick(),"Simulated time mismatch");
    }
    @Override protected void drainEvents(){
        if(!record){super.drainEvents();return;}
        require(shadow!=null&&tape!=null,"Unmirrored run");
        int n=0,prior=shadow.ticks;
        while(shadow.ticks<game.bell.ticks){
            require(!shadow.ended(),"Reference ended");
            tape.apply(shadow,shadowKeys);
            keyMask|=WorkshopReview.mask(shadowKeys);
            shadow.step(shadowKeys);
            for(Cue cue:shadow.events){
                require(n<game.events.size()&&game.events.get(n++).equals(cue),"Cue mismatch");
                String clip=Soundtrack.effect(cue,game,stepSound);
                if(cue.kind()==Cue.Kind.FOOT)stepSound++;
                float gain=Soundtrack.gain(cue.kind());
                audio("fx",clip,gain);
                effects.append(f).append(',').append(label).append(',').append(shadow.ticks).append(',')
                    .append(cue.kind()).append(',').append(clip).append(',').append(gain).append(',')
                    .append(cue.x()).append(',').append(cue.y()).append(',').append(cue.z()).append('\n');
                cues++;
            }
            shadow.events.clear();
        }
        var p=game.player;
        require(n==game.events.size()&&game.bell.ticks==shadow.ticks&&p.x==shadow.player.x&&p.y==shadow.player.y&&p.z==shadow.player.z
            &&game.bell.count==shadow.count&&game.bell.hitsTaken==0,"Simulation drift");
        if(shadow.ticks>prior)require(p.pitch==shadow.player.pitch&&p.yaw==shadow.player.yaw,"Aim mismatch");
        super.drainEvents();
    }
    private void practice(double rate){
        int t=tick();
        if(rate>0 && t%2==0 && t/2!=practiceFrame){
            practiceFrame=t/2;
            String[] row=keyRows[practiceFrame];
            require(Integer.parseInt(row[0])==practiceFrame,"Input ordering");
            int n=0;
            int[] keys=new int[KEY_CODES.length];
            for(int i=0;i<keys.length;i++)if(row[3+i].equals("1"))keys[n++]=KEY_CODES[i];
            controls(Arrays.copyOf(keys,n));
            game.player.look(Integer.parseInt(row[1])*options.radiansPerPixel(),
                    -Integer.parseInt(row[2])*options.radiansPerPixel());
        }
        live(rate);
    }
    private void reviewAction(int code,String display,int expected){
        tap(code);editorKey=display;
        for(int n=0;n<120&&review!=null&&review.seeking();n++)idle();
        require(tick()==expected,"Review at "+expected);
        audio("fx","ui",.24f);
        mark(display);
    }
    private void erase(){
        int which=(f-2700)/180, i=(f-2700)%180;
        int col=ERASE_X[which],row=ERASE_Z[which];
        if(i==0){readyBoard(SEEDS[which]);audio("fx","ui",.24f);}
        if(i>=64&&i<76){
            x=Math.round(board.x0+(col+.5f)*board.size);
            y=Math.round(board.z0+(row+.5f)*board.size);
        }else{x=y=1;}
        right=i>=70&&i<76;click=i==70;
        if(right)editorKey="RMB";
        idle();
        if(i==0)mark("One-cell alternatives");
        if(i==70){
            require(board.inside&&board.col==col&&board.row==row&&dragging&&slot.draft.at(col,row)=='.',"Virtual eraser");
            require(slot.walk.steps()==WALK_STEPS[which]&&slot.open.steps()==BREAK_STEPS[which],"Walking distances");
            audio("fx","confirm",.32f);
            mark("Erase "+col+" "+row);
        }
        if(i==76){
            editorReady();
            require(race.source==WorkshopRace.Source.AUTO&&race.route.ticks()==ALTERNATIVE[which]&&slot.best()==null,"Recomputed guide");
            mark("New guide "+race.route.ticks());
        }
    }
    private void shot(){
        keyMask=0;editorKey="";speed=-1;
        if(f==0) {
            audio("beat","middle",.42f);
            readyBoard(SEEDS[0]);demo(1988);
        }
        if(f<180){
            live(f<20?.5:f<120?1:0);
            if(f==0){require(tick()==1989,"First hook");mark("Flight begins");}
            if(f==120){require(tick()==2208&&game.bell.count==6,"Opening hold");mark("Hold before the seal");}
        }else if(f<720){
            if(f==180){readyBoard(SEEDS[0]);require(routeMode==1,"Walk selected");mark("No walking route");}
            if(f==270){
                tap(TAB);editorKey="TAB";require(routeMode==2,"Breakable board");audio("fx","ui",.24f);mark("After breaking planks");
            }else idle();
            if(f==315)mark("BFS from spawn");
            if(f==540)mark("Six of seven reachable on foot");
        }else if(f<1080){
            if(f==720){readyBoard(SEEDS[2]);mark("Angled shot");}
            if(f==810)demo(0);
            if(f<810)idle();else live(f<926?.5:f<966?.25:f<990?0:.5);
            if(f==990){require(tick()==137&&game.bell.count==2,"First pad target");mark("Second seal / 5-373");}
        }else if(f<1440){
            if(f==1080){readyBoard(SEEDS[3]);mark("Change the angle");}
            if(f==1170)demo(64);
            if(f<1170)idle();else live(f<1300?1:f<1350?0:.5);
            if(f==1350){require(tick()==325&&game.bell.count==2,"Second pad target");mark("Second seal / 5-732");}
        }else if(f<1800){
            if(f==1440){readyBoard(SEEDS[1]);mark("Low ceiling");}
            if(f==1530)demo(1338);
            if(f<1530)idle();else live(f<1600?1:f<1620?0:f<1708?.25:f<1710?0:.5);
            if(f==1621){require(tick()==1479&&game.bell.slides==1,"Sliding");mark("Slide");}
            if(f==1710){require(tick()==1523&&game.bell.count==5,"Slide target");mark("Fifth seal / 3-992");}
        }else if(f<2070){
            if(f==1800){readyBoard(SEEDS[0]);mark("Return to 3-321");}
            switch(f){
                case 1820 -> reviewAction(I,"I",0);
                case 1860 -> reviewAction(END,"END",2391);
                case 1890 -> reviewAction(A,"A",2209);
                case 1915 -> reviewAction(LEFT,"LEFT",2089);
                case 1940 -> reviewAction(LEFT,"LEFT",1969);
                case 1960 -> reviewAction(RIGHT_BRACKET,"]",1989);
                case 1980 -> reviewAction(COMMA,",",1988);
                case 2025 -> {
                    tap(B);editorKey="B";require(waitingForPractice()&&tick()==1988,"Take over before hook");
                    audio("fx","ready",.35f);
                    shadow=tape.seek(1988);mark("Practice handoff");
                }
                default -> idle();
            }
        }else if(f<2700){
            if(f<=2612)practice(f<2160?.25:f<2310?.5:f<2360?.25:f<2430?0:.5);
            else{record=false;idle();}
            if(f==2071){require(tick()==1989&&game.bell.grapples==1,"Hook");mark("Hook");}
            if(f==2087){require(tick()==1997,"Dash");mark("Air dash");}
            if(f==2360){require(tick()==2208&&game.bell.count==6,"Hold before hit");mark("Pause over the seal");}
            if(f==2430){require(tick()==2209&&game.bell.count==7&&!game.player.powered(),"Open exit");mark("Shot over roofs");}
            if(f==2612){
                require(page==Page.RESULTS&&game.bell.ticks==2391&&game.bell.hitsTaken==0&&game.state()==Run.State.CLEARED
                    &&game.trace.points.equals(tape.trace().points)&&game.trace.splits.equals(tape.trace().splits)
                    &&slot.best()==null&&!race.record,"Practice clear");
                mark("Practice clear / no record");
            }
        }else if(f<3420)erase();
        else{
            if(f==3420){readyBoard(SEEDS[0]);demo(2118);mark("Original map / normal speed");}
            if(f<=3556)live(1);else{record=false;idle();}
            if(f==3556){
                require(page==Page.RESULTS&&tick()==2391&&game.state()==Run.State.CLEARED&&game.bell.hitsTaken==0
                    &&game.trace.points.equals(tape.trace().points)&&slot.best()==null,"Final flight");
                mark("All four original maps clear");
            }
        }
    }
    private void collect()throws IOException{
        boolean world=page==Page.PLAY||page==Page.RESULTS;
        String keys=editorKey.equals(",")?"COMMA":editorKey.isEmpty()?Integer.toString(keyMask):editorKey;
        String motion=world?game.player.x+","+game.player.y+","+game.player.z+","+game.player.yaw+","+game.player.pitch+","+game.bell.count:",,,,,";
        frames.append(f).append(',').append(label).append(',').append(page).append(',').append(world?race.mode:"")
            .append(',').append(tick()).append(',').append(speed).append(',').append(routeMode)
            .append(',').append(slot.walk.steps()).append(',').append(slot.open.steps())
            .append(',').append(keys).append(',').append(motion).append('\n');
        art.poll();
        boolean still=STILLS.contains(f);
        if(proof&&!still)return;
        hiddenContext();
        pixels.clear();
        Gdx.gl.glPixelStorei(GL_PACK_ALIGNMENT,1);
        Gdx.gl.glReadPixels(0,0,WIDTH,HEIGHT,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
        pixels.rewind().get(rgba);
        require(Gdx.gl.glGetError()==GL_NO_ERROR,"Readback error");
        byte[] frame=art.compose(rgba,still?stills.resolve(String.format(Locale.ROOT,"%04d.png",f)):null);
        if(!proof)pipe.write(frame);
    }
    private void complete()throws IOException,InterruptedException{
        require(f==COUNT&&cues==73,"Expected 73 in-game sound events");
        if(pipe!=null){
            pipe.close();
            if(!encoder.waitFor(120,TimeUnit.SECONDS)||encoder.exitValue()!=0)throw new IOException("Encode failed");
        }
        mark("End / exclusive");
        audio("end","-",0);
        Files.writeString(out.resolve("master.tsv"),audio,CREATE_NEW);
        Files.writeString(out.resolve("events.csv"),effects,CREATE_NEW);
        Files.writeString(out.resolve("frames.csv"),frames,CREATE_NEW);
        Files.writeString(out.resolve("marks.tsv"),labels,CREATE_NEW);
        System.out.printf("Verified %,d frames and %d on-screen game cues%n",f,cues);
        finished=true;Gdx.app.exit();
    }
    @Override public void render(){
        if(finished)return;
        Input actual=Gdx.input;
        try{
            Gdx.input=local;focused=true;
            shot();collect();
            if(++f==COUNT)complete();
        }catch(IOException ex){throw new UncheckedIOException(ex);}
        catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
        finally{Gdx.input=actual;}
    }
    @Override public void dispose(){
        if(encoder!=null&&encoder.isAlive())encoder.destroyForcibly();
        art.close();
        super.dispose();
    }
}
