package bell;

import bell.game.Run;
import bell.workshop.MapReplay;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import static com.badlogic.gdx.Input.Keys.*;
import static org.lwjgl.glfw.GLFW.*;

/** Isolated, silent, hidden-window confirmation of the packaged editor and incoming tapes. */
public class CheckUI extends Workshop {
    final Path folder, runs;
    private int key=-1, frames;
    private final java.util.Set<Integer> held=new java.util.HashSet<>(), touched=new java.util.HashSet<>();
    private static final int[] KEYS={W,A,S,D,F,G,C,SHIFT_LEFT,E,SPACE};
    private boolean done;
    private CheckUI(Path root,Path runs){
        super(root.resolve("profile"),new Options(),true,true);
        this.folder=root;
        this.runs=runs;
        options.zh=true;
    }
    private Input virtual(Input backend){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (p,m,args)->switch(m.getName()){
                case "getX","getY" -> 0;
                case "isKeyPressed" -> key==(Integer)args[0]||held.contains((Integer)args[0]);
                case "isKeyJustPressed" -> key==(Integer)args[0]||touched.contains((Integer)args[0]);
                case "isButtonPressed","isButtonJustPressed" -> false;
                case "setCursorCatched","setCursorPosition" -> throw new AssertionError("Unexpected pointer access");
                default -> m.invoke(backend,args);
            });
    }
    private void verify(boolean ok,String name){
        if(!ok) throw new AssertionError(name+" at "+frames+" ("+page+", slot "+(level+1)+")");
    }
    private void step(double seconds){
        frames++;
        frame(seconds);
        verify(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"OpenGL");
        key=-1;
    }
    private void step(){step(1./60);}
    private void key(int code){key=code;step();}
    private void snap(String name){
        if(Boolean.getBoolean("capture")){
            Pixmap image=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
            try { PixmapIO.writePNG(Gdx.files.absolute(folder.resolve(name+".png").toString()),image,2,true); }
            finally { image.dispose(); }
        }
    }
    private void waitMap(){
        long end=System.nanoTime()+10_000_000_000L;
        do{step(.1);}while((rebuilding||race.planning())&&System.nanoTime()<end);
        verify(!rebuilding&&!race.planning()&&page==Page.HOME,"Editor");
        step();
    }
    private void importOne(Path path,boolean guest,boolean same){
        filesDropped(new String[]{path.toString()});
        long end=System.nanoTime()+10_000_000_000L;
        do{step();}while(page==Page.HOME&&System.nanoTime()<end);
        verify(page==Page.COURSES && (incoming!=null)==guest && sameLayout()==same,"Confirm");
        key(ENTER);
        waitMap();
    }
    private void align(int target){
        for(int n=0;n<550 && page==Page.PLAY && game.bell.ticks<target;n++){
            int left=target-game.bell.ticks;
            step(Math.min(left,12)/120.);
        }
        verify(game.bell.ticks==target,"Demo at "+target+" saw "+game.bell.ticks);
    }
    private void jump(int action,int expected){
        key(action);
        for(int k=0;k<110 && review.seeking();k++)step();
        verify(!review.seeking()&&review.tick()==expected,"Review sought "+expected+", reached "+review.tick());
    }
    private void sample(String label,int tick,int id,int dx,int dz) throws IOException {
        Path map=runs.resolve(label+".maze"), recording=runs.resolve(label+".mazerun");
        MapReplay tape=MapReplay.load(recording);
        key(NUM_1+tape.slot());waitMap();
        importOne(map,false,false);
        verify(slot.source().equals(tape.source()) && slot.index==tape.slot(),"Map and slot");
        verify(race.route==null&&slot.walk.steps()==-1&&slot.open.steps()==-1&&slot.open.missing().size()==1,"Walking status");
        var point=slot.open.missing().get(0);
        verify(point.col()==dx&&point.row()==dz&&slot.draft.at(dx,dz)=='S',"Missing seal");
        if(routeMode==1)key(TAB);
        verify(routeMode==2,"After breaking planks");
        snap(label+"-board");key(L);snap(label+"-board-en");key(L);
        key(V);verify(page==Page.HOME,"No guide");
        key(ENTER);step();verify(page==Page.PLAY&&race.mode==WorkshopRace.Mode.SOLO,"Try an original map");
        key(BACKSPACE);waitMap();
        key(HOME);waitMap();
        key(NUM_1);waitMap();
        importOne(recording,true,false);
        verify(slot.index==tape.slot() && slot.source().equals(tape.source()),"Direct import selected the recording slot");
        importOne(recording,true,true);
        verify(race.route!=null&&race.route.ticks()==tape.ticks()&&race.source==WorkshopRace.Source.GUEST,"Guest guide");
        key(V);step();
        verify(page==Page.PLAY&&race.mode==WorkshopRace.Mode.DEMO,"Watch");
        if(label.equals("3-321")){
            align(1989);snap(label+"-hook");align(2072);snap(label+"-jump");
        }
        align(tick-1);snap(label+"-before");
        verify(game.bell.count==id-1,"Before special seal");
        align(tick);snap(label+"-seal");
        verify(game.bell.count==id,"Special seal");
        align(tape.ticks());
        verify(page==Page.RESULTS && game.bell.hitsTaken==0 && game.state()==Run.State.CLEARED &&
            game.trace.points.equals(tape.trace().points) && game.trace.splits.equals(tape.trace().splits),"Demo through exit");
        verify(slot.best()==null && !race.record && race.completed==null,"Record after demo");
        snap(label+"-result");
        key(ESCAPE);waitMap();key(I);step();verify(page==Page.REPLAY&&review.tick()==0,"Review start");
        for(int i=0;i<id;i++){
            key(D);
            for(int k=0;k<100&&review.seeking();k++)step();
            verify(!review.seeking()&&review.scene.bell.count==i+1,"Review at seal "+(i+1));
        }
        verify(review.tick()==tick,"Review tick");snap(label+"-review");
        if(label.startsWith("3-")){
            jump(END,tape.ticks());jump(A,tick);
            if(label.equals("3-321")){
                jump(LEFT,2089);jump(LEFT,1969);jump(RIGHT_BRACKET,1989);
                jump(RIGHT_BRACKET,1991);jump(RIGHT_BRACKET,1997);
                jump(LEFT_BRACKET,1991);jump(LEFT_BRACKET,1989);jump(COMMA,1988);
            }else{
                jump(LEFT_BRACKET,1479);jump(COMMA,1478);
            }
        }else jump(COMMA,tick-1);
        int wanted=review.tick();
        key(B);step();verify(race.mode==WorkshopRace.Mode.DRILL&&race.waiting&&game.bell.ticks==wanted,"Practice handoff");
        var rows=Files.readAllLines(runs.resolve(label+"-keys.csv"));
        for(int n=wanted/2;game.bell.ticks<tick;n++) {
            String[] row=rows.get(n+1).split(",");
            verify(game.bell.ticks==2*n,"Live practice frame");
            for(int i=0;i<KEYS.length;i++) {
                if(row[i+3].equals("0"))held.remove(KEYS[i]);
                else if(held.add(KEYS[i]))touched.add(KEYS[i]);
            }
            game.player.look(Integer.parseInt(row[1])*options.radiansPerPixel(),-Integer.parseInt(row[2])*options.radiansPerPixel());
            step();touched.clear();
            verify(!race.waiting&&game.bell.ticks==2*n+2,"Practice clock");
        }
        held.clear();
        verify(game.bell.count==id && game.bell.hitsTaken==0 && game.trace.splits.equals(tape.trace().splits.subList(0,id)),"Practice route reached the seal");
        key(BACKSPACE);step();
        verify(page==Page.REPLAY&&review.tick()==wanted,"Back to review");
        key(G);step();verify(page==Page.PLAY&&race.mode==WorkshopRace.Mode.CHASE&&opponent()!=null,"Chase");
        key(BACKSPACE);waitMap();verify(slot.best()==null,"Training leaves records empty");
        System.out.printf("%s, seal %d at tick %d, reviewed and raced%n",label,id,tick);
    }
    @Override public void render(){
        if(done)return;
        Input actual=Gdx.input;
        try{
            long handle=((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle();
            verify(glfwGetWindowAttrib(handle,GLFW_VISIBLE)==GLFW_FALSE,"Hidden window");
            Gdx.input=virtual(actual);
            focused=true;
            waitMap();
            sample("3-321",2209,7,9,14);
            sample("3-992",1523,5,9,7);
            sample("5-373",137,2,15,22);
            sample("5-732",325,2,9,22);
            verify(closeWindow(),"Safe close");
            done=true;
            System.out.println("PASS hidden "+Gdx.graphics.getWidth()+" x "+Gdx.graphics.getHeight()+" in "+frames+" frames");
        }catch(IOException ex){throw new AssertionError(ex);}
        finally{Gdx.input=actual;Gdx.app.exit();}
    }
    public static void main(String[] args)throws IOException {
        Path dir=Files.createDirectory(Path.of(args[0]).toAbsolutePath());
        CheckUI app=new CheckUI(dir,Path.of(args[1]).toAbsolutePath());
        var cfg=Launcher.configuration(app,true,true);
        cfg.setWindowedMode(Integer.parseInt(args[2]),Integer.parseInt(args[3]));
        cfg.setInitialVisible(false);
        cfg.disableAudio(true);
        new Lwjgl3Application(app,cfg);
        if(!app.done)throw new AssertionError("UI interrupted");
    }
}
