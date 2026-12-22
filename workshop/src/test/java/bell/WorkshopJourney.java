package bell;

import bell.game.Run;
import bell.workshop.DraftStore;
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
import java.util.HashSet;
import java.util.Set;

import static com.badlogic.gdx.Input.Keys.*;

/** Exercise the actual menus, renderer, autosave and 120 Hz game with process-local input. */
public final class WorkshopJourney extends Workshop {
    private static final String STRAIGHT="""
            #######
            #..E..#
            #.....#
            #..S..#
            #.....#
            #.....#
            #.....#
            #..@..#
            #######
            """;
    private final Set<Integer> down=new HashSet<>(), edges=new HashSet<>();
    private final Path report;
    private int x,y,button=-1,click=-1,frames;
    private boolean finished, grab;

    private WorkshopJourney(Path folder){
        super(folder.resolve("profile"),new Options(),true,true);
        report=folder;
        options.zh=true;
    }

    private Input virtual(Input backend){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (p,m,args)->switch(m.getName()){
                    case "getX" -> x;
                    case "getY" -> y;
                    case "isKeyPressed" -> down.contains((Integer)args[0]);
                    case "isKeyJustPressed" -> edges.contains((Integer)args[0]);
                    case "isButtonPressed" -> button==(Integer)args[0];
                    case "isButtonJustPressed" -> click==(Integer)args[0];
                    case "setCursorCatched","setCursorPosition" -> throw new AssertionError("Native pointer");
                    default -> m.invoke(backend,args);
                });
    }

    @Override protected void captureMouse(boolean on){grab=on;}

    private void verify(boolean ok,String name){
        if(!ok)throw new AssertionError(name+" / frame "+frames+" / "+page+" / slot "+(level+1));
    }

    private void step(double seconds){
        ++frames;
        frame(seconds);
        verify(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"OpenGL");
        verify(grab==(page==Page.PLAY && race.mode!=WorkshopRace.Mode.DEMO),"Mouse capture");
        edges.clear();
        click=-1;
    }
    private void step(){step(1./60);}
    private void startKey(int key){down.add(key);edges.add(key);}
    private void key(int key){startKey(key);step();down.remove(key);}

    private void point(float u,float v){
        float scale=Gdx.graphics.getWidth()/canvas.span;
        x=Math.round((u-canvas.left)*scale);
        y=Math.round((v-canvas.top)*scale);
    }

    private void cell(int col,int row){
        point(board.x0+(col+.5f)*board.size,board.z0+(row+.5f)*board.size);
    }
    private void press(int which){click=button=which;step();}
    private void release(){button=-1;step();}

    private void button(float u,float v,int action){
        point(u,v);
        verify(ui.at(canvas.mouseX(x),canvas.mouseY(y))==action,"Button "+action);
        press(Input.Buttons.LEFT);
        release();
    }

    private void save(String name){
        Pixmap p=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try {PixmapIO.writePNG(Gdx.files.absolute(report.resolve(name+".png").toString()),p,2,true);}
        finally {p.dispose();}
    }

    private void ready(){
        long limit=System.nanoTime()+3_000_000_000L;
        do{step(.06);}while((rebuilding||race.planning()) && System.nanoTime()<limit);
        verify(!rebuilding && race.route!=null,"Preview and guide");
        step();
    }

    private void editor() throws IOException {
        ready();
        String starter=slot.source();
        verify(page==Page.HOME && slot.starter() && slot.walk.steps()==26 && slot.open.steps()==16,"First board");
        save("workshop");
        button(637,802,OPEN);
        verify(routeMode==2,"Show shortcut");
        save("shortcut");
        key(TAB);verify(routeMode==0,"Hide route");
        key(TAB);verify(routeMode==1,"Show route");
        button(1371,333,CAMERA);
        verify(direction==1,"Turn preview");
        for(int i=0;i<3;i++)key(T);
        verify(direction==0,"Return north");
        key(F1);verify(page==Page.HELP,"Help");
        save("help");
        key(L);verify(!options.zh,"English");
        save("help-en");
        key(F1);verify(page==Page.HOME,"Exit help");
        key(L);
        // One fast drag crosses five floor cells. It is one undo operation.
        cell(2,2);press(Input.Buttons.LEFT);cell(6,2);step();release();
        for(int i=2;i<=6;i++)verify(slot.draft.at(i,2)=='#',"Drag interpolation");
        String changed=slot.source();
        verify(changed.equals(maps.store.load(0)),"Autosave");
        key(Z);verify(starter.equals(slot.source()) && !slot.draft.canUndo(),"Undo stroke");
        down.add(CONTROL_LEFT);down.add(SHIFT_LEFT);key(Z);down.clear();
        verify(changed.equals(slot.source()),"Redo shortcut");
        button(115,603,UNDO);
        button(188,603,REDO);
        verify(changed.equals(slot.source()),"Redo button");
        key(Z);
        cell(9,8);press(Input.Buttons.LEFT);release();
        verify(slot.walk.steps()==26 && slot.open.steps()==26,"Closed shortcut");
        cell(9,8);press(Input.Buttons.RIGHT);release();
        verify(slot.walk.steps()==16 && slot.open.steps()==16,"Open passage");
        key(Z);key(Z);
        cell(9,8);press(Input.Buttons.MIDDLE);release();
        verify(MapBoard.TOOLS.charAt(brush)=='%',"Pick tile");
        button(82,315,TILE+4);
        cell(10,8);press(Input.Buttons.LEFT);release();
        verify(slot.draft.at(6,12)=='.' && slot.draft.at(10,8)=='@' && slot.open.steps()==16,"Move start");
        key(Z);
        cell(12,2);press(Input.Buttons.RIGHT);release();
        cell(0,2);press(Input.Buttons.RIGHT);release();
        verify(slot.source().equals(starter),"Protected objective and border");
        button(59,199,TILE);
        key(N);verify(!starter.equals(slot.source()),"New maze");
        key(B);verify(!starter.equals(slot.source()),"Campaign copy");
        key(HOME);verify(starter.equals(slot.source()),"Restore starter");
        point(100,130);
    }

    private void allGuides(){
        int total=0;
        for(int i=0;i<6;i++){
            if(i%2==0)button(570+72*i,55,SLOT+i);
            else key(NUM_1+i);
            ready();
            verify(level==i && slot.starter() && slot.best()==null,"Independent slot");
            int target=race.route.ticks();
            save("slot-"+(i+1));
            if(i==0)button(1264,710,GUIDE);
            else key(V);
            verify(page==Page.PLAY && race.mode==WorkshopRace.Mode.DEMO,"Watch");
            if(i==0){
                key(SPACE);verify(page==Page.PAUSE,"Pause guide");
                key(ENTER);
            }
            for(int n=0;page==Page.PLAY && n<target/12+25;n++){
                step(.1);
                if(n==18)save("demo-"+(i+1));
            }
            verify(page==Page.RESULTS && game.state()==Run.State.CLEARED && game.bell.ticks==target,"Replay guide");
            verify(slot.best()==null && !race.record && game.bell.hitsTaken==0,"Guide affected record or health");
            total+=target;
            if(i==0){
                save("result");
                key(ENTER);
                verify(page==Page.PLAY && race.mode==WorkshopRace.Mode.CHASE && opponent()!=null,"Guide chase");
                key(BACKSPACE);
            }else key(ESCAPE);
            verify(page==Page.HOME,"Return from guide");
        }
        System.out.println("6 starters / "+total+" ticks / guides leave all records empty");
        key(NUM_1);ready();
    }

    private void timing(){
        button(1200,633,TEST);
        verify(page==Page.PLAY && game.state()==Run.State.READY && race.mode==WorkshopRace.Mode.SOLO,"Try map");
        startKey(F);startKey(G);step(22./120);
        verify(game.bell.ticks==22 && game.bell.count==0,"Seal before tick 23");
        step(1./120);
        verify(game.bell.count==1 && game.bell.grapples==1,"Hook opening");
        save("seal");
        down.clear();startKey(W);
        key(R);step(.025);
        verify(game.bell.ticks==3,"Hold forward over retry");
        startKey(L);startKey(G);step(.20);
        verify(game.bell.ticks==27 && !options.zh,"Language key preserves time");
        down.remove(L);down.remove(G);
        filesDropped(new String[]{"ignored.txt"});
        step(.20);verify(game.bell.ticks==51 && page==Page.PLAY,"Drop preserves time");
        key(L);key(TAB);verify(tab,"Map");
        step();verify(!tab,"Release map");
        focus(false);double paused=game.time();step(.20);
        verify(page==Page.PAUSE && game.time()==paused,"Pause on focus loss");
        focus(true);key(ENTER);step();
        verify(page==Page.PLAY && race.keys.input.forward==0,"No stale movement");
        down.clear();step();startKey(W);step();
        verify(race.keys.input.forward==1,"Forward rearmed");
        down.clear();key(F1);
        verify(page==Page.HELP,"Help in game");
        key(ESCAPE);verify(page==Page.PAUSE,"Help to pause");
        key(ESCAPE);
        verify(page==Page.HOME,"Pause to editor");
        options.keys.bind(KeyLayout.Action.RETRY,G);
        key(V);key(G);
        verify(page==Page.PLAY && race.mode==WorkshopRace.Mode.CHASE,"Demo navigation after rebinding retry");
        key(W);key(G);verify(game.state()==Run.State.READY,"Rebound retry");
        key(ESCAPE);key(menuRetry());verify(page==Page.PLAY,"Menu retry");
        options.keys.reset();
        key(BACKSPACE);
    }

    private void drop(Path path){filesDropped(new String[]{path.toString()});step();}

    private void importsAndRecords() throws IOException {
        Path file=report.resolve("直线 01.maze");
        String initial=slot.source();
        for(String bad:new String[]{"\u0085","X".repeat(4097),"###\n###\n###",STRAIGHT.replace('S','。')}){
            drop(Files.writeString(file,bad));
            verify(page==Page.HOME && noticeTime>0 && slot.source().equals(initial),"Malformed import");
        }
        Files.writeString(file,"\ufeff"+STRAIGHT.replace("\n","\r\n"));
        drop(file);verify(page==Page.COURSES,"Confirm drop");
        save("import");
        key(ESCAPE);verify(page==Page.HOME && slot.source().equals(initial),"Cancel import");
        drop(file);key(ENTER);ready();
        verify(slot.source().equals(STRAIGHT) && slot.open.steps()==6,"Load external map");
        key(Z);verify(slot.source().equals(initial),"Undo import");
        key(Y);ready();
        key(X);
        Path exported;
        try(var stream=Files.list(home.resolve("exports"))){exported=stream.findFirst().orElseThrow();}
        verify(DraftStore.read(exported).equals(STRAIGHT),"Export text");
        key(G);verify(race.mode==WorkshopRace.Mode.CHASE && page==Page.PLAY,"Race guide");
        startKey(W);startKey(F);
        for(int n=0;n<300 && page==Page.PLAY;n++){
            step();
            if(n==24)save("chase");
        }
        down.clear();
        verify(page==Page.RESULTS && game.state()==Run.State.CLEARED,"Manual finish");
        verify(race.record && race.persisted && slot.best()!=null,"Write personal record");
        double fastest=game.time();
        save("winner");
        key(ESCAPE);
        WorkshopMaps other=new WorkshopMaps(home);
        verify(other.slot().best()!=null && other.slot().best().time()==fastest && scores.finished()==0,
                "Reload record outside campaign");
        key(ENTER);
        verify(opponent()!=null && opponent().time()==fastest,"Replay personal ghost");
        Session stale=game;
        key(BACKSPACE);
        cell(1,1);press(Input.Buttons.LEFT);release();
        verify(slot.best()==null,"Different layout has no ghost");
        try{slot.record(stale);throw new AssertionError("Stale score accepted");}
        catch(IllegalArgumentException expected){ /* A different layout owns this run. */ }
        key(Z);verify(slot.best()!=null && slot.best().time()==fastest,"Undo restores ghost");
        key(HOME);ready();
        verify(slot.best()==null && Files.readString(file).startsWith("\ufeff"),"No write to imported file");
    }

    private void conflicts() throws IOException {
        // Two windows loaded the same non-starter. Only one can replace it.
        key(N);String local=slot.source();
        var second=new WorkshopMaps(home).slot();
        verify(second.source().equals(local),"Second window loaded");
        second.generate();
        second.save();
        String foreign=second.source();
        verify(!foreign.equals(local),"Second window changed file");
        cell(9,8);press(Input.Buttons.RIGHT);release();
        if(slot.source().equals(local))key(B);
        verify(slot.storage()==WorkshopMaps.Storage.CONFLICT && slot.atRisk(),"Concurrent write blocked");
        key(Z);verify(slot.source().equals(local) && slot.atRisk(),"Undo does not mask conflict");
        key(NUM_2);key(ENTER);
        verify(!closeWindow() && level==0 && page==Page.QUIT && !grab,"Guard system close");
        verify(!closeWindow(),"Guard repeated close");
        step();save("conflict");
        key(ESCAPE);key(X);
        verify(!slot.atRisk() && closeWindow(),"Export makes close safe");
        verify(maps.store.load(0).equals(foreign),"Foreign file preserved");
        key(ESCAPE);verify(page==Page.QUIT,"Exit dialog");
        button(500,623,Workshop.BACK);
        verify(page==Page.HOME,"Cancel exit");
    }

    @Override public void render(){
        if(finished)return;
        Input actual=Gdx.input;
        try {
            Gdx.input=virtual(actual);
            focused=true;
            editor();
            allGuides();
            timing();
            importsAndRecords();
            conflicts();
            finished=true;
            System.out.printf("Workshop journey passed at %dx%d in %d frames. Results in %s%n",
                    Gdx.graphics.getWidth(),Gdx.graphics.getHeight(),frames,report);
        } catch(IOException failure){
            throw new AssertionError("Temporary profile",failure);
        } finally {
            Gdx.input=actual;
            Gdx.app.exit();
        }
    }

    public static void main(String[] args) throws IOException {
        Path parent=Files.createDirectories(Path.of(args.length==0?"build/workshop-report":args[0]).toAbsolutePath());
        WorkshopJourney app=new WorkshopJourney(Files.createTempDirectory(parent,"run-"));
        var config=Launcher.configuration(app,true,true);
        config.setWindowedMode(args.length>1?Integer.parseInt(args[1]):1440,args.length>2?Integer.parseInt(args[2]):810);
        new Lwjgl3Application(app,config);
        if(!app.finished)throw new AssertionError("Workshop journey interrupted");
    }
}
