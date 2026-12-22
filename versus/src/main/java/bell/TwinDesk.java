package bell;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.ui.Canvas;
import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static bell.TwinSet.Event.*;
import static com.badlogic.gdx.Input.Keys.*;
import static java.lang.Math.*;

/** Menu state and one shared accumulator. Both players use the very same
 * elapsed seconds, including slow frames, even at 240 Hz and above. */
class TwinDesk extends ApplicationAdapter {
    enum Page { ROOM, READY, RUN, REVIEW, BOARD, DRILL_END }
    enum Panel { NONE, HOLD, KEYS, OPTIONS, RETRY, QUIT }
    static final float BEAT=.68f;
    static final float[] SPEED={.25f,.5f,1f,1.5f,2f};

    final Options options;
    final TwinSet set=new TwinSet();
    final int[] wins=new int[2];
    final String[] tags={"P1","P2"};
    final TwinActions[] actions=new TwinActions[2];
    final Path home;
    private final boolean silent;
    private String[] incoming;
    private boolean dirty,focused=true;
    private int layout;
    private float noticeTime;
    String notice="";
    Page page=Page.ROOM;
    Panel panel=Panel.NONE;
    TwinRace race;
    TwinKeys keys;
    TwinLesson lesson;
    TwinDrill drill;
    private String[] reviewTags;
    private int reviewSpeed;
    private boolean reviewInputs,reviewLoop;
    boolean looping;
    TwinResult result;
    TwinSet.Event event=PAIR;
    TwinView view;
    TwinMenu menu;
    Canvas canvas;
    TwinAudio sound;
    double phase,countdown;
    boolean frozen,map,clean,inputs;
    int rate=2,leg=-1,option;
    private boolean dragging;

    TwinDesk(Path home,Options options,boolean silent){
        this.options=options;
        this.home=home;
        this.silent=silent;
        set.select(options.lastMode,options.lastCourse);
    }
    @Override public void create(){
        canvas=new Canvas();
        view=new TwinView(canvas);
        menu=new TwinMenu(canvas,this);
        sound=new TwinAudio(options,!silent);
        sound.menu();
        if(incoming!=null){
            String[] files=incoming;incoming=null;
            drop(files);
        }
    }

    String t(String en,String cn){return options.zh?cn:en;}
    String startHint(int side){
        if(drill!=null)return drill.target(options.zh);
        if(!race.live(side))return tags[side];
        if(set.mode()==Session.SNOW&&set.course()==3)return side==0?"W + C":"I + /";
        return switch(set.mode()){
            case Session.PORT -> side==0?t("W + SPACE","W + 空格"):t("I + COMMA","I + 逗号");
            case Session.SNOW -> side==0?"W + G":"I + ENTER";
            default -> side==0?"F + G":t("PERIOD + ENTER","句号 + 回车");
        };
    }
    boolean still(){return panel!=Panel.NONE || !focused || page==Page.DRILL_END || page==Page.REVIEW&&frozen;}
    boolean stack(){
        if(layout==0)return Gdx.graphics.getWidth()<1.5f*Gdx.graphics.getHeight();
        return layout==2;
    }
    boolean canFinish(){return page==Page.RUN&&(race.cleared(0)||race.cleared(1));}
    private boolean livePlay(){return page==Page.READY||page==Page.RUN;}
    private Session live(int i){return race.live(i)&&!race.stopped(i)?race.game(i):null;}
    private void say(String en,String cn){notice=t(en,cn);noticeTime=3;}
    void tick(){if(sound!=null)sound.ui("ui");}

    void drop(String[] files){
        if(menu==null){
            incoming=files.clone();
            return;
        }
        if(page!=Page.ROOM || panel!=Panel.NONE){
            say("Drop recordings on the selection screen","请在选关页拖入录像");
            return;
        }
        try{
            set.load(files);
            changedCourse();
            say(files.length==1?"Ready to race the imported run":"Ready to compare both runs",
                    files.length==1?"录像已就位，回车开始竞速":"两条录像已就位，回车同看");
            sound.ui("confirm");
        }catch(IOException|RuntimeException bad){
            say("Choose one or two valid .ctape files for the same course","请拖入同一关的一条或两条有效 .ctape 录像");
        }
    }

    void choose(int mode,int index){
        if(mode==set.mode()&&index==set.course())return;
        set.select(mode,index);
        changedCourse();tick();
    }
    private void changedCourse(){
        options.lastMode=set.mode();
        options.lastCourse=set.course();
        dirty=true;
        wins[0]=wins[1]=0;
    }
    void chooseEvent(TwinSet.Event e){
        if(set.event()!=e){
            set.choose(e);
            wins[0]=wins[1]=0;
            tick();
        }
    }
    void cycle(int d){set.cycle(d);wins[0]=wins[1]=0;tick();}
    void cycleLeft(int d){set.cycleLeft(d);wins[0]=wins[1]=0;tick();}
    void swap(){set.swap();wins[0]=wins[1]=0;tick();}
    void course(int d){choose(set.mode(),Math.floorMod(set.course()+d,Catalog.COUNTS[set.mode()]));}
    void rotate(int d){chooseEvent(TwinSet.Event.values()[Math.floorMod(set.event().ordinal()+d,3)]);}

    /** Hidden graphics probes override this and never touch the OS pointer. */
    protected void capture(boolean enable){
        if(keys!=null)keys.capture(enable);
    }
    void focus(boolean on){
        focused=on;
        if(on || sound==null)return;
        dragging=map=false;
        if(keys!=null)keys.lostFocus();
        if(livePlay()&&panel==Panel.NONE)show(Panel.HOLD);
        if(page==Page.REVIEW)frozen=true;
        capture(false);
        sound.stopEffects();
    }
    void show(Panel next){
        dragging=map=false;
        option=0;
        panel=next;
        if(keys!=null){
            capture(next==Panel.NONE&&livePlay());
            keys.reset();
        }
        sound.stopEffects();
        if(next!=Panel.NONE)tick();
    }

    void room(){
        capture(false);
        keys=null;
        race=null;
        actions[0]=actions[1]=null;
        result=null;
        lesson=null;
        drill=null;
        reviewTags=null;
        looping=false;
        page=Page.ROOM;
        panel=Panel.NONE;
        map=clean=dragging=inputs=false;
        noticeTime=0;
        sound.stopEffects();
        sound.menu();
        tick();
    }

    void start(TwinSet.Event kind){
        start(kind,set.heat(kind));
    }

    private void start(TwinSet.Event kind,TwinSet.Pair heat){
        capture(false);
        keys=null;
        event=kind;
        lesson=null;
        drill=null;
        reviewTags=null;
        looping=false;
        tags[0]=heat.a()==null?"P1":heat.a().tag();
        tags[1]=heat.b()==null?"P2":heat.b().tag();
        race=new TwinRace(set.mode(),set.course(),heat.a()==null?null:heat.a().tape(),
                heat.b()==null?null:heat.b().tape());
        result=null;
        leg=-1;
        sound.stage(set.mode(),set.course());
        resetRace();
        if(kind==WATCH){
            page=Page.REVIEW;
        }else{
            page=Page.READY;
            keys=new TwinKeys(options,kind==CHASE);
            capture(true);
            keys.reset();
            countdown=3*BEAT;
        }
    }

    /** Leave the two chosen recordings in the lobby untouched. The keyboard
     * lesson has a known pair of inputs and its own synchronized start. */
    void teach(){
        var roster=set.lines();
        start(WATCH,new TwinSet.Pair(roster.get(1),roster.get(0)));
        lesson=TwinLesson.of(set.mode(),set.course());
        cue();
    }
    void cue(){
        seek(lesson.at());
        rate=1;
        clean=map=false;
        inputs=looping=true;
    }

    void takeOver(int side){
        if(page!=Page.REVIEW||drill!=null)return;
        drill=new TwinDrill(race,side);
        reviewTags=tags.clone();
        reviewSpeed=rate;
        reviewLoop=looping;
        reviewInputs=inputs;
        replaySegment();
    }
    private void replaySegment(){
        looping=false;
        tags[0]="P1";
        tags[1]="P2";
        page=Page.READY;
        race=new TwinRace(drill.seed);
        resetRace();
        keys=new TwinKeys(options,false,drill.continuedJump(race.game(0)));
        keys.reset();
        countdown=3*BEAT;
    }
    void leaveSegment(){
        keys=null;
        race=drill.recording;
        drill=null;
        tags[0]=reviewTags[0];
        tags[1]=reviewTags[1];
        reviewTags=null;
        page=Page.REVIEW;
        resetRace();
        sound.stopEffects();
        frozen=true;
        inputs=reviewInputs;
        looping=reviewLoop;
        rate=reviewSpeed;
    }
    void restart(){
        if(drill!=null)replaySegment();
        else start(event);
    }
    void leaveRun(){
        if(drill!=null)leaveSegment();
        else room();
    }

    private void resetRace(){
        for(int i=0;i<2;i++)actions[i]=race.live(i)?null:new TwinActions(race.tape(i),tags[i],i);
        view.reset(race,options);
        noticeTime=0;
        phase=0;
        panel=Panel.NONE;
        rate=2;
        frozen=map=dragging=clean=inputs=false;
        if(!race.live(0)&&!race.live(1))inputs=actions[0].literal()||actions[1].literal();
        sound.ui("ready");
    }

    void resultReplay(boolean highlights){
        if(result==null||!result.replayable())return;
        race=result.replay();
        page=Page.REVIEW;
        resetRace();
        if(highlights && leg>=0){
            seek(result.splits.get(leg).start()-1.0);
            frozen=false;
            rate=1;
        }
    }

    void seek(double seconds){
        if(page!=Page.REVIEW)return;
        looping=false;
        frozen=true;
        phase=0;
        race.seek(seconds);
        sound.stopEffects();
        view.reset(race,options);
    }
    void play(){
        if(frozen&&looping&&abs(race.elapsed()-lesson.at())<1e-7){
            seek(lesson.in());
            looping=true;
        }
        if(race.done())seek(0);
        frozen=!frozen;
        if(frozen)sound.stopEffects();
    }
    void mark(int direction){
        double now=race.elapsed();
        double next=direction<0?0:race.duration();
        for(int i=0;i<2;i++){
            Tape tape=race.tape(i);
            for(var s:tape.splits()){
                double moment=race.reaction(i)+TwinDrill.actual(tape,s.time());
                if(direction<0 && moment<now-.000001)next=max(next,moment);
                if(direction>0 && moment>now+.000001)next=min(next,moment);
            }
        }
        seek(next);
    }
    void findAction(int direction){
        double next=direction<0?0:race.duration();
        for(int i=0;i<2;i++){
            double delay=race.reaction(i);
            double when=actions[i].nearest(race.elapsed()-delay,direction)+delay;
            next=direction<0?max(next,when):min(next,when);
        }
        inputs=true;
        clean=false;
        seek(next);
    }

    void finish(){
        boolean leftEarly=!race.done() || result!=null;
        capture(false);
        keys=null;
        map=dragging=false;
        panel=Panel.NONE;
        if(drill!=null){
            page=Page.DRILL_END;
            frozen=true;
            if(!race.done())sound.stopEffects();
            sound.ui("confirm");
            return;
        }
        if(result==null){
            result=new TwinResult(race,event,tags);
            if(event!=WATCH&&result.winner>=0)wins[result.winner]++;
            leg=result.biggestSwing;
        }
        race=result.race;
        page=Page.BOARD;
        clean=inputs=false;
        noticeTime=0;
        if(leftEarly){
            sound.stopEffects();
            sound.ui("confirm");
        }
    }

    void leaveReview(){
        if(result!=null)finish();
        else room();
    }

    void share(){
        if(result==null)return;
        try{
            Path folder=home.resolve("races");
            if(result.pending()){
                result.export(folder);
                say("Saved in .cutline/versus/races  [O] Open","已保存到 .cutline/versus/races  按 O 打开");
            }else if(result.saved())open(folder);
        }catch(IOException|RuntimeException error){
            say("Could not write or open the race folder","导出或打开录像文件夹失败");
        }
    }
    protected void open(Path path)throws IOException{
        if(!Files.isDirectory(path)||!Desktop.isDesktopSupported()||!Desktop.getDesktop().isSupported(Desktop.Action.OPEN))
            throw new IOException("No file browser");
        Desktop.getDesktop().open(path.toFile());
    }
    void moveLeg(int d){
        if(result==null||result.splits.isEmpty())return;
        leg=Math.floorMod(leg+d,result.splits.size());
        tick();
    }

    void language(){
        options.zh=!options.zh;
        dirty=true;tick();
    }
    void layout(){
        layout=stack()?1:2;
        if(page==Page.ROOM||page==Page.BOARD)tick();
        else {notice="";noticeTime=0;}
    }
    void fullscreen(){
        int width=max(800,Launcher.windowWidth(Gdx.graphics.getDisplayMode()));
        if(Gdx.graphics.isFullscreen())Gdx.graphics.setWindowedMode(width,width*9/16);
        else Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
        options.fullscreen=Gdx.graphics.isFullscreen();
        dirty=true;
    }
    void adjust(int at,int direction){
        option=at;
        switch(at){
            case 0 -> {layout();return;}
            case 1 -> options.quality=Math.floorMod(options.quality+direction,3);
            case 2 -> options.motion=max(0,min(100,options.motion+direction*5));
            case 3 -> options.fov=max(55,min(95,options.fov+direction*2));
            case 4 -> options.sensitivity=max(15,min(300,options.sensitivity+direction*5));
            case 5 -> options.music=max(0,min(100,options.music+direction*5));
            case 6 -> options.effects=max(0,min(100,options.effects+direction*5));
            case 7 -> options.ghost=!options.ghost;
            case 8 -> options.invert=!options.invert;
            case 9 -> {options.vsync=!options.vsync;Gdx.graphics.setVSync(options.vsync);}
        }
        dirty=true;tick();
    }
    static final int SETTINGS=10;
    void back(){
        if(panel==Panel.NONE){
            switch(page){
                case ROOM -> show(Panel.QUIT);
                case READY, RUN -> show(Panel.HOLD);
                case REVIEW -> leaveReview();
                case DRILL_END -> leaveSegment();
                case BOARD -> room();
            }
        }else if(panel==Panel.KEYS||panel==Panel.OPTIONS){
            show(livePlay()?Panel.HOLD:Panel.NONE);
        }else show(Panel.NONE);
    }
    private boolean tap(int key){return Gdx.input.isKeyJustPressed(key);}
    private boolean click(){return Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);}
    private boolean ok(){return tap(ENTER)||tap(NUMPAD_ENTER);}

    private boolean navigate(){
        if(tap(ESCAPE)){back();return true;}
        if(tap(F11)){fullscreen();return true;}
        if(tap(F1)){if(panel==Panel.KEYS)back();else show(Panel.KEYS);return true;}
        if(tap(F2))language();
        if(tap(F3)){options.showFps=!options.showFps;dirty=true;}
        if(tap(F4))layout();
        if(tap(F5)){if(panel==Panel.OPTIONS)back();else show(Panel.OPTIONS);return true;}
        if(click() && menu.click())return true;
        if(panel!=Panel.NONE){
            switch(panel){
                case HOLD -> {
                    if(ok())show(Panel.NONE);
                    else if(tap(R))restart();
                    else if(tap(END)&&canFinish())finish();
                    else if(tap(BACKSPACE))leaveRun();
                }
                case RETRY -> {
                    if(ok()||tap(R))restart();
                    else if(tap(BACKSPACE))leaveRun();
                }
                case QUIT -> {if(ok())Gdx.app.exit();}
                case KEYS -> {} // Enter is a testable P2 action on this page.
                case OPTIONS -> {
                    if(tap(UP)||tap(DOWN))option=Math.floorMod(option+(tap(UP)?-1:1),SETTINGS);
                    if(tap(LEFT)||tap(RIGHT))adjust(option,tap(LEFT)?-1:1);
                    if(ok())back();
                }
            }
            return true;
        }
        switch(page){
            case ROOM -> {
                if(tap(F6)){teach();return true;}
                if(tap(NUM_1)||tap(NUM_2)||tap(NUM_3))choose(tap(NUM_1)?0:tap(NUM_2)?1:2,0);
                if(tap(LEFT)||tap(RIGHT))course(tap(LEFT)?-1:1);
                if(tap(UP)||tap(DOWN)||tap(TAB))rotate(tap(UP)?-1:1);
                if(set.event()!=PAIR && (tap(G)||tap(B)))cycle(tap(G)?1:-1);
                if(set.event()==WATCH){
                    if(tap(Q)||tap(Input.Keys.E))cycleLeft(tap(Q)?-1:1);
                    if(tap(S))swap();
                }
                if(tap(V))start(WATCH);
                else if(ok())start(set.event());
                return true;
            }
            case BOARD -> {
                if(tap(BACKSPACE)){room();return true;}
                if(tap(LEFT)||tap(RIGHT))moveLeg(tap(LEFT)?-1:1);
                if(tap(X)||tap(O)&&result.saved())share();
                if(tap(V))resultReplay(false);
                else if(tap(SPACE))resultReplay(true);
                else if(ok()||tap(R))start(event);
                else if(tap(N)){
                    course(1);
                    start(event);
                }
                return true;
            }
            case REVIEW -> {
                if(tap(B)||tap(N)){takeOver(tap(B)?0:1);return true;}
                if(lesson!=null&&tap(F6)){cue();return true;}
                if(tap(BACKSPACE)){leaveReview();return true;}
                if(tap(SPACE)||ok()){play();return true;}
                if(tap(END)){seek(race.duration());return true;}
                if(tap(HOME)||tap(R)){seek(0);return true;}
                if(tap(LEFT)||tap(RIGHT)){seek(race.elapsed()+(tap(LEFT)?-1:1));return true;}
                if(tap(COMMA)||tap(PERIOD)){
                    seek(race.elapsed()+(tap(COMMA)?-1:1)/(double)Run.HZ);
                    return true;
                }
                if(tap(A)||tap(D)){mark(tap(A)?-1:1);return true;}
                if(tap(LEFT_BRACKET)||tap(RIGHT_BRACKET)){findAction(tap(LEFT_BRACKET)?-1:1);return true;}
                if(tap(UP)||tap(DOWN))rate=max(0,min(SPEED.length-1,rate+(tap(UP)?1:-1)));
                if(tap(H))clean=!clean;
                if(tap(I))inputs=!inputs;
                if(!clean && click() && menu.inTimeline())dragging=true;
                if(!Gdx.input.isButtonPressed(Input.Buttons.LEFT))dragging=false;
                if(dragging){seek(menu.fraction()*race.duration());return true;}
            }
            case RUN,READY -> {
                if(drill!=null&&tap(BACKSPACE)){leaveSegment();return true;}
                if(tap(R)){
                    if(drill!=null||event==PAIR)show(Panel.RETRY);
                    else restart();
                    return true;
                }
            }
            case DRILL_END -> {
                if(tap(BACKSPACE))leaveSegment();
                else if(ok()||tap(R))restart();
                return true;
            }
        }
        map=Gdx.input.isKeyPressed(TAB);
        return false;
    }

    @Override public void render(){frame(Gdx.graphics.getDeltaTime());}
    void frame(double seconds){
        double raw=Double.isFinite(seconds)?max(0,seconds):0;
        float dt=(float)min(raw,.1);
        noticeTime=max(0,noticeTime-dt);
        if(noticeTime==0)notice="";
        boolean handled=focused&&navigate();
        double active=0;
        if(!handled&&!still()){
            if(page==Page.READY){
                int count=(int)ceil(countdown/BEAT);
                float ready=(float)min(dt,countdown);
                countdown-=min(raw,.25);
                keys.prepare(live(0),live(1),ready);
                if(countdown<=0){
                    page=Page.RUN;
                    sound.ui("bell");
                    active=-countdown;
                }else if(count!=ceil(countdown/BEAT))sound.ui("ui");
            }else if(page==Page.RUN)active=raw;
            else if(page==Page.REVIEW)active=raw*SPEED[rate];
            if(page==Page.RUN||page==Page.REVIEW){
                if(keys!=null)keys.poll(live(0),live(1),(float)min(dt,active));
                advance(active);
            }
        }
        sound.volume(dt,panel!=Panel.NONE||page==Page.BOARD||frozen,focused);
        paint(still()?0:page==Page.REVIEW?min(.10f,dt*SPEED[rate]):dt);
    }

    void advance(double amount){
        double used=min(.25,max(0,amount));
        if(amount>used)race.skip(amount-used);
        phase+=used*Run.HZ;
        while(phase+1e-10>=1&&!race.done()){
            Session a=live(0),b=live(1);
            Commands one=a==null?null:keys.before(0,a);
            Commands two=b==null?null:keys.before(1,b);
            view.before(race);
            race.step(one,two);
            if(a!=null)keys.after(0,a);
            if(b!=null)keys.after(1,b);
            phase=max(0,phase-1);
        }
        for(int i=0;i<2;i++){
            Session s=race.game(i);
            for(Cue e:s.events){
                if(event==CHASE && page==Page.RUN && drill==null){
                    if(i==0)sound.emit(e,s,-1);
                }else sound.emit(e,s,i);
                view.event(i,e,s.mode);
            }
            s.events.clear();
        }
        if(looping && lesson!=null && race.elapsed()+1e-9>=lesson.out()){
            seek(lesson.in());
            frozen=false;
            looping=true;
        }else if(race.done()){
            phase=0;
            if(page==Page.REVIEW){
                if(result==null)finish();
                else frozen=true;
            }else finish();
        }
    }

    void paint(float delta){
        view.draw(this,delta);
        canvas.begin();
        menu.draw();
        canvas.end();
    }
    @Override public void dispose(){
        capture(false);
        if(dirty&&home!=null)options.save(home);
        if(sound!=null)sound.dispose();
        if(view!=null)view.dispose();
        if(canvas!=null)canvas.dispose();
    }
}
