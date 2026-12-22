package bell;

import bell.game.Aim;
import bell.game.Run;
import bell.ui.Canvas;
import bell.ui.Hud;
import bell.workshop.Draft;
import bell.workshop.RoutePlan;
import bell.workshop.Challenges;

import java.util.ArrayList;
import java.util.List;

import static bell.Catalog.*;
import static bell.Cutline.Page.*;
import static bell.KeyLayout.Action.*;
import static bell.Workshop.*;
import static bell.WorkshopRace.Mode.*;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static java.lang.Math.*;

/** Layout, drawing and hit rectangles share the campaign's 1600 x 900 design space. */
final class WorkshopUi implements Hud.Advice {
    static final int VIEW_X=1143, VIEW_Y=125, VIEW_W=424, VIEW_H=239;
    private static final int SLATE=0x242739, INK=0x151623, CORAL=0xff6543, GRAY=0x444858;
    private static final String[] NAMES={"Twin courts","Pine alleys","Market grid","Furnace ring","Terraces","Pinwheel"};
    private static final String[] NAMES_ZH={"双院回廊","雪竹错巷","灯市格街","炉心环道","花吹阶庭","日蚀风车"};
    private static final String[] COMPASS={"N","E","S","W"};
    private final Workshop a;
    private final Canvas c;
    private final MapBoard map;
    final ReviewPanel review;
    private final List<Hit> buttons=new ArrayList<>(56);
    private boolean interactive;
    private record Hit(int action,float x,float y,float w,float h){
        boolean contains(float px,float py){return px>=x&&py>=y&&px<x+w&&py<y+h;}
    }

    WorkshopUi(Workshop app,Canvas c,MapBoard map){
        a=app;
        this.c=c;
        this.map=map;
        review=new ReviewPanel(app,c,map,this);
    }

    void clear(){buttons.clear();}
    int at(float x,float y){
        for(Hit button:buttons)if(button.contains(x,y))return button.action;
        return -1;
    }
    boolean hit(int id,float x,float y,float w,float h){
        if(!interactive || id<0)return false;
        Hit b=new Hit(id,x,y,w,h);
        buttons.add(b);
        return b.contains(a.mx,a.my);
    }
    private String t(String en,String zh){return a.t(en,zh);}
    String name(){
        return switch(Challenges.find(a.slot.source())){
            case 0 -> t("Keyhole","钥匙孔");
            case 1 -> t("Fork","岔路");
            case 2 -> t("Skyline","天际线");
            default -> (a.options.zh?NAMES_ZH:NAMES)[a.slot.index];
        };
    }

    String tag(WorkshopRace.Source kind){
        if(kind==null)return t("Guide","示范");
        return switch(kind){
            case AUTO -> t("Guide","示范");
            case EXPERT -> t("Expert","高手");
            case GUEST -> t("Rival","对手");
            case LATEST -> t("Yours","本局");
        };
    }

    void logo(float x,float y,float h){
        for(int i=0;i<3;i++)c.slash(x+i*h*.27f,y-h*.49f,h*.17f,h*.98f,h*.32f,ACCENTS[i],1);
        c.title("CUTLINE",x+h*1.16f,y,h,WHITE);
    }

    void control(int id,String label,float x,float y,float w,float h,boolean active){
        boolean hot=hit(id,x,y,w,h);
        c.rect(x,y,w,h,active?CORAL:hot?WHITE:SLATE);
        c.text(LABEL,label,x+w*.5f,y+h*.5f,18,id<0?0x888998:hot||active?BLACK:WHITE,MID,w-12);
    }

    void command(int id,String key,String label,float x,float y,float w,float h,int color){
        boolean hot=hit(id,x,y,w,h);
        boolean main=color!=SLATE;
        c.rect(x,y,w,h,hot?WHITE:color);
        int ink=hot||main?BLACK:WHITE;
        float kw=key.length()>2?78:40;
        c.rect(x+10,y+9,kw,h-18,hot||main?BLACK:INK);
        c.text(MONO,key,x+10+kw*.5f,y+h*.5f,16,hot?WHITE:main?color:WHITE,MID,kw-10);
        c.text(LABEL,label,x+kw+24,y+h*.5f,main?26:19,ink,LEFT,w-kw-41);
    }

    private void header(){
        logo(32,56,47);
        c.slash(295,32,198,48,10,CORAL,1);
        c.text(LABEL,t("MAZE WORKSHOP","迷宫工坊"),400,56,24,BLACK,MID,173);
        for(int i=0;i<6;i++){
            int x=544+i*72;
            boolean hot=hit(SLOT+i,x,28,68,56), selected=i==a.level;
            c.slash(x,28,59,56,10,hot?WHITE:selected?CORAL:SLATE,1);
            c.text(MONO,number(i+1),x+34,56,20,hot||selected?BLACK:MUTED,MID,48);
        }
        control(Workshop.INFO,"F1  "+t("Help","帮助"),1016,31,124,49,false);
        control(SILENCE,"M  "+(a.muted?t("Muted","静音"):t("Sound","音效")),1150,31,135,49,false);
        control(LANG,t("L  中文","L  ENGLISH"),1295,31,137,49,false);
        control(Workshop.EXIT,t("Esc   Exit","Esc   退出"),1442,31,125,49,false);
        c.rect(32,104,1535,2,GRAY);
    }

    void board(){
        interactive=a.page==HOME || a.page==REPLAY;
        c.fill(BLACK,1);
        c.grain(0x83899f,.075f);
        header();
        palette();
        map.draw(a.slot,a.routeMode,a.brush,a.clock,interactive);
        routeChoices();
        sidebar();
        footer();
    }

    private void palette(){
        c.text(LABEL,t("TOOLS","编辑工具"),33,147,23,WHITE,LEFT,158);
        c.text(MONO,"[   ]",290,147,16,MUTED,RIGHT,98);
        for(int i=0;i<MapBoard.TOOLS.length();i++){
            char tile=MapBoard.TOOLS.charAt(i);
            int x=32+(i%2)*133,y=177+(i/2)*56;
            boolean hot=hit(TILE+i,x,y,126,49), selected=i==a.brush;
            c.rect(x,y,126,49,selected?CORAL:hot?GRAY:SLATE);
            if(selected)c.rect(x+7,y+7,35,35,BLACK);
            map.glyph(tile,x+24.5f,y+24.5f,29,true);
            c.text(LABEL,MapBoard.name(tile,a.options.zh),x+51,y+24.5f,18,selected?BLACK:WHITE,LEFT,70);
        }
        Draft draft=a.slot.draft;
        control(draft.canUndo()?UNDO:-1,t("Z   Undo","Z   撤销"),32,573,126,45,false);
        control(draft.canRedo()?REDO:-1,t("Y   Redo","Y   重做"),165,573,126,45,false);
        c.rect(32,636,259,2,GRAY);
        command(RANDOM,"N",t("New maze","生成新图"),32,648,259,41,SLATE);
        command(ORIGINAL,"B",t("Campaign map","载入原关"),32,695,259,41,SLATE);
        command(RESTORE,"Home",t("Starter","恢复初始图"),32,742,259,41,SLATE);
        command(GALLERY,"J",t("Challenges","挑战书"),32,789,259,41,GOLD);
    }

    private void routeChoices(){
        var slot=a.slot;
        int y=783;
        int x=314,w=230;
        routeButton(WALK,slot.walk,t("Walk","步行"),x,y,w,ICE,a.routeMode==1);
        routeButton(OPEN,slot.open,t("Break planks","破障后"),x+w+9,y,w,GOLD,a.routeMode==2);
        String detail;
        int color=MUTED;
        if(slot.open.steps()<0){
            color=CORAL;
            detail=t("No walk. Try the hook.","步行不通，可试钩索");
        }else if(slot.walk.steps()<0){
            color=GOLD;
            detail=t("Break a barrier to walk through","破障后可步行通过");
        }else{
            int diff=slot.walk.steps()-slot.open.steps();
            if(diff>0)color=MINT;
            detail=diff>0?t("Save "+diff+" cells   /   "+diff*4+" m","节省 "+diff+" 格   /   "+diff*4+" 米"):
                    t("Same walking distance","步行距离相同");
        }
        c.text(LABEL,detail,1117,806,19,color,RIGHT,308);
    }

    private void routeButton(int action,RoutePlan plan,String label,int x,int y,int w,int colour,boolean selected){
        boolean hot=hit(action,x,y,w,46);
        c.rect(x,y,w,46,selected?colour:hot?GRAY:SLATE);
        String total=plan.steps()<0?"--":Integer.toString(plan.steps());
        c.text(LABEL,label,x+14,y+23,18,selected?BLACK:WHITE,LEFT,w*.55f);
        c.text(MONO,total,x+w-17,y+23,19,selected?BLACK:colour,RIGHT,w*.34f);
    }

    private void sidebar(){
        var slot=a.slot;
        Draft d=slot.draft;
        int x=VIEW_X,w=VIEW_W;
        c.text(TITLE,name(),x,408,37,WHITE,LEFT,252);
        c.text(MONO,d.width()+" x "+d.height(),x+w,409,17,MUTED,RIGHT,145);
        c.rect(x,450,w,2,GRAY);
        String seals=t("Seals","封印")+"  "+d.count('S')+" / 8";
        String enemies=t("Enemies","敌人")+"  "+(d.count('H')+d.count('W'));
        c.text(LABEL,seals,x,480,19,ICE,LEFT,200);
        c.text(LABEL,enemies,x+w,480,19,CORAL,RIGHT,190);
        var best=slot.best();
        boolean local=best!=null&&!slot.scoreSaved();
        c.text(LABEL,local?t("Best in memory","最佳仅在内存"):t("Personal best","个人最佳"),
                x,525,18,local?GOLD:WHITE,LEFT,204);
        c.text(MONO,best==null?"--:--.---":time(best.time()),x+w,525,18,WHITE,RIGHT,218);
        boolean ready=a.race.route!=null;
        boolean hot=hit(ready?INSPECT:-1,x,546,w,46);
        c.rect(x,546,w,46,hot?GOLD:SLATE);
        String label=tag(a.race.source);
        String guide=ready?time(a.race.route.ticks()/(double)Run.HZ):
                a.race.planning()?t("Planning...","正在计算"):t("No guide","暂无示范");
        c.text(LABEL,t("I    Review  ","I    复盘")+label,x+14,569,18,hot?BLACK:ready?WHITE:MUTED,LEFT,203);
        c.text(MONO,guide,x+w-14,569,18,hot?BLACK:ready?GOLD:MUTED,RIGHT,195);
        command(TEST,"ENTER",t("PLAY MAP","亲自试跑"),x,610,w,68,CORAL);
        control(ready?GUIDE:-1,t("V    Watch  ","V    看")+label,x,688,207,55,false);
        control(ready?CHALLENGE:-1,t("G    Race  ","G    挑战")+label,x+217,688,207,55,false);
        control(EXPORT,t("X    Export map","X    导出地图"),x,777,207,52,false);
        control(FOLDER,t("O    Open folder","O    打开目录"),x+217,777,207,52,false);
    }

    private void footer(){
        c.rect(32,846,1535,2,GRAY);
        if(a.noticeTime>0){
            c.text(LABEL,a.notice,34,873,17,GOLD,LEFT,1515);
            return;
        }
        String text=t("LMB  Paint      RMB  Erase      MMB  Pick      TAB  Route      Drop .txt / .maze / .mazerun",
                "左键绘制      右键擦除      中键取样      Tab 切换路线      可拖入 .txt / .maze / .mazerun");
        c.text(LABEL,text,34,873,16,MUTED,LEFT,972);
        if(map.inside){
            char tile=a.slot.draft.at(map.col,map.row);
            c.text(MONO,tile+"   "+map.col+", "+map.row,1120,873,15,WHITE,RIGHT,167);
        }
        int color=MINT;
        String state=switch(a.slot.storage()){
            case READY -> t("Starter","初始图");
            case STORED -> t("Saved","已保存");
            case DIRTY -> t("Editing","编辑中");
            case UNWRITABLE -> t("Export with X","未保存，按 X 导出");
            case CONFLICT -> t("Conflict. X to export","地图已变更，按 X 导出");
            case UNREADABLE -> t("Read error. X to export","读图失败，按 X 导出");
        };
        if(a.slot.atRisk()&&!a.dragging)color=CORAL;
        c.text(MONO,a.slot.code(),1153,873,15,MUTED,LEFT,113);
        c.text(LABEL,state,1566,873,17,color,RIGHT,288);
    }

    void preview(){
        int x=VIEW_X,y=VIEW_Y,w=VIEW_W,h=VIEW_H;
        boolean hot=hit(CAMERA,x,y,w,h);
        if(a.rebuilding||a.dragging)c.rect(x,y,w,h,BLACK,.54f);
        c.slash(x,y,131,36,8,BLACK,.96f);
        c.text(LABEL,t("PREVIEW","出生预览"),x+13,y+18,15,WHITE,LEFT,119);
        c.rect(x+w-80,y,80,36,hot?WHITE:GOLD);
        c.text(MONO,"T  "+COMPASS[a.direction],x+w-40,y+18,14,BLACK,MID,72);
        if(a.rebuilding||a.dragging)c.text(LABEL,t("UPDATING VIEW","更新预览"),x+w/2f,y+h/2f,20,WHITE,MID,319);
        if(hot)c.rect(x,y+h-4,w,4,GOLD);
    }

    @Override public String opening(){
        var goal=a.race.goal;
        if(goal==null || goal.id<0)return null;
        KeyLayout keys=a.options.keys;
        var p=a.game.player;
        if(goal.id!=1 && (abs(p.yaw)>.02f || abs(p.pitch)>.02f))
            return keys.label(RETRY)+t("    Reset your aim to try the opening move","    回到开局视角，试试双键起步");
        return switch(goal.id){
            case 0 -> t("Hold ","按住 ")+keys.label(DASH)+" + "+keys.label(PRIMARY)
                    +t("    Face forward, no movement keys","    保持朝向，不按方向键");
            case 1 -> firstSeal()+keys.label(SECONDARY)
                    +t("  Hook    ","  钩索    ")+keys.label(TURN_AROUND)+t("  Turn around","  掉头");
            default -> keys.label(RUN_FORWARD)+t("  Run    ","  前进    ")+keys.label(SECONDARY)
                    +t("  Hook both rings    ","  钩两枚高环    ")+keys.label(SPECIAL)
                    +t("  Transform after two seals","  两枚封印后化魔");
        };
    }

    private String firstSeal(){
        boolean left=a.maps.goals.have(2), right=a.maps.goals.have(4);
        if(left==right)return t("Aim left or right    ","向左或向右瞄准    ");
        return left?t("Right seal first    ","先拿右边封印    "):t("Left seal first    ","先拿左边封印    ");
    }

    @Override public boolean watching(){return a.race.mode==WorkshopRace.Mode.DEMO;}

    @Override public boolean showWalkingRoute(){
        if(watching())return false;
        var goal=a.race.goal;
        if(goal==null || goal.id<0)return true;
        if(a.game.state()==Run.State.READY)return false;
        if(goal.id==0)return !goal.onlyDashAndFire;
        if(goal.id!=2)return true;
        // Skyline's on-foot detours go around the two aerial shortcuts and the breakable gates.
        // Resume normal navigation if the runner misses a ring or takes a side lane.
        Run run=a.game.bell;
        var p=run.player;
        if(abs(p.x-run.maze.start.x())>=2 || abs(p.yaw)>.45f)return true;
        return p.grounded && p.pull<=0 && run.aim(true)==null && !p.powered() && p.charge<1;
    }

    @Override public Aim.Hint allowed(Aim.Hint action){
        var goal=a.race.goal;
        if(goal==null)return action;
        // A hook forfeits Keyhole. Firing forfeits Skyline.
        if(goal.id==0)return switch(action){
            case BREAK, BREAK_OR_HOOK -> Aim.Hint.BREAK;
            default -> Aim.Hint.NONE;
        };
        if(goal.id==2)return switch(action){
            case BREAK -> Aim.Hint.NONE;
            case BREAK_OR_HOOK -> Aim.Hint.HOOK;
            default -> action;
        };
        return action;
    }

    private record KeyCap(int bit,KeyLayout.Action action,int ink){}
    private static final KeyCap[] CAPS={
            new KeyCap(WorkshopReview.FORWARD,RUN_FORWARD,ICE),new KeyCap(WorkshopReview.LEFT,STRAFE_LEFT,ICE),
            new KeyCap(WorkshopReview.BACK,RUN_BACK,ICE),new KeyCap(WorkshopReview.RIGHT,STRAFE_RIGHT,ICE),
            new KeyCap(WorkshopReview.JUMP,JUMP,ICE),new KeyCap(WorkshopReview.FIRE,PRIMARY,GOLD),
            new KeyCap(WorkshopReview.HOOK,SECONDARY,GOLD),new KeyCap(WorkshopReview.POWER,SPECIAL,CORAL),
            new KeyCap(WorkshopReview.DASH,DASH,MINT),new KeyCap(WorkshopReview.SLIDE,SLIDE,MINT),
            new KeyCap(WorkshopReview.TURN,TURN_AROUND,PLUM)
    };

    private void demoInputs(){
        float y=c.top+108;
        c.slash(c.right-231,y,220,32,7,BLACK,.92f);
        c.text(LABEL,tag(a.race.source),c.right-211,y+16,16,GOLD,LEFT,93);
        c.text(MONO,"#"+a.game.bell.ticks,c.right-26,y+16,15,WHITE,RIGHT,84);
        int position=0;
        // Pack from the right edge, keeping movement to the left of action keys.
        for(int i=CAPS.length-1;i>=0;i--){
            KeyCap cap=CAPS[i];
            if(!a.race.recent(cap.bit))continue;
            boolean held=(a.race.demoKeys&cap.bit)!=0;
            float x=c.right-74-(position%5)*63,v=y+38+(position/5)*36;
            c.rect(x-2,v-2,62,35,BLACK);
            c.rect(x,v,58,31,held?cap.ink:SLATE);
            c.text(MONO,a.options.keys.label(cap.action),x+29,v+15,15,held?BLACK:cap.ink,MID,52);
            position++;
        }
    }

    void inRace(){
        boolean demo=a.race.mode==WorkshopRace.Mode.DEMO;
        boolean ready=a.game.state()==Run.State.READY;
        float x=c.right-348,y=c.top+22;
        c.slash(x,y,340,47,10,BLACK,.98f);
        c.text(LABEL,t("WORKSHOP","工坊")+"   "+number(a.level+1)+"   /   "+name(),c.right-26,
                y+23,21,WHITE,RIGHT,289);
        if(demo){
            c.rect(c.right-304,c.top+69,304,24,BLACK);
            c.text(LABEL,KeyLayout.name(a.menuRetry())+t("  Replay     Esc  Pause","  重播     Esc  暂停"),
                    c.right-31,c.top+82,14,WHITE,RIGHT,269);
            if(!a.tab)demoInputs();
        }
        if(a.opponent()==null){
            c.slash(c.left-18,c.top+85,239,33,8,BLACK,1);
            c.text(MONO,a.slot.code(),c.left+30,c.top+102,15,GOLD,LEFT,148);
        }else if(a.race.mode==CHASE || a.race.mode==DRILL){
            c.rect(c.left,c.top+86,92,31,BLACK,.97f);
            c.text(LABEL,tag(a.race.source),c.left+32,c.top+102,14,GOLD,LEFT,53);
        }
        if(a.tab)return;
        if(a.race.goal!=null && a.race.goal.id>=0){
            var goal=a.race.goal;
            String task=switch(goal.id){
                case 0 -> t("Dash + fire only","只用冲刺和射击");
                case 1 -> t("Both orders under 4.808 s","两种顺序跑进 4.808 秒");
                default -> t("No shots   /   Guards ","不开枪   /   守卫 ")+a.game.bell.kills+" / 2";
            };
            boolean missed=goal.id==0 && !goal.onlyDashAndFire ||
                    goal.id==1 && a.game.time()>=577./Run.HZ || goal.id==2 && a.game.bell.shots>0;
            c.slash(c.right-312,c.top+108,302,35,7,BLACK,.88f);
            c.text(LABEL,task,c.right-28,c.top+125,17,missed?CORAL:GOLD,RIGHT,262);
        }
        float foot=c.bottom-(ready && !demo?238:99);
        if(demo){
            c.slash(530,foot,544,54,11,BLACK,.98f);
            c.text(LABEL,t("Space  Pause     I  Inputs     G  Race     Backspace  Edit",
                    "空格暂停    I 复盘    G 竞速    退格编辑"),807,foot+27,19,GOLD,MID,516);
        }else if(a.race.mode==DRILL){
            c.slash(505,foot,590,56,11,BLACK,.98f);
            String text=a.race.waiting?t("Take over     Move to start","接手练习    移动或使用能力开始"):
                    t("Practice    Backspace to review","练习中    退格回到复盘");
            c.text(LABEL,text+"     "+time(a.race.drillStart/(double)Run.HZ),805,foot+28,20,MINT,MID,551);
        }
    }

    void dialog(){
        if(a.page==PLAY || a.page==HOME || a.page==REPLAY)return;
        clear();
        interactive=true;
        c.fill(BLACK,.74f);
        if(a.page==HELP){help();return;}
        c.rect(376,195,848,510,INK);
        c.rect(376,195,848,7,CORAL);
        c.poster(0,941,202,282,503,0,.655f,.73f);
        c.gradient(941,202,146,503,INK,1,0,false);
        c.text(MONO,"WORKSHOP   /   "+number(a.level+1)+"    "+a.slot.code(),423,252,18,CORAL,LEFT,474);
        boolean drill=a.race.mode==DRILL;
        String back=drill?t("Return to review","返回复盘"):t("Edit map","返回编辑");
        if(a.page==PAUSE){
            heading(t("PAUSED","暂停"));
            c.text(MONO,time(a.game.time()),425,391,27,WHITE,LEFT,425);
            command(GO,"ENTER",t("Resume","继续"),423,445,463,64,CORAL);
            command(AGAIN,KeyLayout.name(a.menuRetry()),t("Restart","重试"),423,521,463,58,SLATE);
            command(EDIT,"ESC",back,423,591,463,57,SLATE);
        }else if(a.page==RESULTS){
            boolean demo=a.race.mode==WorkshopRace.Mode.DEMO, won=a.game.state()==Run.State.CLEARED;
            heading(drill?t("PRACTICE","接手练习"):demo?tag(a.race.source):!won?t("CAUGHT","失手"):a.race.record?t("NEW BEST","个人最佳"):t("CLEARED","过关"));
            c.text(MONO,time(a.game.time()),425,397,32,GOLD,LEFT,456);
            String result=demo?t("Guide runs do not set records","示范不写入个人纪录"):
                    won?t("Seals","封印")+"   "+a.game.bell.count:
                            t("Try a different route","换一条路线试试");
            if(won&&!demo&&a.race.opponent!=null)result=t("Difference   ","本次差值   ")+diff(a.game.time()-a.race.opponent.time())+" s";
            if(!demo && !drill && won && !a.slot.scoreSaved())result=t("Best kept in memory only","最佳纪录仅在内存中保留");
            var goal=a.race.goal;
            boolean challenge=goal!=null && goal.id>=0 && won;
            c.text(LABEL,result,425,challenge?436:455,18,WHITE,LEFT,479);
            if(challenge){
                String mark=switch(goal.award){
                    case 1 -> t("Goal met    Dash + fire","已完成    冲刺和射击");
                    case 2 -> t("Left first    Under 4.808 s","左边优先    跑进 4.808 秒");
                    case 4 -> t("Right first    Under 4.808 s","右边优先    跑进 4.808 秒");
                    case 8 -> t("Goal met    Both guards, no shots","已完成    不开枪撞倒两名守卫");
                    default -> t("Goal missed    Retry to try again","已过关，挑战目标还未达成");
                };
                if(goal.award!=0 && !goal.saved)mark+=t("    Unsaved","    未保存");
                c.text(LABEL,mark,425,468,18,goal.award==0?GOLD:MINT,LEFT,484);
            }
            command(demo?CHALLENGE:AGAIN,"ENTER",demo?t("Race ","挑战")+tag(a.race.source):t("Race again","再跑一次"),423,495,463,59,CORAL);
            command(EDIT,"ESC",back,423,562,463,55,SLATE);
            if(a.race.completed!=null){
                control(INSPECT,t("I    Review","I    复盘本局"),423,625,224,48,false);
                control(EXPORT_RUN,t("X    Export race","X    导出挑战"),656,625,230,48,false);
            }else if(won && !demo && !drill)c.text(LABEL,t("No replay. Time gap or run over 3 minutes.",
                    "录像超出三分钟或有计时中断，无法导出。"),423,650,17,MUTED,LEFT,523);
            if(a.noticeTime>0){
                c.rect(376,714,848,59,INK);
                c.text(LABEL,a.notice,401,743,17,GOLD,LEFT,795);
            }
        }else{
            boolean quit=a.page==QUIT;
            int risk=a.maps.risk();
            boolean rival=a.incoming!=null, same=a.sameLayout();
            heading(quit?t("EXIT?","退出工坊？"):rival?t("RIVAL","导入挑战？"):t("IMPORT?","导入地图？"));
            String line=quit?risk<0?t("Your drafts are safe.","改动已保存或导出。"):
                    t("Unsaved slots","未保存的槽位")+riskList():
                    rival?(same?t("Race in slot ","挑战槽位 "):t("Replace slot ","替换槽位 "))+
                            number(a.incoming.slot()+1)+"     /     "+time(a.incoming.ticks()/(double)Run.HZ):
                            same?t("Switch to the expert route?","切换到高手路线？"):t("Replace the current layout?","替换当前布局？");
            c.text(LABEL,line,425,400,20,risk>=0&&quit?CORAL:WHITE,LEFT,482);
            c.text(LABEL,quit?risk<0?t("Return any time to keep building.","下次可从当前布局继续。"):
                    a.maps.unsavedScores()?t("Unsaved times will be lost. X exports maps.","退出会丢失未写入的纪录。按 X 可导出地图。"):
                    t("Return to each slot and press X to export.","可返回这些槽位，逐张按 X 导出。"):
                    same?t("Same layout. Your map will stay as it is.","布局相同，地图保持不变。"):
                    t("Z restores your previous map.","可按 Z 撤销，找回原图。"),425,443,18,MUTED,LEFT,484);
            command(YES,"ENTER",quit?t("Exit","退出"):rival?t("Take challenge","接受挑战"):t("Import map","确认导入"),423,508,463,64,CORAL);
            command(Workshop.BACK,"ESC",t("Cancel","取消"),423,590,463,58,SLATE);
        }
    }

    private void heading(String text){c.text(TITLE,text,421,329,66,WHITE,LEFT,493);}

    private String riskList(){
        StringBuilder result=new StringBuilder();
        int mask=a.maps.riskMask();
        for(int i=0;i<6;i++)if((mask&(1<<i))!=0)result.append("  ").append(number(i+1));
        return result.toString();
    }

    private void help(){
        c.rect(163,74,1274,752,INK);
        c.rect(163,74,1274,7,CORAL);
        c.text(TITLE,t("MAZE WORKSHOP","迷宫工坊"),214,149,58,WHITE,LEFT,817);
        c.text(MONO,"CUTLINE   /   01 - 06",1375,149,16,CORAL,RIGHT,369);
        c.rect(215,211,1164,2,GRAY);
        row(0,"1 - 6",t("Select a layout. Every slot is saved separately.","切换地图。每个槽位独立保存。"));
        row(1,t("Mouse","鼠标"),t("Left paints, right erases, middle picks a tile.","左键绘制，右键擦除，中键取样。"));
        row(2,"Z  /  Y",t("Undo or redo a whole stroke. Keep one seal.","整笔撤销或重做。至少保留一枚封印。"));
        row(3,"TAB",t("Compare four-way walks with or without breaking planks.","比较四向步行路线和打碎木障后的路线。"));
        row(4,"N  /  B",t("Generate a new layout or load a campaign template.","生成新图或载入正式关卡的副本。"));
        row(5,"HOME",t("Restore the starter. Move a start or bell with its tool.","恢复初始图。用起点或钟门工具移动标记。"));
        row(6,"X  /  O",t("Export a text map or open the export folder.","导出文本地图或打开导出目录。"));
        row(7,"ENTER",t("Race. Break all seals and enter the gold bell gate.","试跑。击破全部青色封印，再进入金色钟门。"));
        row(8,"V  /  G",t("Watch or race a guide if a simulation finishes.","模拟通过后，可观看或挑战示范。"));
        var keys=a.options.keys;
        row(9,keys.label(KeyLayout.Action.PRIMARY)+" / "+keys.label(KeyLayout.Action.SECONDARY),
                keys.hint(t("In a race, fire or hook. E transforms when charged.",
                "试跑中射击或钩索。蓄满按 E 化魔。"),a.options.zh));
        row(10,"ESC",t("Pause. Esc again returns to the editor.","暂停试跑。再按一次回到编辑器。"));
        row(11,"F11  /  L",t("Switch fullscreen or change language.","切换全屏或语言。"));
        row(12,"T",t("Turn the preview. Races always start facing north.","转动预览。试跑时始终面朝北方。"));
        row(13,keys.label(KeyLayout.Action.RETRY),t("Retry a race. Backspace returns to the editor.","重试本局。退格键直接回到编辑器。"));
        c.rect(215,652,1164,2,GRAY);
        c.text(LABEL,t("J   Challenges      I   Review a race      B   Take over during review      X   Export the race",
                "J 挑战书       I 复盘       复盘中按 B 接手练习，按 X 导出挑战"),216,686,18,GOLD,LEFT,787);
        c.text(LABEL,t("Drop a .txt or .maze map or a .mazerun challenge onto the editor.",
                "可拖入 .txt 或 .maze 地图，也可拖入 .mazerun 挑战。"),216,725,18,WHITE,LEFT,786);
        c.text(LABEL,t("Maps need a # border, one @, one E, 1-8 seals (S) and 7 to 41 cells per side.",
                "地图宽高各 7 到 41 格，外圈用 # 封闭。保留一个 @、一个 E 和一至八枚 S。"),216,764,18,MUTED,LEFT,786);
        command(Workshop.BACK,"ESC",t("Back","返回"),1051,687,317,68,CORAL);
    }

    private void row(int i,String key,String value){
        int x=i<7?214:818,y=256+i%7*59;
        c.rect(x,y-18,101,37,SLATE);
        c.text(MONO,key,x+50,y,16,ICE,MID,87);
        c.text(LABEL,value,x+118,y,18,WHITE,LEFT,442);
    }
}
