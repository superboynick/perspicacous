package bell.ui;

import bell.Catalog;
import bell.Cutline;
import bell.RaceSplits;
import bell.Session;
import bell.Tape;
import bell.WellRoute;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Trace;
import bell.render.CameraOffset;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.util.function.Consumer;
import static bell.ui.Canvas.BLACK;
import static bell.ui.Canvas.WHITE;
import static bell.ui.Canvas.MUTED;
import static bell.ui.Canvas.MID;
import static bell.ui.Canvas.Face.*;
import static com.badlogic.gdx.Input.Keys.*;
import static java.lang.Math.*;

/** Plays a separate simulation. The live attempt and its result stay untouched. */
public final class ReplayViewer {
    public enum Source { LAST, BEST, GUIDE, RIVAL }
    private static final float[] RATES={.25f,.5f,1f,1.5f,2f};
    private static final String[] LABELS={"0.25x","0.5x","1x","1.5x","2x"};
    private static final float TRACK_X=180, TRACK_W=1240;
    private static final int RETURN=1, PLAY=2, PREV=3, NEXT=4, SLOW=5, FAST=6,
            SCRUB=7, CLEAN=8, REWIND=9, RACE=10, PRACTICE=11, INPUTS=12;
    private final Tape tape;
    private final Tape.Player player;
    private final CameraOffset offset=new CameraOffset();
    private final Canvas c;
    private final RouteMap map;
    private final ReplaySplits sheet;
    private ReplayInputs inputs;
    private boolean showInputs;
    private final RaceSplits splits;
    private RaceSplits.Row selected;
    private int rate=2, hover;
    private boolean paused,clean,scrubbing,wasPaused,seeked,showMap;
    private float visualSeconds;
    private Trace.Split latest;
    public final boolean best, guide, shared;
    private String exportName;

    public ReplayViewer(Canvas canvas,Tape tape,Source source,RaceSplits splits,Trace route) {
        this.tape=tape;
        best=source==Source.BEST;
        guide=source==Source.GUIDE;
        shared=source==Source.RIVAL;
        player=tape.player();
        c=canvas;
        map=new RouteMap(c);
        this.splits=splits;
        sheet=new ReplaySplits(c,splits,route);
    }

    public Session session(){ return player.session(); }
    public boolean paused(){return paused;}
    public double time(){return player.time();}
    public float rate(){return RATES[rate];}
    public float visualSeconds(){return visualSeconds;}
    public CameraOffset eyeOffset(){return offset;}
    public boolean valid(){return player.valid();}
    public void suspend(){paused=true;scrubbing=false;visualSeconds=0;}
    public boolean clearEffects(){boolean reset=seeked; seeked=false; return reset;}
    public Tape recording(){return tape;}
    public RaceSplits splits(){return splits;}
    public RaceSplits.Row selectedLeg(){return selected;}
    public int tickNumber(){return player.tickNumber();}
    public boolean inputsVisible(){return showInputs && !clean && !showMap;}
    public boolean exported(){return exportName!=null;}
    public void markExported(String name){exportName=name;clean=false;}
    private boolean canShare(){return !guide && !shared && tape.state()==Run.State.CLEARED;}
    private boolean raceButton(){
        return Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)
                && hit(c.mouseX(Gdx.input.getX()),c.mouseY(Gdx.input.getY()))==RACE;
    }
    public boolean challengeRequested(){
        return (guide||shared) && !scrubbing && (pressed(V)||raceButton());
    }
    public boolean shareRequested(){
        return canShare() && !scrubbing && (pressed(exported()?O:X)||raceButton());
    }
    public boolean practiceRequested(){
        if(scrubbing)return false;
        return pressed(B) || Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)
                && hit(c.mouseX(Gdx.input.getX()),c.mouseY(Gdx.input.getY()))==PRACTICE;
    }
    private static boolean pressed(int key){return Gdx.input.isKeyJustPressed(key);}

    private static boolean inside(float x,float y,float l,float t,float w,float h) {
        return x>=l && x<=l+w && y>=t && y<=t+h;
    }

    private int hit(float x,float y){
        if(clean)return 0;
        if(inside(x,y,c.right-784,c.top+25,208,48))return PRACTICE;
        if((guide||shared||canShare()) && inside(x,y,c.right-547,c.top+25,295,48))return RACE;
        if(inside(x,y,c.left+31,c.top+26,153,48))return RETURN;
        if(inside(x,y,c.right-227,c.top+25,185,46))return CLEAN;
        float b=c.bottom-138;
        if(inside(x,y,TRACK_X-9,b-17,TRACK_W+18,42))return SCRUB;
        if(inside(x,y,64,b+36,167,56))return PLAY;
        if(inside(x,y,238,b+36,112,56))return REWIND;
        if(inside(x,y,405,b+36,174,56))return PREV;
        if(inside(x,y,590,b+36,174,56))return NEXT;
        if(inside(x,y,837,b+36,60,56))return SLOW;
        if(inside(x,y,1017,b+36,60,56))return FAST;
        if(inside(x,y,1356,b+98,175,33))return INPUTS;
        return 0;
    }

    /** Back up by three quarters of a second on the recording's own clock.
     * Half speed leaves time to take over the approach with B. */
    public void reviewContact(int tick){
        rate=1;
        seek(tape.inputs().timeAt(tick)-.75);
    }

    private void seek(double seconds) {
        selected=null;
        player.seek(max(0,min(tape.duration(),seconds)));
        offset.reset();
        seeked=true;visualSeconds=0;
        if(player.finished())paused=true;
    }

    private void split(int direction) {
        if(direction>0) {
            // A first-tick hit is only 8 ms from the start. Count actual
            // hits so the next jump includes it and groups same-tick hits.
            int next=session().trace.splits.size();
            seek(next<tape.splits().size()?tape.splits().get(next).time():tape.duration());
        } else {
            // Use split precision when paused. During playback leave a
            // grace period so repeated A presses can still rewind.
            double before=paused?(float)time():time()-.18;
            double where=0;
            for(Trace.Split s:tape.splits())if(s.time()<before)where=s.time();
            seek(where);
        }
    }

    /** Handle transport controls before running recorded commands. False returns
     * the user to exactly the menu and selection they came from. */
    public boolean update(double seconds,Consumer<Session> events) {
        float x=c.mouseX(Gdx.input.getX()),y=c.mouseY(Gdx.input.getY());
        hover=hit(x,y);
        int button=Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)?hover:0;
        boolean held=Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        visualSeconds=0;
        if(pressed(ESCAPE)||pressed(BACKSPACE)||pressed(T)||button==RETURN||
                Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)) return false;
        if(pressed(H)||button==CLEAN)clean=!clean;
        if(pressed(I)||button==INPUTS){
            showInputs=clean || !showInputs;
            clean=false;
            if(showInputs && inputs==null)inputs=new ReplayInputs(c,tape);
        }
        showMap=Gdx.input.isKeyPressed(TAB);
        if(!showMap || clean)sheet.resetPointer();
        if(button==SCRUB){scrubbing=true;wasPaused=paused;}
        if(scrubbing) {
            paused=true;
            double point=tape.duration()*(x-TRACK_X)/TRACK_W;
            if(abs(time()-point)>1./240.)seek(point);
            if(!held){scrubbing=false;paused=wasPaused||player.finished();}
            return true;
        }
        boolean click=Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        if(inputsVisible() && click){
            int picked=inputs.target(tickNumber(),x,y);
            if(picked>=0){
                seek(tape.inputs().timeAt(picked));
                paused=true;
                return true;
            }
        }
        boolean table=showMap && !clean;
        boolean enter=pressed(ENTER)||pressed(NUMPAD_ENTER);
        if(table) {
            int move=(pressed(DOWN)?1:0)-(pressed(UP)?1:0);
            RaceSplits.Row row=sheet.point(x,y,time(),move,enter,click);
            if(row!=null && (enter || click)) {
                seek(row.from());
                if(!player.finished() && row.duration()>0 && row.event()!=RaceSplits.Event.LOSS)
                    selected=row;
                paused=true;
                return true;
            }
        }
        if(pressed(SPACE)||pressed(P)||(!table && enter)||button==PLAY) {
            selected=null;
            if(player.finished()){seek(0);paused=false;}
            else paused=!paused;
        }
        if(pressed(R)||pressed(HOME)||button==REWIND)seek(0);
        if(pressed(END))seek(tape.duration());
        if(pressed(LEFT)) seek(time()-1);
        if(pressed(RIGHT))seek(time()+1);
        if(pressed(A)||button==PREV)split(-1);
        if(pressed(D)||button==NEXT)split(1);
        if((!table && pressed(DOWN))||button==SLOW)rate=max(0,rate-1);
        if((!table && pressed(UP))||button==FAST)rate=min(RATES.length-1,rate+1);
        if(inputsVisible() && (pressed(LEFT_BRACKET)||pressed(RIGHT_BRACKET))){
            int next=inputs.nextAction(tickNumber(),pressed(LEFT_BRACKET)?-1:1);
            seek(tape.inputs().timeAt(next));
            paused=true;
        } else if(pressed(COMMA)){
            seek(tape.inputs().timeAt(tickNumber()-1));
            paused=true;
        } else if(pressed(PERIOD)){
            selected=null;
            paused=true;
            offset.reset();
            if(player.step()){events.accept(session());visualSeconds=1/120f;}
        }
        if(!seeked && !paused && seconds>0) {
            double before=time();
            player.watch(min(.20,seconds)*rate(),s->offset.beforeTick(s.player),events);
            offset.sample(session().player,(time()-session().time())*Run.HZ);
            visualSeconds=(float)max(0,time()-before);
        }
        if(player.finished()){paused=true;offset.reset();}
        return true;
    }

    private void button(int id,String label,float x,float y,float w,int accent) {
        boolean selected=hover==id;
        int bg=selected?WHITE:id==PLAY?accent:0x313447;
        c.slash(x,y,w,49,8,bg,1);
        c.text(LABEL,label,x+w*.5f+4,y+24,18,selected||id==PLAY?BLACK:WHITE,MID,w-17);
    }

    public void draw(Cutline a) {
        Session s=session();
        Runner p=s.player;
        int accent=Catalog.ACCENTS[s.mode];
        if(showMap && clean) {
            c.fill(BLACK,.56f);
            map.draw(s,splits.reference,358,85,884,730,true,true);
        }
        if(clean)return;

        float x=c.left+35,y=c.top+26;
        c.gradient(c.left,c.top,c.span,149,BLACK,.57f,0,true);
        if(showMap){
            c.fill(BLACK,.56f);
            sheet.draw(a,map,s,accent,time());
        }
        c.slash(x,y,148,47,8,hover==RETURN?WHITE:BLACK,.97f);
        c.text(LABEL,a.t("ESC   BACK","Esc  返回"),x+77,y+23,18,hover==RETURN?BLACK:WHITE,MID,131);
        c.slash(x+159,y,189,47,8,accent,1);
        String type=shared?a.t("RIVAL","对手录像"):guide?a.t("S ROUTE","S 级示范"):
                best?a.t("PERSONAL BEST","最佳回放"):a.t("REPLAY","本局回放");
        c.text(LABEL,type,x+257,y+23,20,BLACK,MID,167);
        String label=guide && WellRoute.available(s.mode,s.index)?
                s.title(a.options.zh)+"    /    "+a.wellRoute().title(a.options.zh):
                Catalog.number(s.index+1)+"   /   "+s.title(a.options.zh);
        c.text(LABEL,label,x+373,y+23,21,WHITE,Canvas.LEFT,375);
        c.slash(c.right-784,y,200,46,8,hover==PRACTICE?accent:WHITE,1);
        String practice=selected!=null?a.t("B   PRACTICE LEG","B   计时练这段"):
                time()>=tape.duration()-.25?a.t("B   PRACTICE END","B   练最后一段"):
                a.t("B   TAKE OVER","B   从这里练习");
        c.text(LABEL,practice,c.right-680,y+22,19,BLACK,MID,182);
        if(guide || shared || canShare()) {
            c.slash(c.right-547,y,287,46,8,hover==RACE?WHITE:accent,1);
            String action=guide?a.t("V   RACE THIS GHOST","V   和示范幽灵竞速"):
                    shared?a.t("V   RACE THIS RIVAL","V   和对手竞速"):
                    exported()?a.t("O   OPEN FOLDER","O   打开文件夹"):a.t("X   EXPORT RACE","X   导出挑战");
            c.text(LABEL,action,c.right-399,y+22,20,BLACK,MID,260);
        }
        if(exported() && paused && !showMap){
            c.slash(c.right-661,y+64,613,74,11,BLACK,.93f);
            c.text(LABEL,a.t("SAVED   ","已保存   ")+exportName,c.right-626,y+85,20,accent,Canvas.LEFT,568);
            c.text(LABEL,a.t("Drop this .ctape file on the home screen to race it.",
                    "把这份 .ctape 文件拖到另一台电脑的游戏主界面，即可竞速。"),
                    c.right-626,y+116,17,WHITE,Canvas.LEFT,566);
        }
        c.slash(c.right-227,c.top+26,182,45,8,hover==CLEAN?WHITE:BLACK,.87f);
        c.text(LABEL,a.t("H   HIDE UI","H   隐藏界面"),c.right-130,y+21,16,hover==CLEAN?BLACK:WHITE,MID,165);
        if(!showMap) {
            if(showInputs)inputs.draw(a,s.mode,tickNumber(),accent,
                    c.mouseX(Gdx.input.getX()),c.mouseY(Gdx.input.getY()));
            c.diamond(800,450,4,BLACK,.95f);
            c.diamond(800,450,2.4f,WHITE,1);
            float r=p.hit>0?12:8;
            for(int i=0;i<4;i++){
                double ang=(i*.5+(p.hit>0?.25:0))*PI;
                float dx=(float)cos(ang),dy=(float)sin(ang);
                c.line(800+r*dx,450+r*dy,800+(r+6)*dx,450+(r+6)*dy,5,BLACK,.87f);
                c.line(800+r*dx,450+r*dy,800+(r+6)*dx,450+(r+6)*dy,2.4f,p.hit>0?accent:WHITE,.97f);
            }
        }

        float b=c.bottom-138;
        c.rect(c.left,b-32,c.span,170,BLACK,.93f);
        c.rect(TRACK_X,b,TRACK_W,6,0x4d5061);
        float filled=(float)(TRACK_W*time()/tape.duration());
        c.rect(TRACK_X,b,filled,6,accent);
        latest=null;
        int index=0;
        for(Trace.Split f:tape.splits()){
            float px=TRACK_X+TRACK_W*(float)(f.time()/tape.duration());
            boolean past=time()+.0001>=f.time();
            if(past){latest=f;index++;}
            c.diamond(px,b+3,10,BLACK,1);
            c.diamond(px,b+3,6,past?accent:MUTED,1);
        }
        c.slash(TRACK_X+filled-8,b-12,10,30,6,WHITE,1);
        if(hover==SCRUB && !scrubbing){
            float at=max(TRACK_X,min(TRACK_X+TRACK_W,c.mouseX(Gdx.input.getX())));
            c.slash(at-81,b-65,159,36,5,BLACK,.97f);
            c.text(MONO,Catalog.time((at-TRACK_X)/TRACK_W*tape.duration()),at,b-48,17,WHITE,MID,145);
        }
        c.text(MONO,Catalog.time(time()),95,b+3,15,WHITE,MID,142);
        c.text(MONO,Catalog.time(tape.duration()),1505,b+3,15,MUTED,MID,142);
        button(PLAY,player.finished()?a.t("REPLAY","再看一次"):paused?a.t("PLAY","继续"):a.t("PAUSE","暂停"),68,b+39,154,accent);
        button(REWIND,a.t("R  START","R  开头"),236,b+39,111,accent);
        button(PREV,a.t("A   PREV SPLIT","A  上一段"),405,b+39,170,accent);
        button(NEXT,a.t("D   NEXT SPLIT","D  下一段"),591,b+39,170,accent);
        button(SLOW,"-",837,b+39,54,accent);
        c.text(MONO,LABELS[rate],959,b+62,20,WHITE,MID,110);
        button(FAST,"+",1017,b+39,54,accent);
        c.text(MONO,round(p.speed)+" M/S",1517,b+60,23,accent,Canvas.RIGHT,144);
        if(latest!=null)c.text(MONO,"#"+Catalog.number(index)+"  "+Catalog.time(latest.time()),1339,b+60,15,WHITE,Canvas.RIGHT,214);
        String keys=showMap?a.t("SPACE  Play / pause      LEFT / RIGHT  1s      , / .  Step      RELEASE TAB  Close map",
                "空格  播放或暂停      左右键  跳转一秒      , / .  前后单步      松开 Tab  关闭地图"):
                a.t("SPACE  Play / pause      LEFT / RIGHT  1s      UP / DOWN  Speed      , / .  Step      TAB  Map + splits",
                        "空格  播放或暂停      左右键  跳转一秒      上下键  倍速      , / .  前后单步      Tab  地图与分段");
        c.text(LABEL,keys,687,b+114,15,MUTED,MID,1234);
        c.slash(1358,b+98,165,33,6,hover==INPUTS?WHITE:showInputs?accent:0x383c51,1);
        c.text(LABEL,a.t("I    INPUTS","I    操作轨迹"),1443,b+114,16,
                hover==INPUTS||showInputs?BLACK:WHITE,MID,147);
    }
}
