package bell;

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
import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static bell.TwinDesk.Page.*;
import static bell.TwinDesk.Panel.*;
import static com.badlogic.gdx.Input.Keys.*;
import static java.lang.Math.*;
import static org.lwjgl.glfw.GLFW.*;

/**
 * Isolated, real-time dual-screen soak. Run via Shift.ps1 with the desktop JARs.
 * The rate limit applies to the window, not to the 120 Hz simulation.
 * Timings include the input path, TwinDesk.frame and blocking GPU completion.
 */
public final class Shift extends TwinDesk {
    private record Resources(int meshes, int textures, int shaders, int targets) {
        private static int count(String status) {
            String value=status.substring(status.indexOf('{')+1,status.indexOf('}')).trim();
            return value.isEmpty()?0:Integer.parseInt(value);
        }
        static Resources sample() {
            return new Resources(count(Mesh.getManagedStatus()),count(Texture.getManagedStatus()),
                    count(ShaderProgram.getManagedStatus()),count(GLFrameBuffer.getManagedStatus()));
        }
    }

    private static final class Stop extends RuntimeException {
        Stop(String reason) { super(reason); }
    }

    private static final String HEADER="wall_s,utc_ms,event,lap,course,page,panel,layout,left,right,"
            +"playhead_s,p1_s,p2_s,speed,looping,hand,segment_start_s,target_s,frames,batch,"
            +"avg_frame_ms,max_frame_ms,max_gap_ms,slow_frames,heap_used,heap_committed,direct_bytes,"
            +"gdx_unsafe_bytes,gc_count,gc_ms,meshes,textures,shaders,framebuffers,gl_error,"
            +"completed,wrapped,b_restarts,n_restarts,boards,stacked_frames,side_frames";

    private final Path stopFile;
    private final int fps;
    private final long limit,period;
    private final PrintWriter log;
    private final Map<String,Resources> baseline=new HashMap<>();
    private final Input controls;
    private final int[] retries=new int[2];
    private long window,begin,previous,due,heartbeat,frames,batch,sum,maxCost,maxGap,slow;
    private long allCost,maxAll,gapAll,sideFrames,stackFrames,peakHeap,peakDirect;
    private int key=-1,completed,boards,wrapped,glError;
    private boolean moving,finished,disposed;
    private String reason;
    private Resources initial;

    private Shift(Path folder,long seconds,int fps,PrintWriter log) {
        super(folder.resolve("profile"),Versus.defaults(),true);
        this.log=log;
        this.stopFile=folder.resolve("STOP");
        this.limit=Math.multiplyExact(seconds,1_000_000_000L);
        this.fps=fps;
        this.period=1_000_000_000/fps;
        options.quality=0;
        options.zh=true;
        options.fullscreen=options.vsync=false;
        options.music=options.effects=0;
        controls=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (proxy,method,args)->switch(method.getName()){
                    case "getX","getY","getDeltaX","getDeltaY" -> 0;
                    case "isKeyPressed" -> held((int)args[0]);
                    case "isKeyJustPressed" -> key!=-1 && key==(int)args[0];
                    case "isButtonPressed","isButtonJustPressed","isCursorCatched","isTouched" -> false;
                    default -> throw new AssertionError("Unexpected input call "+method.getName());
                });
    }

    private boolean held(int code) {
        if(key!=-1&&code==key)return true;
        if(!moving)return false;
        return switch(code) {
            case W,I,SPACE,COMMA -> true;
            case F,PERIOD,G,ENTER -> set.mode()!=Session.PORT;
            default -> false;
        };
    }

    @Override protected void capture(boolean on) {
        if(on)throw new AssertionError("Unexpected pointer capture request");
    }
    @Override protected void open(Path path) {throw new AssertionError("Unexpected file browser request");}
    @Override void drop(String[] paths) {throw new AssertionError("Unexpected file drop");}
    @Override void focus(boolean on) {if(on)throw new AssertionError("Unexpected focus gain");}

    private void require(boolean ok,String issue) {
        if(!ok)throw new AssertionError(issue+" at frame "+frames+" on "+courseName()+" "+page+"/"+panel);
    }
    private String courseName(){return (set.mode()+1)+"-"+(set.course()+1);}
    private double wall(){return (System.nanoTime()-begin)*1e-9;}
    private void checkWindow(){
        require(glfwGetWindowAttrib(window,GLFW_VISIBLE)==GLFW_FALSE
                && glfwGetWindowAttrib(window,GLFW_FOCUSED)==GLFW_FALSE,"Window visible or focused");
        require(Gdx.graphics.getBackBufferWidth()==960 && Gdx.graphics.getBackBufferHeight()==540,"Resolution");
    }
    private void sync() {
        Gdx.gl.glFinish();
        glError=Gdx.gl.glGetError();
        require(glError==GL20.GL_NO_ERROR,"OpenGL "+glError);
    }

    @Override public void create(){
        window=((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle();
        checkWindow();
        initial=Resources.sample();
        Input original=Gdx.input;
        Gdx.input=controls;
        try{super.create();sync();}
        finally{Gdx.input=original;}
        System.out.printf(Locale.ROOT,"Shift %dx%d hidden, silent, real time, %d fps, %d s, %s%n",
                Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight(),fps,
                limit/1_000_000_000L,Gdx.gl.glGetString(GL20.GL_RENDERER));
        begin=due=previous=System.nanoTime();
        heartbeat=begin+10_000_000_000L;
        sample("start");
    }

    /** Wait while servicing the hidden window. Never fast-forward after a stall. */
    private long waitFrame(){
        for(;;) {
            if(Files.exists(stopFile))throw new Stop("stop_file");
            if(Thread.currentThread().isInterrupted()||glfwWindowShouldClose(window))
                throw new IllegalStateException("Unexpected close");
            long now=System.nanoTime(),left=limit-(now-begin);
            if(left<=0)throw new Stop("duration");
            long wait=min(left,due-now);
            if(wait<=0){
                // Preserve cadence under small timer jitter. Drop missed windows.
                due=max(due+period,now+period*9/10);
                return now;
            }
            glfwWaitEventsTimeout(wait*1e-9);
        }
    }

    private double draw(int press){
        long stamp=waitFrame(),gap=stamp-previous;
        previous=stamp;
        double seconds=gap*1e-9;
        checkWindow();
        long start=System.nanoTime();
        key=press;
        try{super.frame(seconds);sync();}
        finally{key=-1;}
        long cost=System.nanoTime()-start;
        frames++;batch++;
        sum+=cost;allCost+=cost;
        maxCost=max(maxCost,cost);maxAll=max(maxAll,cost);
        maxGap=max(maxGap,gap);gapAll=max(gapAll,gap);
        if(cost>period)slow++;
        if(page!=ROOM && page!=BOARD){
            if(stack())stackFrames++;else sideFrames++;
            require(race!=null&&Double.isFinite(race.elapsed()),"Invalid race clock");
            for(int i=0;i<2;i++){
                Session s=race.game(i);
                require(s.mode==set.mode()&&s.index==set.course(),"Wrong course");
                require(Double.isFinite(s.time())&&Double.isFinite(race.time(i))
                        &&Float.isFinite(s.player.x)&&Float.isFinite(s.player.y)&&Float.isFinite(s.player.z)
                        &&Float.isFinite(s.player.yaw)&&Float.isFinite(s.player.pitch),"Invalid pose");
            }
        }
        if(stamp>=heartbeat){
            heartbeat=stamp+10_000_000_000L;
            sample("heartbeat");
        }
        return seconds;
    }

    private void tap(int code,Page expected){
        draw(code);
        require(page==expected && panel==NONE,"Key "+code+" expected "+expected);
    }

    private void lobby() {
        int slot=completed%Catalog.TOTAL;
        int mode=2-slot%3,course=slot/3;
        require(page==ROOM&&race==null,"Expected clean lobby");
        tap(new int[]{NUM_1,NUM_2,NUM_3}[mode],ROOM);
        int hops=min(course,6-course);
        for(int s=0;s<hops;s++)tap(course<=3?RIGHT:LEFT,ROOM);
        require(set.mode()==mode&&set.course()==course,"Navigation");
        if(set.event()!=TwinSet.Event.WATCH)tap(UP,ROOM);
        require(set.event()==TwinSet.Event.WATCH,"Recording selection");
        int lap=completed/Catalog.TOTAL;
        if(slot==0&&lap>0)tap(F2,ROOM);
        // Rotate the original tapes over repeated laps. The F6 pair is fixed.
        for(int j=0;j<lap%set.count();j++)tap(G,ROOM);
        if((slot+lap)%2==1)tap(S,ROOM);
        var pair=set.heat(TwinSet.Event.WATCH);
        require(pair.a().tape()!=pair.b().tape(),"Identical lobby tapes");
        sample("selected");
    }

    private void cueCheck() {
        require(lesson!=null&&frozen&&looping&&inputs&&rate==1
                &&abs(race.elapsed()-lesson.at())<1e-8,"Lesson marker");
        for(int side=0;side<2;side++) {
            Session s=race.game(side);
            require(!race.live(side)&&!s.ended()&&(s.bell==null?s.other.ticks:s.bell.ticks)==lesson.tick(),
                    "Lesson alignment");
        }
    }

    private void tutorial() {
        tap(F6,REVIEW);
        cueCheck();
        boolean old=stack();
        tap(F4,REVIEW);
        require(stack()!=old,"F4 in lesson");
        tap(SPACE,REVIEW);
        require(!frozen&&looping&&abs(race.elapsed()-lesson.in())<1e-8,"Lead-in");
        sample("half_speed");
        for(int f=0;;f++) {
            require(f<fps*20,"No loop boundary");
            double previous=race.elapsed(),dt=draw(-1);
            require(page==REVIEW&&looping&&!frozen&&rate==1,"Lesson stopped");
            if(race.elapsed()<previous || abs(race.elapsed()-lesson.in())<1e-8
                    &&previous+dt*.5+1.0/Run.HZ>=lesson.out()){
                require(abs(race.elapsed()-lesson.in())<1e-8&&previous+dt*.5+1.0/Run.HZ>=lesson.out(),
                        "Wrong loop boundary");
                break;
            }
            require(abs(race.elapsed()-previous-dt*.5)<1.0/Run.HZ+1e-8,"Half-speed clock");
        }
        wrapped++;
        sample("looped");
        tap(F6,REVIEW);
        cueCheck();
        for(int side=0;side<2;side++)practice(side);
        tap(ESCAPE,ROOM);
        require(race==null&&lesson==null&&drill==null,"Leaked lesson");
    }

    private void sameStart(TwinRace source,int side){
        require(drill!=null&&drill.recording==source&&drill.side==side&&drill.goal>0&&drill.seed.leg()!=null,
                "Missing segment");
        require(race!=source&&race.live(0)&&race.live(1)&&race.elapsed()==0&&race.tape(0)==null&&race.tape(1)==null,
                "Restart state");
        Session a=race.game(0),b=race.game(1);
        var p=a.player;var q=b.player;
        require(a!=b&&p!=q&&a.time()==b.time()&&a.time()==drill.seed.from()
                &&drill.seed.target()==source.tape(side).duration()
                &&a.trace.splits.size()==b.trace.splits.size()&&a.state()==b.state()
                &&p.x==q.x&&p.y==q.y&&p.z==q.z&&p.yaw==q.yaw&&p.pitch==q.pitch
                &&p.vx==q.vx&&p.vy==q.vy&&p.vz==q.vz,"Unequal segment state");
    }

    private void practice(int side){
        TwinRace source=race;
        String a=tags[0],b=tags[1];
        tap(side==0?B:N,READY);
        sameStart(source,side);
        double from=drill.seed.from();
        sample(side==0?"take_b":"take_n");
        moving=true;
        try{
            for(int f=0;page==READY;f++){
                require(f<5*fps,"Countdown hang");
                draw(-1);
            }
            for(int f=0;page==RUN&&f<fps;f++)draw(-1);
        }finally{moving=false;}
        require((page==RUN||page==DRILL_END)&&race.elapsed()>0,"Handoff did not advance");
        require(race.game(0).time()==race.game(1).time()&&race.game(0).time()>from
                &&race.game(0).player.x==race.game(1).player.x&&race.game(0).player.z==race.game(1).player.z,
                "Identical keys diverged");
        TwinRace attempt=race;
        if(page==RUN){
            draw(R);
            require(panel==RETRY&&race==attempt,"Missing retry confirmation");
        }
        tap(R,READY);
        require(race!=attempt&&drill.seed.from()==from,"Retry changed the segment");
        sameStart(source,side);
        retries[side]++;
        sample(side==0?"retry_b":"retry_n");
        tap(BACKSPACE,REVIEW);
        require(race==source&&drill==null&&a.equals(tags[0])&&b.equals(tags[1]),"Lost parent replay");
        cueCheck();
    }

    private void watch(){
        var selected=set.heat(TwinSet.Event.WATCH);
        double left=selected.a().tape().duration(),right=selected.b().tape().duration();
        tap(V,REVIEW);
        require(lesson==null&&drill==null&&rate==2&&!frozen&&!looping&&race.elapsed()==0
                &&race.tape(0)==selected.a().tape()&&race.tape(1)==selected.b().tape(),"Wrong replay pair");
        sample("race");
        boolean old=stack();
        for(int f=0;page==REVIEW;f++){
            require(f<(max(left,right)+5)*fps*2,"Replay hang");
            double previous=race.elapsed(),dt=draw(f==1?F4:f==3?TAB:-1);
            if(f==1)require(stack()!=old,"F4 in race");
            if(page==REVIEW)require(abs(race.elapsed()-previous-dt)<1.0/Run.HZ+1e-8,"Replay clock");
        }
        int expected=round(left*1000)==round(right*1000)?-1:left<right?0:1;
        require(page==BOARD&&race.done()&&result!=null&&result.replayable()
                &&result.clear(0)&&result.clear(1)&&result.winner==expected&&race.winner()==expected
                &&abs(result.time(0)-left)<1e-7&&abs(result.time(1)-right)<1e-7
                &&wins[0]+wins[1]==0,"Incorrect finish");
        boards++;
        sample("board");
        TwinResult finish=result;
        tap(LEFT,BOARD);
        tap(SPACE,REVIEW);
        require(rate==1&&!frozen&&result==finish,"Segment review");
        draw(-1);
        tap(ESCAPE,BOARD);
        require(result==finish&&result.winner==expected&&wins[0]+wins[1]==0,"Result changed");
        tap(BACKSPACE,ROOM);
        require(race==null&&result==null&&drill==null&&lesson==null,"Race state in lobby");
        Resources now=Resources.sample();
        Resources first=baseline.putIfAbsent(courseName(),now);
        require(first==null||first.equals(now),"Managed resources changed from "+first+" to "+now);
        completed++;
        sample("completed");
        if(completed%Catalog.TOTAL==0)
            System.out.printf(Locale.ROOT,"Lap %d after %.3f s. %d boards and %d retries.%n",
                    completed/Catalog.TOTAL,wall(),boards,retries[0]+retries[1]);
    }

    private void sample(String event){
        Resources r=Resources.sample();
        var heap=ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long direct=ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream()
                .filter(b->b.getName().equals("direct")).mapToLong(BufferPoolMXBean::getMemoryUsed)
                .findFirst().orElse(-1);
        peakHeap=max(peakHeap,heap.getUsed());peakDirect=max(peakDirect,direct);
        long gc=0,pause=0;
        for(var bean:ManagementFactory.getGarbageCollectorMXBeans()){
            gc+=max(0,bean.getCollectionCount());
            pause+=max(0,bean.getCollectionTime());
        }
        int lap=(completed-(event.equals("completed")?1:0))/Catalog.TOTAL+1;
        log.printf(Locale.ROOT,"%.3f,%d,%s,%d,%s,%s,%s,%s,%s,%s,%.6f,%.6f,%.6f,%.2f,%b,%d,%.6f,%.6f,"
                        +"%d,%d,%.4f,%.4f,%.4f,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",
                wall(),System.currentTimeMillis(),event,lap,courseName(),page,panel,stack()?"stacked":"side",
                race==null?"":tags[0],race==null?"":tags[1],race==null?0:race.elapsed(),
                race==null?0:race.time(0),race==null?0:race.time(1),page==REVIEW?SPEED[rate]:1f,
                looping,drill==null?-1:drill.side,drill==null?0:drill.seed.from(),drill==null?0:drill.goal,
                frames,batch,sum*1e-6/max(1,batch),maxCost*1e-6,maxGap*1e-6,slow,
                heap.getUsed(),heap.getCommitted(),direct,BufferUtils.getAllocatedBytesUnsafe(),gc,pause,
                r.meshes,r.textures,r.shaders,r.targets,glError,completed,wrapped,retries[0],retries[1],
                boards,stackFrames,sideFrames);
        if(log.checkError())throw new IllegalStateException("Cannot flush events.csv");
        batch=sum=maxCost=maxGap=0;
    }

    @Override public void render(){
        if(finished)return;
        Input original=Gdx.input;
        Gdx.input=controls;
        try{
            lobby();
            tutorial();
            watch();
        }catch(Stop stop){
            reason=stop.getMessage();
            finished=true;
            sample(reason);
            Gdx.app.exit();
        }catch(RuntimeException|Error failure){
            try{sample("failure");}catch(RuntimeException nested){failure.addSuppressed(nested);}
            throw failure;
        }finally{Gdx.input=original;}
    }

    @Override public void dispose(){
        Input original=Gdx.input;
        Gdx.input=controls;
        try{
            super.dispose();
            sync();
            Resources after=Resources.sample();
            require(initial.equals(after),"Unreleased resources "+initial+" -> "+after);
            sample("disposed");
            disposed=true;
        }finally{Gdx.input=original;}
    }

    private String summary(){
        require(finished&&disposed&&frames>0,"Incomplete exit");
        double elapsed=wall();
        return String.format(Locale.ROOT,
                "PASS reason=%s elapsed_s=%.3f frames=%d fps=%.3f completed=%d laps=%d boards=%d loops=%d "
                +"retry_b=%d retry_n=%d side=%d stacked=%d gl_error=%d mean_ms=%.3f max_ms=%.3f "
                +"max_gap_ms=%.3f slow_frames=%d max_sampled_heap=%d max_sampled_direct=%d disposal=ok",
                reason,elapsed,frames,frames/elapsed,completed,completed/Catalog.TOTAL,boards,wrapped,
                retries[0],retries[1],sideFrames,stackFrames,glError,allCost*1e-6/frames,maxAll*1e-6,
                gapAll*1e-6,slow,peakHeap,peakDirect);
    }

    public static void main(String[] args)throws IOException{
        if(args.length!=3)throw new IllegalArgumentException("Expected output, seconds and fps");
        Path root=Path.of(args[0]).toAbsolutePath().normalize();
        long seconds=Long.parseLong(args[1]);
        int fps=Integer.parseInt(args[2]);
        if(seconds<1||fps<4||fps>5)throw new IllegalArgumentException("Use positive seconds and 4 or 5 fps");
        for(String property:new String[]{"java.io.tmpdir","user.home"}){
            Path dir=Path.of(System.getProperty(property)).toAbsolutePath().normalize();
            if(!dir.startsWith(root)||dir.equals(root))throw new IllegalArgumentException("Isolate "+property);
        }
        try(PrintWriter out=new PrintWriter(Files.newBufferedWriter(root.resolve("events.csv"),
                StandardOpenOption.CREATE_NEW))){
            out.println(HEADER);
            Shift test=new Shift(root,seconds,fps,out);
            var cfg=Versus.configuration(test,true,true);
            cfg.setWindowedMode(960,540);
            new Lwjgl3Application(test,cfg);
            String result=test.summary();
            Files.writeString(root.resolve("summary.txt"),result+System.lineSeparator(),StandardOpenOption.CREATE_NEW);
            System.out.println(result);
        }
    }
}
