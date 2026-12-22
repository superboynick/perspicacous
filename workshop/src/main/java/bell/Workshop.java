package bell;

import bell.render.SceneRenderer;
import bell.workshop.Challenges;
import bell.workshop.Draft;
import bell.workshop.DraftStore;
import bell.workshop.MapReplay;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.function.BooleanSupplier;

import static bell.Controls.pressed;
import static bell.WorkshopRace.Mode.*;
import static com.badlogic.gdx.Input.Keys.*;
import static com.badlogic.gdx.graphics.GL20.*;

/** A separate, optional editor. The campaign never sees user-created maps or their scores. */
public class Workshop extends Cutline {
    static final int SLOT=10, TILE=20, UNDO=40, REDO=41, RANDOM=42, ORIGINAL=43,
            RESTORE=44, WALK=45, OPEN=46, EXPORT=47, FOLDER=48, TEST=49,
            GUIDE=50, CHALLENGE=51, INFO=52, LANG=53, EXIT=54, BACK=55,
            YES=56, AGAIN=57, GO=58, EDIT=59, CAMERA=60, SILENCE=61,
            GALLERY=62, INSPECT=63, EXPORT_RUN=64, TAKE_OVER=65, TOGGLE=66, BEFORE=67, AFTER=68,
            RATE=69, SOURCE=70, SCRUB=74, LAST_SEAL=75, NEXT_SEAL=76;

    final WorkshopMaps maps;
    final WorkshopRace race;
    final boolean hidden;
    WorkshopUi ui;
    MapBoard board;
    ChallengeMenu gallery;
    WorkshopReview review;
    WorkshopMaps.Slot slot;
    int brush, routeMode=1, direction;
    float mx,my;
    boolean dragging, muted, rebuilding;
    private int sx,sz,dragButton;
    private char dragTile;
    private boolean line;
    private float countdown;
    private String stageSource;
    private int stageIndex=-1;
    private long last;
    private int previousFps, volumeMusic, volumeFx;
    private boolean skip=true;
    private Page from;
    private String pending;
    private Future<MapReplay> loading;
    MapReplay incoming;
    private boolean scrubbing, following;
    private boolean challenge;
    private String[] dropped;
    private final Options previewOptions=new Options();
    private FrameBuffer preview;
    private SpriteBatch picture;
    private final Matrix4 projection=new Matrix4();
    private boolean hasPicture;
    private boolean exiting, discardEdges, refocusing;
    private int warned;

    public static void main(String[] args) throws IOException {
        var list=Arrays.asList(args);
        if(list.contains("--check")){
            WorkshopSmoke.verify();
            return;
        }
        Path profile=Path.of(System.getProperty("user.home"),".cutline");
        Options settings=new Options();
        settings.load(profile);
        if(list.contains("--zh"))settings.zh=true;
        if(list.contains("--en"))settings.zh=false;
        if(list.contains("--windowed"))settings.fullscreen=false;
        Workshop app=new Workshop(profile.resolve("workshop"),settings,list.contains("--mute"),false);
        String[] files=list.stream().filter(s->!s.startsWith("--")).toArray(String[]::new);
        if(files.length>0)app.filesDropped(files);
        var config=Launcher.configuration(app,false,app.silent);
        config.setTitle("CUTLINE  /  Maze Workshop");
        config.setWindowListener(new Lwjgl3WindowAdapter(){
            @Override public void focusLost(){app.focus(false);}
            @Override public void focusGained(){app.focus(true);}
            @Override public void filesDropped(String[] paths){app.filesDropped(paths);}
            @Override public boolean closeRequested(){return app.closeWindow();}
        });
        new Lwjgl3Application(app,config);
    }

    Workshop(Path root,Options settings,boolean silent,boolean hidden){
        super(root,settings,silent);
        this.hidden=hidden;
        muted=silent;
        volumeMusic=settings.music;
        volumeFx=settings.effects;
        previewOptions.quality=0;
        previewOptions.motion=0;
        previewOptions.fov=settings.fov;
        race=new WorkshopRace(settings);
        maps=new WorkshopMaps(root);
        slot=maps.slot();
        mode=Session.BELL;
        level=0;
    }

    @Override public void create(){
        super.create();
        board=new MapBoard(canvas);
        ui=new WorkshopUi(this,canvas,board);
        gallery=new ChallengeMenu(this,canvas);
        preview=new FrameBuffer(Pixmap.Format.RGBA8888,768,432,false);
        picture=new SpriteBatch();
        picture.disableBlending();
        select(0);
    }

    @Override public void resize(int width,int height){
        if(canvas==null || width<=0 || height<=0)return;
        canvas.resize();
        if(!hidden && page==Page.PLAY)race.keys.resetPointer();
        if(page!=Page.PLAY)skip=true;
    }

    @Override public void focus(boolean on){
        focused=on;
        skip=true;
        if(!on && ui!=null){
            discardEdges=true;
            refocusing=true;
            releaseBrush();
            scrubbing=following=false;
            if(review!=null)review.playing=false;
            if(page==Page.PLAY)pauseRace();
            race.keys.lostFocus();
            race.continueFire=false;
            sound.stopEffects();
        }
    }

    @Override protected void captureMouse(boolean capture){
        if(!hidden)race.keys.capture(capture);
    }

    @Override public boolean waitingForPractice(){
        return page==Page.PLAY && race.mode==DRILL && race.waiting;
    }

    @Override void filesDropped(String[] files){
        if(files!=null && page==Page.HOME && loading==null && dropped==null)dropped=files.clone();
    }

    // Windows can request a close mid-stroke or after another window replaced a slot.
    boolean closeWindow(){
        if(ui==null || exiting)return true;
        releaseBrush();
        maps.verifyCopies();
        if(maps.risk()<0)return true;
        if(page!=Page.QUIT)askExit();
        return false;
    }

    private void askExit(){
        cancelImport();
        if(page!=Page.HOME)edit();
        int risk=maps.risk();
        warned=maps.riskMask();
        if(risk>=0 && slot.index!=risk)select(risk);
        switchPage(Page.QUIT);
    }

    boolean sameLayout(){
        return pending!=null && pending.equals(incoming==null?slot.source():maps.peek(incoming.slot()).source());
    }

    private void receive(){
        String[] files=dropped;
        dropped=null;
        if(page!=Page.HOME || files.length!=1){
            message("Drop one map in the editor","请在编辑器里拖入一张地图");return;
        }
        releaseBrush();
        try{
            Path path=Path.of(files[0]);
            if(files[0].toLowerCase(Locale.ROOT).endsWith(".mazerun")){
                loading=race.read(path);
                message("Checking the run...  Esc  Cancel","正在复核路线，按 Esc 取消");
                return;
            }
            String source=DraftStore.read(path);
            if(source.equals(slot.source())){
                message("This map is already open","当前就是这张地图");return;
            }
            pending=source;
            switchPage(Page.COURSES);
        }catch(IOException | IllegalArgumentException | SecurityException error){
            message("Invalid map. Press F1 for file rules","无法载入地图。按 F1 查看文本规则");
        }
    }

    private void cancelImport(){
        if(loading!=null)loading.cancel(true);
        loading=null;
        pending=null;
        incoming=null;
        challenge=false;
        dropped=null;
    }

    private void checkImport(){
        if(pressed(ESCAPE)){cancelImport();noticeTime=0;return;}
        if(!loading.isDone())return;
        try{incoming=loading.get();}
        catch(InterruptedException e){Thread.currentThread().interrupt();}
        catch(ExecutionException invalid){incoming=null;}
        loading=null;
        if(incoming==null)message("The run could not be verified","无法复核这条路线");
        else{
            pending=incoming.source();
            switchPage(Page.COURSES);
        }
    }

    private void confirmImport(){
        if(incoming!=null && incoming.slot()!=level)select(incoming.slot());
        switchPage(Page.HOME);
        if(!sameLayout()){
            if(!replaceLayout(()->slot.draft.replace(pending))){cancelImport();return;}
        }else if(challenge && !race.choose(WorkshopRace.Source.EXPERT))race.request(slot,true);
        if(incoming!=null){
            race.attach(slot,incoming);
            if(!slot.atRisk())message("Rival loaded. I to review, G to race","已载入对手，按 I 复盘，G 竞速");
        }
        cancelImport();
    }

    // Replacing an entire layout also replaces what X will export. If the
    // previous draft only exists in this window, preserve it before editing.
    private boolean replaceLayout(BooleanSupplier action){
        slot.verifyCopy();
        boolean backup=slot.atRisk();
        if(backup){
            try{slot.copy(true);}
            catch(IOException | SecurityException failed){
                message("Kept the old map. Check the export folder before replacing it.",
                        "无法备份原稿，保留原图。请检查导出目录后再替换。");
                return false;
            }
        }
        if(action.getAsBoolean())commit();
        if(backup)message("Previous map exported. O to find it. X to save a copy of this map.",
                "原稿已自动备份，按 O 查看。按 X 导出当前地图。");
        return true;
    }

    private void switchPage(Page next){
        page=next;
        age=0;
        tab=false;
        skip=true;
        noticeTime=0;
        if(ui!=null)ui.clear();
    }

    private void select(int index){
        releaseBrush();
        slot=maps.select(index);
        level=index;
        direction=0;
        edited(true);
    }

    private void edited(boolean immediate){
        race.request(slot,challenge);
        rebuilding=true;
        countdown=immediate?0:.15f;
    }

    private void commit(){
        slot.draft.finish();
        if(slot.refresh())edited(false);
        else slot.plan();
        slot.save();
        if(slot.atRisk())message("Kept in memory. X exports a copy","仅在内存中保留，按 X 导出副本");
    }

    private void releaseBrush(){
        if(!dragging)return;
        dragging=false;
        commit();
    }

    private void rejected(){
        switch(slot.draft.issue()){
            case MARKER -> message("Move the start or bell with its own tool","用起点或钟门工具移动这个标记");
            case LAST_SEAL -> message("Keep one seal on the board","地图至少需要一枚封印");
            case BOUNDARY -> message("Outer walls stay in place","外圈高墙需要保留");
            case SEAL_LIMIT -> message("Eight seals per map","最多可放八枚封印");
            case ENEMY_LIMIT -> message("Sixteen enemies per map","最多可放十六名敌人");
            case OBJECT_LIMIT -> message("Limit reached for this tile","这类物件已达到数量上限");
            case UNKNOWN_TILE -> message("Unknown tile","未知地块");
            default -> {}
        }
    }

    private void paint(boolean start,int button){
        Draft d=slot.draft;
        if(start){
            dragButton=button;
            dragTile=button==Input.Buttons.LEFT?MapBoard.TOOLS.charAt(brush):'.';
            d.begin();
            dragging=true;
            line=false;
        }
        if(!board.inside){line=false;return;}
        int x=board.col,z=board.row;
        if(line && x==sx && z==sz)return;
        int prior=d.revision();
        if(line)MapBoard.stroke(d,sx,sz,x,z,dragTile);
        else d.paint(x,z,dragTile);
        sx=x;sz=z;
        line=true;
        if(d.revision()!=prior)slot.plan();
        rejected();
    }

    private void brushKeys(){
        Input in=Gdx.input;
        if(dragging){
            if(!in.isButtonPressed(dragButton))releaseBrush();
            else paint(false,dragButton);
            return;
        }
        int left=Input.Buttons.LEFT;
        if(board.inside){
            if(in.isButtonJustPressed(left))paint(true,left);
            else if(in.isButtonJustPressed(Input.Buttons.RIGHT))paint(true,Input.Buttons.RIGHT);
            else if(in.isButtonJustPressed(Input.Buttons.MIDDLE))
                brush=MapBoard.TOOLS.indexOf(slot.draft.at(board.col,board.row));
        }else if(in.isButtonJustPressed(left))command(ui.at(mx,my));
    }

    private int editorShortcut(){
        boolean ctrl=Gdx.input.isKeyPressed(CONTROL_LEFT)||Gdx.input.isKeyPressed(CONTROL_RIGHT);
        if(pressed(Z))return ctrl && (Gdx.input.isKeyPressed(SHIFT_LEFT)||
                Gdx.input.isKeyPressed(SHIFT_RIGHT))?REDO:UNDO;
        if(pressed(Y))return REDO;
        if(pressed(ENTER)||pressed(NUMPAD_ENTER))return TEST;
        if(pressed(ESCAPE))return EXIT;
        for(int i=0;i<6;i++)if(pressed(NUM_1+i))return SLOT+i;
        if(pressed(N))return RANDOM;
        if(pressed(J))return GALLERY;
        if(pressed(I))return INSPECT;
        if(pressed(HOME))return RESTORE;
        if(pressed(B))return ORIGINAL;
        if(pressed(X))return EXPORT;
        if(pressed(O))return FOLDER;
        if(pressed(TAB)){routeMode=(routeMode+1)%3;return -1;}
        if(pressed(V))return GUIDE;
        if(pressed(G))return CHALLENGE;
        if(pressed(T))return CAMERA;
        if(pressed(M))return SILENCE;
        if(pressed(LEFT_BRACKET))return TILE+Math.floorMod(brush-1,MapBoard.TOOLS.length());
        if(pressed(RIGHT_BRACKET))return TILE+(brush+1)%MapBoard.TOOLS.length();
        return -1;
    }

    private void export(MapReplay run){
        try{
            var source=page==Page.RESULTS?WorkshopRace.Source.LATEST:race.source;
            Path path=run==null?slot.export():run.export(maps.store.folder().resolve("exports"),switch(source){
                case AUTO -> "Guide";
                case EXPERT -> "Expert";
                case GUEST -> "Rival";
                case LATEST -> "Local";
            });
            String file=path.getFileName().toString();
            String label=run==null?"":ui.tag(source)+"  ";
            notify(t("Exported  ","已导出  ")+label+file+t("    O  Folder","    O 目录"));
        }catch(IOException | SecurityException failed){
            message("Could not export. Check folder access","导出失败，请检查文件夹写入权限");
        }
    }

    private void folder(){
        if(hidden)return;
        try{
            Path path=maps.store.folder().resolve("exports");
            Files.createDirectories(path);
            openRaceFolder(path);
        }catch(IOException | RuntimeException error){
            message("Open .cutline/workshop/exports in your home folder",
                    "请在用户目录打开 .cutline/workshop/exports");
        }
    }

    private void message(String en,String zh){notify(t(en,zh));}

    void command(int id){
        if(id<0)return;
        releaseBrush();
        if(id>=SLOT && id<SLOT+6){if(id-SLOT!=slot.index)select(id-SLOT);return;}
        if(id>=TILE && id<TILE+MapBoard.TOOLS.length()){
            brush=id-TILE;
            return;
        }
        Draft d=slot.draft;
        switch(id){
            case UNDO -> {if(d.undo())commit();}
            case REDO -> {if(d.redo())commit();}
            case RANDOM -> replaceLayout(slot::generate);
            case ORIGINAL -> replaceLayout(slot::useCampaign);
            case RESTORE -> {if(!slot.starter())replaceLayout(()->d.replace(slot.starter));}
            case WALK -> routeMode=routeMode==1?0:1;
            case OPEN -> routeMode=routeMode==2?0:2;
            case EXPORT -> export(null);
            case EXPORT_RUN -> {
                MapReplay tape=page==Page.RESULTS?race.completed:race.route;
                if(tape!=null)export(tape);
            }
            case GALLERY -> {maps.goals.refresh();switchPage(Page.DUEL);}
            case INSPECT -> inspect();
            case TAKE_OVER -> {
                race.drillStart=review.target==review.length()?Math.max(0,review.length()-360):review.target;
                review.playing=false;
                start(DRILL);
            }
            case TOGGLE -> review.toggle();
            case RATE -> review.speed=(review.speed+1)%WorkshopReview.SPEEDS.length;
            case BEFORE,AFTER -> review.jump(false,id==AFTER);
            case LAST_SEAL,NEXT_SEAL -> review.jump(true,id==NEXT_SEAL);
            case SOURCE,SOURCE+1,SOURCE+2,SOURCE+3 -> {
                if(race.choose(WorkshopRace.Source.values()[id-SOURCE]))
                    review=new WorkshopReview(race.route,0);
            }
            case FOLDER -> folder();
            case CAMERA -> {direction=(direction+1)%4;rebuilding=true;countdown=0;}
            case TEST -> start(SOLO);
            case GUIDE,CHALLENGE -> {
                if(race.route!=null)start(id==GUIDE?WorkshopRace.Mode.DEMO:CHASE);
                else message("No guide yet. Enter to try the map yourself","暂时没有示范，仍可按回车试跑");
            }
            case INFO -> {
                if(page==Page.HELP){command(BACK);return;}
                if(page==Page.PLAY)pauseRace();
                from=page;
                switchPage(Page.HELP);
            }
            case LANG -> options.zh=!options.zh;
            case SILENCE -> {
                if(silent){message("Audio disabled on launch","启动时已禁用声音");return;}
                muted=!muted;
                options.music=muted?0:volumeMusic;
                options.effects=muted?0:volumeFx;
                if(muted)sound.stopEffects();
            }
            case EXIT -> {maps.verifyCopies();askExit();}
            case GO -> resumeRace();
            case AGAIN -> start(race.mode);
            case EDIT -> leaveRace();
            case BACK -> {
                if(page==Page.HELP)switchPage(from);
                else if(page==Page.PAUSE || page==Page.RESULTS)leaveRace();
                else if(page==Page.REPLAY)edit();
                else {
                    boolean gallery=challenge;
                    cancelImport();
                    switchPage(gallery?Page.DUEL:Page.HOME);
                }
            }
            case YES -> {
                if(page==Page.QUIT){
                    maps.verifyCopies();
                    if((maps.riskMask()&~warned)!=0){askExit();return;}
                    exiting=true;
                    Gdx.app.exit();
                    return;
                }
                if(page==Page.COURSES)confirmImport();
            }
            default -> {}
        }
    }

    private void leaveRace(){
        if(race.mode==DRILL && review!=null){
            captureMouse(false);
            previous=null;
            sound.stopEffects();
            sound.browse(0);
            switchPage(Page.REPLAY);
            review.changed=true;
            return;
        }
        edit();
    }

    private void inspect(){
        if(page==Page.RESULTS && race.completed!=null)race.choose(WorkshopRace.Source.LATEST);
        if(race.route==null){
            message("No recording yet. Try a run with Enter","还没有录像，可按回车试跑");return;
        }
        boolean demo=page==Page.PLAY && race.mode==WorkshopRace.Mode.DEMO;
        captureMouse(false);
        previous=null;
        sound.stopEffects();
        sound.browse(0);
        switchPage(Page.REPLAY);
        review=new WorkshopReview(race.route,demo?game.bell.ticks:0);
        scrubbing=following=false;
        rebuilding=false;
    }

    void start(WorkshopRace.Mode kind){
        releaseBrush();
        boolean retry=kind==race.mode && (page==Page.PLAY ||
                (page==Page.RESULTS || page==Page.PAUSE) && pressed(menuRetry()));
        game=race.start(slot,kind,retry);
        ensureLayout();
        previous=race.opponent;
        benchmark=null;
        hud.reset();
        renderer.seek(game,options);
        captureMouse(kind!=WorkshopRace.Mode.DEMO);
        sound.stage(mode,level);
        sound.ui("ready");
        switchPage(Page.PLAY);
    }

    private void pauseRace(){
        captureMouse(false);
        sound.stopEffects();
        switchPage(Page.PAUSE);
    }

    private void resumeRace(){
        race.reset(false);
        captureMouse(race.mode!=WorkshopRace.Mode.DEMO);
        switchPage(Page.PLAY);
    }

    private void edit(){
        review=null;
        scrubbing=following=false;
        captureMouse(false);
        switchPage(Page.HOME);
        sound.stopEffects();
        sound.browse(0);
        previous=null;
        rebuilding=true;
        countdown=0;
    }

    private void play(double seconds){
        if(pressed(ESCAPE)||pressed(P)||race.mode==WorkshopRace.Mode.DEMO && pressed(SPACE)){pauseRace();return;}
        if(race.mode==WorkshopRace.Mode.DEMO&&pressed(G)){start(CHASE);return;}
        if(race.mode==WorkshopRace.Mode.DEMO&&pressed(I)){inspect();return;}
        if(race.mode==WorkshopRace.Mode.DEMO?pressed(menuRetry()):race.keys.tapped(KeyLayout.Action.RETRY)){
            start(race.mode);return;
        }
        if(pressed(BACKSPACE)){leaveRace();return;}
        tab=race.keys.down(KeyLayout.Action.MAP);
        race.drive(seconds,options);
        drainEvents();
        if(game.ended()){
            captureMouse(false);
            race.complete(slot);
            switchPage(Page.RESULTS);
        }
    }

    private void menuKeys(){
        if(pressed(ESCAPE)){command(BACK);return;}
        boolean enter=pressed(ENTER)||pressed(NUMPAD_ENTER);
        if(page==Page.HELP && (enter||pressed(F1))){command(BACK);return;}
        if(page==Page.RESULTS || page==Page.PAUSE){
            if(page==Page.RESULTS && race.completed!=null){
                if(pressed(X)){command(EXPORT_RUN);return;}
                if(pressed(I)){inspect();return;}
                if(pressed(O)){folder();return;}
            }
            if(pressed(BACKSPACE)){command(EDIT);return;}
            if(page==Page.PAUSE && (enter||pressed(P)||pressed(SPACE))){command(GO);return;}
            if(page==Page.RESULTS && enter){command(race.mode==WorkshopRace.Mode.DEMO?CHALLENGE:AGAIN);return;}
            if(pressed(menuRetry())){command(AGAIN);return;}
            if(pressed(G)&&race.route!=null){command(CHALLENGE);return;}
        }else if(enter){command(YES);return;}
        if(Gdx.input.isButtonJustPressed(Input.Buttons.LEFT))command(ui.at(mx,my));
    }

    private void galleryKeys(){
        int id=-1;
        if(pressed(ESCAPE)||pressed(J))id=3;
        else if(Gdx.input.isButtonJustPressed(Input.Buttons.LEFT))id=gallery.at(mx,my);
        else for(int i=0;i<3;i++)if(pressed(NUM_1+i))id=i;
        if(id==3)command(BACK);
        else if(id>=0){
            pending=Challenges.source(id);
            challenge=true;
            switchPage(Page.COURSES);
        }
    }

    private void reviewKeys(){
        if(pressed(ESCAPE)||pressed(I)||pressed(BACKSPACE)){command(BACK);return;}
        if(pressed(SPACE)){command(TOGGLE);return;}
        if(pressed(HOME)){review.seek(0);return;}
        if(pressed(END)){review.seek(review.length());return;}
        if(pressed(COMMA)||pressed(PERIOD)){review.seek(review.target+(pressed(COMMA)?-1:1));return;}
        if(pressed(LEFT)||pressed(RIGHT)){review.seek(review.target+(pressed(LEFT)?-120:120));return;}
        if(pressed(UP)||pressed(DOWN)){review.changeRate(pressed(UP)?1:-1);return;}
        if(pressed(LEFT_BRACKET)||pressed(RIGHT_BRACKET)){command(pressed(LEFT_BRACKET)?BEFORE:AFTER);return;}
        if(pressed(A)||pressed(D)){command(pressed(A)?LAST_SEAL:NEXT_SEAL);return;}
        if(pressed(B)){command(TAKE_OVER);return;}
        if(pressed(G)){command(CHALLENGE);return;}
        if(pressed(X)){command(EXPORT_RUN);return;}
        if(pressed(O)){folder();return;}
        for(int i=0;i<4;i++)if(pressed(NUM_1+i)){command(SOURCE+i);return;}
        if(Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)){
            int id=ui.at(mx,my);
            scrubbing=id==SCRUB;
            following=board.inside;
            if(!scrubbing && !following){command(id);return;}
        }else if(!Gdx.input.isButtonPressed(Input.Buttons.LEFT)){scrubbing=following=false;}
        if(scrubbing)review.seek(ReviewPanel.tickAt(mx,review.length()));
        else if(following && board.inside){
            float x=(mx-board.x0)*bell.game.Maze.CELL/board.size;
            float z=(my-board.z0)*bell.game.Maze.CELL/board.size;
            review.seek(review.nearest(x,z));
        }
    }

    private void readInput(double seconds){
        if(loading!=null){checkImport();return;}
        if(dropped!=null && page==Page.HOME){receive();return;}
        dropped=null;
        if(pressed(F11)&&!hidden){
            var display=Gdx.graphics.getDisplayMode();
            int w=Launcher.windowWidth(display);
            if(Gdx.graphics.isFullscreen())Gdx.graphics.setWindowedMode(w,w*9/16);
            else Gdx.graphics.setFullscreenMode(display);
            if(page!=Page.PLAY){skip=true;return;}
        }
        if(pressed(L)){command(LANG);if(page!=Page.PLAY)return;}
        if(page==Page.DUEL){galleryKeys();return;}
        if(page==Page.REPLAY){reviewKeys();return;}
        if(pressed(F1) && page!=Page.QUIT && page!=Page.COURSES){command(INFO);return;}
        if(page==Page.PLAY)play(seconds);
        else if(page==Page.HOME){
            int action=editorShortcut();
            if(action>=0)command(action);
            else brushKeys();
        }else menuKeys();
    }

    int menuRetry(){
        int key=options.keys.menuRetry();
        return key==G || key==X || key==I || key==O?R:key;
    }

    private void ensureLayout(){
        if(stageIndex==slot.index && !slot.source().equals(stageSource)){
            // The campaign cache keys geometry by stage number. A new layout in the
            // same slot needs a new renderer, never another stage's cached mesh.
            renderer.dispose();
            renderer=new SceneRenderer();
        }
        stageIndex=slot.index;
        stageSource=slot.source();
    }

    private void renderPreview(){
        Session scene=slot.newRace();
        scene.player.look((float)(direction*Math.PI*.5),-.07f);
        ensureLayout();
        renderer.seek(scene,previewOptions);
        renderer.draw(scene,previewOptions,null,0,null,preview);
        rebuilding=false;
        hasPicture=true;
        skip=true;
    }

    private void drawEditor(float dt){
        boolean analysis=page==Page.REPLAY;
        if(analysis && review.changed){
            ensureLayout();
            renderer.seek(review.scene,previewOptions);
            renderer.draw(review.scene,previewOptions,null,0,null,preview);
            hasPicture=true;
            review.changed=false;
        }else if(!analysis && page!=Page.DUEL && rebuilding && !dragging && (countdown-=dt)<=0)renderPreview();
        int w=Gdx.graphics.getBackBufferWidth(),h=Gdx.graphics.getBackBufferHeight();
        Gdx.gl.glViewport(0,0,w,h);
        Gdx.gl.glClearColor(.055f,.055f,.09f,1);
        Gdx.gl.glClear(GL_COLOR_BUFFER_BIT);
        Gdx.gl.glDisable(GL_DEPTH_TEST);
        canvas.begin();
        if(page==Page.DUEL){
            gallery.draw();
            canvas.end();
            return;
        }
        if(analysis)ui.review.draw();
        else ui.board();
        canvas.end();
        if(hasPicture){
            projection.setToOrtho2D(canvas.left,canvas.top,canvas.span,canvas.height);
            picture.setProjectionMatrix(projection);
            picture.begin();
            picture.draw(preview.getColorBufferTexture(),WorkshopUi.VIEW_X,
                    900-WorkshopUi.VIEW_Y-WorkshopUi.VIEW_H,WorkshopUi.VIEW_W,WorkshopUi.VIEW_H,0,0,1,1);
            picture.end();
        }
        canvas.begin();
        if(analysis)ui.review.preview();
        else {ui.preview();ui.dialog();}
        canvas.end();
    }

    private void drawRace(float dt){
        float passed=page==Page.PLAY && !waitingForPractice()?dt:0;
        boolean initial=options.ghost;
        if(race.mode==CHASE || race.mode==DRILL)options.ghost=true;
        try{
            renderer.draw(game,options,race.ghost(),passed,race.camera);
            canvas.begin();
            if(page==Page.PLAY){
                hud.draw(this,renderer.camera,passed);
                ui.inRace();
            }
            ui.dialog();
            canvas.end();
        }finally{
            options.ghost=initial;
        }
    }

    @Override public void render(){
        long time=System.nanoTime();
        double seconds=skip?0:Math.max(0,(time-last)*1e-9);
        last=time;
        skip=false;
        frame(seconds);
    }

    void frame(double seconds){
        float dt=(float)Math.min(.06,seconds);
        age+=dt;
        clock+=dt;
        noticeTime=Math.max(0,noticeTime-dt);
        mx=canvas.mouseX(Gdx.input.getX());
        my=canvas.mouseY(Gdx.input.getY());
        board.layout(slot.draft,mx,my);
        race.poll();
        // A fresh click, even between two frames, ends the previous hold.
        if(!Gdx.input.isButtonPressed(Input.Buttons.LEFT) || Gdx.input.isButtonJustPressed(Input.Buttons.LEFT))
            race.continueFire=false;
        if(focused){
            // The OS may pass through the click used to bring this window back.
            boolean focusClick=refocusing && (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)
                    || Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)
                    || Gdx.input.isButtonJustPressed(Input.Buttons.MIDDLE));
            if(!discardEdges && !focusClick)readInput(seconds);
            refocusing=false;
        }
        discardEdges=false;
        if(page==Page.REPLAY)review.advance(focused?seconds:0);
        if(Gdx.graphics.getWidth()<1 || Gdx.graphics.getHeight()<1)return;
        if(!hidden){
            int limit=!focused?30:page==Page.PLAY?240:60;
            if(previousFps!=limit){Gdx.graphics.setForegroundFPS(limit);previousFps=limit;}
        }
        sound.volume(dt,page!=Page.PLAY,focused);
        board.layout(slot.draft,mx,my);
        ui.clear();
        if(page==Page.PLAY || page==Page.PAUSE || page==Page.RESULTS ||
                page==Page.HELP && (from==Page.PAUSE || from==Page.RESULTS))drawRace(dt);
        else drawEditor(dt);
    }

    @Override public void dispose(){
        if(ui!=null)releaseBrush();
        cancelImport();
        race.close();
        if(picture!=null)picture.dispose();
        if(preview!=null)preview.dispose();
        super.dispose();
    }
}
