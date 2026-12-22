package bell;

import bell.game.Commands;
import bell.game.Run;
import bell.breakline.BreaklinePilot;
import bell.whiteout.Whiteout;
import bell.whiteout.WhiteoutPilot;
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

/**
 * Hidden desktop integration test. Feed the normal render loop virtual input
 * within this process, without moving the pointer or sending OS events.
 * Optional arguments are window width and height.
 */
public final class PlayerJourney extends Cutline {
    private final Set<Integer> held=new HashSet<>(), pressed=new HashSet<>();
    private int x,y,button=-1,buttonEdge=-1,frames;
    private boolean captured,complete;
    private double elapsed=1.0/60.0;
    private float forward;
    private boolean right;
    private Path images;
    private Path openedFolder;

    private PlayerJourney(Path profile) {
        super(profile,new Options(),true);
        options.zh=true;
        options.quality=0;
    }

    private Input virtualInput(Input original) {
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (proxy,method,args)->switch(method.getName()) {
                    case "getX" -> x;
                    case "getY" -> y;
                    case "isKeyPressed" -> held.contains((Integer)args[0]);
                    case "isKeyJustPressed" -> pressed.contains((Integer)args[0]);
                    case "isButtonPressed" -> button==(Integer)args[0];
                    case "isButtonJustPressed" -> buttonEdge==(Integer)args[0];
                    case "setCursorCatched","setCursorPosition" -> throw new AssertionError("Native pointer request");
                    default -> method.invoke(original,args);
                });
    }

    @Override protected void captureMouse(boolean on) { captured=on; }

    @Override protected void openRaceFolder(Path directory) { openedFolder=directory; }

    // Simulate exact frame boundaries even when rendering much faster on a GPU.
    @Override public void advance(double seconds, Commands input) {
        forward=input.forward;
        right=input.heldRight;
        super.advance(elapsed,input);
    }

    @Override protected void menuInput(float dt) { super.menuInput((float)elapsed); }

    private void check(boolean condition,String description) {
        if(!condition) throw new AssertionError(description+" at frame "+frames+
                " on "+page+" mode="+mode+" course="+level+" choice="+choice+" hover="+hover);
    }

    private void page(Page expected) { check(page==expected,"Expected "+expected); }

    private void frame() {
        frames++;
        super.render();
        check(captured==page.controlsRunner(),"Pointer ownership");
        check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"OpenGL error");
        pressed.clear();
        buttonEdge=-1;
    }

    private void key(int code) {
        held.add(code);
        pressed.add(code);
        frame();
        held.remove(code);
    }

    private void pointer(float u,float v) {
        float scale=Gdx.graphics.getWidth()/canvas.span;
        x=Math.round((u-canvas.left)*scale);
        y=Math.round((v-canvas.top)*scale);
    }

    private void press(float u,float v,int id) {
        pointer(u,v);
        check(menu.hit(canvas.mouseX(x),canvas.mouseY(y))==id,"Wrong hit at "+u+","+v);
        buttonEdge=button=Input.Buttons.LEFT;
        frame();
    }

    private void release() { button=-1; frame(); }

    private void click(float u,float v,int id) { press(u,v,id);release(); }

    private void duelBoard(Duel.Phase phase){
        page(Page.DUEL);
        check(duel!=null && duel.phase()==phase && circuit==null,"Wrong duel phase "+phase);
        check(!record && !canReplay() && viewer==null && previous==null && benchmark==null,
                "Duel exposed a solo result, replay or challenge");
    }

    /** Run every duel on a completely empty profile before any setting is changed. */
    private void freshDuels() {
        frame();
        for(int world=0;world<Catalog.MODES;world++){
            key(NUM_1+world);
            page(Page.COURSES);
            for(int index=0;index<Catalog.COUNTS[world];index++){
                if(index>0)key(DOWN);
                key(J);
                duelBoard(Duel.Phase.READY);
                check(duel.mode==world && duel.level==index && duel.round()==1
                        && duel.player()==0 && opponent()==null,"Duel chose the wrong course or runner");
                key(ENTER);
                page(Page.PLAY);
                game=DuelChecks.clear(world,index,.125);
                frame();
                duelBoard(Duel.Phase.HANDOFF);
                RecordBook.Best route=duel.result(0);
                check(route!=null && route.trace()==game.trace && duel.player()==1,"Lost first route");
                key(ENTER);
                page(Page.PLAY);
                check(opponent()==route && game.time()==0 && game.trace!=route.trace(),"Second start");
                game=DuelChecks.clear(world,index,0);
                frame();
                duelBoard(Duel.Phase.COMPLETE);
                check(duel.winner()==1 && duel.gap()==.125 && duel.wins(1)==1,"Duel gap or winner");
                key(ESCAPE);
                page(Page.COURSES);
                check(level==index && choice==index && duel==null && opponent()==null && game==null,
                        "Leaving a duel lost the course or kept a ghost");
                check(!canReplay() && scores.finished()==0 && circuits.best(world)==null,
                        "Duel unlocked a solo time");
            }
            key(ESCAPE);
            page(Page.HOME);
        }
        key(NUM_2);
        check(level==0,"Duel replaced the remembered solo course");
        key(ESCAPE);
        check(options.newProfile && options.lastMode==Session.SNOW && options.lastCourse==0,
                "Duel created settings for a new profile");
        try(var files=Files.list(home)){
            check(files.findAny().isEmpty(),"Duel wrote a file to a new profile");
        }catch(IOException e){throw new AssertionError(e);}
    }

    private void menuTour() {
        frame();
        page(Page.HOME);
        check(mode==Session.SNOW && choice==mode,"New profile default");
        click(1364,58,LANGUAGE);
        check(!options.zh,"Language click");
        key(L);
        check(options.zh,"Language key");
        click(1050,56,MANUAL);
        page(Page.HELP);
        click(525,55,PREVIOUS);
        check(mode==Session.BELL,"Previous help page");
        click(835,55,NEXT);
        key(RIGHT);
        check(mode==Session.PORT,"Next help page");
        pointer(104,56);
        frame();
        check(hover==BACK && menu.hit(169,56)==BACK,"Help back hover");
        click(104,56,BACK);
        page(Page.HOME);
        check(mode==Session.SNOW && choice==mode,"Restored world");
        click(1496,56,LEAVE);
        page(Page.QUIT);
        click(600,612,0);
        page(Page.HOME);
        key(ESCAPE);
        page(Page.QUIT);
        key(BACKSPACE);
        page(Page.HOME);
        for(int m=0;m<Catalog.MODES;m++){
            pointer(330+477*m,451);
            frame();
            check(hover==m && mode==m,"World hover");
            click(330+477*m,451,m);
            page(Page.COURSES);
            check(mode==m,"World selected");
            click(461,42,NEXT);
            check(mode==(m+1)%3,"World cycle");
            click(241,42,PREVIOUS);
            check(mode==m,"World restored");
            click(1194,43,MANUAL);
            page(Page.HELP);
            key(ESCAPE);
            page(Page.COURSES);
            for(int i=0;i<Catalog.COUNTS[m];i++) {
                pointer(287,402+62*i);
                for(int tick=0;tick<8;tick++)frame();
                check(choice==i && level==i,"Course hover");
            }
            Gdx.input.getInputProcessor().scrolled(0,1);
            frame();
            check(choice==0,"Scroll wrap");
            pointer(287,402);
            frame();
            for(int tick=1;tick<=26;tick++) {
                pointer(287+(1042-287)*tick/26f,402+(819-402)*tick/26f);
                frame();
                check(choice==0 && level==0,"Crossing rows changed the intended demo");
            }
            click(1042,819,DEMO);
            page(Page.REPLAY);
            check(viewer.guide && viewer.session().key()==m*100,"Wrong course demo");
            key(ESCAPE);
            page(Page.COURSES);
            click(104,41,BACK);
            page(Page.HOME);
        }
        key(LEFT);
        key(ENTER);
        page(Page.COURSES);
        key(ESCAPE);
    }

    private void settings() {
        click(1211,55,OPTIONS);
        page(Page.SETTINGS);
        int originalFov=options.fov;
        press(1060,154,0);
        pointer(1300,207);
        frame();
        check(choice==0 && options.sensitivity>=290 && options.fov==originalFov,"Slider crossed rows");
        pointer(-1000,260);
        frame();
        check(options.sensitivity==15,"Drag left of window");
        pointer(2600,314);
        frame();
        check(options.sensitivity==300,"Drag right of window");
        release();
        press(930,154,0);
        pointer(2600,207);
        release();
        check(options.sensitivity==300 && choice==0 && options.fov==originalFov,"Drag released between frames");
        pointer(1055,207);
        frame();
        check(options.fov==originalFov,"Release left a drag active");
        press(1055,260,2);
        focus(false);
        pointer(1200,313); frame();
        focus(true); frame();
        check(options.motion==50 && options.music==65,"Focus loss changed another slider");
        release();
        click(1055,207,1);
        check(options.fov==75,"FOV midpoint");
        key(LEFT);
        check(options.fov==74,"FOV key");
        click(1315,313,3);
        check(options.music==100,"Volume endpoint");
        click(795,366,4);
        check(options.effects==0,"Effects endpoint");
        click(1300,154+53*8,8);
        check(!options.guide,"Guide toggle");
        key(RIGHT);
        check(options.guide,"Guide key");
        key(F3);
        check(options.showFps,"HUD toggle");
        key(F3);
        key(ESCAPE);
        page(Page.HOME);
        Options disk=new Options();
        disk.load(home);
        check(!disk.newProfile && disk.fov==74 && disk.motion==50 && disk.sensitivity==300
                && disk.effects==0 && disk.music==100,"Persisted sliders");
    }

    /** Menu navigation can overlap the next key press for several frames. */
    private void heldMenuKeys() {
        page(Page.HOME);
        key(NUM_2);
        held.add(S);pressed.add(S);frame();
        key(ENTER);frame();page(Page.PLAY);
        check(game.time()==0 && forward==0,"Course browsing began a backward run");
        held.clear();frame();key(S);
        check(game.time()>0 && forward==-1,"Released navigation key did not re-arm");

        key(P);
        held.add(S);pressed.add(S);frame();
        key(ENTER);frame();page(Page.PLAY);
        check(game.time()==0,"Pause selection moved during restart");
        held.clear();frame();
        key(P);key(UP);key(ENTER);page(Page.COURSES);
        key(V);
        held.add(D);pressed.add(D);frame();
        key(V);frame();page(Page.PLAY);
        check(game.time()==0,"Replay split key started the race");
        held.clear();frame();
        key(P);key(UP);key(ENTER);key(ESCAPE);page(Page.HOME);

        options.keys.bind(KeyLayout.Action.PRIMARY,NUM_2);
        held.add(NUM_2);pressed.add(NUM_2);frame();
        key(NUM_1);frame();page(Page.PLAY);
        check(game.time()==0,"World selection fired the remapped weapon");
        held.add(W);pressed.add(W);held.add(G);pressed.add(G);frame();
        Whiteout snow=(Whiteout)game.other;
        check(forward==1 && snow.tool()==0,"Fresh W + G opening lost");
        key(R);frame();
        check(forward==1 && game.time()>0,"Keyboard retry interrupted held movement");
        held.clear();frame();
        options.keys.reset();
        key(P);key(UP);key(ENTER);key(ESCAPE);page(Page.HOME);
    }

    private void inputs() {
        key(NUM_1);
        page(Page.COURSES);
        press(300,401,0);
        frame();
        check(game.time()==0 && game.bell.shots==0,"Held course click fired");
        key(R);frame();
        check(game.bell.shots==0 && game.time()==0,"Course click persisted through retry");
        release();
        key(TAB);
        check(tab && game.time()==0,"Map started the clock");
        saveImage("map-before-start");
        frame();
        check(!tab,"Map stuck open");
        key(F1);
        page(Page.HELP);
        key(RIGHT);
        key(F1);
        page(Page.PAUSE);
        check(mode==Session.BELL,"Help changed an active run");
        click(180,587,3);
        page(Page.SETTINGS);
        click(101,50,BACK);
        page(Page.PAUSE);
        check(choice==3,"Forgot pause selection");
        click(172,508,2);
        page(Page.HELP);
        key(ESCAPE);
        page(Page.PAUSE);
        check(choice==2,"Help lost pause selection");
        press(220,362,0);
        frame();
        check(game.time()==0 && game.bell.shots==0,"Resume click fired");
        // A genuine release and re-press may both arrive in one frame. The
        // new edge must pass even when the button is down in both polls.
        buttonEdge=Input.Buttons.LEFT;
        frame();
        check(game.bell.shots==1,"Fresh left press after resuming lost");
        release();
        key(R);
        key(P);
        page(Page.PAUSE);
        buttonEdge=button=Input.Buttons.RIGHT;
        frame(); frame();
        check(!right && game.bell.grapples==0 && game.time()==0,"Right click resumed and grappled");
        buttonEdge=Input.Buttons.RIGHT;
        frame();
        check(game.bell.grapples==1,"Fresh right press after resuming lost");
        release();
        key(R);
        elapsed=1.0/240;
        key(F);
        check(game.time()==0,"Sub-tick advanced too early");
        frame();
        check(game.bell.shots==1,"Short F press lost");
        key(R);
        button=buttonEdge=Input.Buttons.LEFT;
        frame(); release();
        check(game.bell.shots==1,"Short left click lost");
        key(R);
        elapsed=.25;
        pressed.add(F);
        frame();
        check(game.bell.shots==1,"Short press repeated in catch-up steps");
        key(R);
        key(F);
        check(game.bell.shots>=2,"Sustained fire lost");
        key(R);
        button=buttonEdge=Input.Buttons.LEFT;
        frame();key(R);frame();
        check(game.bell.shots==2,"Held left shot interrupted by retry");
        key(P);key(R);key(R);frame();
        check(game.bell.shots==2,"Held left shot interrupted by pause or double retry");
        focus(false);frame();focus(true);frame();key(R);frame();
        check(game.time()==0 && game.bell.shots==0,"Focus loss did not cancel continued fire");
        release();key(R);
        elapsed=1.0/240;
        key(SPACE);
        key(P);
        key(P);
        frame(); frame();
        check(game.bell.jumps==0 && game.time()==0,"Buffered jump leaked through pause");
        key(R);
        elapsed=1.0/120;
        game.player.dashCooldown=Run.STEP*5.2f;
        key(SHIFT_LEFT);
        for(int i=0;i<4;i++)frame();
        check(game.bell.dashes==0,"Accelerated dash cooldown");
        frame();
        check(game.bell.dashes==1,"Early shift lost");
        key(R);
        game.player.dashCooldown=Run.STEP*3.8f;
        key(SHIFT_LEFT);
        key(P);key(P);
        for(int i=0;i<6;i++)frame();
        check(game.bell.dashes==0,"Queued dash leaked through pause");
        key(R);
        elapsed=1.0/240;
        held.add(W);
        for(int i=0;i<36;i++)frame();
        float lastEye=renderer.camera.position.z, lastPlayer=game.player.z;
        frame();
        check(game.player.z==lastPlayer && renderer.camera.position.z<lastEye,
                "High refresh draw repeated an eye position");
        held.clear();
        elapsed=1.0/60;
        key(R);
        key(G);
        check(game.bell.grapples==1,"Initial seal not reachable with G");
    }

    private void bind(KeyLayout.Action action,int key){
        int rows=KeyLayout.COUNT/2,id=action.ordinal();
        click(id<rows?595:1230,203+55*(id%rows),id);
        check(listening && choice==id,"Didn't select "+action);
        key(key);
        check(!listening,"Didn't accept "+action);
    }

    private void rebindTour(){
        KeyLayout keys=options.keys;
        key(O);
        page(Page.SETTINGS);
        saveImage("keys-settings");
        key(UP);key(ENTER);
        page(Page.KEYS);
        saveImage("keys-editor");
        key(RIGHT);
        check(choice==KeyLayout.Action.PRIMARY.ordinal(),"Wrong column");
        key(ENTER);
        check(listening,"Didn't begin keyboard capture");
        pressed.add(B);pressed.add(Y);frame();
        check(listening && reservedKey && !keys.custom(),"Key chord changed a binding");
        key(L);key(P);key(F1);key(F3);
        check(listening && reservedKey && options.zh && !options.showFps,"Reserved key escaped capture");
        saveImage("keys-reserved");
        key(ESCAPE);
        check(!listening && !keys.custom(),"Esc changed controls");
        key(ENTER);
        held.add(ALT_LEFT);
        key(TAB);
        held.clear();
        check(listening && !keys.custom(),"Captured Alt+Tab");
        focus(false);frame();focus(true);frame();
        check(!listening,"Focus loss left keyboard capture active");
        key(ESCAPE);
        page(Page.SETTINGS);
        click(1220,66,KEYBOARD);
        page(Page.KEYS);
        key(L);
        bind(KeyLayout.Action.RUN_FORWARD,UP);
        check(keys.code(KeyLayout.Action.LOOK_UP)==W,"Missing exchange");
        saveImage("keys-exchange-en");key(L);saveImage("keys-exchange");
        bind(KeyLayout.Action.STRAFE_LEFT,LEFT);
        bind(KeyLayout.Action.RUN_BACK,DOWN);
        bind(KeyLayout.Action.STRAFE_RIGHT,RIGHT);
        bind(KeyLayout.Action.JUMP,CONTROL_RIGHT);
        bind(KeyLayout.Action.SLIDE,SPACE);
        bind(KeyLayout.Action.MAP,NUMPAD_9);
        bind(KeyLayout.Action.SPECIAL,SHIFT_RIGHT);
        bind(KeyLayout.Action.PRIMARY,NUM_1);
        bind(KeyLayout.Action.SECONDARY,K);
        bind(KeyLayout.Action.TURN_AROUND,NUMPAD_7);
        bind(KeyLayout.Action.RETRY,U);
        key(L);saveImage("keys-custom-en");
        key(L);saveImage("keys-custom-zh");
        click(118,53,BACK);
        page(Page.SETTINGS);
        Options disk=new Options();disk.load(home);
        check(disk.keys.code(KeyLayout.Action.JUMP)==CONTROL_LEFT
                && disk.keys.code(KeyLayout.Action.PRIMARY)==NUM_1,"Settings lost remaps");
        key(ESCAPE);
        page(Page.HOME);
        key(NUM_1);
        page(Page.COURSES);
        held.add(NUM_1);pressed.add(NUM_1);frame();frame();frame();
        check(game.time()==0 && game.bell.shots==0,"Course selection fired custom weapon key");
        held.clear();frame();
        saveImage("keys-bell");
        key(TAB);
        check(!tab,"Previous map binding leaked");
        key(NUMPAD_9);
        check(tab && game.time()==0,"New map binding lost");
        saveImage("keys-map");
        float pitch=game.player.pitch;
        key(W);
        check(forward==0 && game.player.pitch>pitch,"Swapped keyboard look");
        key(UP);
        check(forward==1 && game.time()>0,"New movement binding");
        key(R);
        check(game.time()>0,"Old retry binding");
        key(U);
        check(game.time()==0,"New retry binding");
        key(NUM_1);
        check(game.bell.shots==1,"Remapped primary");
        key(U);key(K);
        check(game.bell.grapples==1,"Remapped secondary");
        key(U);key(E);
        check(game.bell.dashes==1,"Remapped dash");
        key(U);
        game.player.charge=1;
        key(SHIFT_RIGHT);
        check(game.player.powered(),"Remapped special");
        key(U);
        held.add(UP);frame();
        focus(false);frame();focus(true);frame();
        page(Page.PAUSE);
        key(P);frame();
        check(forward==0,"Held new key leaked through focus loss");
        held.clear();frame();key(UP);
        check(forward==1,"New key did not re-arm");
        key(F1);
        saveImage("keys-help");
        key(ESCAPE);
        page(Page.PAUSE);
        saveImage("keys-pause");
        key(U);
        page(Page.PLAY);
        check(game.time()==0,"Pause ignored custom retry");
        key(P);key(UP);key(ENTER);
        page(Page.COURSES);
        key(LEFT);key(NUM_1);
        page(Page.PLAY);
        frame();
        check(game.mode==Session.PORT && game.time()==0,"Unexpected run after menu");
        saveImage("keys-port");
        key(L);saveImage("keys-port-en");key(L);
        key(CONTROL_RIGHT);
        check(game.player.vy>0,"Right Control did not jump");
        key(U);key(CONTROL_LEFT);
        check(game.player.vy>0,"Left Control did not jump");
        key(U);key(SPACE);
        check(game.player.low,"Space did not slide");
        key(P);key(UP);key(UP);key(ENTER);
        page(Page.SETTINGS);
        key(K);
        page(Page.KEYS);
        click(1129,717,KeyLayout.COUNT);
        check(confirmDefaults && keys.custom(),"Reset without confirmation");
        saveImage("keys-reset");
        key(ESCAPE);
        check(!confirmDefaults && keys.custom(),"Reset cancel");
        key(ENTER);key(ENTER);
        check(!keys.custom(),"Default reset");
        key(ESCAPE);key(ESCAPE);
        page(Page.PAUSE);
        check(choice==3,"Nested keyboard editor lost pause position");
        disk.load(home);
        check(!disk.keys.custom(),"Defaults not persisted");
        key(DOWN);key(ENTER);
        page(Page.COURSES);
        key(ESCAPE);
        page(Page.HOME);
    }

    private void focusLoss() {
        key(R);
        held.add(W);held.add(LEFT);
        frame();
        check(forward==1,"Move did not start");
        double stopped=game.time();
        float yaw=game.player.yaw;
        focus(false);
        frame();
        page(Page.PAUSE);
        frame();
        focus(true);
        frame();
        check(game.time()==stopped,"Clock ran while unfocused");
        key(P);
        frame();
        check(forward==0 && game.player.yaw==yaw,"Held movement leaked across focus");
        held.clear();
        frame();
        key(W);
        check(forward==1,"Movement did not re-arm");
        held.add(RIGHT);
        focus(false);
        focus(true);
        pressed.add(ESCAPE);
        frame();
        page(Page.PAUSE);
        key(ESCAPE);
        yaw=game.player.yaw;
        frame();
        check(yaw==game.player.yaw,"Held steering leaked across rapid focus change");
        held.clear();
        key(ESCAPE);
        click(179,663,4);
        page(Page.COURSES);
        key(ESCAPE);
        page(Page.HOME);
    }

    private void clearCourse() {
        page(Page.PLAY);
        game=DemoRuns.visit(mode,level,s->s.events.clear());
        frame();
        page(Page.RESULTS);
        check(game.state()==Run.State.CLEARED && scores.best(game.key())!=null,"No result saved");
    }

    private void waitForLoss(){
        key(W);
        elapsed=.25;
        for(int i=0;i<50 && page==Page.PLAY;i++) frame();
        elapsed=1.0/60;
        check(game.state()==Run.State.LOST,"Standing still did not trigger a loss");
    }

    private void results() {
        key(NUM_2);
        key(NUM_1);
        page(Page.PLAY);
        key(F);
        check(((Whiteout)game.other).count()==1,"First shot missed the initial drone");
        key(R);
        waitForLoss();
        page(Page.RESULTS);
        check(game.state()==Run.State.LOST && scores.finished()==0,"Loss saved as a win");
        check(suggestedLeg()==null && menu.hit(184,575)!=TRAIN_LEG,"Offered a split for a loss");
        check(canReplay(),"Failed attempts should be reviewable");
        saveImage("first-loss");
        button=buttonEdge=Input.Buttons.RIGHT;
        frame();release();
        key(W);key(SPACE);key(D);
        page(Page.RESULTS);
        check(choice==0,"Accidental post-finish action");
        for(int i=0;i<6;i++)frame();
        key(D);
        check(choice==1,"Result navigation stayed blocked");
        key(A);
        check(choice==0,"Retry could not be reselected");
        key(T);
        page(Page.REPLAY);
        key(X);
        check(!viewer.exported() && !Files.exists(home.resolve("races")),"Failed run was exported");
        key(END);
        check(viewer.paused() && viewer.session().state()==Run.State.LOST,"Lost attempt ending changed");
        key(B);
        page(Page.PRACTICE);
        check(waitingForPractice() && !practicingFinish(),"Loss recovery practice");
        key(W);
        elapsed=.25;
        for(int i=0;i<40 && !activeRun().ended();i++)frame();
        elapsed=1./60;
        page(Page.PRACTICE);
        check(activeRun().ended() && scores.finished()==0,"Practice left the training session");
        saveImage("practice-lost");
        key(ESCAPE);
        page(Page.REPLAY);
        check(viewer.paused() && viewer.session().state()==Run.State.LOST,"Practice lost the failure replay");
        key(ESCAPE);
        page(Page.RESULTS);
        check(scores.finished()==0,"Replay saved a lost attempt");
        click(281,646,0);
        check(game.time()==0,"Retry click fired");
        clearCourse();
        key(DOWN);
        for(int i=0;i<3;i++) {
            key(F1);
            page(Page.HELP);
            key(RIGHT);
            key(F1);
            page(Page.RESULTS);
            check(mode==Session.SNOW && choice==1,"Help changed result selection");
        }
        key(R);
        check(previous!=null && game.time()==0,"No previous best on retry");
        clearCourse();
        check(!record,"Tie replaced record");
        key(ENTER);
        page(Page.PLAY);
        check(level==1 && game.time()==0,"Next course");
        clearCourse();
        click(220,802,2);
        page(Page.COURSES);
        key(ESCAPE);
        key(NUM_3);
        key(NUM_6);
        check(mode==Session.PORT && level==5,"Direct stage shortcut");
        key(F);
        check(!game.player.grounded && game.player.vy>0,"Breakline F jump");
        key(R);
        button=buttonEdge=Input.Buttons.LEFT;
        frame();release();
        check(!game.player.grounded && game.player.vy>0,"Breakline mouse jump");
        key(R);
        clearCourse();
        key(ENTER);
        page(Page.HOME);
        check(mode==Session.PORT && scores.finished()==3,"Final stage did not return home");
    }

    private void saveImage(String id) {
        if(images==null)return;
        Pixmap p=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        PixmapIO.writePNG(Gdx.files.absolute(images.resolve(id+".png").toAbsolutePath().toString()),p,2,true);
        p.dispose();
    }

    /** Send a whole successful race through the shipping clock and recorder,
     * using a second pilot simulation only to choose inputs. */
    private void theatre() {
        options.zh=true;
        key(NUM_2);key(NUM_4);
        page(Page.PLAY);
        Commands cmd=new Commands();
        WhiteoutPilot.play(3,(original,in)->{
            game.player.yaw=original.player.yaw;
            game.player.pitch=original.player.pitch;
            cmd.forward=in.forward; cmd.strafe=in.strafe;
            cmd.slide=in.slide;cmd.jump=in.jump;cmd.dash=in.dash;cmd.turn=in.turn;
            cmd.grapple=in.grapple;cmd.fire=in.fire;cmd.transform=in.transform;
            cmd.heldJump=in.heldJump;cmd.heldRight=in.heldRight;cmd.heldShift=in.heldShift;
            super.advance(1./Run.HZ,cmd);
        },original->original.events.clear());
        frame();
        page(Page.RESULTS);
        check(canReplay() && record && Files.exists(Tape.path(home,103)),"Fresh PB not recorded");
        check(suggestedLeg()==null,"Suggested a leg against the identical guide");
        Session done=game;
        saveImage("theatre-result");
        click(1180,82,WATCH);
        page(Page.REPLAY);
        check(!viewer.paused() && !viewer.best && game==done,"Result was replaced");
        key(SPACE);
        check(viewer.paused(),"Pause");
        key(R);
        key(PERIOD);
        check(Math.abs(viewer.time()-1./Run.HZ)<1e-6,"Single tick");
        key(D);
        check(!viewer.session().trace.splits.isEmpty(),"Split seek");
        key(DOWN);key(DOWN);
        check(viewer.rate()==.25f,"Slow motion");
        check(viewer.splits().comparison==RaceSplits.Reference.GUIDE,"Compared first PB against itself");
        key(TAB);saveImage("theatre-map");
        splitTour();
        key(UP);key(UP);key(UP);
        check(viewer.rate()==1.5f,"Fast motion");
        pointer(800,canvas.bottom-138);
        button=buttonEdge=Input.Buttons.LEFT;
        frame();release();
        check(Math.abs(viewer.time()-done.time()*.5)<.04,"Timeline seek");
        saveImage("theatre-half");
        key(H);saveImage("theatre-clean");key(H);
        key(END);
        check(viewer.paused() && viewer.valid() && viewer.session().trace.points.equals(done.trace.points),"Replay desync");
        key(LEFT);
        check(viewer.time()<done.time() && !viewer.session().ended(),"Backward seek");
        key(A);
        check(viewer.time()<=done.time()-1,"Previous checkpoint");
        key(SPACE);
        focus(false);frame();
        check(viewer.paused(),"Focus loss must pause playback");
        focus(true);frame();
        key(ESCAPE);
        page(Page.RESULTS);
        check(game==done && scores.finished()==4,"Playback mutated results");
        key(ESCAPE);
        page(Page.COURSES);
        check(canReplay(),"PB watch unavailable");
        saveImage("theatre-course");
        key(T);
        page(Page.REPLAY);
        check(viewer.best,"Requested best");
        key(T);
        page(Page.COURSES);
        check(choice==3 && mode==Session.SNOW,"Replay did not restore selected course");
    }

    /** Exercise the same coordinate transform as a windowed, full-screen
     * or letterboxed display, including a direct jump backwards. */
    private void splitTour(){
        Session result=game;
        key(END);
        key(L);
        held.add(TAB);
        pointer(980,191+1.5f*Math.min(50,452f/viewer.splits().rows.size()));
        button=buttonEdge=Input.Buttons.LEFT;
        frame();release();
        saveImage("splits-review");
        held.remove(TAB);
        double time=viewer.time();
        check(viewer.paused() && Math.abs(time-viewer.recording().splits().get(0).time())<.0001
                && viewer.session().trace.splits.size()==1,"Click should start the second leg");
        key(B);page(Page.PRACTICE);
        check(waitingForPractice() && Math.abs(practiceStart()-time)<.0001
                && activeRun().trace.splits.size()==1,"Split takeover shifted a tick");
        check(practiceLeg().number()==2 && !practiceDone(),"Missing exercise target");
        saveImage("leg-ready-en");
        followWhiteout();
        frame();
        check(practiceDone() && !activeRun().ended() && activeRun().trace.splits.size()==2
                && Math.abs(activeRun().time()-practiceLeg().until())<.0001,"Practice missed the stop tick");
        double last=activeRun().time();
        key(W);key(SPACE);key(L);saveImage("leg-time");
        key(TAB);frame();key(L);
        check(!tab && activeRun().time()==last,"Finished leg advanced or map stuck");
        key(R);
        check(waitingForPractice() && !practiceDone() && practiceLeg().number()==2,
                "The same split could not restart");
        key(ESCAPE);page(Page.REPLAY);
        check(viewer.paused() && viewer.time()==time && game==result,"Split practice mutated replay");
        key(RIGHT);
        check(viewer.selectedLeg()==null,"Manual seek kept a stale goal");
        key(L);
    }

    /** Keep sending the pilot's input after a chosen goal. The desktop
     * loop must stop exactly at the split, even mid-frame. */
    private void followWhiteout(){
        int startTick=activeRun().other.ticks;
        WhiteoutPilot.play(activeRun().index,(original,in)->{
            if(original.ticks<startTick)return;
            if(!practiceDone()){
                activeRun().player.yaw=original.player.yaw;
                activeRun().player.pitch=original.player.pitch;
            }
            Commands cmd=new Commands();
            cmd.forward=in.forward;cmd.strafe=in.strafe;cmd.fire=in.fire;cmd.slide=in.slide;
            cmd.jump=in.jump;cmd.dash=in.dash;cmd.grapple=in.grapple;cmd.turn=in.turn;
            cmd.transform=in.transform;cmd.heldJump=in.heldJump;cmd.heldRight=in.heldRight;cmd.heldShift=in.heldShift;
            super.advance(1./Run.HZ,cmd);
        },original->original.events.clear());
    }

    private void practiceTour() {
        Session live=game,playhead=viewer.session();
        double head=viewer.time();
        int finished=scores.finished();
        key(B);
        page(Page.PRACTICE);
        double at=practiceStart();
        check(Math.abs(at-(head-3))<.009 && waitingForPractice(),"Final practice point");
        check(activeRun()!=live && activeRun()!=playhead && game==live && practicingFinish(),"Borrowed a live session");
        saveImage("practice-start");
        float yaw=activeRun().player.yaw;
        key(Q);key(TAB);
        check(activeRun().time()==at && tab && activeRun().player.yaw!=yaw,"Free look or map advanced the practice");
        frame();key(W);
        check(!waitingForPractice() && activeRun().time()>at,"Practice refused movement");
        double paused=activeRun().time();
        focus(false);frame();focus(true);frame();
        check(waitingForPractice() && activeRun().time()==paused,"Focus loss advanced practice");
        key(F1);page(Page.HELP);key(ESCAPE);page(Page.PRACTICE);
        check(waitingForPractice() && activeRun().time()==paused,"Help left the simulation running");
        key(R);
        check(activeRun().time()==at && activeRun().player.yaw==yaw && waitingForPractice(),"Practice retry changed the start");
        // Resume the original pilot at the chosen tick through the production
        // race clock. Finishing a perfect exercise must never create a PB.
        followWhiteout();
        frame();
        page(Page.PRACTICE);
        check(activeRun().state()==Run.State.CLEARED && activeRun().time()==head,"Could not rejoin the demonstrated finish");
        check(scores.finished()==finished && scores.time(104)==0 && !Files.exists(Tape.path(home,104)),
                "Practice awarded a score or replay");
        saveImage("practice-clear");
        key(R);
        check(waitingForPractice() && activeRun().time()==at,"Retry after a practice finish");
        key(ESCAPE);
        page(Page.REPLAY);
        check(viewer.paused() && viewer.time()==head && viewer.session()==playhead && game==live,
                "Practice mutated the source or playhead");
    }

    private void guideTour(){
        page(Page.COURSES);
        check(mode==Session.SNOW && choice==3,"Selection before guide");
        double pb=scores.time(103);
        key(DOWN);
        check(level==4 && !canReplay(),"Need a course without a PB");
        saveImage("guide-course");
        click(1010,817,DEMO);
        page(Page.REPLAY);
        check(viewer.guide && !viewer.best,"Expected a guide");
        check(viewer.splits().comparison==RaceSplits.Reference.NONE,"Compared guide against itself");
        key(END);
        check(viewer.session().state()==Run.State.CLEARED && scores.time(104)==0,
                "Demo wrote a score");
        double reference=viewer.time();
        practiceTour();
        key(LEFT);key(L);saveImage("guide-playback-en");key(L);
        key(TAB);saveImage("guide-map");
        key(ESCAPE);
        page(Page.COURSES);
        check(level==4 && !canReplay() && benchmark==null,"Guide changed selected PB");
        key(V);
        saveImage("guide-playback");
        pointer(canvas.right-399,canvas.top+43);
        button=buttonEdge=Input.Buttons.LEFT;
        frame();
        page(Page.PLAY);
        release();
        check(viewer==null && benchmark!=null && opponent().time()==reference,"Challenge missing");
        check(previous==null && game.time()==0 && game.trace.splits.isEmpty(),"Challenge click fired");
        saveImage("guide-clock");
        key(TAB);saveImage("guide-live-map");
        key(R);
        check(benchmark!=null && opponent().time()==reference && game.time()==0,"Retry lost opponent");
        key(P);key(UP);key(ENTER);
        page(Page.COURSES);
        check(benchmark==null && scores.time(104)==0,"Stale guide after leaving");
        key(UP);key(V);
        check(viewer.splits().comparison==RaceSplits.Reference.BEST,"Guide ignored existing PB");
        key(V);
        page(Page.PLAY);
        check(level==3 && previous.time()==pb && opponent()!=previous,"Guide replaced PB");
        game=DemoRuns.visit(mode,level,s->s.events.clear());
        frame();
        page(Page.RESULTS);
        check(benchmark!=null && benchmark.time()==game.time() && !record,"Guide tie changed score");
        saveImage("guide-results");
        key(ENTER);
        check(level==4 && benchmark!=null && opponent().time()==reference,"Next guide");
        key(P);key(UP);key(ENTER);
        key(UP);
        page(Page.COURSES);
        check(choice==3 && scores.time(103)==pb && scores.finished()==4 && canReplay(),
                "Guide interfered with personal record");
    }

    /** Give the next player a chance to take the controls before any movement counts. */
    private void duelHandoff(){
        duelBoard(Duel.Phase.HANDOFF);
        RecordBook.Best ghost=duel.result(0);
        saveImage("duel-handoff");
        age=0;
        click(335,680,0);
        duelBoard(Duel.Phase.HANDOFF);
        age=.21f;
        button=buttonEdge=Input.Buttons.RIGHT;
        frame();release();
        key(SPACE);key(R);key(T);key(V);key(M);key(B);key(X);
        duelBoard(Duel.Phase.HANDOFF);
        key(ESCAPE);
        page(Page.END_DUEL);
        saveImage("duel-exit");
        key(ENTER);
        duelBoard(Duel.Phase.HANDOFF);
        check(duel.result(0)==ghost,"Cancelling exit lost the first player");
        key(F1);key(RIGHT);key(ESCAPE);
        duelBoard(Duel.Phase.HANDOFF);
        check(mode==Session.SNOW && level==3,"Help lost the duel course");

        options.keys.bind(KeyLayout.Action.PRIMARY,J);
        held.add(W);held.add(J);held.add(SPACE);held.add(SHIFT_LEFT);
        button=Input.Buttons.LEFT;
        key(ENTER);
        frame();frame();
        page(Page.PLAY);
        check(game.time()==0 && forward==0 && game.trace.splits.isEmpty()
                && opponent()==ghost,"Inherited input started the second turn");
        held.clear();release();
        key(J);
        check(game.time()>0,"Remapped fire key did not re-arm");
        options.keys.bind(KeyLayout.Action.PRIMARY,F);
        key(R);
        check(game.time()==0 && opponent()==ghost && duel.player()==1,"Retry erased the opponent");
        focus(false);frame();focus(true);frame();
        page(Page.PAUSE);
        key(UP);key(ENTER);
        page(Page.END_DUEL);
        key(ESCAPE);
        check(page==Page.PAUSE && choice==4 && duel.result(0)==ghost,"Cancel lost paused turn");
        key(P);
        page(Page.PLAY);
        key(TAB);
        saveImage("duel-ghost-map");
        key(L);saveImage("duel-second-en");key(L);
        check(opponent()==ghost && game.time()==0,"Map or language switch started the clock");
    }

    /** Both runners must be able to lose and retry without retiring their opponent. */
    private void duelLoss(){
        page(Page.COURSES);
        for(int i=0;i<3;i++)key(UP);
        check(level==0 && mode==Session.SNOW,"Expected Lift Pass");
        key(J);key(ENTER);
        for(int player=0;player<2;player++){
            page(Page.PLAY);
            RecordBook.Best before=opponent();
            waitForLoss();
            duelBoard(Duel.Phase.LOST);
            check(duel.player()==player && duel.result(player)==null && opponent()==before,
                    "Loss switched runners or removed a route");
            if(player==1){
                options.keys.bind(KeyLayout.Action.RETRY,U);
                key(R);duelBoard(Duel.Phase.LOST);
                saveImage("duel-loss");
            }
            key(DOWN);key(ENTER);
            page(Page.END_DUEL);
            key(ESCAPE);
            duelBoard(Duel.Phase.LOST);
            check(choice==1,"Lost selection on abort");
            key(UP);
            key(player==0?R:U);
            page(Page.PLAY);
            options.keys.bind(KeyLayout.Action.RETRY,R);
            check(game.time()==0 && opponent()==before && duel.player()==player,"Retry after loss");
            if(player==1){
                waitForLoss();
                duelBoard(Duel.Phase.LOST);
                key(ENTER);
                page(Page.PLAY);
                check(game.time()==0 && opponent()==before,"Enter did not retry the second turn");
            }
            followWhiteout();
            frame();
            if(player==0){
                duelBoard(Duel.Phase.HANDOFF);
                age=.21f;
                press(335,680,0);
                frame();release();
                check(game.time()==0,"Handoff click fired in the second turn");
            }
        }
        duelBoard(Duel.Phase.COMPLETE);
        check(duel.winner()==-1 && duel.wins(0)==0 && duel.wins(1)==0,"Loss retry added a time penalty");
        saveImage("duel-tie");
        key(ENTER);
        page(Page.PLAY);
        key(P);key(UP);key(ENTER);
        page(Page.END_DUEL);
        key(RIGHT);key(ENTER);
        page(Page.COURSES);
        check(duel==null && opponent()==null,"Aborted duel retained a runner");
        for(int i=0;i<3;i++)key(DOWN);
    }

    /** Exercise challenges on a course that already has a full personal-best tape. */
    private void duelTour() {
        page(Page.COURSES);
        RecordBook.Best pb=scores.best(103);
        int savedMode=options.lastMode,savedCourse=options.lastCourse;
        check(level==3 && mode==Session.SNOW && pb!=null && canReplay(),"No duel test PB");
        saveImage("duel-entry");
        click(800,42,TWO_PLAYERS);
        duelBoard(Duel.Phase.READY);
        saveImage("duel-ready");
        key(L);saveImage("duel-ready-en");key(L);
        click(335,758,1);
        page(Page.COURSES);
        check(duel==null && level==3 && canReplay(),"Duel preview forgot the original PB");
        key(J);
        click(335,680,0);
        page(Page.PLAY);
        check(game.time()==0 && opponent()==null,"First player inherited a PB or a click");
        saveImage("duel-first");
        // Give the first player a slower, different path through the logging camp.
        game=new Session(mode,WhiteoutPilot.play(level,(s,input)->input.dash=false,s->s.events.clear()));
        double target=game.time();
        frame();
        duelHandoff();
        followWhiteout();
        frame();
        duelBoard(Duel.Phase.COMPLETE);
        double lead=(Math.round(target*1000)-Math.round(game.time()*1000))/1000.;
        check(duel.winner()==1 && duel.gap()==lead && duel.wins(1)==1,"Completed duel");
        saveImage("duel-complete");
        key(L);saveImage("duel-complete-en");key(L);
        key(SPACE);key(R);
        duelBoard(Duel.Phase.COMPLETE);
        key(ENTER);
        page(Page.PLAY);
        check(duel.round()==2 && duel.player()==1 && opponent()==null && duel.wins(1)==1,
                "Rematch failed to rotate the runners");
        options.ghost=false;
        followWhiteout();
        frame();
        duelBoard(Duel.Phase.HANDOFF);
        check(duel.player()==0 && duel.result(1)!=null,"Rematch handoff");
        key(ENTER);
        key(TAB);
        check(!options.ghost && opponent()==duel.result(1),"Hidden ghost removed the target time");
        saveImage("duel-no-ghost");
        key(P);key(UP);key(ENTER);
        page(Page.END_DUEL);
        click(970,612,1);
        page(Page.COURSES);
        check(!options.ghost && duel==null && choice==3,"Duel exit changed preferences");
        options.ghost=true;
        duelLoss();
        check(level==3 && options.lastMode==savedMode && options.lastCourse==savedCourse
                && scores.best(103)==pb && scores.finished()==4 && canReplay(),"Duel overwrote a solo record");
        check(Tape.load(home,103).matches(pb) && new RecordBook(home).time(103)==pb.time(),
                "Duel changed the stored score or tape");
        key(T);
        page(Page.REPLAY);
        check(viewer.best && viewer.recording().matches(pb),"Duel displaced the cached personal best");
        key(ESCAPE);key(ENTER);
        page(Page.PLAY);
        check(duel==null && opponent()==pb && benchmark==null,"Solo run retained a duel target");
        key(P);key(UP);key(ENTER);
        page(Page.COURSES);
    }

    private void circuitTour(){
        page(Page.COURSES);
        click(775,812,MARATHON);
        page(Page.CIRCUIT);
        check(circuit==null,"Circuit started before confirmation");
        saveImage("relay-intro");
        key(ESCAPE);
        page(Page.COURSES);
        check(choice==3 && circuit==null,"Preview changed selected course");
        key(M);key(ENTER);
        page(Page.PLAY);
        check(circuit!=null && level==0,"Circuit must start at the first level");
        key(W);key(W);
        double missed=game.time();
        check(missed>0,"Clock did not start");
        key(R);
        check(circuit.penalty()==missed && game.time()==0,"Retry should charge elapsed running time");
        key(ESCAPE);
        page(Page.PAUSE);
        double heldTime=circuit.elapsed(game);
        frame();frame();
        check(circuit.elapsed(game)==heldTime,"Pause charged the circuit");
        key(ESCAPE);
        double total=missed;
        for(int i=0;i<Catalog.COUNTS[mode];i++) {
            check(level==i && circuit.index()==i,"Circuit order");
            if(i==2)saveImage("relay-clock");
            game=DemoRuns.visit(mode,level,s->s.events.clear());
            total+=game.time();
            frame();
            check(Math.abs(circuit.elapsed(game)-total)<.0001,"Lost leg time");
            if(i+1<Catalog.COUNTS[mode]){
                page(Page.RESULTS);
                if(i==1) {
                    saveImage("relay-leg");
                    key(ESCAPE);
                    page(Page.END_CIRCUIT);
                    saveImage("relay-leave");
                    key(ENTER);
                    page(Page.RESULTS);
                    check(choice==0 && circuit.index()==1,"Cancelled exit lost circuit progress");
                }
                key(ENTER);
                page(Page.PLAY);
            }
        }
        page(Page.CIRCUIT);
        check(circuit.record && circuit.complete(),"Final leg did not set circuit time");
        check(circuit.result().retries()==1,"Forgot a retry");
        check(new CircuitBook(home).best(mode).total()==circuit.result().total(),"Circuit save");
        saveImage("relay-complete");
        key(L);saveImage("relay-complete-en");key(L);
        key(R);
        page(Page.PLAY);
        check(level==0 && circuit.elapsed(game)==0,"New circuit did not reset clock");
        key(P);key(UP);key(ENTER);
        page(Page.END_CIRCUIT);
        key(ESCAPE);
        page(Page.PAUSE);
        check(choice==4 && circuit!=null,"Cancel did not restore pause");
        key(ENTER);key(RIGHT);key(ENTER);
        page(Page.COURSES);
        check(circuit==null && circuits.best(mode)!=null,"Abandon corrupted best");
        key(M);frame();
        saveImage("relay-pb");
        key(ESCAPE);
    }

    private void sharedRaces() {
        page(Page.COURSES);
        for(int i=0;i<6 && choice!=3;i++)key(DOWN);
        check(mode==Session.SNOW && choice==3 && canReplay(),"Missing personal race for export");
        key(T);
        page(Page.REPLAY);
        Path folder=home.resolve("races");
        Path shared=folder.resolve(RaceExchange.filename(viewer.recording()));
        key(X);
        check(viewer.paused() && viewer.exported() && Files.isRegularFile(shared),"Replay export");
        saveImage("share-export");
        key(O);
        check(folder.equals(openedFolder),"Open folder chose the wrong directory");
        key(ESCAPE);
        key(LEFT);
        page(Page.COURSES);
        check(mode==Session.BELL,"Need a different course browser");
        int selected=level, finished=scores.finished();
        double best=scores.time(103);
        filesDropped(new String[]{shared.toString(),shared.toString()});
        frame();
        page(Page.COURSES);
        check(noticeTime>0 && choice==selected,"Multiple files were not rejected");
        filesDropped(new String[]{home.resolve("settings.properties").toString()});
        frame();
        page(Page.COURSES);
        filesDropped(new String[]{shared.toString()});
        frame();
        page(Page.REPLAY);
        check(viewer.shared && !viewer.guide && !viewer.best && viewer.session().key()==103,"Rival playback");
        check(viewer.splits().comparison==RaceSplits.Reference.BEST,"Rival ignored local record");
        key(RIGHT);
        double at=viewer.time();
        pointer(canvas.right-680,canvas.top+43);
        button=buttonEdge=Input.Buttons.LEFT;
        frame();release();
        page(Page.PRACTICE);
        check(activeRun().key()==103 && mode==Session.BELL && waitingForPractice()
                && Math.abs(activeRun().time()-at)<.009,"Mouse opened the wrong practice or fired");
        key(F1);page(Page.HELP);
        check(mode==Session.SNOW,"Wrong controls for imported practice");
        key(F1);page(Page.PRACTICE);key(P);
        page(Page.REPLAY);
        check(viewer.paused() && viewer.time()==at && mode==Session.BELL,"Did not restore the shared race");
        key(END);
        check(viewer.valid() && scores.finished()==finished && scores.time(103)==best,"Drop changed player records");
        saveImage("share-rival");
        key(ESCAPE);
        page(Page.COURSES);
        check(mode==Session.BELL && level==selected && choice==selected,"Import lost the original selection");
        filesDropped(new String[]{shared.toString()});
        frame();key(V);
        page(Page.PLAY);
        check(racingRival() && game.key()==103 && benchmark!=previous && game.time()==0,"Wrong race target");
        saveImage("share-start");
        filesDropped(new String[]{shared.toString()});
        frame();
        page(Page.PLAY);
        key(R);
        check(racingRival() && opponent().time()==best,"Retry lost rival");
        game=DemoRuns.visit(mode,level,s->s.events.clear());
        frame();
        page(Page.RESULTS);
        check(racingRival() && !record && scores.time(103)==best,"Rival replaced personal record");
        saveImage("share-results");
        key(ENTER);
        page(Page.PLAY);
        check(!racingRival() && benchmark==null && game.key()==104,"Next course inherited a rival");
        key(P);key(UP);key(ENTER);key(ESCAPE);
        page(Page.HOME);
        int world=choice;
        try {
            Path second=RaceExchange.export(TapeChecks.record(Session.BELL,4),folder);
            focus(false);
            filesDropped(new String[]{second.toString()});
            frame();
            page(Page.REPLAY);
            check(viewer.shared && viewer.paused() && viewer.session().key()==4,"Unfocused drop");
            focus(true);frame();key(ESCAPE);
        }catch(IOException e){throw new AssertionError(e);}
        page(Page.HOME);
        check(mode==world && choice==world && scores.finished()==finished,"Home selection changed on import");
        try(var in=PlayerJourney.class.getResourceAsStream("/legacy/port-early-jump.ctape")){
            Tape legacy=Tape.read(in,200);
            Path race=RaceExchange.export(legacy,folder);
            filesDropped(new String[]{race.toString()});
            frame();page(Page.REPLAY);
            key(END);
            RaceSplits sheet=viewer.splits();
            check(sheet.comparison==RaceSplits.Reference.GUIDE && sheet.mostTimeLost>=0,
                    "No reference for a slower legacy port run");
            pointer(800,680);
            held.add(TAB);frame();
            pointer(1130,264);frame();saveImage("splits-harbor");
            held.remove(TAB);
            key(H);key(TAB);saveImage("splits-hidden");key(H);
            key(ESCAPE);page(Page.HOME);
        }catch(IOException e){throw new AssertionError(e);}
    }

    /** Review input transitions and choose a timed leg with no pointer.
     * Changing a replay selection must never change the original run. */
    private void inputTimeline(){
        page(Page.HOME);
        options.zh=true;
        int count=scores.finished();
        for(int world=0;world<Catalog.MODES;world++){
            selectCampaign(world);
            for(int i=0;i<6 && choice!=0;i++)key(UP);
            check(level==0,"First course selection");
            key(V);page(Page.REPLAY);
            key(END);key(R);key(COMMA);
            check(viewer.paused() && viewer.time()==0 && viewer.tickNumber()==0,"Before first tick");
            if(world==Session.SNOW){
                key(D);
                check(viewer.tickNumber()==1 && viewer.session().trace.splits.size()==1,"Skipped opening hit");
                key(PERIOD);key(A);
                check(viewer.tickNumber()==1,"Missed previous split one tick back");
                key(R);
            }
            key(I);key(PERIOD);
            check(viewer.inputsVisible() && viewer.tickNumber()==1,"Inputs missing");
            saveImage("input-first-"+world);
            // Click the middle of the column 24 ticks ahead of the playhead.
            pointer(canvas.left+35+256+84.5f*2.35f,canvas.top+183);
            button=buttonEdge=Input.Buttons.LEFT;
            frame();release();
            check(viewer.paused() && viewer.tickNumber()==25 && viewer.time()==25./Run.HZ,"Input seek");
            key(COMMA);
            check(viewer.tickNumber()==24 && viewer.time()==24./Run.HZ,"Previous input tick");
            key(PERIOD);
            check(viewer.tickNumber()==25 && viewer.valid(),"Next input tick");
            if(world==Session.SNOW){
                key(LEFT_BRACKET);
                check(viewer.tickNumber()==1,"Simultaneous fire and dash did not count once");
                key(RIGHT_BRACKET);
                check(viewer.tickNumber()==25,"Missed throw command");
                key(RIGHT_BRACKET);
                check(viewer.tickNumber()==46,"Missed magnetic pull");
                key(LEFT_BRACKET);
                check(viewer.tickNumber()==25,"Did not rewind to throw");
                // Hit the far edge of the next diamond, two ticks after centre.
                pointer(canvas.left+35+256+83.5f*2.35f,canvas.top+99+66+5*25+9);
                button=buttonEdge=Input.Buttons.LEFT;
                frame();release();
                check(viewer.tickNumber()==46,"Tiny-window click missed the edge of an input");
                key(LEFT_BRACKET);
            }
            pointer(800,450);frame();
            saveImage("inputs-"+world);
            key(L);saveImage("inputs-en-"+world);key(L);
            key(H);
            check(!viewer.inputsVisible(),"Clean replay shows inputs");
            key(H);key(R);
            pointer(1190,432);
            held.add(TAB);
            key(DOWN);frame();key(world==Session.PORT?NUMPAD_ENTER:ENTER);
            check(!viewer.inputsVisible() && viewer.rate()==1 && viewer.paused()
                    && viewer.selectedLeg()==viewer.splits().rows.get(1),"Keyboard leg selection");
            saveImage("input-table-"+world);
            held.remove(TAB);frame();
            check(viewer.inputsVisible(),"Map lost input preference");
            int tick=viewer.tickNumber();
            key(B);page(Page.PRACTICE);
            check(waitingForPractice() && practiceLeg()==viewer.selectedLeg(),"Wrong keyboard exercise");
            key(ESCAPE);page(Page.REPLAY);
            check(viewer.tickNumber()==tick && viewer.paused() && viewer.inputsVisible(),"Practice moved input strip");
            pointer(1442,canvas.bottom-24);
            button=buttonEdge=Input.Buttons.LEFT;
            frame();release();
            check(!viewer.inputsVisible(),"Input button did not close the strip");
            key(END);
            int size=viewer.recording().ticks();
            key(COMMA);
            check(viewer.tickNumber()==size-1 && !viewer.session().ended(),"Back from finish");
            key(PERIOD);
            check(viewer.tickNumber()==size && viewer.session().ended() && viewer.valid(),"Finish after rewind");
            key(ESCAPE);key(ESCAPE);page(Page.HOME);
        }
        check(count==scores.finished(),"Input viewer changed scores");
    }

    /** The other window sets the first score after this window opened the
     * course menu. Render both results and reopen the newly available replay. */
    private void concurrentFinishes() {
        page(Page.HOME);
        selectCampaign(Session.PORT);
        for(int i=0;i<6 && choice!=0;i++)key(DOWN);
        check(level==0 && !canReplay() && scores.best(200)==null,"Expected fresh port menu");
        key(ENTER);page(Page.PLAY);
        Tape tape=GuideRuns.get(mode,0);
        Tape.Player player=tape.player();
        player.seek(tape.duration());
        RecordBook other=new RecordBook(home);
        check(other.record(player.session(),tape) && other.replaySaved,"Could not seed faster finish");
        game=DuelChecks.clear(mode,0,2.5);
        frame();page(Page.RESULTS);
        check(!record && scores.time(200)==tape.duration() && opponent()==null,"Wrong opponent or result");
        key(ESCAPE);page(Page.COURSES);
        check(canReplay(),"Stale negative replay cache");
        key(T);page(Page.REPLAY);
        check(viewer.best && viewer.recording().matches(other.best(200)),"Loaded the wrong window's replay");
        key(ESCAPE);key(M);key(ENTER);page(Page.PLAY);
        CircuitBook outside=new CircuitBook(home);
        Circuit winner=outside.start(mode);
        for(int i=0;i<Catalog.COUNTS[mode];i++)winner.finishLeg(DuelChecks.clear(mode,i,0));
        check(circuit.previous==null && outside.submit(winner),"Could not seed other circuit");
        for(int i=0;i<Catalog.COUNTS[mode];i++){
            game=DuelChecks.clear(mode,i,i==0?2.5:0);
            frame();
            if(i+1<Catalog.COUNTS[mode]){page(Page.RESULTS);key(ENTER);page(Page.PLAY);}
        }
        page(Page.CIRCUIT);
        check(!circuit.record && circuits.best(mode).total()==winner.result().total(),"Lost external best");
        key(ESCAPE);page(Page.COURSES);
    }

    private void scenicRoute(){
        int start=activeRun().other.ticks;
        BreaklinePilot.coast(0,(original,in)->{
            if(original.ticks<start || practiceDone())return;
            activeRun().player.yaw=original.player.yaw;
            activeRun().player.pitch=original.player.pitch;
            Commands step=new Commands();
            step.forward=in.forward;step.strafe=in.strafe;step.slide=in.slide;
            step.jump=in.jump;step.heldJump=in.heldJump;step.dash=in.dash;step.heldShift=in.heldShift;
            step.fire=in.fire;step.grapple=in.grapple;step.heldRight=in.heldRight;step.transform=in.transform;
            super.advance(1./Run.HZ,step);
        },original->original.events.clear());
        frame();
    }

    private void resultsTraining(){
        page(Page.COURSES);
        options.zh=true;
        key(NUM_1);
        var best=scores.best(200);
        scenicRoute();
        page(Page.RESULTS);
        var row=suggestedLeg();
        Session finish=game;
        check(row!=null && row.segmentDelta()>.1 && resultReference()==RaceSplits.Reference.BEST,
                "Expected time loss against the personal best");
        var route=suggestedRoute().points;
        check(!route.isEmpty() && route.get(0).time()==(float)row.from()
                && route.get(route.size()-1).time()==(float)row.until() && resultOpponent()==best.trace(),
                "Wrong highlighted segment or reference");
        key(DOWN);saveImage("train-link");
        key(T);page(Page.REPLAY);
        var comparison=viewer.splits();
        check(comparison.rows.get(comparison.mostTimeLost).equals(row),"Finish and replay disagree about the split");
        key(ESCAPE);
        pointer(185,575);focus(false);frame();focus(true);
        buttonEdge=button=Input.Buttons.LEFT;frame();release();
        page(Page.RESULTS);
        held.add(W);key(B);frame();
        page(Page.PRACTICE);
        check(waitingForPractice() && practiceLeg()==row && viewer==null,"Held movement started the exercise");
        held.clear();frame();
        check(Math.abs(practiceStart()-row.from())<.0001,"Wrong quick practice time");
        for(int code:new int[]{F,G,W,SHIFT_LEFT,ESCAPE,R}){
            held.add(code);pressed.add(code);focus(false);focus(true);frame();frame();
            check(waitingForPractice() && activeRun().time()==practiceStart(),"Stale practice input after focus change");
            held.clear();frame();
        }
        held.add(W);frame();
        check(!waitingForPractice(),"New movement lost after refocus");
        double stopped=activeRun().time();
        key(F1);key(F1);frame();
        check(waitingForPractice() && activeRun().time()==stopped,"Help resumed practice before a new action");
        held.clear();key(R);
        saveImage("train-start");
        scenicRoute();
        check(practiceDone() && Math.abs(activeRun().time()-row.until())<.0001,"Missed the quick practice target");
        saveImage("train-done");
        key(R);check(waitingForPractice(),"Could not repeat suggested leg");
        key(F1);key(ESCAPE);page(Page.PRACTICE);
        key(ESCAPE);page(Page.RESULTS);
        check(game==finish && scores.best(200)==best && choice==1 && row==suggestedLeg(),"Result changed after training");
        key(L);saveImage("train-link-en");
        click(185,575,TRAIN_LEG);
        check(waitingForPractice(),"Click started exercise");
        key(ESCAPE);page(Page.RESULTS);
        options.keys.bind(KeyLayout.Action.RETRY,B);
        frame();saveImage("train-rebind");
        key(V);page(Page.PRACTICE);
        key(ESCAPE);key(B);page(Page.PLAY);
        options.keys.reset();
        check(suggestedLeg()==null && game.time()==0,"Rebound retry kept an old recommendation");
        key(P);key(UP);key(ENTER);page(Page.COURSES);
        key(M);key(ENTER);scenicRoute();page(Page.RESULTS);
        Circuit original=circuit;
        double elapsed=original.elapsed(game);
        check(suggestedLeg()!=null,"Missing circuit training");
        key(B);key(W);key(R);key(ESCAPE);page(Page.RESULTS);
        check(circuit==original && original.elapsed(game)==elapsed && scores.best(200)==best,
                "Training changed circuit or PB");
        saveImage("train-circuit");
        key(ENTER);page(Page.PLAY);
        check(level==1 && circuit.elapsed(game)==elapsed,"Circuit charged for practice");
    }

    @Override public void render() {
        if(complete) return;
        Input nativeInput=Gdx.input;
        Gdx.input=virtualInput(nativeInput);
        try {
            freshDuels();
            menuTour();
            settings();
            rebindTour();
            heldMenuKeys();
            inputs();
            focusLoss();
            results();
            theatre();
            guideTour();
            duelTour();
            circuitTour();
            sharedRaces();
            inputTimeline();
            concurrentFinishes();
            resultsTraining();
            complete=true;
            System.out.printf("Player journey passed at %dx%d in %d frames.%n",
                    Gdx.graphics.getWidth(),Gdx.graphics.getHeight(),frames);
        } finally {
            Gdx.input=nativeInput;
            Gdx.app.exit();
        }
    }

    public static void main(String[] args) throws IOException {
        Path directory=Files.createDirectories(Path.of(".work","userjourney"));
        Path profile=Files.createTempDirectory(directory,"profile-");
        try {
            PlayerJourney run=new PlayerJourney(profile);
            if(args.length>2)run.images=Files.createDirectories(Path.of(args[2]));
            var config=Launcher.configuration(run,true,true);
            config.setWindowedMode(args.length>0?Integer.parseInt(args[0]):1440,
                    args.length>1?Integer.parseInt(args[1]):810);
            new Lwjgl3Application(run,config);
            if(!run.complete)throw new AssertionError("Player journey exited early");
        } finally {
            for(int m=0;m<Catalog.MODES;m++) for(int i=0;i<Catalog.COUNTS[m];i++)
                Files.deleteIfExists(profile.resolve("times/race-"+(m*100+i)+".bin"));
            Files.deleteIfExists(profile.resolve("times"));
            Files.deleteIfExists(Tape.path(profile,103));
            Files.deleteIfExists(Tape.path(profile,200));
            Files.deleteIfExists(profile.resolve("replays"));
            Path races=profile.resolve("races");
            if(Files.isDirectory(races)) {
                try(var generated=Files.newDirectoryStream(races,"*.ctape")){
                    for(Path file:generated)Files.deleteIfExists(file);
                }
                Files.deleteIfExists(races);
            }
            Files.deleteIfExists(profile.resolve("circuits/circuit-1.bin"));
            Files.deleteIfExists(profile.resolve("circuits/circuit-2.bin"));
            Files.deleteIfExists(profile.resolve("circuits"));
            Files.deleteIfExists(profile.resolve("settings.properties"));
            Files.deleteIfExists(profile.resolve(ScoreLock.FILE));
            Files.deleteIfExists(profile);
        }
    }
}
