package bell;

import bell.game.Run;
import bell.workshop.Challenges;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.utils.BufferUtils;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.lang.reflect.Proxy;
import static com.badlogic.gdx.Input.Keys.*;
import static org.lwjgl.glfw.GLFW.*;

/**
 * Long session on an installed build. Pass a fresh output folder and a number
 * of minutes. Zero minutes runs all eighteen starter/challenge pairs once
 * without pacing. Keyboard events never leave this JVM.
 */
public final class WorkshopShift extends Workshop {
    static final int[] EXPERT={26,347,442};
    final int minutes;
    final PrintWriter out;
    final Set<Integer> keys=new HashSet<>();
    boolean captured, complete, testing;
    long origin, next, visits, frames, cleared, ticks;
    float peakFrame;
    int impacts;
    Path replayMap;
    record Stable(int triangles, String data, String start, int ticks){}
    final Map<Integer,Stable> baseline=new HashMap<>();

    WorkshopShift(Path home,PrintWriter out,int minutes){
        super(home,new Options(),true,true);
        this.minutes=minutes;
        this.out=out;
        options.zh=true;
    }
    @Override protected void captureMouse(boolean enabled){captured=enabled;}
    void check(boolean test,String label){
        if(!test)throw new AssertionError(label+" visit="+visits+" frame="+frames+" page="+page+" course="+level);
    }
    Input virtual(Input keyboard){
        return (Input) Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (p,m,args)->switch(m.getName()){
                case "getX","getY","getDeltaX","getDeltaY" -> 0;
                case "isKeyPressed","isKeyJustPressed" -> keys.contains((Integer)args[0]);
                case "isTouched","justTouched","isButtonPressed","isButtonJustPressed" -> false;
                case "setCursorPosition","setCursorCatched" -> throw new AssertionError("Native pointer");
                default -> m.invoke(keyboard,args);
            });
    }
    void step(int...codes){
        if(minutes>0){
            while(System.nanoTime()<next){
                long remain=next-System.nanoTime();
                if(remain>0)glfwWaitEventsTimeout(remain*1e-9);
            }
        }
        long start=System.nanoTime();
        next=start+200_000_000L;
        for(int code:codes)keys.add(code);
        frame(.2);
        Gdx.gl.glFinish();
        peakFrame=Math.max(peakFrame,(System.nanoTime()-start)*1e-6f);
        frames++;
        keys.clear();
        check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"graphics");
        check(captured==(page==Page.PLAY && race.mode!=WorkshopRace.Mode.DEMO),"mouse capture flag");
    }
    void ready(){
        long limit=System.nanoTime()+12_000_000_000L;
        do {step();} while((rebuilding||race.planning())&&System.nanoTime()<limit);
        check(page==Page.HOME && !rebuilding && !race.planning() && race.route!=null,"background guide");
        check(slot.source().equals(race.route.source()) && race.route.slot()==level,"stale route");
    }
    int watch(){
        int target=race.route.ticks();
        Run reference=race.route.seek(target);
        check(reference.state==Run.State.CLEARED && reference.ticks==target,"reference");
        if(slot.starter() || race.source==WorkshopRace.Source.EXPERT)
            check(reference.hitsTaken==0,"starter or expert damage");
        step(V);
        check(page==Page.PLAY && race.mode==WorkshopRace.Mode.DEMO,"watch");
        for(int i=0;i<target/24+32 && page==Page.PLAY;i++)step();
        check(page==Page.RESULTS && game.state()==Run.State.CLEARED,"demo");
        Run live=game.bell;
        check(live.ticks==target && live.hitsTaken==reference.hitsTaken && live.count==reference.count,
            "observed "+live.ticks+"/"+live.hitsTaken+" expected "+target+"/"+reference.hitsTaken+" map "+slot.code());
        check(live.trace.points.equals(reference.trace.points) && live.trace.splits.equals(reference.trace.splits),"positions and splits");
        if(live.hitsTaken>0)impacts++;
        check(slot.best()==null && !race.record && race.completed==null,"demo counted");
        cleared++;
        ticks+=target;
        step(ESCAPE);ready();
        return target;
    }
    void impact(){
        step(NUM_5);ready();
        check(level==4 && !slot.starter() && slot.best()==null,"loaded incident maze");
        var recorded=race.route;
        Run clean=recorded.seek(recorded.ticks());
        int before=impacts;
        int played=watch();
        System.out.printf("Slot 5 %s. Independent run %d ticks, %d hit(s). Displayed run %d ticks, same hits, positions and splits.%n",
                slot.code(),clean.ticks,clean.hitsTaken,played);
        check(impacts==before+1,"incident did not reproduce");
    }
    void visit() throws IOException{
        final int which=(int)(visits%6), challengeId=(int)((visits/6+which)%3);
        step(NUM_1+which);ready();
        check(level==which && slot.starter() && slot.best()==null,"slot select");
        var reference=renderer;
        int count=renderer.totalTriangles();
        var now=new Stable(count,slot.code(),slot.source(),race.route.ticks());
        Stable old=baseline.putIfAbsent(which,now);
        check(old==null||old.equals(now),"starter drift");
        if(which==0){
            step(ENTER);step(F,G);
            check(game.bell.ticks==24 && game.bell.count==1 && game.bell.grapples==1,"opening");
            step(R);check(game.bell.ticks==0,"retry");
            step(BACKSPACE);ready();
            step(L);
        }
        int basic=watch();
        step(N);ready();
        String alternate=slot.source();
        String code=slot.code();
        check(!slot.starter() && alternate.equals(maps.store.load(which)),"generate");
        int random=race.route.ticks();
        step(Z);check(slot.starter(),"undo");
        step(Y);ready();check(alternate.equals(slot.source()) && random==race.route.ticks(),"redo");
        // Keep guide cancellation and the save/reload path active over many edits.
        if(visits/6%3==1)watch();
        step(HOME);ready();check(slot.starter(),"restore");
        step(J);step(NUM_1+challengeId);
        check(page==Page.COURSES && slot.starter(),"confirmation");
        step(ENTER);ready();
        check(Challenges.find(slot.source())==challengeId && race.source==WorkshopRace.Source.EXPERT,"challenge");
        check(race.route.ticks()==EXPERT[challengeId],"expert length "+race.route.ticks());
        step(I);check(page==Page.REPLAY && review.tick()==0,"review");
        step(RIGHT_BRACKET);check(review.tick()==1,"advance");
        step(B);step();
        check(waitingForPractice() && game.bell.ticks==1,"take over");
        step(W);check(!waitingForPractice() && game.bell.ticks>1,"play from review");
        step(R);check(waitingForPractice() && game.bell.ticks==1,"drill retry");
        step(BACKSPACE);check(page==Page.REPLAY && review.tick()==1,"return");
        step(ESCAPE);ready();
        int expert=watch();
        step(HOME);ready();
        check(slot.starter() && maps.store.load(which).equals(slot.source()),"draft after challenge");
        check(maps.risk()<0 && slot.best()==null && slot.latest==null,"score or unsaved edit");
        check(renderer==reference && count==renderer.totalTriangles(),"stage geometry");
        var vm=Runtime.getRuntime();
        ++visits;
        out.printf("%.3f,%d,%d,%d,%s,%d,%d,%d,%d,%d,%d,%d,%.3f,%d,%d,%d,%s,%d%n",
            (System.nanoTime()-origin)*1e-9,visits,which+1,challengeId+1,code,basic,random,expert,
            cleared,ticks,frames,count,peakFrame,BufferUtils.getAllocatedBytesUnsafe(),
            vm.totalMemory()-vm.freeMemory(),Thread.getAllStackTraces().size(),options.zh?"zh":"en",impacts);
        check(!out.checkError(),"log");
        peakFrame=0;
    }
    @Override public void render(){
        if(testing)return;
        testing=true;
        var gfx=(Lwjgl3Graphics)Gdx.graphics;
        check(hidden && silent && glfwGetWindowAttrib(gfx.getWindow().getWindowHandle(),GLFW_VISIBLE)==GLFW_FALSE,"window");
        Input backend=Gdx.input;
        Gdx.input=virtual(backend);focused=true;
        try{
            origin=next=System.nanoTime();
            ready();
            if(replayMap!=null){
                impact();
                complete=true;
            }else{
                do {visit();} while(minutes==0?visits<18:(System.nanoTime()-origin)*1e-9<minutes*60.);
                complete=baseline.size()==6;
            }
        }catch(IOException failure){throw new UncheckedIOException(failure);}
        finally{Gdx.input=backend;focused=false;}
        Gdx.app.exit();
    }
    public static void main(String[] args)throws IOException{
        Locale.setDefault(Locale.ROOT);
        Path root=Path.of(args[0]).toAbsolutePath(), profile=root.resolve("isolated");
        Files.createDirectory(profile);
        int minutes=Integer.parseInt(args[1]);
        if(minutes<0 || minutes>1440)throw new IllegalArgumentException("duration");
        try(var out=new PrintWriter(Files.newBufferedWriter(root.resolve("visits.csv"),StandardOpenOption.CREATE_NEW),true)){
            out.println("seconds,visits,starter,challenge,generated,starterTicks,generatedTicks,expertTicks,clears,clearTicks,frames,triangles,peakMs,unsafeBytes,heapBytes,threads,language,routesWithHits");
            var app=new WorkshopShift(profile,out,minutes);
            if(args.length==3){
                app.replayMap=Path.of(args[2]);
                Files.copy(app.replayMap,profile.resolve("slot-5.txt"));
            }
            var cfg=Launcher.configuration(app,true,true);
            cfg.setWindowedMode(960,540);cfg.setInitialVisible(false);cfg.disableAudio(true);
            new Lwjgl3Application(app,cfg);
            app.check(app.complete,"did not finish");
            app.check(BufferUtils.getAllocatedBytesUnsafe()==0,"native buffers pending");
            System.out.printf("Passed on %s, %d visits, %d clears, %d ticks, %d frames, 0 tracked native bytes after dispose.%n",
                System.getProperty("java.version"),app.visits,app.cleared,app.ticks,app.frames);
        }
    }
}
