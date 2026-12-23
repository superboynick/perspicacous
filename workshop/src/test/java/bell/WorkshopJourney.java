package bell;

import bell.game.Aim;
import bell.game.Commands;
import bell.game.Run;
import bell.workshop.DraftStore;
import bell.workshop.Challenges;
import bell.workshop.MapReplay;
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
        // The preview and the next race share the same slot. A new wall
        // needs fresh geometry without recreating the cameras or shaders.
        ready();
        var stageRenderer=renderer;
        int triangles=renderer.totalTriangles();
        cell(9,8);press(Input.Buttons.LEFT);release();
        verify(slot.walk.steps()==26 && slot.open.steps()==26,"Closed shortcut");
        ready();
        verify(renderer==stageRenderer && renderer.totalTriangles()!=triangles,"Replace the preview geometry");
        cell(9,8);press(Input.Buttons.RIGHT);release();
        verify(slot.walk.steps()==16 && slot.open.steps()==16,"Open passage");
        key(Z);key(Z);
        ready();
        verify(renderer==stageRenderer && renderer.totalTriangles()==triangles,"Restore the original preview");
        cell(9,8);press(Input.Buttons.MIDDLE);release();
        verify(MapBoard.TOOLS.charAt(brush)=='%',"Pick tile");
        button(82,315,TILE+4);
        cell(10,8);press(Input.Buttons.LEFT);release();
        verify(slot.draft.at(6,12)=='.' && slot.draft.at(10,8)=='@' && slot.open.steps()==16,"Move start");
        key(Z);
        for(int i=0;i<2;i++){
            char marker=i==0?'@':'E';
            if(i==1)button(188,315,TILE+5);
            cell(1,8);press(Input.Buttons.LEFT);
            for(int x=2;x<=10;x++){cell(x,8);step();}
            cell(11,8);release();
            var expected=new bell.workshop.Draft(starter);
            expected.paint(11,8,marker);
            verify(expected.source().equals(slot.source()) && slot.source().equals(maps.store.load(0)),
                    "Only the marker destination changed");
            key(Z);verify(slot.starter(),"One undo restores a dragged marker");
            int x=i==0?6:12, z=i==0?12:2;
            cell(x,z);press(Input.Buttons.LEFT);cell(x,8);step();cell(x,z);release();
            verify(slot.starter() && slot.draft.canRedo(),"Return the marker without erasing a seal");
        }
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
        key(ENTER);press(Input.Buttons.LEFT);
        key(R);step(.25);
        verify(game.bell.shots==2,"Keep firing over retry");
        key(P);key(R);step(.25);
        verify(game.bell.shots==2,"Keep firing over paused retry");
        key(R);key(R);step(.25);
        verify(game.bell.shots==2,"Keep firing over repeated retries");
        focus(false);step();focus(true);step();key(R);step(.25);
        verify(game.bell.shots==0 && game.time()==0,"Lose focus to cancel a held shot");
        release();press(Input.Buttons.LEFT);step(.25);
        verify(game.bell.shots==2,"New shot after focus loss");
        release();
        focus(false);focus(true);key(G);
        verify(page==Page.PAUSE && game.bell.shots==2,"Ignore stale input after rapid focus change");
        key(ESCAPE);
        cell(9,8);focus(false);focus(true);press(Input.Buttons.LEFT);release();
        verify(slot.starter() && !dragging,"Focus click does not paint");
        focus(false);step();step();focus(true);press(Input.Buttons.RIGHT);release();
        verify(slot.starter() && !dragging,"Delayed focus click does not erase");
        options.keys.bind(KeyLayout.Action.RETRY,G);
        key(V);key(G);
        verify(page==Page.PLAY && race.mode==WorkshopRace.Mode.CHASE,"Demo navigation after rebinding retry");
        key(W);key(G);verify(game.state()==Run.State.READY,"Rebound retry");
        key(ESCAPE);key(menuRetry());verify(page==Page.PLAY,"Menu retry");
        options.keys.reset();
        key(BACKSPACE);
    }

    private void seekDone(){
        for(int i=0;i<200 && review.seeking();i++)step();
        verify(!review.seeking() && review.tick()==review.target,"Seek");
    }

    private void reviewGuide(){
        button(1222,572,INSPECT);
        verify(page==Page.REPLAY && review.tick()==0 && review.keys()==0,"Route review");
        key(RIGHT_BRACKET);
        verify(review.tick()==1 && (review.keys()&WorkshopReview.HOOK)!=0,"Opening action");
        key(D);seekDone();
        verify(review.tick()==23 && review.scene.bell.count==1,"First seal");
        save("analysis");
        key(COMMA);seekDone();
        verify(review.tick()==22 && review.scene.bell.count==0,"Undo a seal");
        key(PERIOD);key(D);seekDone();
        verify(review.tick()==197 && review.scene.bell.count==2,"Second seal");
        key(A);seekDone();verify(review.tick()==23,"Previous seal");
        key(END);seekDone();verify(review.tick()==368 && review.scene.ended(),"End");
        key(SPACE);step(.10);
        verify(review.playing && review.tick()>10 && review.tick()<32,"Restart");
        focus(false);int when=review.tick();step(.25);focus(true);
        verify(!review.playing && review.tick()==when,"Suspend review");
        key(HOME);key(DOWN);key(DOWN);
        verify(review.speed==0,"Quarter speed");
        key(SPACE);int first=review.tick();step(.1);
        verify(review.tick()==first+3,"Rate");
        key(SPACE);
        button(1050,809,RATE);
        verify(review.speed==1,"Rate button");
        point(439,806);press(Input.Buttons.LEFT);
        point(715,805);step();release();seekDone();
        verify(review.tick()==184 || Math.abs(review.tick()-184)<=1,"Timeline");
        cell(6,12);press(Input.Buttons.LEFT);release();seekDone();
        verify(review.tick()<=2,"Seek along route");
        key(RIGHT);seekDone();
        verify(review.tick()>=120 && review.tick()<=122,"Seek one second");
        key(L);save("analysis-en");key(L);
        key(HOME);key(D);seekDone();
        float speed=review.scene.player.speed;
        button(1236,728,TAKE_OVER);
        verify(race.mode==WorkshopRace.Mode.DRILL && race.waiting && game.bell.ticks==23 &&
                game.player.speed==speed && game.bell.count==1,"Exact practice entry");
        step(.5);verify(game.bell.ticks==23,"Practice waits");
        save("practice");
        options.ghost=false;
        key(TAB);verify(tab && waitingForPractice() && !options.ghost,"Practice clock on map");
        save("practice-map");options.ghost=true;
        key(W);verify(game.bell.ticks==25 && !race.waiting,"Practice play");
        key(R);step();verify(race.waiting && game.bell.ticks==23,"Practice retry");
        key(BACKSPACE);
        verify(page==Page.REPLAY && review.tick()==23 && !review.playing,"Return to review");
        key(G);verify(page==Page.PLAY && race.mode==WorkshopRace.Mode.CHASE && game.bell.ticks==0,"Full chase");
        key(BACKSPACE);
        key(V);step(.10);key(I);verify(page==Page.REPLAY,"From demo");
        key(ESCAPE);
        ready();
    }

    /** Feed real key transitions at 60 Hz for all four challenge objectives. */
    private void hold(int frames,int... keys){
        Set<Integer> next=new HashSet<>();
        for(int code:keys)next.add(code);
        down.retainAll(next);
        for(int code:next)if(!down.contains(code))startKey(code);
        for(int i=0;i<frames && page==Page.PLAY;i++)step();
    }

    private void fork(boolean right){
        hold(34,right?RIGHT:LEFT);
        hold(24,W,F,G);
        hold(40,W,F,Q,SHIFT_LEFT);
        hold(36,W,F,G);
        int strafe=right?D:A;
        hold(5,strafe,E,SHIFT_LEFT);
        for(int i=1;i<4;i++){hold(17,strafe);hold(5,strafe,SHIFT_LEFT);}
        if(right)hold(10,D);
        else{
            hold(7,A);
            for(int i=0;i<5;i++){
                hold(5,S,SHIFT_LEFT);
                hold(17,S);
            }
        }
        down.clear();
        verify(page==Page.RESULTS && game.bell.ticks==(right?347:542) && race.goal.award==(right?4:2),
                "Fork order "+right+" in "+game.bell.ticks);
    }

    private void openingAdvice(int id){
        verify(game.state()==Run.State.READY && race.goal.id==id && !ui.showWalkingRoute(),
                "Fresh challenge without detour arrows");
        String suggestion=ui.opening();
        Aim.Hint choice=ui.allowed(Aim.Hint.BREAK_OR_HOOK);
        boolean zh=options.zh;
        save("opening-"+(id+1));
        if(id==0){
            verify(choice==Aim.Hint.BREAK && ui.allowed(Aim.Hint.HOOK)==Aim.Hint.NONE &&
                    suggestion.contains("SHIFT + F"),"Only dash and fire");
            options.keys.bind(KeyLayout.Action.DASH,SPACE);
            options.keys.bind(KeyLayout.Action.PRIMARY,NUMPAD_ENTER);
            options.zh=false;
            step();
            verify(ui.opening().contains("SPACE + NUMEN"),"Rebound dash and fire");
            save("opening-rebound");
            float yaw=game.player.yaw;
            game.player.yaw=.5f;
            verify(ui.opening().startsWith("R "),"Restore opening aim");
            game.player.yaw=yaw;
        }else if(id==1){
            verify(choice==Aim.Hint.BREAK_OR_HOOK && suggestion.contains("Q"),"Both orders");
        }else{
            verify(choice==Aim.Hint.HOOK && ui.allowed(Aim.Hint.BREAK)==Aim.Hint.NONE &&
                    suggestion.contains("G") && suggestion.contains("E"),"No shots");
            options.keys.bind(KeyLayout.Action.SPECIAL,NUMPAD_0);
            verify(ui.opening().contains("NUM0"),"Rebound demon");
        }
        options.keys.reset();
        options.zh=zh;
        step();
        verify(game.bell.ticks==0,"Opening hint did not start the clock");
    }

    private void earn(int id){
        key(G);
        openingAdvice(id);
        if(id==0){
            hold(15,W,SHIFT_LEFT,F);down.clear();
            verify(page==Page.RESULTS && !maps.goals.complete(id),"Movement disallowed");
            key(R);key(Q);key(Q);hold(15,SHIFT_LEFT,F);down.clear();
            verify(page==Page.RESULTS && game.bell.ticks==26,"Shoot and dash");
        }else if(id==1){
            fork(true);
            verify(!maps.goals.complete(id) && maps.goals.have(4),"Still need the second order");
            key(R);
            verify(ui.opening().contains(options.zh?"左边":"Left"),"Show the missing seal order");
            fork(false);
        }else{
            hold(5,W,G);hold(35,W);hold(5,W,G);hold(65,W);
            hold(6,W,G);hold(10,W);hold(6,W,G);hold(28,W);
            verify(game.bell.open() && game.player.charge==1 && !ui.showWalkingRoute(),
                    "Exit and demon ready together without a detour");
            save("charged-exit");
            hold(5,W,E,SHIFT_LEFT);hold(18,W);hold(5,W,SHIFT_LEFT);
            hold(18,W);hold(5,W,SHIFT_LEFT);hold(18,W);
            down.clear();
            verify(page==Page.RESULTS && game.bell.ticks==442 && game.bell.shots==0,"Skyline no shots");
        }
        verify(race.goal.saved && maps.goals.complete(id),"Challenge mark");
        save("goal-"+(id+1));
        key(ESCAPE);
    }

    private void challenges(){
        button(100,811,GALLERY);verify(page==Page.CHALLENGE_LIST,"Challenge gallery");
        save("challenges");key(L);save("challenges-en");key(L);
        key(NUM_3);verify(page==Page.COURSES,"Confirm challenge");
        key(ESCAPE);verify(page==Page.CHALLENGE_LIST,"Back to challenges");
        point(1466,66);press(Input.Buttons.LEFT);release();
        verify(page==Page.HOME,"Exit gallery");
        for(int i=0;i<3;i++){
            key(J);
            point(288+i*516,450);press(Input.Buttons.LEFT);release();
            verify(page==Page.COURSES && slot.starter(),"Wait for confirmation");
            key(ENTER);ready();
            verify(Challenges.find(slot.source())==i && race.source==WorkshopRace.Source.EXPERT,"Expert available");
            save("challenge-"+(i+1));
            key(I);key(NUM_1);
            verify(race.source==WorkshopRace.Source.AUTO,"Switch to simple route");
            int guide=review.length();
            button(124,254,SOURCE+1);
            verify(race.source==WorkshopRace.Source.EXPERT && review.length()<guide,"Switch to expert shortcut");
            key(RIGHT_BRACKET);
            if(i==2){key(RIGHT_BRACKET);key(RIGHT_BRACKET);key(RIGHT_BRACKET);key(RIGHT_BRACKET);}
            seekDone();
            save("expert-"+(i+1));
            key(END);seekDone();
            verify(review.scene.state()==Run.State.CLEARED,"Replay expert");
            if(i==0){
                key(B);step();
                verify(race.drillStart==0,"Practice short replay");
                startKey(SHIFT_LEFT);startKey(F);
                for(int j=0;j<14;j++)step();
                down.clear();
                verify(page==Page.RESULTS && game.bell.ticks==26 && game.state()==Run.State.CLEARED &&
                        slot.best()==null && race.completed==null,"No record for drill");
                key(ESCAPE);verify(page==Page.REPLAY,"Drill result");
            }
            key(ESCAPE);key(V);
            verify(ui.watching() && race.demoKeys==0 && !ui.showWalkingRoute(),"Watch without movement prompts");
            Commands sample=new Commands();
            int last=0;
            for(int j=0;page==Page.PLAY && j<80;j++){
                step(.10);
                int tick=game.bell.ticks,recent=0;
                for(int t=Math.max(0,tick-Run.HZ/10+1);t<=tick;t++){
                    race.route.read(t,sample);
                    recent|=WorkshopReview.mask(sample);
                }
                verify(race.demoKeys==WorkshopReview.mask(sample),"Demo shows the latest recorded controls");
                for(int bit=1;bit<=WorkshopReview.TURN;bit*=2)
                    verify(race.recent(bit)==((recent&bit)!=0),"One-tick demonstration key at "+tick);
                if(i==2 && last<321 && tick>=321)save("demo-demon");
                last=tick;
            }
            verify(page==Page.RESULTS && game.bell.ticks==race.route.ticks() &&
                    slot.best()==null && race.completed==null,"Expert ending");
            verify(!maps.goals.complete(i),"An automatic demonstration earned a mark");
            key(ESCAPE);
            if(i==1){
                key(I);float yaw=review.scene.player.yaw;
                key(B);
                verify(yaw>1.55f && game.player.yaw==yaw && game.bell.ticks==0,"Restore starting view");
                hold(1,W,F,G);down.clear();
                verify(game.bell.grapples==1,"Hook after takeover");
                key(BACKSPACE);key(ESCAPE);
            }
            earn(i);
            if(i==0){
                key(G);startKey(SHIFT_LEFT);press(Input.Buttons.LEFT);
                for(int j=0;j<20 && page==Page.PLAY;j++)step();
                down.clear();
                verify(page==Page.RESULTS,"Hold mouse over finish");
                key(R);step(.25);
                verify(game.bell.shots==2,"Keep firing on results retry");
                key(R);startKey(SHIFT_LEFT);
                for(int j=0;j<20 && page==Page.PLAY;j++)step();
                down.clear();
                verify(page==Page.RESULTS,"Finish on repeated mouse retry");
                release();point(80,60);press(Input.Buttons.LEFT);step();key(R);step(.25);
                verify(game.bell.shots==0 && game.time()==0,"Fresh menu click must not fire");
                release();key(BACKSPACE);
            }
            key(Z);ready();verify(slot.starter(),"Undo challenge");
        }
        verify(new ChallengeProgress(home).count()==4,"Stored challenge marks");
        key(J);save("goals");key(ESCAPE);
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
        focus(false);focus(true);key(ENTER);
        verify(page==Page.COURSES && slot.source().equals(initial),"Stale key cannot confirm import");
        save("import");
        key(ESCAPE);verify(page==Page.HOME && slot.source().equals(initial),"Cancel import");
        drop(file);key(ENTER);ready();
        verify(slot.source().equals(STRAIGHT) && slot.open.steps()==6,"Load external map");
        key(Z);verify(slot.source().equals(initial),"Undo import");
        key(Y);ready();
        key(X);
        Path exported;
        try(var stream=Files.list(home.resolve("exports"))){
            exported=stream.filter(f->f.getFileName().toString().startsWith("CUTLINE-slot-1-")).findFirst().orElseThrow();
        }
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
        button(760,650,EXPORT_RUN);
        Path shared;
        try(var files=Files.list(home.resolve("exports"))){
            shared=files.filter(p->p.toString().endsWith(".mazerun")).findFirst().orElseThrow();
        }
        verify(MapReplay.load(shared).ticks()==game.bell.ticks &&
                shared.getFileName().toString().contains("-Local-"+game.bell.ticks+"t-"),"Export a challenge");
        button(520,651,INSPECT);
        verify(page==Page.REPLAY && race.source==WorkshopRace.Source.LATEST,"Replay own run");
        key(END);seekDone();
        verify(review.scene.time()==fastest,"Replay time");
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

        Path broken=Files.writeString(report.resolve("broken.mazerun"),"bad");
        drop(broken);
        for(int i=0;i<500 && notice.indexOf("无法复核")<0;i++)step();
        verify(notice.contains("无法复核") && page==Page.HOME && slot.starter(),"Reject damaged file");
        key(NUM_2);ready();drop(shared);
        filesDropped(new String[]{broken.toString()});
        for(int i=0;i<500 && page==Page.HOME;i++)step();
        verify(page==Page.COURSES && level==1 && slot.starter(),"Imported target confirmed before layout changes");
        save("accept");
        key(ESCAPE);verify(slot.starter() && level==1,"Decline incoming ghost");
        drop(shared);
        for(int i=0;i<500 && page==Page.HOME;i++)step();
        key(ENTER);ready();
        verify(slot.index==0 && slot.source().equals(STRAIGHT) && race.source==WorkshopRace.Source.GUEST &&
                race.route.ticks()/(double)Run.HZ==fastest,"Shared target matches");
        drop(shared);
        for(int i=0;i<500 && page==Page.HOME;i++)step();
        verify(sameLayout(),"Recognize same map");
        key(ENTER);
        key(J);key(NUM_2);key(ENTER);ready();key(Z);ready();
        verify(race.source==WorkshopRace.Source.GUEST,"Previous rival survives a trip to the gallery");
        key(I);key(NUM_1);key(NUM_3);
        verify(race.source==WorkshopRace.Source.GUEST,"Return to incoming run");
        key(X);
        try(var files=Files.list(home.resolve("exports"))){
            Path rival=files.filter(p->p.getFileName().toString().contains("-Rival-")).findFirst().orElseThrow();
            verify(Files.mismatch(rival,shared)==-1,"Filename tells equal-time rivals apart without changing inputs");
        }
        key(G);verify(opponent().time()==fastest,"Race incoming ghost");
        key(BACKSPACE);key(Z);ready();
        verify(slot.starter() && race.get(WorkshopRace.Source.GUEST)==null,"Undo imported course");
        key(Y);ready();verify(race.get(WorkshopRace.Source.GUEST)!=null,"Redo imported course");
        key(HOME);ready();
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

        key(NUM_2);key(N);key(NUM_3);key(N);
        key(ESCAPE);verify(page==Page.QUIT && maps.riskMask()==0,"Initial close is safe");
        var outside=new WorkshopMaps(home);
        for(int i=1;i<=2;i++){
            var replacement=outside.select(i);
            replacement.generate();replacement.save();
        }
        key(ENTER);
        verify(page==Page.QUIT && maps.riskMask()==6 && slot.index==1,"Concurrent changes need another confirmation");
        save("two-conflicts");
        key(ESCAPE);key(X);key(NUM_3);key(X);
        verify(closeWindow(),"All stale maps exported");
    }

    private void protectReplacedDraft() throws IOException {
        key(NUM_4);key(N);
        var outside=new WorkshopMaps(home).select(3);
        outside.useCampaign();outside.save();
        String other=outside.source();
        slot.draft.replace(STRAIGHT);slot.save();
        verify(slot.atRisk() && slot.source().equals(STRAIGHT),"Only this window has the draft");
        var incomingFile=Challenges.expert(3,1).export(report);
        key(NUM_6);drop(incomingFile);
        for(int i=0;i<500 && page==Page.HOME;i++)step();
        verify(page==Page.COURSES && level==5,"Ask before changing slot");
        // No other files have been exported to this profile yet. A file
        // instead of a directory should prevent the backup and the import.
        Path dir=home.resolve("exports");
        Files.writeString(dir,"blocked",java.nio.file.StandardOpenOption.CREATE_NEW);
        key(ENTER);
        verify(page==Page.HOME && slot.index==3 && slot.source().equals(STRAIGHT) && slot.atRisk(),
                "Cannot back up a draft, do not replace it");
        verify(Files.readString(dir).equals("blocked"),"Unrelated file untouched");
        Files.delete(dir);
        key(NUM_6);drop(incomingFile);
        for(int i=0;i<500 && page==Page.HOME;i++)step();
        key(ENTER);ready();
        verify(slot.index==3 && race.source==WorkshopRace.Source.GUEST && Challenges.find(slot.source())==1,
                "Switch to incoming course");
        try(var files=Files.list(dir)){
            var backups=files.toList();
            verify(backups.size()==1 && backups.get(0).getFileName().toString().startsWith("Backup-slot-4-") &&
                    DraftStore.read(backups.get(0)).equals(STRAIGHT),"Back up the outgoing map");
        }
        key(X);
        verify(closeWindow() && other.equals(maps.store.load(3)),"Preserve the other window too");
        outside.draft.replace(slot.source());outside.save();
        verify(closeWindow() && slot.storage()==WorkshopMaps.Storage.STORED,"Both editors reached the same map");
        key(NUM_1);ready();
    }

    private Path handDrawnCopy(String expected) throws IOException {
        try(var stream=Files.list(home.resolve("exports"))){
            var files=stream.filter(p->p.getFileName().toString().startsWith("Backup-slot-5-")).toList();
            verify(files.size()==1 && DraftStore.read(files.get(0)).equals(expected),"One backup per custom layout");
            return files.get(0);
        }
    }

    private void protectSavedDraft() throws IOException {
        key(NUM_5);button(55,480,TILE+10);
        cell(2,2);press(Input.Buttons.LEFT);cell(5,2);step();release();
        String old=slot.source();
        var reopened=new WorkshopMaps(home).select(4);
        verify(old.equals(reopened.source()) && reopened.needsBackup() && !reopened.atRisk(),
                "A saved drawing is still at risk when the whole map is replaced");
        key(Z);verify(slot.starter(),"Undo one stroke");
        key(Y);verify(slot.source().equals(old),"Redo one stroke");
        key(N);
        Path backup=handDrawnCopy(old);
        key(Z);key(Y);key(Z);
        verify(slot.source().equals(old) && handDrawnCopy(old).equals(backup),"Undo and redo share the same backup");
        Files.move(backup,report.resolve("moved-backup.txt"));
        key(Y);
        verify(!slot.source().equals(old) && !handDrawnCopy(old).equals(backup),"Redo replaces a moved copy");
        key(N);key(N);key(B);key(HOME);
        verify(slot.starter() && closeWindow(),"Close after template changes");
        drop(handDrawnCopy(old));key(ENTER);
        verify(old.equals(slot.source()) && old.equals(new WorkshopMaps(home).select(4).source()),
                "Restore the saved drawing after switching templates");
        key(J);key(NUM_2);key(ENTER);handDrawnCopy(old);
    }

    private void retryScore() throws IOException {
        Path profile=Files.createDirectory(report.resolve("score-test"));
        var storage=new WorkshopMaps(profile);
        var target=storage.slot();
        target.draft.replace(Challenges.source(0));target.save();
        Path blocked=Files.writeString(profile.resolve("records"),"busy");
        var expert=Challenges.expert(0,0);
        var keys=new bell.game.Commands();
        System.out.println("Temporarily obstructing the test score folder. One record lock warning is expected.");
        for(int trial=0;trial<2;trial++){
            Session run=target.newRace();
            for(int i=0;i<expert.ticks();i++){
                expert.apply(run.bell,keys);run.step(keys);
            }
            verify(target.record(run)==(trial==0),"A tie is not a second best");
            verify(target.scoreSaved()==(trial==1),"Retry saving a best after a temporary failure");
            if(trial==0){
                target.generate();target.save();
                verify(storage.risk()==0 && storage.unsavedScores() && target.best()==null,
                        "Keep the old layout's unsaved time separate");
                Files.delete(blocked);
                target.draft.undo();target.save();
                verify(target.best()!=null && !storage.unsavedScores(),"Retry on undo");
            }
        }
        var next=new WorkshopMaps(profile);
        verify(next.slot().best()!=null && next.slot().best().time()==target.best().time(),"Recovered best on disk");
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
            reviewGuide();
            challenges();
            protectReplacedDraft();
            retryScore();
            importsAndRecords();
            conflicts();
            protectSavedDraft();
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
