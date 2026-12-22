package bell;

import bell.render.SceneRenderer;
import bell.workshop.Draft;
import bell.workshop.DraftStore;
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

import static bell.Controls.pressed;
import static bell.WorkshopRace.Mode.*;
import static com.badlogic.gdx.Input.Keys.*;
import static com.badlogic.gdx.graphics.GL20.*;

/** A separate, optional editor. The campaign never sees user-created maps or their scores. */
public class Workshop extends Cutline {
    static final int SLOT=10, TILE=20, UNDO=40, REDO=41, RANDOM=42, ORIGINAL=43,
            RESTORE=44, WALK=45, OPEN=46, EXPORT=47, FOLDER=48, TEST=49,
            GUIDE=50, CHALLENGE=51, INFO=52, LANG=53, EXIT=54, BACK=55,
            YES=56, AGAIN=57, GO=58, EDIT=59, CAMERA=60, SILENCE=61;

    final WorkshopMaps maps;
    final WorkshopRace race;
    final boolean hidden;
    WorkshopUi ui;
    MapBoard board;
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
    private String[] dropped;
    private final Options previewOptions=new Options();
    private FrameBuffer preview;
    private SpriteBatch picture;
    private final Matrix4 projection=new Matrix4();
    private boolean hasPicture;
    private boolean exiting;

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
            releaseBrush();
            if(page==Page.PLAY)pauseRace();
            race.keys.lostFocus();
            sound.stopEffects();
        }
    }

    @Override protected void captureMouse(boolean capture){
        if(!hidden)race.keys.capture(capture);
    }

    @Override void filesDropped(String[] files){
        if(files!=null)dropped=files.clone();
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
        pending=null;
        if(page!=Page.HOME)edit();
        int risk=maps.risk();
        if(risk>=0 && slot.index!=risk)select(risk);
        switchPage(Page.QUIT);
    }

    private void receive(){
        String[] files=dropped;
        dropped=null;
        if(page!=Page.HOME || files.length!=1){
            message("Drop one map in the editor","请在编辑器里拖入一张地图");return;
        }
        releaseBrush();
        try{
            String source=DraftStore.read(Path.of(files[0]));
            if(source.equals(slot.source())){
                message("This map is already open","当前就是这张地图");return;
            }
            pending=source;
            switchPage(Page.COURSES);
        }catch(IOException | IllegalArgumentException | SecurityException error){
            message("Invalid map. Press F1 for file rules","无法载入地图。按 F1 查看文本规则");
        }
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
        race.request(slot);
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

    private void export(){
        try{
            String file=slot.export().getFileName().toString();
            notify(t("Exported  ","已导出  ")+file+t("    O  Open folder","    O 打开目录"));
        }catch(IOException | SecurityException failed){
            message("Could not export. Check folder access","导出失败，请检查文件夹写入权限");
        }
    }

    private void folder(){
        if(hidden)return;
        try{
            Path path=maps.store.folder().resolve("exports");
            Files.createDirectories(path);
            if(!Gdx.net.openURI(path.toUri().toString()))throw new IOException();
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
            case RANDOM -> {if(slot.generate())commit();}
            case ORIGINAL -> {if(slot.useCampaign())commit();}
            case RESTORE -> {if(d.replace(slot.starter))commit();}
            case WALK -> routeMode=routeMode==1?0:1;
            case OPEN -> routeMode=routeMode==2?0:2;
            case EXPORT -> export();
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
            case EDIT -> edit();
            case BACK -> {
                if(page==Page.HELP)switchPage(from);
                else if(page==Page.PAUSE || page==Page.RESULTS)edit();
                else {pending=null;switchPage(Page.HOME);}
            }
            case YES -> {
                if(page==Page.QUIT){exiting=true;Gdx.app.exit();return;}
                if(page==Page.COURSES){
                    String source=pending;
                    pending=null;
                    switchPage(Page.HOME);
                    if(d.replace(source))commit();
                }
            }
            default -> {}
        }
    }

    void start(WorkshopRace.Mode kind){
        releaseBrush();
        boolean retry=page==Page.PLAY && kind==race.mode;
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
        if(race.keys.tapped(KeyLayout.Action.RETRY)){start(race.mode);return;}
        if(pressed(BACKSPACE)){edit();return;}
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
            if(pressed(BACKSPACE)){command(EDIT);return;}
            if(page==Page.PAUSE && (enter||pressed(P)||pressed(SPACE))){command(GO);return;}
            if(page==Page.RESULTS && enter){command(race.mode==WorkshopRace.Mode.DEMO?CHALLENGE:AGAIN);return;}
            if(pressed(menuRetry())){command(AGAIN);return;}
            if(pressed(G)&&race.route!=null){command(CHALLENGE);return;}
        }else if(enter){command(YES);return;}
        if(Gdx.input.isButtonJustPressed(Input.Buttons.LEFT))command(ui.at(mx,my));
    }

    private void readInput(double seconds){
        if(dropped!=null){
            if(page!=Page.PLAY){receive();return;}
            dropped=null;
        }
        if(pressed(F11)&&!hidden){
            var display=Gdx.graphics.getDisplayMode();
            int w=Launcher.windowWidth(display);
            if(Gdx.graphics.isFullscreen())Gdx.graphics.setWindowedMode(w,w*9/16);
            else Gdx.graphics.setFullscreenMode(display);
            if(page!=Page.PLAY){skip=true;return;}
        }
        if(pressed(L)){command(LANG);if(page!=Page.PLAY)return;}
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
        return key==G?R:key;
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
        if(rebuilding && !dragging && (countdown-=dt)<=0)renderPreview();
        int w=Gdx.graphics.getBackBufferWidth(),h=Gdx.graphics.getBackBufferHeight();
        Gdx.gl.glViewport(0,0,w,h);
        Gdx.gl.glClearColor(.055f,.055f,.09f,1);
        Gdx.gl.glClear(GL_COLOR_BUFFER_BIT);
        Gdx.gl.glDisable(GL_DEPTH_TEST);
        canvas.begin();
        ui.board();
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
        ui.preview();
        ui.dialog();
        canvas.end();
    }

    private void drawRace(float dt){
        float passed=page==Page.PLAY?dt:0;
        boolean initial=options.ghost;
        if(race.mode==CHASE)options.ghost=true;
        renderer.draw(game,options,race.ghost(),passed,race.camera);
        options.ghost=initial;
        canvas.begin();
        if(page==Page.PLAY){
            hud.draw(this,renderer.camera,passed);
            if(!tab)ui.inRace();
        }
        ui.dialog();
        canvas.end();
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
        if(focused)readInput(seconds);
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
        race.close();
        if(picture!=null)picture.dispose();
        if(preview!=null)preview.dispose();
        super.dispose();
    }
}
