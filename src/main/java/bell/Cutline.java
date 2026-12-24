package bell;

import bell.game.*;
import bell.render.CameraOffset;
import bell.render.SceneRenderer;
import bell.ui.Canvas;
import bell.ui.Hud;
import bell.ui.Menu;
import bell.ui.OnlinePanel;
import bell.breakline.Breakline;
import bell.ui.ReplayViewer;
import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.GL20;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import static com.badlogic.gdx.Input.Keys.*;
import static bell.Controls.pressed;
import static java.lang.Math.*;

/** Desktop screens, clock and input. Course logic never reads wall time. */
public class Cutline extends ApplicationAdapter {
    public enum Page {
        TITLE_SCREEN, HOME, COURSES, CIRCUIT, CHALLENGE_LIST, PLAY, PRACTICE, PAUSE, SETTINGS, KEYS, HELP,
        RESULTS, REPLAY, END_CIRCUIT, QUIT;
        public boolean controlsRunner(){return this==PLAY || this==PRACTICE;}
    }
    public static final int BACK=100, LANGUAGE=101, OPTIONS=102, LEAVE=103, MANUAL=104, NEXT=105, PREVIOUS=106;
    public static final int SETTINGS_COUNT=13;
    public static final int KEYBOARD=SETTINGS_COUNT;
    public static final int WATCH=107, MARATHON=108, DEMO=109, TRAIN_LEG=110, TO_TITLE=111;
    public static final int PREV_ROUTE=112, NEXT_ROUTE=113, REPLAY_HIT=114;
    private WellRoute wellRoute=WellRoute.DROP;
    public WellRoute wellRoute(){return wellRoute;}
    public final Options options;
    public final Catalog catalog=new Catalog();
    public final RecordBook scores;
    public final CircuitBook circuits;
    public Circuit circuit;
    public Session game;
    public OnlineRace online;
    public Page page=Page.TITLE_SCREEN;
    public RecordBook.Best previous, benchmark;
    /** A guide can be the opponent without becoming a personal record. */
    public RecordBook.Best opponent(){
        if(page==Page.PRACTICE)return practiceGhost;
        return benchmark==null?previous:benchmark;
    }
    public boolean record, focused=true, settingsSaved=true;
    public int mode, level, choice, hover=-1;
    public float age, clock;
    private float resultAge;
    public String notice="";
    public float noticeTime;
    public boolean tab;
    public boolean listening, confirmDefaults, reservedKey;
    protected Canvas canvas;
    protected Soundtrack sound;
    protected SceneRenderer renderer;
    protected Hud hud;
    protected Menu menu;
    protected final Path home;
    protected final boolean silent;
    private final int[] last=new int[Catalog.MODES];
    private final Controls controls;
    private int settingsChoice;
    private final DashBuffer dashBuffer=new DashBuffer();
    private final CameraOffset eyeOffset=new CameraOffset();
    private Page parent=Page.HOME;
    private int helpOrigin, parentChoice;
    private int draggedSlider=-1;
    private long lastTime;
    private int lastX=-1, lastY=-1;
    private float restX,restY,restSeconds;
    private double accumulator;
    private boolean pausedByFocus, discardEdges, refocusing, newFrame=true, dirty;
    private float saveAfter;
    private int frameLimit=-1;
    private int scroll;
    private long settingsRepeat;
    private Tape.Recorder recorder;
    private Tape lastTape, bestTape;
    private int bestTapeKey=-1;
    private Page replayOrigin;
    private int returnChoice;
    protected ReplayViewer viewer;
    private String droppedTape;
    private RaceExchange.Rival rival;
    private Practice practice;
    private RaceSplits resultSplits;
    private Trace suggestedRoute;
    private Session practiceRun;
    private RecordBook.Best practiceGhost;
    private boolean waiting;

    public boolean racingRival(){return rival!=null && benchmark==rival.best();}
    public Session activeRun(){return page==Page.PRACTICE?practiceRun:game;}
    public boolean practiceDone(){return page==Page.PRACTICE && (practiceRun.ended() || practice.reached(practiceRun));}
    public boolean waitingForPractice(){return page==Page.PRACTICE && waiting && !practiceDone();}
    public RaceSplits.Row practiceLeg(){return practice.leg();}
    public double practiceStart(){return practice.from();}
    public boolean practiceFromResult(){return practice!=null && viewer==null;}
    public boolean practicingFinish(){return practiceFromResult() || viewer.recording().state()==Run.State.CLEARED;}
    public RaceSplits.Row suggestedLeg(){
        if(resultSplits==null || resultSplits.mostTimeLost<0)return null;
        RaceSplits.Row row=resultSplits.rows.get(resultSplits.mostTimeLost);
        return row.duration()>0 && row.event()!=RaceSplits.Event.LOSS?row:null;
    }
    public RaceSplits.Reference resultReference(){
        return resultSplits==null?RaceSplits.Reference.NONE:resultSplits.comparison;
    }
    public Trace suggestedRoute(){return suggestedRoute;}
    public Trace resultOpponent(){
        if(suggestedRoute!=null)return resultSplits.reference;
        return opponent()==null?null:opponent().trace();
    }
    private int legKey(){return options.keys.menuRetry()==B?V:B;}
    public String legBinding(){return KeyLayout.name(legKey());}

    public Cutline(Path home,Options options,boolean silent) {
        this.home=home;
        this.options=options;
        controls=new Controls(options.keys);
        this.silent=silent;
        scores=new RecordBook(home);
        circuits=new CircuitBook(home);
        Arrays.fill(last,0);
        mode=Session.DEPTHS;
        if(!options.newProfile) last[options.lastMode]=min(options.lastCourse,Catalog.COUNTS[options.lastMode]-1);
        for (int m=0;m<Catalog.MODES;m++){
            if(!options.newProfile && options.lastMode==m) continue;
            while (last[m]+1<Catalog.COUNTS[m] && scores.time(m*100+last[m])>0) last[m]++;
        }
    }

    /** Starting at the first uncleared floor never alters the remembered
     * selection for the city, snow or rail campaigns. */
    public int nextFloor() {
        int n=Catalog.COUNTS[Session.DEPTHS];
        for(int i=0;i<n;i++)if(scores.time(Session.DEPTHS*100+i)<=0)return i;
        return last[Session.DEPTHS];
    }

    @Override public void create() {
        canvas=new Canvas();
        hud=new Hud(canvas);
        menu=new Menu(canvas);
        renderer=new SceneRenderer();
        sound=new Soundtrack(options,!silent);
        sound.menu();
        Gdx.input.setInputProcessor(new InputAdapter() {
            private boolean inWell(){
                return focused && page.controlsRunner() && activeRun().mode==Session.DEPTHS;
            }
            @Override public boolean touchDown(int x,int y,int pointer,int button){
                if(inWell() && pointer==0)controls.buttonDown(button,x,y);
                return false;
            }
            @Override public boolean keyDown(int key){
                if(inWell())controls.keyDown(key);
                return false;
            }
            @Override public boolean scrolled(float amountX,float amountY) {
                if(!page.controlsRunner()) scroll+=(int)signum(amountY);
                return true;
            }
        });
        lastTime=System.nanoTime();
    }

    public String t(String en,String zh){return options.zh?zh:en;}

    public void focus(boolean on) {
        focused=on;
        if(!on){
            discardEdges=refocusing=true;
            tab=false;
            if(sound!=null)sound.stopEffects();
            if(page==Page.PLAY && online==null) pausedByFocus=true;
            if(page==Page.PLAY && online!=null)captureMouse(false);
            if(page==Page.PRACTICE)waiting=true;
            if(viewer!=null) viewer.suspend();
            cancelCapture();
            draggedSlider=-1;
            scroll=0;
            controls.lostFocus();
            dashBuffer.clear();
            eyeOffset.reset();
        }
        newFrame=true;
    }

    @Override public void pause(){focus(false);}
    @Override public void resume(){focus(true);}
    /** Offscreen exports and tests drive their own clocks. */
    void useDesktopFrameLimits(){ frameLimit=0; }

    private void updateFrameLimit(){
        if(frameLimit<0)return;
        boolean active=page==Page.PLAY || page==Page.PRACTICE && !practiceDone()
                || page==Page.REPLAY && !viewer.paused();
        int desired=!focused?30:active?240:60;
        if(frameLimit==desired)return;
        Gdx.graphics.setForegroundFPS(desired);
        frameLimit=desired;
    }

    @Override public void resize(int width,int height) {
        if (canvas==null || width<=0 || height<=0) return;
        canvas.resize();
        if(page.controlsRunner()) controls.resetPointer();
        newFrame=true;
    }

    @Override public void render(){
        long now=System.nanoTime();
        double seconds=newFrame ? 0 : max(0,(now-lastTime)*1e-9);
        newFrame=false;
        lastTime=now;
        float dt=(float)min(.060,seconds);
        controls.observeTrigger();
        // A key already in this frame predates a rapid focus switch. The
        // click used to bring a window back may arrive several frames later.
        boolean focusClick=refocusing && (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)
                || Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)
                || Gdx.input.isButtonJustPressed(Input.Buttons.MIDDLE));
        boolean ignore=discardEdges || focusClick;
        discardEdges=false;
        if(focused)refocusing=false;
        if(online!=null){
            onlineFrame(seconds,dt,ignore);
        } else if (pausedByFocus){
            pausedByFocus=false;
            if(page==Page.PLAY) pauseGame();
        } else if(droppedTape!=null && (page==Page.HOME || page==Page.TITLE_SCREEN || page==Page.COURSES)) {
            loadSharedRace();
        } else if(focused && ignore){
            controls.blockHeld();
            if(page==Page.PRACTICE){
                controls.resetActions(true);
                captureMouse(true);
            }
        } else if (focused && page==Page.KEYS && listening) {
            captureBinding();
        } else if (focused) {
            if(pressed(F11)) fullscreen();
            if(pressed(F3)) { options.showFps=!options.showFps; changed(); }
            if(pressed(L)) language();
            if(page==Page.REPLAY) {
                updateReplay(seconds);
            } else if(pressed(F1) && page!=Page.QUIT && page!=Page.END_CIRCUIT && page!=Page.SETTINGS && page!=Page.KEYS) {
                if(page==Page.HELP) back();
                else showChild(Page.HELP);
            } else if(page.controlsRunner()) {
                if(pressed(ESCAPE)||pressed(P)) {
                    if(page==Page.PRACTICE)leavePractice();
                    else pauseGame();
                } else if(controls.tapped(KeyLayout.Action.RETRY)){
                    if(page==Page.PRACTICE)restartPractice();
                    else retry();
                } else if(!practiceDone()) {
                    controls.read(activeRun(),options,dt);
                    tab=controls.down(KeyLayout.Action.MAP);
                    advance(seconds,controls.input);
                } else tab=controls.down(KeyLayout.Action.MAP);
            } else menuInput(dt);
        }
        // Keep configuration file I/O outside timed movement and playback.
        if(dirty && !page.controlsRunner() && page!=Page.REPLAY && (saveAfter-=dt)<=0) save();
        updateFrameLimit();
        display(dt);
    }

    /** Reconcile real time with constant physics steps. Stalls charge the timer,
     * but never turn into a giant displacement or unbounded catch-up work. */
    public void advance(double seconds,Commands commands) {
        if(!page.controlsRunner() || practiceDone())return;
        Session run=activeRun();
        if(page==Page.PRACTICE && waiting){
            if(!commands.active()){
                if(commands.turn)run.player.look((float)PI,0);
                commands.turn=false;
                return;
            }
            waiting=false;
        }
        Tape.Recorder capture=page==Page.PLAY?recorder:null;
        double used=min(.25,max(0,seconds));
        if (seconds>used) {
            if(capture!=null)capture.skip(run,seconds-used);
            run.skipTime(seconds-used);
            dashBuffer.clear();
        }
        accumulator+=used*Run.HZ;
        // The kill beat spends a longer wall-clock interval on a handful of
        // fixed steps. Mouse look is still polled at the full display rate.
        double cost;
        while (!run.ended() && accumulator+1e-10>=(cost=run.tickCost())) {
            dashBuffer.before(run,commands);
            controls.beforeTick(run.player,commands);
            if(capture!=null)capture.capture(run,commands);
            eyeOffset.beforeTick(run.player);
            run.step(commands);
            dashBuffer.after(run);
            controls.consumed();
            accumulator=max(0,accumulator-cost);
            if(practiceDone()){accumulator=0;break;}
        }
        eyeOffset.sample(run.player,accumulator/run.tickCost());
        drainEvents();
        if(page==Page.PLAY && run.ended() && online==null)finish();
    }

    protected void drainEvents(){
        Session run=activeRun();
        for(Cue event:run.events) {
            sound.emit(event,run);
            renderer.emit(event,run.mode);
            hud.event(run,event);
        }
        run.events.clear();
    }

    protected void display(float dt){
        age+=dt;
        clock+=dt;
        noticeTime=max(0,noticeTime-dt);
        boolean world=page==Page.PLAY||page==Page.RESULTS||page==Page.PAUSE||
                ((page==Page.SETTINGS||page==Page.HELP)&&parent==Page.PAUSE);
        if(page==Page.REPLAY) {
            renderer.draw(viewer.session(),options,null,viewer.visualSeconds(),viewer.eyeOffset());
        } else if(page==Page.PRACTICE){
            renderer.draw(practiceRun,options,practiceGhost.trace(),waiting||practiceDone()?0:dt,eyeOffset);
        } else if(world && game!=null) {
            if(online!=null)renderer.liveRacer(online.liveRival());
            RecordBook.Best ghost=online==null?opponent():null;
            renderer.draw(game,options,ghost==null?null:ghost.trace(),page==Page.PLAY?dt:0,
                    page==Page.PLAY?eyeOffset:null);
        } else {
            Gdx.gl.glClearColor(.04f,.04f,.08f,1);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        }
        canvas.begin();
        if(page.controlsRunner()){
            hud.draw(this,renderer.camera,dt);
            if(online!=null)OnlinePanel.hud(canvas,this);
        }else if(online!=null)OnlinePanel.draw(canvas,this);
        else if(page==Page.REPLAY)viewer.draw(this);
        else menu.draw(this);
        if(options.showFps) {
            canvas.rect(731,3,138,23,Canvas.BLACK,.84f);
            canvas.centre(Gdx.graphics.getFramesPerSecond()+" FPS",800,15,14,Canvas.WHITE);
        }
        if(noticeTime>0) {
            float x=page==Page.KEYS?583:465,y=page==Page.KEYS?52:88;
            canvas.slash(x,y,663,42,9,Canvas.BLACK,.96f);
            canvas.centre(notice,x+335,y+21,20,Canvas.GOLD);
        }
        canvas.end();
        boolean soft=page==Page.PAUSE||page==Page.SETTINGS||page==Page.KEYS||page==Page.HELP||page==Page.RESULTS||
                page==Page.END_CIRCUIT||
                (page==Page.REPLAY&&viewer.paused()) || practiceDone();
        sound.volume(dt,soft,focused);
    }

    public void start(int newMode,int course,boolean retry){
        start(newMode,course,retry,false);
    }

    private void start(int newMode,int course,boolean retry,boolean challenge){
        mode=newMode;
        level=course;
        game=Catalog.start(mode,course);
        lastTape=null;
        resultSplits=null;
        suggestedRoute=null;
        if(!retry && (options.newProfile || options.lastMode!=mode || options.lastCourse!=course)) {
            options.lastMode=mode;
            options.lastCourse=course;
            changed();
        }
        last[mode]=course;
        recorder=new Tape.Recorder();
        previous=scores.best(game.key());
        if(!challenge || rival!=null && rival.tape().key()!=game.key())rival=null;
        benchmark=rival!=null?rival.best():challenge?GuideRuns.best(mode,level,wellRoute):null;
        record=false;
        noticeTime=0;
        accumulator=0;
        hud.reset(course==0 && previous==null && circuit==null && !challenge);
        renderer.prepare(game,options);
        sound.stage(mode,course);
        sound.ui(retry?"restart":"ready");
        // Starting from a menu or replay should not inherit a held navigation
        // key as movement or a shot. A live retry keeps the runner's controls.
        boolean carry=retry && (page==Page.PLAY || pressed(options.keys.menuRetry()));
        screen(Page.PLAY,0,carry);
        if(!carry)controls.blockHeld();
        if(challenge && benchmark==null)
            notify(t("Guide unavailable. Running solo.","示范路线不可用，已切换到普通挑战"));
        newFrame=true;
    }

    public void finish() {
        finish(recorder==null?null:recorder.finish(game));
    }

    /** The desktop recorder and an offline recording both use this results flow. */
    void finish(Tape recording){
        if(recording!=null && (recording.key()!=game.key() || recording.duration()!=game.time()
                || recording.state()!=game.state()))throw new IllegalArgumentException("Mismatched run");
        lastTape=recording;
        recorder=null;
        RecordBook.Best before=scores.best(game.key());
        record=scores.record(game,lastTape);
        if(record) {
            bestTape=lastTape;
            bestTapeKey=game.key();
            if(lastTape!=null && scores.writable && !scores.replaySaved)
                notify(t("Best time saved. Replay unavailable on disk.","纪录已保存，录像写入失败"));
        } else if(bestTapeKey==game.key() && before!=scores.best(game.key())) {
            // Another window improved the record. The course menu must reload
            // its replay, while this attempt still raced the original ghost.
            bestTapeKey=-1;
            bestTape=null;
        }
        resultAge=0;
        if (record && !scores.writable) notify(t("Record held in memory only","成绩仅保存在本次运行中"));
        if(circuit!=null && game.state()==Run.State.CLEARED && level+1==Catalog.COUNTS[mode]){
            circuit.finishLeg(game);
            if(circuits.submit(circuit) && !circuits.writable)
                notify(t("Circuit time held in memory only","全程成绩仅保存在本次运行中"));
            screen(Page.CIRCUIT,0);
            return;
        }
        screen(Page.RESULTS,0);
        if(lastTape!=null && game.state()==Run.State.CLEARED){
            resultSplits=splitsFor(lastTape,false,false);
            RaceSplits.Row leg=suggestedLeg();
            if(leg!=null)suggestedRoute=leg.section(game.trace);
        }
    }

    private void startCircuit(){
        circuit=circuits.start(mode);
        start(mode,0,false);
    }

    private void retry(){
        if(circuit!=null) {
            if(circuit.complete()){startCircuit();return;}
            circuit.retry(game);
        }
        start(mode,level,true,benchmark!=null);
    }

    public void pauseGame(){sound.stopEffects();screen(Page.PAUSE,0);}
    public void resumeGame(){screen(Page.PLAY,0);newFrame=true;}

    private Tape availableTape(){
        if(page==Page.RESULTS || page==Page.CIRCUIT && circuit!=null && circuit.complete())return lastTape;
        if(page!=Page.COURSES)return null;
        int key=mode*100+level;
        if(bestTapeKey!=key){
            bestTapeKey=key;
            RecordBook.Best best=scores.best(key);
            bestTape=best==null?null:Tape.load(home,key);
            if(bestTape!=null && !bestTape.matches(best))bestTape=null;
        }
        return bestTape;
    }

    public boolean canReplay(){return availableTape()!=null;}

    public int replayHits(){
        return page==Page.RESULTS && mode==Session.DEPTHS && circuit==null && lastTape!=null
                ?game.bell.chainMoves.recentCount():0;
    }

    /** Respect a custom retry binding even when it occupies a number key. */
    public String hitBinding(int index){return KeyLayout.name(hitKey(index));}
    int hitKey(int index){
        int number=NUM_1+index;
        return options.keys.menuRetry()==number?NUM_6:number;
    }

    private void replay(boolean guide){
        Tape tape=guide?GuideRuns.get(mode,level,wellRoute):availableTape();
        if(tape==null) {
            notify(guide?t("Guide unavailable","示范路线不可用"):t("No recording for this run","这次挑战没有可用的录像"));
            return;
        }
        watch(tape,guide,false);
    }

    /** Defer file I/O to the render thread after the window is ready. */
    void filesDropped(String[] files){
        if(page!=Page.HOME && page!=Page.TITLE_SCREEN && page!=Page.COURSES){
            notify(t("Drop a race on the home or course screen","请在主界面或选关页拖入录像"));
            return;
        }
        droppedTape=files.length==1 && files[0]!=null?files[0]:"";
    }

    private void loadSharedRace(){
        String path=droppedTape;
        droppedTape=null;
        try {
            rival=RaceExchange.read(Path.of(path));
        } catch(IOException|IllegalArgumentException|SecurityException ex){
            notify(t("Choose one valid .ctape from a finished race","请拖入一份完整有效的 .ctape 通关录像"));
            return;
        }
        watch(rival.tape(),false,true);
        if(!focused)viewer.suspend();
    }

    /** A new record may have just replaced the PB on disk. A result replay
     * must still compare with the opponent who was there at the start. */
    private RaceSplits splitsFor(Tape tape,boolean guide,boolean shared) {
        if(guide || shared){
            RecordBook.Best local=scores.best(tape.key());
            if(guide || local!=null)return new RaceSplits(tape,local,RaceSplits.Reference.BEST);
        } else if((page==Page.RESULTS || page==Page.CIRCUIT) && opponent()!=null) {
            RaceSplits.Reference kind=racingRival()?RaceSplits.Reference.RIVAL:
                    benchmark!=null?RaceSplits.Reference.GUIDE:RaceSplits.Reference.BEST;
            return new RaceSplits(tape,opponent(),kind);
        }
        return new RaceSplits(tape,GuideRuns.best(tape.mode(),tape.index(),wellRoute),RaceSplits.Reference.GUIDE);
    }

    private void watch(Tape tape,boolean guide,boolean shared){
        watch(tape,guide,shared,0);
    }

    private void watch(Tape tape,boolean guide,boolean shared,int contact){
        sound.stopEffects();
        replayOrigin=page;
        returnChoice=choice;
        ReplayViewer.Source source=guide?ReplayViewer.Source.GUIDE:shared?ReplayViewer.Source.RIVAL:
                page==Page.COURSES?ReplayViewer.Source.BEST:ReplayViewer.Source.LAST;
        Trace route=switch(source){
            case GUIDE -> GuideRuns.best(tape.mode(),tape.index(),wellRoute).trace();
            case RIVAL -> rival.best().trace();
            case BEST -> scores.best(tape.key()).trace();
            case LAST -> game.trace;
        };
        viewer=new ReplayViewer(canvas,tape,source,splitsFor(tape,guide,shared),route);
        if(contact>0)viewer.reviewContact(contact);
        renderer.seek(viewer.session(),options);
        sound.stage(tape.mode(),tape.index());
        noticeTime=0;
        screen(Page.REPLAY,0);
        newFrame=true;
    }

    protected void openRaceFolder(Path directory) throws IOException {
        if(!Files.isDirectory(directory) || !Desktop.isDesktopSupported()
                || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN))
            throw new IOException("Folder unavailable");
        Desktop.getDesktop().open(directory.toFile());
    }

    private void shareRace(){
        Path folder=home.resolve("races");
        viewer.suspend();
        sound.stopEffects();
        try {
            if(viewer.exported()) openRaceFolder(folder);
            else {
                Path file=RaceExchange.export(viewer.recording(),folder);
                viewer.markExported(file.getFileName().toString());
            }
        } catch(IOException|IllegalArgumentException|SecurityException|UnsupportedOperationException ex) {
            notify(viewer.exported()?t("Open ~/.cutline/races in your file manager","请在用户目录中打开 .cutline/races"):
                    t("Could not export this race","无法导出本次挑战"));
        }
        newFrame=true;
    }

    private void updateReplay(double seconds){
        if(viewer.practiceRequested()){
            viewer.suspend();
            beginPractice(viewer.recording(),viewer.time(),viewer.selectedLeg());
            return;
        }
        if(viewer.shareRequested()){shareRace();return;}
        if(viewer.challengeRequested()){
            Tape tape=viewer.recording();
            viewer=null;
            start(tape.mode(),tape.index(),false,true);
            return;
        }
        boolean wasPlaying=!viewer.paused();
        boolean stay=viewer.update(seconds,frame->{
            for(Cue e:frame.events) {
                renderer.emit(e,frame.mode);
                sound.emit(e,frame);
            }
        });
        if(!stay || !viewer.valid()){
            sound.stopEffects();
            if(!viewer.valid())notify(t("This replay no longer matches the course","此录像与当前关卡不兼容"));
            viewer=null;
            if(replayOrigin==Page.RESULTS || replayOrigin==Page.CIRCUIT)renderer.seek(game,options);
            screen(replayOrigin,returnChoice);
            newFrame=true;
        } else if(viewer.clearEffects()){
            sound.stopEffects();
            renderer.seek(viewer.session(),options);
        } else if(wasPlaying && viewer.paused() && !viewer.session().ended())sound.stopEffects();
    }

    /** Practice borrows the camera and controls. The original session,
     * its result, the circuit and the viewer's playhead remain untouched. */
    private void practiceSuggestion(){
        RaceSplits.Row leg=suggestedLeg();
        if(page!=Page.RESULTS || leg==null || lastTape==null)return;
        returnChoice=choice;
        beginPractice(lastTape,leg.from(),leg);
    }

    private void beginPractice(Tape tape,double at,RaceSplits.Row leg){
        try {
            practice=new Practice(tape,at,leg);
        } catch(IllegalArgumentException e){
            notify(t("Cannot practice from this recording","此录像无法进入练习"));
            return;
        }
        practiceGhost=new RecordBook.Best(practice.target(),practice.reference());
        restartPractice();
    }

    private void restartPractice(){
        sound.stopEffects();
        practiceRun=practice.restart();
        renderer.seek(practiceRun,options);
        noticeTime=0;
        hud.reset();
        accumulator=0;
        waiting=true;
        screen(Page.PRACTICE,0,page==Page.PRACTICE);
        newFrame=true;
    }

    private void leavePractice(){
        sound.stopEffects();
        practice=null;
        practiceRun=null;
        practiceGhost=null;
        waiting=false;
        if(viewer==null){
            renderer.seek(game,options);
            screen(Page.RESULTS,returnChoice);
        }else{
            renderer.seek(viewer.session(),options);
            screen(Page.REPLAY,0);
        }
        newFrame=true;
    }

    protected void screen(Page next,int selected){
        screen(next,selected,false);
    }

    private void screen(Page next,int selected,boolean retry){
        if((page==Page.RESULTS || page==Page.CIRCUIT) && (next==Page.HOME || next==Page.TITLE_SCREEN || next==Page.COURSES))
            sound.stopEffects();
        if(page.controlsRunner() || next.controlsRunner()) {
            boolean canRetry=page==Page.PLAY && (next==Page.PAUSE || next==Page.RESULTS);
            controls.resetActions(next.controlsRunner() && !page.controlsRunner(),retry||canRetry);
            if(next==Page.PRACTICE && !retry)controls.blockHeld();
            dashBuffer.clear();
            eyeOffset.reset();
            captureMouse(next.controlsRunner());
        }
        page=next;choice=selected;hover=-1;age=0;
        if(next==Page.COURSES || next==Page.HOME || next==Page.TITLE_SCREEN){
            benchmark=null;
            rival=null;
            resultSplits=null;
            suggestedRoute=null;
        }
        tab=false;scroll=0;draggedSlider=-1;
        lastX=Gdx.input.getX();lastY=Gdx.input.getY();
        if(menu!=null) menu.clear();
        if(page==Page.HOME || page==Page.TITLE_SCREEN) sound.menu();
        if(page==Page.COURSES) sound.browse(mode);
    }

    protected void captureMouse(boolean capture) { controls.capture(capture); }

    private void showChild(Page child){
        if(page==Page.PLAY) pauseGame();
        parent=page;
        parentChoice=choice;
        helpOrigin=mode;
        if(page==Page.PRACTICE){
            sound.stopEffects();
            waiting=true;
            mode=practiceRun.mode;
        }
        screen(child,0);
    }

    private void showKeys(){
        settingsChoice=choice;
        cancelCapture();
        screen(Page.KEYS,0);
    }

    private void cancelCapture(){
        listening=confirmDefaults=reservedKey=false;
    }

    /** While listening, swallow global shortcuts. An accidental L or F11
     * should neither bind a reserved key nor interrupt the edit. */
    private void captureBinding(){
        scroll=0;
        if(pressed(ESCAPE) || Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)
                || Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)){
            cancelCapture();
            sound.ui("ui");
            return;
        }
        int key=-1;
        if(Gdx.input.isKeyPressed(ALT_LEFT) || Gdx.input.isKeyPressed(ALT_RIGHT))return;
        for(int candidate=0;candidate<=MAX_KEYCODE;candidate++){
            if(!Gdx.input.isKeyJustPressed(candidate))continue;
            if(key!=-1 || KeyLayout.name(candidate)==null){
                reservedKey=true;
                return;
            }
            key=candidate;
        }
        if(key==-1)return;
        KeyLayout.Action swapped=options.keys.bind(KeyLayout.action(choice),key);
        cancelCapture();
        changed();
        sound.ui("confirm");
        if(swapped!=null)notify(t("Keys swapped with ","已互换键位  /  ")+swapped.title(options.zh));
    }

    private void courses(int selected){
        circuit=null;
        level=max(0,min(Catalog.COUNTS[mode]-1,selected));
        screen(Page.COURSES,level);
    }

    private void leaveCourse(){
        if(circuit!=null && !circuit.complete()) showChild(Page.END_CIRCUIT);
        else courses(level);
    }

    public void selectCampaign(int id) {
        mode=id;
        courses(last[mode]);
    }

    private void titleScreen(){
        mode=Session.DEPTHS;
        screen(Page.TITLE_SCREEN,0);
    }

    private void campaignBack(){
        if(mode==Session.DEPTHS)titleScreen();
        else screen(Page.HOME,mode);
    }

    private void back(){
        switch(page) {
            case COURSES -> campaignBack();
            case CIRCUIT -> courses(level);
            case PAUSE -> resumeGame();
            case KEYS -> {
                if(confirmDefaults){cancelCapture();return;}
                if(dirty)save();
                noticeTime=0;
                screen(Page.SETTINGS,settingsChoice);
            }
            case HELP, SETTINGS, END_CIRCUIT -> {
                mode=helpOrigin;
                if(dirty)save();
                screen(parent,parentChoice);
            }
            case RESULTS -> leaveCourse();
            case QUIT -> campaignBack();
            case TITLE_SCREEN -> screen(Page.QUIT,0);
            case HOME -> titleScreen();
            default -> { }
        }
    }

    private int count() {
        return switch (page) {
            case HOME, TITLE_SCREEN -> 3;
            case COURSES -> Catalog.COUNTS[mode];
            case PAUSE -> 5;
            case SETTINGS -> SETTINGS_COUNT+1;
            case KEYS -> KeyLayout.COUNT+1;
            case RESULTS -> game.state()==Run.State.CLEARED ? 3:2;
            case QUIT,CIRCUIT,END_CIRCUIT -> 2;
            default -> 1;
        };
    }

    private void focusChoice(int to) {
        if(choice==to) return;
        confirmDefaults=false;
        choice=to;
        if(page==Page.HOME)mode=choice;
        if(page==Page.COURSES)level=choice;
        sound.ui("ui");
    }

    // Course rows also set the target of the three buttons below the table.
    // Only settle on a row after the pointer rests, or on a direct click.
    // Use design pixels so pointer jitter on high-DPI displays is harmless.
    private void pointAtMenu(int x,int y,float mx,float my,boolean click,float dt) {
        if(x!=lastX||y!=lastY||click) {
            int next=menu.hit(mx,my);
            if(next!=hover || abs(mx-restX)>8 || abs(my-restY)>8) {
                restX=mx;restY=my;restSeconds=0;
            }
            hover=next;
            lastX=x;lastY=y;
        }
        if(hover<0||hover>=count())return;
        if(page!=Page.COURSES || click || restSeconds>=.09f)focusChoice(hover);
        else restSeconds+=dt;
    }

    private boolean canOpenRace(){
        return page==Page.TITLE_SCREEN || page==Page.HOME || page==Page.COURSES && mode==Session.PORT;
    }

    private void openRace(){
        if(!canOpenRace())return;
        online=new OnlineRace(this,page==Page.COURSES?level:last[Session.PORT]);
        noticeTime=0;
        circuit=null;
        screen(Page.HOME,0);
    }

    private void leaveRace(){
        OnlineRace room=online;
        room.close();
        online=null;
        game=null;
        mode=room.previousMode;
        level=room.previousLevel;
        sound.stopEffects();
        screen(room.previousPage,room.previousChoice);
        newFrame=true;
    }

    private void onlineRun(boolean retry){
        if(online.duel){
            mode=Session.DEPTHS;
            level=0;
            game=Catalog.duel(online.seat);
            online.attachDuel(game.bell);
        }else{
            mode=Session.PORT;
            level=online.course;
            game=Catalog.start(mode,level);
            ((Breakline)game.other).allowShortcuts();
        }
        recorder=null;
        lastTape=null;
        previous=benchmark=null;
        noticeTime=0;
        accumulator=0;
        hud.reset(false);
        renderer.prepare(game,options);
        if(!retry)sound.stage(mode,level);
        screen(Page.PLAY,0,retry);
        if(!focused)captureMouse(false);
        newFrame=true;
    }

    private void onlineFrame(double seconds,float dt,boolean ignore){
        online.update(this);
        boolean keys=focused && !ignore;
        int click=-1;
        if(keys && page!=Page.PLAY && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT))
            click=OnlinePanel.hit(canvas,this,Gdx.input.getX(),Gdx.input.getY());
        if(keys && (pressed(ESCAPE)||click==ESCAPE)){leaveRace();return;}
        if(keys && pressed(F11))fullscreen();
        if(keys && pressed(F3)){options.showFps=!options.showFps;changed();}
        if(keys && pressed(L) && online.seat>=0)language();
        if(!online.playing()){
            if(page==Page.PLAY){sound.stopEffects();screen(Page.HOME,0);return;}
            if(keys)online.action(this,click);
            return;
        }
        if(page!=Page.PLAY){onlineRun(false);return;}
        if(focused && ignore){controls.blockHeld();captureMouse(true);}
        int elapsed=online.elapsed();
        if(elapsed<0)return;
        if(keys && !online.duel && controls.tapped(KeyLayout.Action.RETRY)){
            online.restart();
            onlineRun(true);
            return;
        }
        if(keys){
            controls.read(game,options,dt);
            tab=controls.down(KeyLayout.Action.MAP);
            if(online.duel && online.duelGame!=null && online.duelGame.dead)controls.input.clear();
            advance(online.duel?seconds:min(seconds,elapsed*.001),controls.input);
        }
        if(online.duel)online.duelTick(dt);
        else online.sample((Breakline)game.other,game.state()==Run.State.CLEARED);
        if(!online.playing())screen(Page.HOME,0);
    }

    protected void menuInput(float dt) {
        if(pressed(N) && canOpenRace()){openRace();return;}
        // A final throw, jump or strafe may arrive just after the finish.
        // Leave Retry, Enter, Esc, arrow navigation and button clicks live.
        boolean settling=page==Page.RESULTS && resultAge<.14f;
        if(settling)resultAge+=dt;
        int x=Gdx.input.getX(),y=Gdx.input.getY();
        float mx=canvas.mouseX(x),my=canvas.mouseY(y);
        boolean click=Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        if(pressed(ESCAPE)||pressed(BACKSPACE)||(!settling && Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT))){
            sound.ui("ui");back();return;
        }
        // A pointer drag belongs to the slider where the press began. Its
        // neighbours and the scroll wheel stay inert until the button comes up.
        if(draggedSlider>=0) {
            if(!click) {
                if(x!=lastX) setSlider(draggedSlider,(mx-795)/520f);
                lastX=x;lastY=y;scroll=0;
                if(downMouse())return;
            }
            draggedSlider=-1;hover=-1;
        }
        pointAtMenu(x,y,mx,my,click,dt);
        if(pressed(T)&&(page==Page.RESULTS||page==Page.COURSES||page==Page.CIRCUIT&&circuit!=null)) {replay(false);return;}
        if(page==Page.COURSES && WellRoute.available(mode,level) && (pressed(Q)||pressed(Input.Keys.E))){
            activate(pressed(Q)?PREV_ROUTE:NEXT_ROUTE);
            return;
        }
        if(pressed(V)&&page==Page.COURSES){replay(true);return;}
        if(pressed(options.keys.menuRetry())&&(page==Page.RESULTS||page==Page.PAUSE||page==Page.CIRCUIT&&circuit!=null)) {retry();return;}
        for(int i=0;i<replayHits();i++)if(pressed(hitKey(i))){activate(REPLAY_HIT+i);return;}
        if(page==Page.RESULTS && pressed(legKey()) && suggestedLeg()!=null){practiceSuggestion();return;}
        if(page==Page.SETTINGS && pressed(K)){showKeys();return;}
        if(pressed(M)&&page==Page.COURSES && Catalog.COUNTS[mode]>1) {screen(Page.CIRCUIT,0);return;}
        if(pressed(M)&&page==Page.CIRCUIT) {startCircuit();return;}
        if(page==Page.PAUSE&&pressed(P)){resumeGame();return;}
        if(page==Page.TITLE_SCREEN) {
            if(pressed(O)){showChild(Page.SETTINGS);return;}
            if(pressed(NUM_1)){selectCampaign(Session.DEPTHS);return;}
            if(pressed(NUM_2)){selectCampaign(Session.SNOW);return;}
            if(pressed(NUM_3)){selectCampaign(Session.PORT);return;}
            if(pressed(TAB)){activate(2);return;}
        }
        if(page==Page.COURSES||page==Page.HOME) {
            if(pressed(O)){showChild(Page.SETTINGS);return;}
            for(int i=0;i<count();i++) if(pressed(NUM_1+i)){
                if(page==Page.HOME)selectCampaign(i);
                else start(mode,i,false);
                return;
            }
        }
        boolean letters=!settling;
        int vertical=(pressed(DOWN)||letters&&pressed(S)?1:0)-(pressed(UP)||letters&&pressed(W)?1:0);
        int horizontal=(pressed(RIGHT)||letters&&pressed(D)?1:0)-(pressed(LEFT)||letters&&pressed(A)?1:0);
        if(page==Page.SETTINGS&&choice<5) {
            if(horizontal!=0) settingsRepeat=System.nanoTime()+325_000_000L;
            else if((controls.down(LEFT)||controls.down(RIGHT))&&System.nanoTime()>settingsRepeat){
                horizontal=controls.down(LEFT)?-1:1; settingsRepeat=System.nanoTime()+56_000_000L;
            }
        }
        int move=vertical+scroll;
        scroll=0;
        if(horizontal!=0) {
            if(page==Page.SETTINGS) { if(choice<SETTINGS_COUNT)adjust(choice,horizontal); return; }
            if(page==Page.KEYS){
                hover=-1;
                if(choice<KeyLayout.COUNT)focusChoice((choice+KeyLayout.COUNT/2)%KeyLayout.COUNT);
                return;
            }
            if(page==Page.COURSES) {selectCampaign(floorMod(mode+horizontal,Catalog.MODES));return;}
            if(page==Page.HELP) {mode=floorMod(mode+horizontal,Catalog.MODES);return;}
            move+=horizontal;
        }
        if(move!=0){ hover=-1;focusChoice(floorMod(choice+move,count())); }
        if(click && hover>=0) {
            if(page==Page.SETTINGS&&hover<SETTINGS_COUNT) {
                if(hover<5&&mx>=787&&mx<=1324) {
                    if(downMouse())draggedSlider=hover;
                    setSlider(hover,(mx-795)/520f);
                }
                else adjust(hover,mx<815?-1:1);
            } else activate(hover);
        } else if(pressed(ENTER)||(!settling&&pressed(SPACE))||pressed(NUMPAD_ENTER))activate(choice);
    }

    private static boolean downMouse(){return Gdx.input.isButtonPressed(Input.Buttons.LEFT);}

    private void activate(int id){
        if(id==Menu.ONLINE_RACE && canOpenRace()){openRace();return;}
        sound.ui("confirm");
        if(id==BACK) {back();return;}
        if(id==TO_TITLE){titleScreen();return;}
        if(id==PREV_ROUTE || id==NEXT_ROUTE){
            if(page==Page.COURSES && WellRoute.available(mode,level))
                wellRoute=wellRoute.next(id==PREV_ROUTE?-1:1);
            return;
        }
        if(id>=REPLAY_HIT && id<REPLAY_HIT+replayHits()){
            watch(lastTape,false,false,game.bell.chainMoves.recent(id-REPLAY_HIT).tick());
            return;
        }
        if(id==WATCH || id==DEMO) {replay(id==DEMO);return;}
        if(id==TRAIN_LEG){practiceSuggestion();return;}
        if(id==MARATHON){if(Catalog.COUNTS[mode]>1)screen(Page.CIRCUIT,0);return;}
        if(id==LANGUAGE) {language();return;}
        if(id==LEAVE) {screen(Page.QUIT,0);return;}
        if(id==OPTIONS) {showChild(Page.SETTINGS);return;}
        if(id==MANUAL) {showChild(Page.HELP);return;}
        if(id==PREVIOUS||id==NEXT) {
            int m=floorMod(mode+(id==PREVIOUS?-1:1),Catalog.MODES);
            if(page==Page.HELP)mode=m; else selectCampaign(m);
            return;
        }
        switch(page) {
            case TITLE_SCREEN -> {
                if(id==0)start(Session.DEPTHS,nextFloor(),false);
                else if(id==1)selectCampaign(Session.DEPTHS);
                else{
                    mode=options.lastMode==Session.DEPTHS?Session.BELL:options.lastMode;
                    screen(Page.HOME,mode);
                }
            }
            case HOME -> selectCampaign(id);
            case COURSES -> start(mode,id,false);
            case CIRCUIT -> {
                boolean done=circuit!=null && circuit.complete();
                if(id==(done?1:0)) startCircuit();
                else courses(level);
            }
            case HELP -> back();
            case PAUSE -> {
                if(id==0) resumeGame();
                else if(id==1) retry();
                else if(id==2) showChild(Page.HELP);
                else if(id==3) showChild(Page.SETTINGS);
                else leaveCourse();
            }
            case RESULTS -> {
                if(game.state()==Run.State.LOST) { if(id==0)retry();else leaveCourse(); }
                else if(id==0) {
                    if(circuit!=null)circuit.finishLeg(game);
                    if(level+1<Catalog.COUNTS[mode]) start(mode,level+1,false,benchmark!=null&&!racingRival());
                    else campaignBack();
                } else if(id==1) retry();
                else leaveCourse();
            }
            case END_CIRCUIT -> { if(id==1) courses(level); else back(); }
            case SETTINGS -> { if(id==KEYBOARD)showKeys();else adjust(id,1); }
            case KEYS -> {
                noticeTime=0;
                if(id==KeyLayout.COUNT){
                    if(confirmDefaults){
                        options.keys.reset();
                        changed();
                        confirmDefaults=false;
                        notify(t("Default keys restored","已恢复默认键位"));
                    } else confirmDefaults=true;
                } else listening=true;
            }
            case QUIT -> { if(id==1) Gdx.app.exit(); else back(); }
            default -> { }
        }
    }

    private void setSlider(int index,float ratio) {
        float f=min(1,max(0,ratio));
        switch(index){
            case 0 -> options.setSensitivityPosition(f);
            case 1 -> options.fov=55+round(40*f);
            case 2 -> options.motion=round(100*f);
            case 3 -> options.music=round(100*f);
            case 4 -> options.effects=round(100*f);
        }
        changed();
    }

    private void adjust(int id,int d) {
        sound.ui("ui");
        if(id>=5 && id<=11) {
            switch(id) {
                case 5 -> options.quality=floorMod(options.quality+d,3);
                case 6 -> fullscreen();
                case 7 -> {options.vsync=!options.vsync;Gdx.graphics.setVSync(options.vsync);}
                case 8 -> options.guide=!options.guide;
                case 9 -> options.ghost=!options.ghost;
                case 10 -> options.invert=!options.invert;
                case 11 -> options.showFps=!options.showFps;
            }
        } else {
            switch(id) {
                case 0 -> options.adjustSensitivity(d);
                case 1 -> options.fov=max(55,min(95,options.fov+d));
                case 2 -> options.motion=max(0,min(100,options.motion+5*d));
                case 3 -> options.music=max(0,min(100,options.music+5*d));
                case 4 -> options.effects=max(0,min(100,options.effects+5*d));
                case 12 -> language();
            }
        }
        changed();
    }

    private void language(){options.zh=!options.zh;changed();}
    private void fullscreen(){
        Graphics.DisplayMode display=Gdx.graphics.getDisplayMode();
        int w=Launcher.windowWidth(display);
        if(Gdx.graphics.isFullscreen())Gdx.graphics.setWindowedMode(w,w*9/16);
        else Gdx.graphics.setFullscreenMode(display);
        options.fullscreen=Gdx.graphics.isFullscreen();
        changed();
    }
    private void changed(){dirty=true;saveAfter=.44f;}
    private void save(){
        dirty=false;
        settingsSaved=options.save(home);
        if(settingsSaved)options.newProfile=false;
        else notify(t("Settings could not be saved","设置未能写入磁盘"));
    }
    public void notify(String message){notice=message;noticeTime=2.3f;}

    @Override public void dispose(){
        if(online!=null)online.close();
        if(dirty)save();
        if(sound!=null)sound.dispose();
        if(renderer!=null)renderer.dispose();
        if(canvas!=null)canvas.dispose();
    }
}
