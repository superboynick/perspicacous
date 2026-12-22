package bell;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static com.badlogic.gdx.Input.Keys.*;

/** Exercise transport with 18 S runs and 24 unmodified shared race files. */
public final class VisitSplits extends Cutline {
    private final Set<Integer> held=new HashSet<>(), pressed=new HashSet<>();
    private final Path folder, ghosts;
    private boolean done;
    private int frames, visits, packed, unique, pauses, backward, forward, previous, next, tie, nearPrev, nearNext;
    private final List<String> log=new ArrayList<>(List.of("run,key,from_tick,expected_tick,actual_tick,splits,head"));
    private String title;
    private boolean draw,full;
    private int mapTests,mapMisses;

    private VisitSplits(Path root, Path ghosts)throws IOException {
        super(Files.createTempDirectory(root,"profile-"),new Options(),true);
        options.zh=true;
        options.quality=0;
        folder=root;
        this.ghosts=ghosts;
    }
    private Input virtualInput(Input original) {
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (proxy,method,args)->switch(method.getName()) {
                    case "getX","getY" -> 1;
                    case "isKeyPressed" -> held.contains((Integer)args[0]);
                    case "isKeyJustPressed" -> pressed.contains((Integer)args[0]);
                    case "isButtonPressed","isButtonJustPressed" -> false;
                    case "setCursorCatched","setCursorPosition" -> throw new AssertionError("Native pointer request");
                    default -> method.invoke(original,args);
                });
    }
    @Override protected void captureMouse(boolean on){if(on)throw new AssertionError("Unexpected live race");}
    @Override protected void openRaceFolder(Path folder){throw new AssertionError("Unexpected folder");}
    @Override protected void display(float dt){if(draw||full)super.display(dt);}

    private void check(boolean ok,String what){if(!ok)throw new AssertionError(title+" frame "+frames+": "+what);}
    private void frame() {
        frames++;
        super.render();
        check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"GL");
        check(page!=Page.REPLAY || viewer.valid(),"recording");
        pressed.clear();
    }
    private void key(int code) {held.add(code); pressed.add(code);frame();held.remove(code);}
    private void snap(String stem){
        draw=true;frame();draw=false;
        Pixmap p=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        PixmapIO.writePNG(Gdx.files.absolute(folder.resolve(stem+".png").toAbsolutePath().toString()),p,2,true);
        p.dispose();
    }
    // Move by selecting the preceding split through the map. This deliberately
    // does not use any A/D jumps to set up an A/D test.
    private void at(int index, int[] bounds){
        if(index==bounds.length-1)key(END);
        else {
            key(HOME);
            if(index>0){
                held.add(TAB);
                // Direct numerical row traversal avoids pixel-coordinate assumptions.
                int direction=index>bounds.length/2?UP:DOWN;
                for(int i=0;i<(direction==DOWN?index:bounds.length-1-index);i++)key(direction);
                key(ENTER);held.remove(TAB);frame();
            }
        }
        check(viewer.paused() && viewer.tickNumber()==bounds[index],
                "unreliable test setup expected "+bounds[index]+" got "+viewer.tickNumber());
    }
    private int position(int code,int expected,String label){
        int from=viewer.tickNumber();
        key(code);
        int actual=viewer.tickNumber();
        log.add(title+","+label+","+from+","+expected+","+actual+","+viewer.session().trace.splits.size()+","+viewer.time());
        visits++;
        check(viewer.paused(),"unpaused");
        return actual==expected?0:1;
    }
    private void probe(String name) {
        title=name;
        check(page==Page.REPLAY,"not in replay");
        var tape=viewer.recording();
        var track=tape.player();
        var edges=new ArrayList<Integer>();
        edges.add(0);
        int last=0;
        while(!track.finished()){
            check(track.step(),"step");
            int n=track.session().trace.splits.size();
            if(n!=last||track.finished()){
                edges.add(track.tickNumber());
                if(n-last>1)tie++;
            }
            last=n;
        }
        var ticks=edges.stream().mapToInt(i->i).toArray();
        int len=ticks.length-1;
        check(viewer.splits().rows.size()==len,"lost playable row");
        packed+=last;
        unique+=len;
        key(END);
        for(int i=0;i<len;i++){
            at(i,ticks);
            if(i>0){
                // Revisit this split by stepping from the preceding tick.
                // The map should now offer the next playable leg.
                key(COMMA);key(PERIOD);
                check(viewer.tickNumber()==ticks[i],"manual step");
                held.add(TAB);frame();
                if(title.equals("guide-2-3")&&ticks[i]==715)snap("peaks-map");
                mapMisses+=position(ENTER,ticks[i],"stepped_map_enter");
                mapTests++;
                held.remove(TAB);frame();
                at(i,ticks);
            }
            forward+=position(D,ticks[i+1],"D");
            if(i==0 && title.equals("guide-2-1"))snap("whiteout-d");
            at(i+1,ticks);
            backward+=position(A,ticks[i],"A");
            if(ticks[i+1]==715 && title.equals("guide-2-3"))snap("peaks-a");
            at(i+1,ticks);
            key(COMMA);
            check(viewer.tickNumber()+1==ticks[i+1],"comma");
            nearNext+=position(D,ticks[i+1],"comma_D");
            next++;
            if(i==0||ticks[i+1]==ticks[i]+1)continue;
            at(i,ticks);
            key(PERIOD);
            check(viewer.tickNumber()==ticks[i]+1,"period");
            nearPrev+=position(A,ticks[i],"period_A");previous++;
        }
        pauses++;
        key(ESCAPE);
        check(page==Page.COURSES,"return");
    }
    private void tests()throws IOException {
        for(int m=0;m<3;m++){
            selectCampaign(m);
            for(int i=0;i<6;i++){
                if(i>0)key(DOWN);
                check(level==i,"level");
                key(V);probe("guide-"+(m+1)+"-"+(i+1));
            }
        }
        try(var files=Files.list(ghosts)){
            for(Path p:files.sorted().toList()){
                if(!p.toString().endsWith(".ctape"))continue;
                filesDropped(new String[]{p.toString()});frame();
                probe("friend-"+p.getFileName().toString().replace(".ctape",""));
            }
        }
        check(pauses==42 && packed==377 && unique==394 && tie==7,"incomplete comparison");
        check(scores.finished()==0 && duel==null && circuit==null,"changed personal data");
        Files.write(folder.resolve("trace.csv"),log);
        System.out.printf("Tapes %d | transport events %d | objectives %d | grouped hits %d | playable rows %d%n",
                pauses,visits,packed,tie,unique);
        System.out.printf("Mismatched D %d/%d, A %d/%d, comma_D %d/%d, period_A %d/%d%n",
                forward,unique,backward,unique,nearNext,next,nearPrev,previous);
        System.out.printf("Map Enter after a manual step mismatched %d/%d%n",mapMisses,mapTests);
        System.out.printf("Frames %d; totals mismatched %d/%d%n",frames,forward+backward+nearNext+nearPrev+mapMisses,visits);
        done=true;
    }
    @Override public void render(){
        if(done)return;
        Input original=Gdx.input;
        try{
            Gdx.input=virtualInput(original);focused=true;frame();tests();
        }catch(IOException e){throw new AssertionError(e);}
        finally{Gdx.input=original;Gdx.app.exit();}
    }
    public static void main(String[] args)throws IOException{
        VisitSplits app=new VisitSplits(Files.createDirectories(Path.of(args[0])),Path.of(args[1]));
        app.full=args.length>4 && "full".equals(args[4]);
        var config=Launcher.configuration(app,true,true);
        config.setWindowedMode(Integer.parseInt(args[2]),Integer.parseInt(args[3]));
        new Lwjgl3Application(app,config);
        if(!app.done)throw new AssertionError("aborted");
    }
}
