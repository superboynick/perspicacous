package bell;

import bell.game.ArmoryChecks;
import bell.game.Commands;
import bell.game.Run;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.GLFrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.BufferUtils;

import java.io.IOException;
import java.io.PrintWriter;
import java.lang.reflect.Proxy;
import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static org.lwjgl.glfw.GLFW.*;

/**
 * Hidden, silent desktop soak test. No arguments runs one accelerated circuit.
 * --minutes 20 or --seconds 45 repeats at real speed until that wall-time budget
 * expires. --quick also accelerates a timed run. --fps 8 limits rendering, never
 * the 120 Hz physics. --csv PATH writes one new audit file. Creating the file
 * named by --stop PATH ends the run gracefully at the next display sample.
 * --varied rotates graphics presets, camera and HUD options, then exercises
 * the replay, split sheet, practice controls and a focus change after each run.
 *
 * --well exercises the six routes of The Well only, including replay
 * selection, weapon hand-offs, real personal best saves and retries.
 *
 * Draw timings include glFinish but exclude rate limiting and level preparation.
 * Memory columns are snapshots, with cumulative JVM garbage collection counters.
 * Resource counts cover libGDX-managed objects. VRAM usage is not sampled.
 */
public final class Endurance extends Cutline {
    private static final class Settings {
        long duration;
        int fps=8;
        boolean quick,varied,well;
        Path csv,stop;

        Settings(String[] args) {
            for(int i=0;i<args.length;i++) {
                String key=args[i];
                if(key.equals("--well")) { well=varied=true; continue; }
                if(key.equals("--quick")) { quick=true; continue; }
                if(key.equals("--varied")) { varied=true; continue; }
                if(++i==args.length) throw new IllegalArgumentException("Missing value for "+key);
                switch(key){
                    case "--fps" -> fps=Integer.parseInt(args[i]);
                    case "--minutes", "--seconds" -> {
                        if(duration!=0)throw new IllegalArgumentException("Choose a single duration");
                        duration=Math.multiplyExact(Long.parseLong(args[i]),
                                key.equals("--minutes")?60_000_000_000L:1_000_000_000L);
                        if(duration<=0)throw new IllegalArgumentException("Duration must be positive");
                    }
                    case "--csv" -> csv=Path.of(args[i]).toAbsolutePath().normalize();
                    case "--stop" -> stop=Path.of(args[i]).toAbsolutePath().normalize();
                    default -> throw new IllegalArgumentException("Unknown argument "+key);
                }
            }
            if(fps<5||fps>12||Run.HZ%fps!=0)
                throw new IllegalArgumentException("Choose a frame rate of 5, 6, 8, 10 or 12");
            if(csv!=null&&csv.equals(stop))throw new IllegalArgumentException("Separate CSV and stop paths required");
            if(duration==0)quick=true;
        }
    }

    private static final class Stop extends RuntimeException {
        private static final long serialVersionUID=1L;
        Stop(String reason){super(reason);}
    }

    private record Resources(int meshes,int textures,int shaders,int targets) {
        private static int count(String status) {
            // libGDX exposes mesh and framebuffer totals as one entry per app.
            // This process owns exactly one hidden desktop application.
            String value=status.substring(status.indexOf('{')+1,status.indexOf('}')).trim();
            return value.isEmpty()?0:Integer.parseInt(value);
        }
        static Resources sample(){
            return new Resources(count(Mesh.getManagedStatus()),count(Texture.getManagedStatus()),
                    count(ShaderProgram.getManagedStatus()),count(GLFrameBuffer.getManagedStatus()));
        }
    }
    private static final String HEADER="wall_s,lap,world,course,status,sim_s,draws,mean_draw_ms,max_draw_ms,"
            +"load_ms,retry_ms,heap_bytes,direct_bytes,gdx_unsafe_bytes,gc_count,gc_ms,"
            +"meshes,textures,shaders,framebuffers,gl_error,quality,review_frames";
    private final Settings settings;
    private final PrintWriter log;
    private final Map<Integer,Resources> baseline=new HashMap<>();
    private final int stride;
    private final long period;
    private long window,begin,nextFrame,drawSum,drawMax,loadTime,retryTime;
    private int lap=1,completed,draws,glError,world,course;
    private int virtualKey=-1,reviewFrames;
    private Input virtualInput;
    private boolean finished;
    private double simulated;
    private Resources initial;
    private Tape fastest;
    private WellRoute route;

    private int lapSize(){return settings.well?WellRoute.COUNT:Catalog.TOTAL;}

    private Endurance(Path profile,Settings settings,PrintWriter log) {
        super(profile,new Options(),true);
        this.settings=settings;
        if(settings.well)world=Session.DEPTHS;
        this.log=log;
        options.quality=0;
        options.fullscreen=options.vsync=false;
        options.music=options.effects=0;
        stride=settings.quick?2*Run.HZ:Run.HZ/settings.fps;
        period=1_000_000_000L/settings.fps;
    }

    @Override protected void captureMouse(boolean capture) {}

    @Override public void create(){
        window=((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle();
        if(glfwGetWindowAttrib(window,GLFW_VISIBLE)!=GLFW_FALSE)
            throw new IllegalStateException("Expected an invisible window");
        initial=Resources.sample();
        super.create();
        if(settings.varied) {
            Input nativeInput=Gdx.input;
            virtualInput=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                    (proxy,method,args)->switch(method.getName()) {
                        case "getX","getY" -> 0;
                        case "isKeyPressed","isKeyJustPressed" -> (Integer)args[0]==virtualKey;
                        case "isButtonPressed","isButtonJustPressed" -> false;
                        case "setCursorCatched","setCursorPosition" -> throw new AssertionError("Native input");
                        default -> method.invoke(nativeInput,args);
                    });
        }
        System.out.printf(Locale.ROOT,"Endurance %dx%d, %d fps cap, %s, %s%n",
                Gdx.graphics.getWidth(),Gdx.graphics.getHeight(),settings.fps,
                settings.quick?"accelerated":"real time",Gdx.gl.glGetString(GL20.GL_RENDERER));
        begin=nextFrame=System.nanoTime();
    }

    private void waitForSample(){
        if(settings.stop!=null && Files.exists(settings.stop)) throw new Stop("stop_file");
        for(;;){
            long now=System.nanoTime();
            if(Thread.currentThread().isInterrupted()||glfwWindowShouldClose(window))throw new Stop("interrupted");
            long wait=nextFrame-now;
            if(settings.duration>0){
                long left=settings.duration-(now-begin);
                if(left<=0)throw new Stop("duration");
                wait=Math.min(wait,left);
            }
            if(wait<=0){
                // Absorb a little OS timer jitter without racing to catch up
                // after a long stall or system suspend.
                nextFrame=Math.max(nextFrame+period,now);
                return;
            }
            // One pilot owns the render thread for one course. Service native
            // events while sleeping, even during the longest course.
            glfwWaitEventsTimeout(wait*1e-9);
        }
    }

    private void frame(float dt){
        waitForSample();
        long started=System.nanoTime();
        display(dt);
        Gdx.gl.glFinish();
        long draw=System.nanoTime()-started;
        draws++;
        drawSum+=draw;
        drawMax=Math.max(drawMax,draw);
        glError=Gdx.gl.glGetError();
        if(glError!=GL20.GL_NO_ERROR)throw new AssertionError("OpenGL error "+glError+" on "+page);
    }

    private long launch(boolean retry){
        long start=System.nanoTime();
        start(world,course,retry);
        Gdx.gl.glFinish();
        long elapsed=System.nanoTime()-start;
        if(game.time()!=0||game.state()!=Run.State.READY||page!=Page.PLAY)
            throw new AssertionError("Dirty restart");
        return elapsed;
    }

    private void visit(Session run){
        game=run;
        drainEvents();
        int tick=game.bell!=null?game.bell.ticks:game.other.ticks;
        if(tick%stride!=0&&!game.ended())return;
        simulated=game.time();
        tab=(settings.varied || mode==Session.BELL)&&tick==2*stride;
        frame(1f/settings.fps);
        tab=false;
        if(tick==stride&&!game.ended()){
            pauseGame();
            Commands move=new Commands();
            move.forward=1;
            advance(.25,move);
            frame(0);
            if(game.time()!=simulated)throw new AssertionError("Timer advanced on pause");
            resumeGame();
        }
    }

    /** Keep transport and input work separate from the pure drawing times. */
    private void key(int code,Page expected){
        waitForSample();
        virtualKey=code;
        try { super.render(); }
        finally { virtualKey=-1; }
        Gdx.gl.glFinish();
        reviewFrames++;
        glError=Gdx.gl.glGetError();
        if(glError!=GL20.GL_NO_ERROR || page!=expected)
            throw new AssertionError("Review key "+code+" on "+page+", GL "+glError);
    }

    /** The current run may be slower than the saved best or a different guide.
     * A moment on its result page must lead back into this run only. */
    private void reviewHit(){
        Session actual=game;
        int count=replayHits();
        if(count==0)throw new AssertionError("Missing combat summary");
        int index=(lap+route.ordinal())%count;
        for(int i=0;i<count;i++){
            float centre=885+610f*(i+.5f)/count;
            if(menu.hit(centre,786)!=REPLAY_HIT+i || hitKey(i)==options.keys.menuRetry())
                throw new AssertionError("Missing replay control "+i);
        }
        var hit=actual.bell.chainMoves.recent(index);
        key(hitKey(index),Page.REPLAY);
        if(!viewer.valid() || viewer.paused() || viewer.guide || viewer.rate()!=.5f
                || viewer.recording().ticks()!=actual.bell.ticks
                || Math.abs(viewer.time()-Math.max(0,hit.time()-.75))>.009)
            throw new AssertionError("Incorrect moment "+hit);
        key(Input.Keys.B,Page.PRACTICE);
        if(!waitingForPractice() || Math.abs(practiceStart()-viewer.time())>.009)
            throw new AssertionError("Wrong practice from hit "+index);
        key(Input.Keys.ESCAPE,Page.REPLAY);
        key(Input.Keys.ESCAPE,Page.RESULTS);
        if(game!=actual || replayHits()!=count)throw new AssertionError("Hit review changed the result");
        verifyBest();
    }

    private void review(){
        Session actual=game;
        int key=actual.key();
        double saved=scores.time(key);
        selectCampaign(world);
        key(Input.Keys.V,Page.REPLAY);
        if(viewer.session().key()!=key)throw new AssertionError("Wrong recording");
        if(settings.well && viewer.recording()!=GuideRuns.get(world,course,route))
            throw new AssertionError("Wrong guide for "+route);
        key(Input.Keys.END,Page.REPLAY);
        key(Input.Keys.TAB,Page.REPLAY);
        if(!viewer.valid() || !viewer.session().ended())throw new AssertionError("Broken guide");
        int size=viewer.recording().ticks();
        key(Input.Keys.I,Page.REPLAY);
        key(Input.Keys.COMMA,Page.REPLAY);
        if(!viewer.inputsVisible() || viewer.tickNumber()!=size-1 || viewer.session().ended())
            throw new AssertionError("Bad input rewind");
        key(Input.Keys.PERIOD,Page.REPLAY);
        key(Input.Keys.LEFT_BRACKET,Page.REPLAY);
        if(viewer.tickNumber()>=size)throw new AssertionError("Could not find preceding action");
        key(Input.Keys.RIGHT_BRACKET,Page.REPLAY);
        if(!viewer.valid() || viewer.tickNumber()!=size || !viewer.session().ended())
            throw new AssertionError("Input timeline lost the finish");
        key(Input.Keys.A,Page.REPLAY);
        double start=viewer.time();
        key(Input.Keys.B,Page.PRACTICE);
        if(!waitingForPractice() || Math.abs(practiceStart()-start)>.009)
            throw new AssertionError("Wrong practice point");
        Commands walk=new Commands();
        walk.forward=1;
        advance(.05,walk);
        if(waitingForPractice())throw new AssertionError("Practice frozen");
        focus(false);focus(true);
        double at=activeRun().time();
        key(Input.Keys.TAB,Page.PRACTICE);
        if(!waitingForPractice() || activeRun().time()!=at)
            throw new AssertionError("Practice advanced after focus loss");
        key(Input.Keys.R,Page.PRACTICE);
        if(activeRun().time()!=practiceStart())throw new AssertionError("Restart missed checkpoint");
        key(Input.Keys.ESCAPE,Page.REPLAY);
        if(!viewer.paused() || viewer.time()!=start)throw new AssertionError("Viewer moved");
        key(Input.Keys.ESCAPE,Page.COURSES);
        if(game!=actual || viewer!=null || scores.time(key)!=saved)
            throw new AssertionError("Playback mutated the active attempt");
    }

    private void playWell(){
        Tape guide=GuideRuns.get(world,course,route);
        if(guide==null)throw new AssertionError("Missing guide for "+route);
        DepthPilot.drive(game,route,c->{
            advance(game.tickCost()/(double)Run.HZ,c);
            ArmoryChecks.conserved(game.bell);
            if(game.bell.hitsTaken!=0)throw new AssertionError("Lost health on "+route);
            visit(game);
        });
        if(game.state()!=Run.State.CLEARED || game.bell.ticks!=guide.ticks())
            throw new AssertionError("Pilot drift on "+route);
        if(fastest==null || guide.duration()<fastest.duration())fastest=guide;
        verifyBest();
    }

    private void verifyBest(){
        Tape saved=Tape.load(home,game.key());
        if(!scores.replaySaved || saved==null || !Arrays.equals(fastest.encoded(),saved.encoded()))
            throw new AssertionError("Wrong personal best after "+route);
    }

    private void runCourse(){
        if(settings.well)route=WellRoute.STEEL.next(completed%WellRoute.COUNT);
        int variant=settings.well?route.ordinal():course;
        options.zh=(lap+variant)%2==0;
        if(settings.varied) {
            options.quality=(lap+world+variant)%3;
            options.fov=switch((lap+variant)%3){case 0 -> 55;case 1 -> 71;default -> 95;};
            options.motion=switch((lap+world+(settings.well?variant/2:0))%3){case 0 -> 0;case 1 -> 65;default -> 100;};
            options.ghost=(lap+world)%4!=0;
            options.guide=(lap+variant)%3!=0;
        }
        mode=world;
        screen(world==Session.DEPTHS?Page.TITLE_SCREEN:Page.HOME,world==Session.DEPTHS?0:world);
        frame(0);
        selectCampaign(world);
        if(settings.well){
            for(int n=0;wellRoute()!=route;n++){
                if(n>=WellRoute.COUNT)throw new AssertionError("Cannot select "+route);
                key(Input.Keys.E,Page.COURSES);
            }
        }
        frame(0);
        loadTime=launch(false);
        frame(0);
        if(settings.well)playWell();
        else {
            DemoRuns.visit(world,course,this::visit);
            if(game.state()!=Run.State.CLEARED)throw new AssertionError("Pilot did not clear course");
            finish();
        }
        frame(0);
        if(page!=Page.RESULTS||!scores.writable)throw new AssertionError("Missing results or record");
        if(settings.well)reviewHit();
        retryTime=launch(true);
        if(previous==null||previous.time()<=0)throw new AssertionError("Retry lost previous best");
        Commands input=new Commands();
        input.forward=1;
        advance(.25,input);
        if(Math.abs(game.time()-.25)>1e-6)throw new AssertionError("Retry clock");
        frame(1f/settings.fps);
        launch(true);
        frame(0);
        if(settings.varied)review();
        if(settings.well)verifyBest();
    }

    private double elapsed(){return (System.nanoTime()-begin)*1e-9;}

    private void report(String status){
        Resources r=Resources.sample();
        int key=options.quality*1000+world*100+course;
        Resources old=status.equals("clear")?baseline.putIfAbsent(key,r):null;
        boolean changed=old!=null&&!old.equals(r);
        if(log!=null){
            long direct=ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream()
                    .filter(b->b.getName().equals("direct")).mapToLong(BufferPoolMXBean::getMemoryUsed)
                    .findFirst().orElse(-1);
            long collections=0,pause=0;
            for(var gc:ManagementFactory.getGarbageCollectorMXBeans()){
                collections+=Math.max(0,gc.getCollectionCount());
                pause+=Math.max(0,gc.getCollectionTime());
            }
            log.printf(Locale.ROOT,"%.3f,%d,%s,%d,%s,%.3f,%d,%.3f,%.3f,%.3f,%.3f,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",
                    elapsed(),lap,Catalog.NAMES[world]+(settings.well?" "+route:""),course+1,changed?"resource_change":status,simulated,
                    draws,drawSum*1e-6/Math.max(1,draws),drawMax*1e-6,loadTime*1e-6,retryTime*1e-6,
                    ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(),direct,
                    BufferUtils.getAllocatedBytesUnsafe(),collections,pause,r.meshes,r.textures,r.shaders,r.targets,
                    glError,options.quality,reviewFrames);
            if(log.checkError())throw new IllegalStateException("Cannot write endurance CSV");
        }
        if(changed)throw new AssertionError("GL allocation changed on "+key+" from "+old+" to "+r);
    }

    private void exit(String reason){
        finished=true;
        System.out.printf(Locale.ROOT,"Endurance %s. Courses cleared %d, full laps %d, elapsed %.2f s.%n",
                reason,completed,completed/lapSize(),elapsed());
        Gdx.app.exit();
    }

    @Override public void render(){
        if(finished)return;
        draws=glError=reviewFrames=0;
        drawSum=drawMax=loadTime=retryTime=0;
        simulated=0;
        Input nativeInput=Gdx.input;
        if(settings.varied)Gdx.input=virtualInput;
        try { runCourse(); }
        catch(Stop stop){report(stop.getMessage());exit(stop.getMessage());return;}
        catch(RuntimeException|Error failure){
            try { report("failed"); }
            catch(RuntimeException loggingFailure){failure.addSuppressed(loggingFailure);}
            throw failure;
        }
        finally {Gdx.input=nativeInput;}
        report("clear");
        completed++;
        if(settings.well){
            if(completed%lapSize()!=0)return;
        }else{
            if(++course<Catalog.COUNTS[world])return;
            course=0;
            if(++world<Catalog.MODES)return;
            world=0;
        }
        if(scores.finished()!=(settings.well?1:Catalog.TOTAL))throw new AssertionError("Missing records");
        if(settings.duration==0){exit("complete");return;}
        System.out.printf(Locale.ROOT,"Lap %d complete after %.2f s. %d courses verified.%n",lap++,elapsed(),completed);
    }

    @Override public void dispose(){
        super.dispose();
        Resources after=Resources.sample();
        if(finished&&!initial.equals(after))
            throw new AssertionError("Resources survived disposal. Before "+initial+", after "+after);
    }

    public static void main(String[] args) throws IOException {
        Settings s=new Settings(args);
        if(s.csv!=null)Files.createDirectories(s.csv.getParent());
        try(PrintWriter out=s.csv==null?null:new PrintWriter(Files.newBufferedWriter(s.csv,StandardOpenOption.CREATE_NEW))){
            if(out!=null){out.println(HEADER);out.flush();}
            Path home=Files.createTempDirectory("cutline-endurance-");
            try {
                Endurance test=new Endurance(home,s,out);
                var config=Launcher.configuration(test,true,true);
                config.setWindowedMode(960,540);
                new Lwjgl3Application(test,config);
                if(!test.finished)throw new IllegalStateException("Unexpected exit");
            } finally {
                for(int mode=0;mode<Catalog.MODES;mode++)for(int i=0;i<Catalog.COUNTS[mode];i++){
                    int key=mode*100+i;
                    Files.deleteIfExists(home.resolve("times/"+Catalog.recordName(key)+".bin"));
                    Files.deleteIfExists(Tape.path(home,key));
                }
                Files.deleteIfExists(home.resolve("replays"));
                Files.deleteIfExists(home.resolve("times"));
                Files.deleteIfExists(home.resolve("settings.properties"));
                Files.deleteIfExists(home.resolve(ScoreLock.FILE));
                Files.deleteIfExists(home);
            }
        }
    }
}
