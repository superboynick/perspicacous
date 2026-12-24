package bell.ui;

import bell.*;
import bell.breakline.Breakline;
import bell.game.*;
import bell.whiteout.CombatOverlay;
import bell.whiteout.Whiteout;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector3;

import static bell.Session.*;
import static bell.KeyLayout.Action.*;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static java.lang.Math.*;

/** Race instrumentation in design pixels. All timers here are cosmetic. */
public final class Hud {
    /** A challenge may restrict the suggested moves without changing player input. */
    public interface Advice {
        String opening();
        Aim.Hint allowed(Aim.Hint action);
        boolean showWalkingRoute();
        boolean watching();
    }

    private final Canvas c;
    private final RouteMap map;
    private final CombatOverlay snow=new CombatOverlay();
    private final Vector3 projection=new Vector3();
    private PerspectiveCamera camera;
    private Cutline a;
    private Session game;
    private Runner p;
    private Alternative.Panel panel;
    private boolean zh, ready, firstMoves, online;
    private int accent;
    private float hit, impact, damage, surge, locked;
    private Cue.Kind last;
    private float toast;
    private float hitX,hitZ;

    public Hud(Canvas c) { this.c=c; map=new RouteMap(c); }

    public void reset() {reset(false);}

    public void reset(boolean firstMoves) {
        this.firstMoves=firstMoves;
        hit=impact=damage=surge=locked=toast=0;
        last=null;
    }

    public void event(Session game, Cue e) {
        switch(e.kind()) {
            case HIT -> hit=.12f;
            case PARRY, BREAK -> {hit=.18f; impact=.16f;}
            case SLAY -> {hit=.24f;impact=.23f;}
            case SEAL -> {if(game.bell!=null)hit=.17f; surge=.3f;}
            case BOOST, DEMON -> surge=.4f;
            case HURT -> {damage=.43f;hitX=e.x();hitZ=e.z();}
            case LOCKED -> locked=.95f;
            default -> {}
        }
        if(game.bell!=null) {
            switch(e.kind()){
                case EXIT, DEMON, CHARGED -> {toast=1.65f; last=e.kind();}
                case HUNT -> {if(toast==0) {toast=1.15f;last=e.kind();}}
                default -> {}
            }
        }
    }

    public void draw(Cutline app, PerspectiveCamera camera, float dt) {
        draw(app,camera,dt,null);
    }

    public void draw(Cutline app, PerspectiveCamera camera, float dt, Advice advice) {
        a=app;game=a.activeRun();p=game.player;
        this.camera=camera;
        zh=a.options.zh; ready=game.state()==Run.State.READY;
        online=a.online!=null && a.page==Cutline.Page.PLAY && game.mode==PORT;
        panel=game.other==null ? null:game.other.panel(zh);
        accent=game.bell==null ? panel.accent() : p.powered()?RED:game.bell.open()?GOLD:ICE;
        if(game.bell!=null && p.pull>0) rope();
        if (a.options.guide && (advice==null || advice.showWalkingRoute())) targets();
        crosshair();
        timing();
        objective();
        course();
        meters();
        if(a.page==Cutline.Page.PRACTICE)practice();
        else if(ready){
            if(!online && (advice==null || !advice.watching()))launch(advice);
        }
        else prompts(advice);
        if(a.tab) fullMap();
        hit=max(0,hit-dt);impact=max(0,impact-dt);damage=max(0,damage-dt);
        surge=max(0,surge-dt);locked=max(0,locked-dt);toast=max(0,toast-dt);
    }

    private String t(String en,String cn){return zh?cn:en;}

    private void timing(){
        float x=c.left+32,y=c.top+27;
        c.slash(x-52,y,291,59,13,BLACK,.93f);
        c.slash(x-3,y+11,6,37,8,accent,1);
        double elapsed=online?max(0,a.online.elapsed())*.001:game.time();
        c.text(MONO,Catalog.time(elapsed),x+23,y+28,27,WHITE,LEFT,208);
        if(online)return;
        c.slash(x-48,y+59,229,31,7,BLACK,.78f);
        RecordBook.Best opponent=a.opponent();
        if(opponent==null){
            c.label(t("S RANK","S 目标"),x+2,y+74,14,GOLD);
            c.mono(Catalog.time(game.target()),x+62,y+74,13,WHITE);
        } else {
            String label=a.page==Cutline.Page.PRACTICE?t("TAPE","原局"):
                    a.racingRival()?t("RIVAL","对手"):a.benchmark==null?t("BEST","最佳"):t("GUIDE","示范");
            c.label(label,x+3,y+74,14,accent);
            c.mono(Catalog.time(opponent.time()),x+62,y+74,13,WHITE);
        }
        int n=game.trace.splits.size();
        if(n==0) return;
        Trace.Split split=game.trace.splits.get(n-1);
        if(game.time()-split.time()>2.65) return;
        boolean compare=opponent!=null && opponent.trace().splits.size()>=n;
        double delta=compare?split.time()-opponent.trace().splits.get(n-1).time():0;
        String text=compare ? Catalog.diff(delta):Catalog.time(split.time());
        int color=compare?deltaColor(delta):accent;
        c.slash(x-50,y+96,219,32,6,BLACK,.86f);
        c.label("#"+Catalog.number(n),x+1,y+112,15,color);
        c.text(MONO,text,x+50,y+112,14,WHITE,LEFT,113);
    }

    private void objective(){
        float y=c.top+32;
        String what=panel!=null?panel.objective():game.bell.open()?t("RING THE BELL","冲进钟门"):t("SEALS","击破封印");
        String score=panel!=null?panel.progress():game.bell.count+" / "+game.bell.taken.length;
        float w=max(90,c.measure(LABEL,what,18)+47);
        float x=800-(w+108)*.5f;
        c.slash(x,y,w+108,39,8,BLACK,.9f);
        c.slash(x+w,y,108,39,8,surge>.18f?WHITE:accent,1);
        c.centre(what,x+5+w*.5f,y+19,18,WHITE);
        c.text(MONO,score,x+w+57,y+18,18,BLACK,MID,88);
    }

    private void course(){
        float x=c.right-31,y=c.top+29;
        c.gradient(x-392,y-29,423,109,BLACK,0,.48f,false);
        c.slash(x-63,y,57,34,8,Catalog.ACCENTS[game.mode],1);
        c.text(MONO,Catalog.number(game.index+1),x-31,y+16,18,BLACK,MID,45);
        String name=game.title(zh);
        c.text(LABEL,name,x-77,y+18,21,0x161424,RIGHT,292);
        c.text(LABEL,name,x-79,y+16,21,WHITE,RIGHT,292);
        boolean practice=a.page==Cutline.Page.PRACTICE;
        String retry=a.options.keys.label(RETRY)+(practice?t("  RETRY    ESC   REPLAY","  重练    ESC  返回录像"):
                t("   RETRY     ESC   PAUSE","  重试    ESC  暂停"));
        if(online)retry=a.options.keys.label(RETRY)+t("   RESTART    ESC   RETIRE","   重新起跑    ESC  退赛");
        else if(a.practiceFromResult())retry=a.options.keys.label(RETRY)+t("  RETRY    ESC   RESULTS","  重练    ESC  返回结算");
        c.text(LABEL,retry,x,y+56,14,BLACK,RIGHT,278);
        c.text(LABEL,retry,x-1,y+55,14,WHITE,RIGHT,278);
        if(practice){
            c.slash(x-278,y+78,278,34,8,GOLD,1);
            c.text(LABEL,t("PRACTICE","练习"),x-259,y+95,17,BLACK,LEFT,104);
            c.text(MONO,Catalog.time(a.practiceStart()),x-12,y+94,15,BLACK,RIGHT,143);
            RaceSplits.Row leg=a.practiceLeg();
            if(leg!=null){
                String label=leg.event()==RaceSplits.Event.EXIT?t("EXIT","出口"):
                        t("REACH #","完成目标 ")+Catalog.number(leg.number());
                c.slash(x-286,y+112,279,34,8,BLACK,.93f);
                c.text(LABEL,label,x-267,y+129,15,GOLD,LEFT,112);
                c.text(MONO,Catalog.time(leg.duration()),x-20,y+128,15,WHITE,RIGHT,143);
            }
        } else if(a.circuit!=null){
            c.slash(x-301,y+78,301,34,8,BLACK,.94f);
            c.text(LABEL,t("CIRCUIT ","连跑 ")+(game.index+1)+"/"+Catalog.COUNTS[game.mode],
                    x-280,y+95,15,accent,LEFT,122);
            c.text(MONO,Catalog.time(a.circuit.elapsed(game)),x-12,y+94,15,WHITE,RIGHT,139);
        }
    }

    private void practice(){
        if(!a.waitingForPractice() && !a.practiceDone()){
            prompts(null);
            return;
        }
        float y=c.bottom-181;
        String retry=a.options.keys.label(RETRY);
        boolean won=a.practiceDone() && game.state()!=Run.State.LOST;
        RaceSplits.Row leg=a.practiceLeg();
        String heading;
        String text;
        if(a.practiceDone()){
            double duration=game.time()-a.practiceStart();
            heading=(won?leg==null?t("CLEARED","练习完成"):t("LEG TIME","分段用时"):t("CAUGHT","练习结束"))
                    +"    /    "+Catalog.time(duration);
            if(won && leg!=null)heading+="     "+Catalog.diff(duration-leg.duration())+"s";
            else if(won && a.practicingFinish())heading+="     "+Catalog.diff(game.time()-a.opponent().time())+"s";
            text=retry+t("   Try again      Esc   Return to the recording","   从练习点再来一次     Esc   返回录像");
            if(a.practiceFromResult())text=retry+t("   Retry this leg     Esc   Back to results","   重练这段     Esc   返回结算");
        }else{
            heading=leg==null?t("Move or act to continue","移动或使用能力，接手这一段"):
                    t("Move to start    /    Stops at the selected split","行动后开始计时，完成选定目标时停表");
            text=retry+t("  Reset      Esc  Back to replay      No scores saved","  重练     Esc  返回录像     练习不计入纪录");
            if(a.practiceFromResult())text=retry+t("  Retry     Esc  Results      Compare with this run",
                    "  重练     Esc  返回结算     对比本局，练习不计入纪录");
        }
        c.slash(473,y,640,48,9,a.practiceDone()&&!won?RED:GOLD,1);
        c.text(LABEL,heading,800,y+24,22,BLACK,MID,585);
        c.slash(463,y+48,641,40,9,BLACK,.95f);
        c.text(LABEL,text,793,y+68,18,WHITE,MID,592);
    }

    private String jumpKey(){
        return zh && !a.options.keys.changed(JUMP)?"空格":a.options.keys.label(JUMP);
    }

    // All three opening routes start facing north. A changed aim invalidates
    // the two-key shortcut, but looking around before the start is free.
    private String firstMove(){
        KeyLayout k=a.options.keys;
        if(game.mode==DEPTHS){
            if(abs(p.yaw)>.18f)return t("Walk over a weapon with empty hands to pick it up","空手靠近武器自动拾取");
            return k.label(RUN_FORWARD)+t("    Run off the edge to stomp     /     Left for blade, right for gun",
                    "    直冲下台踩杀    /    左边拿刀，右边拿枪");
        }
        if(abs(p.yaw)>.02f || game.mode!=PORT && abs(p.pitch)>.02f)
            return k.label(RETRY)+t("    Reset your aim to try the opening move","    回到开局视角，试试双键起步");
        String forward=k.label(RUN_FORWARD), right=k.label(STRAFE_RIGHT);
        return switch(game.mode){
            case BELL -> t("Hold ","按住 ")+k.label(PRIMARY)+" + "+k.label(SECONDARY)
                    +t("    Hook and break the first seal","    钩向正前方，击破第一枚封印");
            case SNOW -> t("Hold ","按住 ")+forward+" + "+k.label(SECONDARY)
                    +t("    Run straight to throw, catch and vault","    向前投枪，接枪后越过横木");
            default -> t("Hold ","按住 ")+forward+" + "+jumpKey()+t("    2/6  ","    2/6 换 ")+forward+" + "+right
                    +t("    3/6  Release ","    3/6  先松 ")+right+t(" then "," 再松 ")+forward;
        };
    }

    private String gateHint(Breakline b){
        if(!firstMoves || b.gates>3 || abs(p.yaw)>.02f || b.falls+b.resets+b.dashes>0)return null;
        KeyLayout k=a.options.keys;
        String forward=k.label(RUN_FORWARD), right=k.label(STRAFE_RIGHT);
        String release=t("Release ","先松 ")+right+t(" then "," 再松 ")+forward;
        return switch(b.gates){
            case 0 -> t("Hold ","按住 ")+forward+" + "+jumpKey()+t("    Run straight to 2/6","    向前跑到 2/6");
            case 1 -> forward+" + "+jumpKey()+t("    At 2/6 switch to ","    到 2/6 换成 ")+forward+" + "+right;
            case 2 -> forward+" + "+right+"    3/6  "+release;
            case 3 -> game.time()-game.trace.splits.get(2).time()<1 ? release : null;
            default -> null;
        };
    }

    private void launch(Advice advice){
        float y=c.bottom-175;
        c.slash(473,y,637,48,10,BLACK,.94f);
        c.slash(485,y+7,67,34,7,accent,1);
        c.text(LABEL,t("GOAL","目标"),522,y+24,17,BLACK,MID,53);
        c.text(LABEL,Catalog.objective(game.mode,zh),831,y+23,20,WHITE,MID,515);
        String keys=switch(game.mode){
            case DEPTHS -> t("Move to a weapon to take it    /    RMB  Throw","空手靠近自动拾取    /    持武器时右键投掷");
            case BELL -> t("WASD  Run    RMB  Hook 22 m    LMB  Strike 11 m","WASD  跑动    右键  钩索 22 米    左键  击破 11 米");
            case SNOW -> t("WASD  Run    LMB  Fire    RMB  Throw    E  Catch","WASD  跑动    左键  开火    右键  投掷    E  磁吸");
            default -> panel.hint();
        };
        String opening=advice==null?null:advice.opening();
        if(opening==null && firstMoves && a.options.guide)opening=firstMove();
        String line=opening!=null?opening:a.options.keys.hint(keys,zh);
        float width=opening!=null?min(800,max(584,c.measure(LABEL,line,17)+29)):584;
        c.slash(785-width*.5f,y+48,width,39,8,accent,1);
        c.text(LABEL,line,790,y+67,17,BLACK,MID,width-29);
        c.slash(624,y+91,326,27,6,BLACK,.81f);
        c.centre(t("Move to start    /    F1  Controls","行动后开始计时    /    F1  操作说明"),790,y+104,14,WHITE);
    }

    private void prompts(Advice advice) {
        if(game.bell==null) {
            if(!a.options.guide)return;
            String opening=game.other instanceof Breakline b?gateHint(b):null;
            if(firstMoves && game.other instanceof Whiteout w)
                opening=w.secondThrow(zh,a.options.keys.label(RUN_FORWARD),a.options.keys.label(SECONDARY));
            if(opening!=null)hint(opening,accent,c.bottom-66);
            else if(!panel.hint().isBlank())hint(a.options.keys.hint(panel.hint(),zh),accent,c.bottom-66);
            return;
        }
        Run g=game.bell;
        if(toast>0) {
            String text=switch(last){
                // The last seal can both fill the meter and unlock the exit on the same tick.
                case EXIT -> p.charge>=1 && !p.powered() && a.options.guide ?
                        a.options.keys.label(SPECIAL)+t("   TRANSFORM   /   RUSH THE GOLD BELL","   化魔   /   奔向金色钟门"):
                        t("SEALS DOWN   /   FIND THE GOLD BELL","封印已破   /   奔向金色钟门");
                case CHARGED -> a.options.keys.hint(t("E    /    BECOME THE DEMON","按 E   /   化魔"),zh);
                case DEMON -> t("DEMON    /    DASH THROUGH SPIRITS","化魔   /   冲穿幽灵");
                default -> hunterWarning(g);
            };
            int color=last==Cue.Kind.EXIT?GOLD:last==Cue.Kind.HUNT && canHunt()?MINT:0xff6640;
            if(text!=null)hint(text,color,151);
        }
        if(g.chain>=2 && g.chainTimer>0) {
            c.slash(c.left+32,c.top+167,118,31,7,BLACK,.87f);
            c.centre(g.chain+t("x   CHAIN"," 连击"),c.left+93,c.top+182,16,GOLD);
        }
        if(!a.options.guide || advice!=null && advice.watching())return;
        if(g.lockedTimer>0 || locked>0) hint(t("Break every seal before entering","先击破全部青色封印"),GOLD,c.bottom-65);
        else if(game.mode==DEPTHS){
            if(g.chainMoves.weapons.empty() && !p.grounded && p.y>1.89f && p.vy<4 && p.pull<=0) {
                for(Shade s:g.shades) {
                    if(s.alive() && p.y>s.y+2 && p.dist(s.x,s.z)<3.55f){
                        hint(t("LMB    Dive","左键    下砸"),GOLD,c.bottom-87);
                        break;
                    }
                }
            }else if(g.chainMoves.weapons.pistol() && !g.chainMoves.weapons.loaded()){
                hint(t("Out of rounds    /    RMB   Throw to disarm","子弹用尽    /    右键扔枪缴械"),GOLD,c.bottom-87);
            }
        }else {
            Aim.Hint action=Aim.hint(g);
            if(advice!=null)action=advice.allowed(action);
            String s=switch(action){
                case HOOK -> t("RMB   Hook","右键  钩索");
                case BREAK_OR_HOOK -> t("LMB   Break     RMB   Hook","左键  击破     右键  钩索");
                case BREAK -> t("LMB   Break","左键  击破");
                case JUMP -> t("SPACE   Jump over wall","空格  跳过矮墙");
                case NONE -> null;
            };
            if(s!=null) hint(a.options.keys.hint(s,zh),action==Aim.Hint.JUMP?GOLD:accent,523);
        }
    }

    // Leave time to close the gap on the ground before the transformation ends.
    private boolean canHunt(){return p.demon>=1.15f && p.y<2.3f;}

    /** Close threats can pass behind the player during a single slide.
     * Follow the current bearing while the warning is on screen. */
    private String hunterWarning(Run run) {
        if(!a.options.guide)return t("YOU ARE BEING HUNTED","追猎者正在逼近");
        Shade nearest=null;
        float distance=13.5f;
        for(Shade shade:run.shades) {
            if(!shade.hunter || !shade.alive() || shade.alert<=0)continue;
            float d=p.dist(shade.x,shade.z);
            if(d<distance && run.maze.visible(shade.x,shade.eye(),shade.z,p.x,p.eyeY(),p.z)){
                distance=d;
                nearest=shade;
            }
        }
        if(nearest==null)return null;
        double angle=IEEEremainder(atan2(nearest.x-p.x,p.z-nearest.z)-p.yaw,2*PI);
        boolean right=angle>0;
        if(abs(angle)>PI*.84)return t("HUNTER BEHIND YOU","追猎者在身后");
        if(abs(angle)>PI*.55)return right?t("HUNTER   /   REAR RIGHT","追猎者在右后方"):
                t("HUNTER   /   REAR LEFT","追猎者在左后方");
        if(abs(angle)>PI*.3)return right?t("HUNTER ON YOUR RIGHT","追猎者在右侧"):
                t("HUNTER ON YOUR LEFT","追猎者在左侧");
        return canHunt()?t("RAM THE HUNTER AHEAD","向前撞碎追猎者"):t("HUNTER AHEAD","追猎者在前方");
    }

    private void hint(String text,int color,float y){
        float width=min(555,max(104,c.measure(LABEL,text,17)+45));
        c.slash(796-width*.5f,y,width,33,8,BLACK,.86f);
        c.text(LABEL,text,800,y+16,17,color,MID,width-27);
    }

    private void meters(){
        float x=c.left+38,y=c.bottom-39;
        if(game.bell!=null) {
            float size=173;
            c.rect(x-8,y-270,size+8,size+8,BLACK,.74f);
            map.draw(game,null,x-4,y-266,size,size,true,false);
            String key=a.options.keys.label(MAP);
            float w=max(32,c.measure(LABEL,key,12)+10);
            c.rect(x-8,y-270,w,20,BLACK,.9f);
            c.text(LABEL,key,x-8+w*.5f,y-260,12,WHITE,MID,w-6);
        }
        if(game.mode!=PORT) {
            for(int i=0;i<3;i++){
                c.slash(x+i*57,y-73,58,25,6,BLACK,.88f);
                c.slash(x+4+i*57,y-69,50,17,4,i<p.hearts?(damage>.26f?WHITE:RED):0x504655,1);
            }
        } else {
            c.slash(x-6,y-85,221,40,9,BLACK,.88f);
            String status=online?a.options.keys.label(SPECIAL)+t("   RECOVER","   回到上一道门"):panel.weapon();
            c.text(LABEL,status,x+9,y-66,online?17:22,WHITE,LEFT,191);
        }
        String ability=panel==null?t("DEMON","化魔"):panel.ability();
        String key=p.powered()?((int)ceil(p.demon))+"s":a.options.keys.label(panel==null?SPECIAL:DASH);
        float charge=panel==null?p.powered()?p.demon/Run.DEMON_TIME:p.charge:panel.charge();
        int color=panel==null?0xff7540:accent;
        int keyWidth=panel==null && key.length()<=2?39:67;
        boolean primed=charge>=(game.mode==PORT?.5f:1f) && p.dashCooldown<=0;
        if(game.bell!=null)primed=p.powered()||p.charge>=1;
        c.slash(x-8,y-40,253,43,10,BLACK,.91f);
        c.slash(x-1,y-35,keyWidth,32,7,primed?color:NAVY,1);
        c.text(LABEL,key,x+keyWidth*.5f+3,y-19,16,primed?BLACK:MUTED,MID,keyWidth-8);
        c.text(LABEL,ability,x+keyWidth+14,y-21,16,WHITE,LEFT,89);
        if(game.bell!=null) {
            c.text(LABEL,a.options.keys.label(DASH),x+171,y-24,12,p.dashCooldown<=0?WHITE:MUTED,LEFT,56);
            c.slash(x+170,y-13,55,4,1,NAVY,1);
            c.slash(x+170,y-13,55*max(0,1-p.dashCooldown/p.dashPeriod),4,1,ICE,1);
        }
        c.slash(x-9,y+4,251,9,2,BLACK,.9f);
        c.slash(x-7,y+5,245*max(0,min(1,charge)),6,1,color,1);
        if(game.mode==PORT)c.slash(x+113,y+3,4,10,2,BLACK,1);
        if(game.other instanceof Whiteout alpine)
            snow.draw(c,alpine,camera.fieldOfView,panel.weapon(),zh);
        if(game.mode==DEPTHS)inventory(game.bell,c.right-38,y);
        float right=c.right-38,base=y-(game.mode==SNOW?56:game.mode==DEPTHS?87:0);
        c.slash(right-138,base-33,134,34,7,BLACK,.82f);
        c.text(MONO,String.valueOf(round(p.speed)),right-59,base-18,21,accent,RIGHT,64);
        c.text(LABEL,"M/S",right-12,base-15,14,WHITE,RIGHT,37);
    }

    private void inventory(Run run,float x,float y) {
        Chain b=run.chainMoves;
        Armory gear=b.weapons;
        boolean gun=gear.pistol(),blade=gear.blade();
        String title=gun?t("PISTOL","手枪"):blade?t("MOONBLADE","月刃"):t("FISTS","徒手");
        int hue=gun?(gear.loaded()?GOLD:RED):blade?MINT:WHITE;
        float pop=max(0,1-(run.ticks-gear.pickedAt)/20f);
        float left=x-246;
        c.slash(left,y-79,239,52,10,BLACK,.93f);
        c.slash(left-2,y-79,5+pop*9,52,10,hue,1);
        c.text(LABEL,title,left+21,y-54,23,hue,LEFT,gun?91:148);
        if(gun){
            int ammo=gear.hand().ammo();
            c.text(MONO,Catalog.number(ammo),x-25,y-55,29,ammo==0?RED:WHITE,RIGHT,62);
            for(int i=0;i<Weapon.CAPACITY;i++){
                int fill=i<ammo?hue:0x464052;
                c.slash(left+99+12*i,y-63,9,18,2,fill,1);
                c.slash(left+100+12*i,y-67,7,3,1,fill,1);
            }
        }else if(blade) {
            c.tri(x-87,y-47,x-28,y-65,x-55,y-48,MINT,1);
            c.tri(x-87,y-47,x-67,y-52,x-64,y-44,WHITE,1);
            c.line(x-96,y-43,x-79,y-50,4,GOLD,1);
        }else {
            for(int i=0;i<4;i++)
                c.slash(x-91+i*13,y-65+abs(1.5f-i)*2,11,i<3?20:16,4,i<3?WHITE:GOLD,1);
            c.line(x-96,y-39,x-50,y-39,3,RED,1);
        }
        String primary=blade?t("Cut","挥刀"):gun?(gear.loaded()?t("Fire","开枪"):t("Bash","砸击")):t("Punch","出拳");
        String secondary=gear.empty()?t("Kick / Hook","飞踢或钩索"):t("Throw","投掷");
        String keys=t("LMB  ","左键  ")+primary+t("    RMB  ","    右键  ")+secondary;
        c.slash(left-9,y-26,240,35,9,BLACK,.84f);
        c.text(LABEL,keys,left+107,y-9,15,WHITE,MID,220);
        if(b.last==null)return;
        int age=run.ticks-b.last.tick();
        if(age>77)return;
        String method=hitName(b.last.by(),zh);
        float slide=a.options.cameraMotion()*(max(0,1-age/8f)*24+max(0,(age-70)/7f)*70);
        float px=c.right-51+slide,py=c.top+234;
        float w=max(101,c.measure(LABEL,method,25)+44);
        c.slash(px-w-14,py+7,w+14,43,14,BLACK,.93f);
        c.slash(px-w-7,py,w,43,12,RED,1);
        c.text(LABEL,method,px-w*.5f,py+21,25,WHITE,MID,w-20);
        if(b.streak>=2){
            c.slash(px-w-63,py+1,53,42,11,GOLD,1);
            c.text(LABEL,"x"+b.streak,px-w-31,py+22,21,BLACK,MID,43);
        }
    }

    static String hitName(Chain.Finish finish,boolean zh){
        return switch(finish){
            case PUNCH -> zh?"重拳":"PUNCH";
            case BASH -> zh?"枪柄":"PISTOL WHIP";
            case HEAD -> zh?"碎面":"MASK BREAK";
            case KICK -> zh?"飞踢":"FLYING KICK";
            case STOMP -> zh?"踩杀":"STOMP";
            case CUT -> zh?"斩击":"SLASH";
            case KNIFE -> zh?"飞刀":"KNIFE THROW";
            case THROW -> zh?"掷枪":"GUN THROW";
            case DASH -> zh?"撞击":"RAM";
            case DEMON -> zh?"化魔":"FURY";
            case SHOT -> zh?"枪击":"SHOT";
        };
    }

    private void fullMap() {
        c.fill(BLACK,.61f);
        Trace other=!online && a.options.ghost && a.opponent()!=null?a.opponent().trace():null;
        if(game.mode==DEPTHS && game.bell.maze.terrain!=null){
            prisonMap(other);
            return;
        }
        c.rect(460,102,680,700,BLACK,.96f);
        map.draw(game,other,493,132,614,589,true,true);
        c.tri(549,734,540,754,558,754,WHITE,1);
        c.label(t("YOU","位置"),570,746,18,WHITE);
        if(game.mode==PORT){
            c.diamond(677,746,10,GOLD,1);
            c.label(t("GATE","计时门"),698,746,18,WHITE);
            c.slash(814,742,17,8,3,ICE,1);
            c.label(t("RAIL","磁轨"),844,746,18,WHITE);
            c.slash(956,742,17,8,3,0x4190b6,1);
            c.label(t("SIDE PATH","侧桥"),990,746,18,WHITE);
        } else {
            boolean forest=game.mode==SNOW;
            c.diamond(677,746,9,forest?ICE:MINT,1);
            c.label(forest?t("DOWN","已击落"):t("SEALS","封印"),698,746,18,WHITE);
            c.circle(822,746,9,3,forest?MINT:GOLD,1);
            c.label(forest?t("EXIT","出口"):t("BELL","钟门"),844,746,18,WHITE);
            c.diamond(968,746,9,RED,1);
            c.label(forest?t("DRONES","无人机"):t("ENEMIES","敌人"),990,746,18,WHITE);
        }
        mapFooter(other);
    }

    private void prisonMap(Trace other){
        Run run=game.bell;
        Terrain terrain=run.maze.terrain;
        boolean bridge=terrain.bridge(Maze.tile(p.x),Maze.tile(p.z));
        boolean high=p.y>=Terrain.DECK-.01f;
        String layer=bridge?(high?t("ON THE BRIDGE","桥面"):t("UNDER THE BRIDGE","桥底")):
                !p.grounded?t("AIRBORNE","空中"):high?t("UPPER LEVEL","上层"):
                p.y>.06f?t("RAMP","斜坡"):t("LOWER LEVEL","下层");
        c.slash(248,78,1082,740,22,BLACK,.97f);
        c.slash(271,78,1081,6,3,RED,1);
        map.draw(game,other,298,113,628,628,true,true);
        c.line(928,136,928,720,1,WellChart.STEEL,.36f);
        c.text(LABEL,game.title(zh),963,154,zh?36:43,WHITE,LEFT,207);
        c.text(MONO,"01",1280,154,26,RED,RIGHT,65);
        c.slash(956,193,326,52,8,high?WellChart.HIGH:WellChart.LOW,1);
        c.tri(987,206,976,227,998,227,WHITE,1);
        c.text(LABEL,layer,1013,219,19,WHITE,LEFT,178);
        c.text(MONO,(Math.round(p.y*10)/10f)+" M",1266,219,15,WHITE,RIGHT,80);
        float x=978;
        c.diamond(x,286,11,MINT,1);c.diamond(x,286,5,NAVY,1);
        mapKey(t("SEALS","青色封印"),286,MINT);
        c.text(MONO,run.count+" / "+run.taken.length,1279,286,18,MINT,RIGHT,80);
        c.circle(x,330,12,3,GOLD,1);
        mapKey(t("BELL GATE","钟门"),330,GOLD);
        WellChart.lock(c,x,374,34,2,true);
        mapKey(t("SEALS NEEDED","铁闸所需封印数"),374,WHITE);
        WellChart.boards(c,x,418,23);
        mapKey(t("BREAKABLE","可击碎的木障"),418,WHITE);
        c.line(963,450,1282,450,1,WellChart.STEEL,.5f);
        c.diamond(x,489,10,RED,1);
        mapKey(t("ENEMY","敌人"),489,WHITE);
        WellChart.weapon(c,x,532,23,true);
        mapKey(t("PISTOL","手枪"),532,WHITE);
        WellChart.weapon(c,x,575,23,false);
        mapKey(t("MOONBLADE","月刃"),575,WHITE);
        c.line(963,605,1282,605,1,WellChart.STEEL,.5f);
        c.rect(x-13,622,26,23,WellChart.HIGH,1);
        c.line(x-11,639,x,628,2.5f,WellChart.RAIL,1);
        c.line(x+11,639,x,628,2.5f,WellChart.RAIL,1);
        mapKey(t("UPPER LEVEL  /  UPHILL","上层与上坡方向"),634,WellChart.RAIL);
        c.rect(x-13,660,26,23,WellChart.LOW,1);
        mapKey(t("LOWER LEVEL","下层通道"),672,WHITE);
        c.circle(x,711,10,3,PLUM,1);
        c.text(LABEL,t("HOOK","吊环"),1013,711,20,PLUM,LEFT,93);
        for(int i=-1;i<=1;i++)c.rect(1134,709+i*7,26,3,PLUM,1);
        c.text(LABEL,t("SLIDE","滑铲"),1179,711,20,PLUM,LEFT,99);
        c.line(301,747,1281,747,1,WellChart.STEEL,.36f);
        mapFooter(other);
    }

    private void mapKey(String label,float y,int color) {
        c.text(LABEL,label,1013,y,zh?20:21,color,LEFT,255);
    }

    private void mapFooter(Trace other) {
        String key=a.options.keys.label(MAP);
        String close=zh?"松开 "+key+" 关闭":"Release "+key+" to close";
        String clock=a.practiceDone()?t("Practice over","练习结束"):a.waitingForPractice()?t("Practice paused","练习暂停"):
                (online?a.online.elapsed()<0:ready)?t("Clock not started","尚未计时"):t("Clock is live","计时继续");
        if(other!=null) {
            c.line(508,778,547,778,4,CourseChart.REFERENCE,1);
            c.circle(528,778,7,3,CourseChart.REFERENCE,1);
            c.text(LABEL,t("GHOST","幽灵"),565,778,17,CourseChart.REFERENCE,LEFT,96);
        }
        c.centre(close+"    ·    "+clock,other==null?800:880,778,16,GOLD);
    }

    private void crosshair(){
        boolean aim=game.bell!=null && game.bell.aim(false)!=null;
        int rgb=aim?accent:WHITE;
        float gap=game.mode==PORT?5:7;
        // Even-sized windows put the centre between pixels. A thinner line
        // or smaller diamond can miss the pixel centres on both sides.
        float stroke=c.atLeastPixels(2.2f,1.1f), border=c.atLeastPixels(5,3.1f);
        for(int i=0;i<4;i++) {
            float x=(i==0?1:i==1?-1:0),y=(i==2?1:i==3?-1:0);
            float len=(game.mode==PORT?4:7);
            c.line(800+x*gap,450+y*gap,800+x*(gap+len),450+y*(gap+len),border,BLACK,.92f);
            c.line(800+x*gap,450+y*gap,800+x*(gap+len),450+y*(gap+len),stroke,rgb,1);
            if(hit>0 && game.mode!=PORT){
                float tx=i<2?-1:1,ty=(i&1)==0?1:-1;
                float r=9+hit*25;
                c.line(800+tx*r,450+ty*r,800+tx*(r+10),450+ty*(r+10),6,BLACK,1);
                c.line(800+tx*r,450+ty*r,800+tx*(r+10),450+ty*(r+10),3,impact>0?GOLD:WHITE,1);
            }
        }
        c.diamond(800,450,c.atLeastPixels(4,2.1f),BLACK,1);
        c.diamond(800,450,c.atLeastPixels(2.1f,1.1f),rgb,1);
        if(damage>0 && p.dist(hitX,hitZ)>.3f) {
            double angle=atan2(hitX-p.x,p.z-hitZ)-p.yaw;
            float dx=(float)sin(angle),dy=(float)-cos(angle);
            c.tri(800+dx*112,450+dy*112,800+dx*97+dy*12,450+dy*97-dx*12,
                    800+dx*97-dy*12,450+dy*97+dx*12,RED,min(1,damage*6));
        }
    }

    private boolean project(float x,float y,float z){
        if((x-camera.position.x)*camera.direction.x+(y-camera.position.y)*camera.direction.y+
                (z-camera.position.z)*camera.direction.z<.08f)return false;
        projection.set(x,y,z).prj(camera.combined);
        projection.x=800+projection.x*c.span*.5f;
        projection.y=450-projection.y*c.height*.5f;
        return true;
    }

    private void rope(){
        if(project(p.pullX,p.pullY,p.pullZ)){
            float x=800-c.span*.18f,y=450+c.height*.22f;
            c.line(x,y,projection.x,projection.y,6,BLACK,.94f);
            c.line(x,y,projection.x,projection.y,2,GOLD,.98f);
        }
    }

    private void targets(){
        if(game.bell!=null){
            Run run=game.bell;
            Maze.Point point=run.nav.nearest(run);
            if(point==null)return;
            int next=run.nav.hint(point,p);
            float x=point.x(),z=point.z();
            boolean turn=next>=0 && next!=run.nav.index(x,z);
            if(turn) {x=Maze.center(next%run.maze.width);z=Maze.center(run.nav.row(next));}
            marker(x,turn?run.nav.hintY(next):run.maze.deck(point)+3.15f,z,run.open()?GOLD:ICE,true,turn);
        } else {
            boolean first=true;
            for(Alternative.Marker m:game.other.guideMarkers()) {
                if(m.bearingOnly()) bearing(m);
                else marker(m.x(),m.y(),m.z(),m.rgb(),first,false);
                first=false;
            }
        }
    }

    /** A hidden drone gives a direction, never a solid target over cover.
     * Keep the middle clear for the aiming reticle and low-beam arrows. */
    private void bearing(Alternative.Marker m) {
        float angle=(float)IEEEremainder(atan2(m.x()-p.x,p.z-m.z())-p.yaw,2*PI);
        float halfFov=(float)atan(tan(toRadians(camera.fieldOfView*.5f))*c.span/c.height);
        float y=c.bottom-(ready?210:108);
        c.slash(656,y-9,280,18,8,BLACK,.83f);
        c.line(682,y,918,y,2,MUTED,.9f);
        for(int i=-2;i<=2;i++) {
            float height=i==0?12:7;
            c.rect(799+i*59,y-height*.5f,2,height,WHITE,.9f);
        }
        if(abs(angle)>=halfFov) {
            boolean right=angle>=0;
            float x=right?924:676;
            c.arrow(x,y,15,right,BLACK);
            c.arrow(x,y,10,right,m.rgb());
        } else {
            float x=800+angle/halfFov*118;
            c.diamond(x,y,15,BLACK,.95f);
            c.diamond(x,y,11,m.rgb(),1);
            c.diamond(x,y,6,BLACK,1);
        }
    }

    private void marker(float x,float y,float z,int color,boolean first,boolean turn) {
        boolean front=project(x,y,z);
        float px=projection.x,py=projection.y;
        if(!front || px<c.left+53||px>c.right-53||py<c.top+98||py>c.bottom-140) {
            if(!first) return;
            double angle=IEEEremainder(atan2(x-p.x,p.z-z)-p.yaw,2*PI);
            boolean right=angle>=0;
            // Once the crossbar leaves the top of the view, the turn sign
            // takes over. An arrow to the gate centre can point the other way.
            if(game.mode==PORT && front && py<c.top+98 && p.dist(x,z)<6 && abs(angle)<PI*.5)return;
            if(front && abs(angle)<.36 && p.dist(x,z)<10) return;
            // Looking above or below a target should never tell the player to turn right.
            if(front && px>=c.left+53 && px<=c.right-53){
                boolean up=py<c.top+98;
                float u=max(c.left+345,min(c.right-345,px));
                float v=up?c.top+114:c.bottom-(ready?264:210);
                verticalArrow(u,v,17,up,BLACK);
                verticalArrow(u,v,11,up,color);
                return;
            }
            float line=right?c.right-55:c.left+55;
            c.arrow(line,450,17,right,BLACK);
            c.arrow(line,450,11,right,color);
            return;
        }
        if(hypot(px-800,py-450)<44)py=391;
        if(turn){
            c.diamond(px,py,12,BLACK,.76f);
            c.diamond(px,py,8,color,.95f);
            c.diamond(px,py,4,BLACK,.92f);
        } else {
            c.tri(px-10,py-11,px+10,py-11,px,py+2,BLACK,.92f);
            c.tri(px-6,py-9,px+6,py-9,px,py-1,color,1);
        }
        if(first && !turn && p.dist(x,z)>4) {
            c.slash(px-26,py-34,48,20,4,BLACK,.8f);
            c.text(LABEL,round(p.dist(x,z))+" M",px,py-24,12,color,MID,43);
        }
    }

    private void verticalArrow(float x,float y,float r,boolean up,int color){
        float sign=up?-1:1;
        c.quad(x-r,y-r*sign,x-r,y,x,y+r*sign,x,y,color,1);
        c.quad(x+r,y-r*sign,x+r,y,x,y+r*sign,x,y,color,1);
    }
}
