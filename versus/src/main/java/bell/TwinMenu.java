package bell;

import bell.ui.Canvas;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;

import java.util.ArrayList;

import static bell.TwinSet.Event.*;
import static bell.TwinDesk.Page.*;
import static bell.TwinDesk.Panel.*;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static java.lang.Math.*;

/** All clickable areas are registered at the same point as their labels.
 * A click belongs only to the page and panel that were actually displayed. */
final class TwinMenu {
    private static final int PAPER=0xfff6de, DARK=0x0d101c, MIDTONE=0x272c3c, COOL=0xa7b3c6;
    private record Box(float x,float y,float w,float h,Runnable action){
        boolean has(float px,float py){return x<=px && px<x+w && y<=py && py<y+h;}
    }
    private final ArrayList<Box> boxes=new ArrayList<>();
    private final Canvas c;
    private final TwinDesk a;
    private final TwinSet set;
    private TwinDesk.Page page;
    private TwinDesk.Panel panel;
    private float mx,my,barY;

    TwinMenu(Canvas canvas,TwinDesk app){c=canvas;a=app;set=a.set;}
    private String t(String en,String zh){return a.t(en,zh);}
    private void mouse(){mx=c.mouseX(Gdx.input.getX());my=c.mouseY(Gdx.input.getY());}
    boolean click(){
        if(page!=a.page || panel!=a.panel)return false;
        mouse();
        for(int i=boxes.size()-1;i>=0;i--){
            Box box=boxes.get(i);
            if(box.has(mx,my)){box.action.run();return true;}
        }
        return false;
    }
    private boolean hot(float x,float y,float w,float h,Runnable action){
        if(action==null)return false;
        Box box=new Box(x,y,w,h,action);
        boxes.add(box);
        return box.has(mx,my);
    }
    private void text(String s,float x,float y,float size,int color,float max){
        c.text(LABEL,s,x,y,size,color,LEFT,max);
    }
    private void mid(String s,float x,float y,float size,int color,float max){
        c.text(LABEL,s,x,y,size,color,MID,max);
    }
    private void right(String s,float x,float y,float size,int color,float max){
        c.text(LABEL,s,x,y,size,color,RIGHT,max);
    }
    private void small(String label,float x,float y,float w,Runnable action){
        boolean hover=hot(x-5,y-20,w+10,40,action);
        mid(label,x+w*.5f,y,18,hover?GOLD:PAPER,w);
    }
    private void button(String label,String key,float x,float y,float w,float h,int color,Runnable action){
        boolean hover=hot(x,y,w,h,action);
        float kick=hover?4:0;
        if(hover)c.slash(x-6,y+4,w+2,h,12,PAPER,1);
        c.slash(x+kick,y-kick,w,h,12,color,1);
        float keyWidth=key.isEmpty()?0:min(w*.43f,42+key.length()*13);
        text(label,x+25+kick,y+h*.5f-kick,h>60?30:23,DARK,w-42-keyWidth);
        if(!key.isEmpty()){
            c.slash(x+w-8-keyWidth+kick,y+9-kick,keyWidth,h-18,8,DARK,1);
            c.text(MONO,key,x+w-5-keyWidth*.5f+kick,y+h*.5f-kick,17,color,MID,keyWidth-12);
        }
    }
    private void arrow(float x,float y,float w,float h,boolean forward,Runnable action){
        boolean over=hot(x,y,w,h,action);
        c.slash(x,y,w-6,h,6,over?GOLD:PAPER,over?1:.13f);
        c.arrow(x+w*.5f,y+h*.5f,min(w,h)*.225f,forward,over?BLACK:WHITE);
    }

    void draw(){
        page=a.page;
        panel=a.panel;
        mouse();
        boxes.clear();
        if(page==ROOM)room();
        else if(page==BOARD)board();
        else{
            divider();
            if(page==REVIEW && !a.clean && !a.map)timeline();
            if(page==RUN && a.canFinish() && !a.map)concede();
            if(a.drill!=null&&!a.map)drill();
        }
        if(panel!=NONE){
            boxes.clear();
            c.fill(BLACK,.84f);
            switch(panel){
                case KEYS -> help();
                case OPTIONS -> settings();
                case HOLD,RETRY,QUIT -> prompt();
                default -> {}
            }
        }
        if(a.options.showFps){
            float x=page==ROOM||page==BOARD?c.right-108:800-54;
            c.rect(x,c.top,108,28,BLACK,.85f);
            c.text(MONO,Gdx.graphics.getFramesPerSecond()+" fps",x+54,c.top+14,15,WHITE,MID,94);
        }
        if(!a.notice.isEmpty()&&panel==NONE){
            float x=page==ROOM?1195:page==BOARD?1038:800;
            float y=page==ROOM?53:page==BOARD?846:c.top+113;
            c.slash(x-277,y-23,554,46,9,BLACK,.96f);
            mid(a.notice,x,y,21,GOLD,514);
        }
    }

    private void room(){
        int selected=set.mode(),tone=Catalog.ACCENTS[selected];
        // A diagonal trim keeps the two illustrated faces visible at any resolution.
        c.quad(c.left,c.top,809,c.top,658,c.bottom,c.left,c.bottom,DARK,1);
        c.quad(809,c.top,818,c.top,667,c.bottom,658,c.bottom,tone,1);
        c.quad(786,c.top,791,c.top,640,c.bottom,635,c.bottom,tone,.23f);
        c.gradient(c.left,c.top,780-c.left,c.height,tone,.05f,0,false);
        c.grain(PAPER,.034f);
        for(int i=0;i<3;i++)c.slash(64+14*i,37,10,32,10,Catalog.ACCENTS[i],1);
        c.title("CUTLINE",123,53,29,PAPER);
        small(t("[F1] KEYS","[F1] 键位"),285,54,116,()->a.show(KEYS));
        small(t("[F2] 中文","[F2] EN"),416,54,109,a::language);
        small(t("[F5] SETTINGS","[F5] 设置"),536,54,152,()->a.show(OPTIONS));

        c.text(TITLE,"VERSUS",62,149,102,PAPER,LEFT,415);
        c.slash(462,156,213,42,9,tone,1);
        mid(t("SPLIT SCREEN","同屏竞速"),573,177,23,DARK,197);

        for(int i=0;i<3;i++){
            int mode=i;
            float x=60+i*208,y=241;
            boolean active=i==selected;
            boolean over=hot(x,y,202,60,()->a.choose(mode,0));
            int color=active?Catalog.ACCENTS[i]:over?PAPER:MIDTONE;
            int ink=active||over?DARK:PAPER;
            c.slash(x,y,197,59,11,color,1);
            c.text(MONO,""+(i+1),x+28,y+30,19,ink,MID,30);
            c.rect(x+50,y+16,2,27,ink,.52f);
            mid(t(Catalog.NAMES[i],Catalog.CHINESE[i]),x+125,y+30,22,ink,127);
        }

        Session info=set.preview();
        c.text(TITLE,Catalog.number(set.course()+1),63,357,53,tone,LEFT,72);
        text(info.title(a.options.zh),155,356,35,PAPER,354);
        arrow(532,327,67,59,false,()->a.course(-1));
        arrow(606,327,67,59,true,()->a.course(1));
        for(int i=0;i<6;i++){
            int level=i;
            float x=59+i*103;
            boolean over=hot(x,393,101,26,()->a.choose(selected,level));
            boolean on=set.course()==i;
            c.slash(x,402,on?98:95,on?8:5,2,on?tone:over?PAPER:COOL,over||on?1:.4f);
        }

        TwinSet.Event pick=set.event();
        for(int i=0;i<3;i++){
            TwinSet.Event e=TwinSet.Event.values()[i];
            float x=58-i*4,y=438+i*62;
            boolean on=e==pick;
            boolean over=hot(x,y,606,57,()->a.chooseEvent(e));
            int ink=on?DARK:PAPER;
            c.slash(x,y,610,55,10,on?PAPER:over?0x383f50:MIDTONE,on?1:.83f);
            icon(i,x+37,y+28,ink);
            String label=switch(e){
                case PAIR -> t("Two players","双人同跑");
                case CHASE -> t("Race a ghost","单人追幽灵");
                case WATCH -> t("Compare two runs","双录像对比");
            };
            text(label,x+77,y+28,25,ink,275);
            String role=switch(e){
                case PAIR -> t("One keyboard","共用键盘");
                case CHASE -> t("Mouse + keys","鼠标与键盘");
                case WATCH -> t("Free replay","同步复盘");
            };
            right(role,x+557,y+28,19,on?0x343959:COOL,204);
            if(on)c.arrow(x+585,y+28,12,true,BLACK);
        }
        if(pick==PAIR){
            text(t("Hold TAB for a map. The clock starts on GO.","发令就计时。按住 Tab 可看双方路线。"),54,665,21,COOL,583);
        }else if(pick==WATCH){
            TwinSet.Pair pair=set.heat(pick);
            arrow(47,643,49,47,false,()->a.cycleLeft(-1));
            arrow(269,643,49,47,true,()->a.cycleLeft(1));
            arrow(383,643,49,47,false,()->a.cycle(-1));
            arrow(600,643,49,47,true,()->a.cycle(1));
            mid(pair.a().name(a.options.zh),182,667,23,ICE,155);
            mid(pair.b().name(a.options.zh),517,667,23,GOLD,156);
            boolean over=hot(323,642,54,48,a::swap);
            mid("VS",350,666,20,over?GOLD:PAPER,48);
        }else{
            arrow(48,643,55,47,false,()->a.cycle(-1));
            arrow(594,643,55,47,true,()->a.cycle(1));
            TwinSet.Line line=set.selected();
            text(t("GHOST","对手"),119,666,18,COOL,76);
            text(line.name(a.options.zh),210,666,23,GOLD,200);
            c.text(MONO,Catalog.time(line.tape().duration()),572,666,21,PAPER,RIGHT,159);
        }
        button(t(pick==WATCH?"WATCH TOGETHER":"START",pick==WATCH?"同步播放":"开始比赛"),
                "ENTER",48,718,583,75,tone,()->a.start(set.event()));
        small(t("[ESC] QUIT","[ESC] 退出"),39,846,136,a::back);
        small(a.stack()?t("[F4] TOP / BOTTOM","[F4] 上下分屏"):t("[F4] LEFT / RIGHT","[F4] 左右分屏"),189,846,227,a::layout);
        small(t("[V] WATCH","[V] 同看"),448,846,158,()->a.start(WATCH));
        tutorial(pick);
    }

    private void icon(int i,float x,float y,int ink){
        if(i==0){
            for(int j=0;j<2;j++)c.slash(x-16+j*18,y-11,14,22,4,ink,1);
        }else if(i==1){
            c.circle(x,y,11,3,ink,1);
            c.diamond(x,y,5,ink,1);
            c.line(x+6,y+10,x+14,y+15,4,ink,1);
        }else{
            c.tri(x-9,y-13,x+13,y,x-9,y+13,ink,1);
        }
    }

    private void tutorial(TwinSet.Event pick){
        int mode=set.mode();
        float x=808,y=695;
        c.gradient(698,579,c.right-698,c.bottom-579,DARK,0,.83f,true);
        boolean peek=hot(1227,576,304,61,a::teach);
        c.slash(1227,576,304,61,12,peek?ICE:DARK,1);
        c.slash(1237,580,65,53,9,peek?DARK:GOLD,1);
        mid("F6",1274,606,22,peek?ICE:DARK,60);
        mid(t("KEY MOVE","看本关一招"),1418,606,23,peek?DARK:PAPER,203);
        c.slash(x-19,y-40,760,170,29,DARK,.94f);
        c.slash(x-14,y-40,108,8,3,ICE,1);
        c.slash(x+94,y-40,108,8,3,GOLD,1);
        String top,explain;
        if(pick==PAIR){
            top=switch(mode){
                case Session.PORT -> t("Hold both keys. Tap E or O once after each gate.","按住两键。每次过门后，各自轻点 E 或 O。");
                case Session.SNOW -> set.course()==3?
                        t("Slide under the log. Throw when the gold arrows appear.","先滑过横木。金色双箭头亮起再投。"):
                        t("Throw at the gold arrows. Turn with A D or J L.","看到金色双箭头再投。用 A D 或 J L 转向。");
                default -> t("Break the cyan seals. E or O turns the chase around.","击破青色封印。能量满后，按 E 或 O 化魔。");
            };
            explain=t("Press F1 for all keys. Start together on GO.","按 F1 看完整键位。发令前可先按住起步键。");
        }else if(pick==CHASE){
            top=Catalog.objective(mode,a.options.zh);
            explain=t("Drop one .ctape here to race a classmate.","拖入一条 .ctape 录像，挑战同学的路线。");
        }else{
            top=t("Q / E   Left run       B / G   Right run       S   Swap","Q / E 选左侧      B / G 选右侧      S 互换");
            explain=t("Drop two .ctape files from the same course here.","一起拖入同一关的两条 .ctape 录像，在这里对比。");
        }
        if(pick==PAIR){
            String[] p= switch(mode){
                case Session.PORT -> new String[]{t("W + SPACE","W + 空格"),t("I + COMMA","I + 逗号")};
                case Session.SNOW -> set.course()==3?new String[]{"W + C","I + /"}:new String[]{"W + G","I + ENTER"};
                default -> new String[]{"F + G",t("PERIOD + ENTER","句号 + 回车")};
            };
            text("P1    "+p[0],x+33,y+1,27,ICE,303);
            text("P2    "+p[1],x+386,y+1,27,GOLD,294);
        }else{
            TwinSet.Pair pair=set.heat(pick);
            text(pair.a()==null?"P1    WASD + MOUSE":Catalog.time(pair.a().tape().duration()),x+34,y+1,25,ICE,257);
            mid("VS",x+355,y+1,22,PAPER,53);
            text(pick==WATCH?Catalog.time(pair.b().tape().duration()):pair.b().name(a.options.zh),x+412,y+1,25,GOLD,283);
        }
        text(top,x+26,y+51,23,PAPER,667);
        text(explain,x+20,y+94,19,COOL,664);
    }

    private void divider(){
        float thickness=c.atLeastPixels(4,3);
        if(a.stack()){
            c.rect(c.left,450-thickness,c.span,2*thickness,BLACK);
            c.rect(c.left,450-thickness*.4f,c.span*.5f,thickness*.8f,ICE);
            c.rect(800,450-thickness*.4f,c.span*.5f,thickness*.8f,GOLD);
        }else{
            c.rect(800-thickness,c.top,2*thickness,c.height,BLACK);
            c.rect(800-thickness*.4f,c.top,thickness*.8f,c.height*.5f,ICE);
            c.rect(800-thickness*.4f,450,thickness*.8f,c.height*.5f,GOLD);
        }
    }

    private void concede(){
        String info=t("ESC  /  End round early","Esc 可提前结算");
        int done=a.race.stopped(0)?0:1;
        float x=a.stack()?800:800+c.span*(done==0?-.25f:.25f);
        boolean stack=a.stack();
        float gap=stack&&a.drill!=null?64:0;
        float unit=min(c.span/(stack?1000f:2000f),(c.height-gap)/(stack?1210f:605f));
        float y=450+(stack?(c.height+gap)*(done==0?-.25f:.25f):0)+111*unit+21;
        c.slash(x-156,y-21,309,42,8,BLACK,.91f);
        mid(info,x,y,19,WHITE,283);
    }

    private void drill(){
        boolean end=page==DRILL_END;
        float y=a.stack()?450:c.top+(end?166:148);
        int win=a.race.winner();
        if(end&&win==-2)win=a.race.cleared(0)?0:1;
        int ink=end?(win==0?ICE:win==1?GOLD:PAPER):a.drill.side==0?ICE:GOLD;
        String title=end?
                (win==-1?t("TIE","平局"):win<0?t("BOTH OUT","双双失手"):"P"+(win+1)+t(" WINS"," 更快")):
                t("SAME START","同起点练习");
        // Keep the result and actions on the divider, clear of both clocks.
        float x=end?73:403;
        c.slash(x,y-26,789,52,11,DARK,.96f);
        c.slash(x,y-26,205,52,11,ink,1);
        mid(title,x+109,y,23,BLACK,188);
        mid(a.drill.target(a.options.zh),x+337,y,22,PAPER,209);
        String from=a.drill.side==0?t("LEFT","左路"):t("RIGHT","右路");
        if(a.stack())from=a.drill.side==0?t("TOP","上路"):t("BOTTOM","下路");
        text(from+t(" TIME","原用时"),x+461,y,18,COOL,133);
        c.text(MONO,Catalog.time(a.drill.goal),x+770,y,21,ink,RIGHT,160);
        if(end){
            button(t("AGAIN","再试"),"R",892,y-27,273,54,ICE,a::restart);
            button(t("REPLAY","回到录像"),"ESC",1189,y-27,331,54,GOLD,a::leaveSegment);
        }
    }

    boolean inTimeline(){mouse();return mx>276&&mx<1324&&my>=barY-21&&my<=barY+21;}
    float fraction(){mouse();return max(0,min(1,(mx-280)/1040));}

    private void timeline(){
        if(a.lesson!=null){
            float by=a.stack()?450:c.top+190;
            boolean over=hot(314,by-23,973,46,a::cue);
            c.slash(307,by-23,978,46,11,DARK,.96f);
            c.slash(311,by-23,125,46,11,over?ICE:GOLD,1);
            mid(t("F6  CUE","F6 定位"),379,by,20,BLACK,115);
            mid(a.lesson.hint(a.options.zh),772,by,21,PAPER,635);
            right(a.looping?t("SPACE  LOOP","空格 循环"):t("FREE","自由回看"),1265,by,17,ICE,158);
        }
        barY=c.bottom-60;
        float y=barY;
        double duration=a.race.duration(),now=a.race.elapsed();
        float t=(float)(now/duration);
        c.slash(105,y-31,1390,83,17,DARK,.91f);
        boolean over=hot(128,y-20,57,44,a::play);
        if(a.frozen)c.tri(144,y-13,144,y+13,166,y,over?WHITE:GOLD,1);
        else{
            c.rect(143,y-12,7,24,over?WHITE:GOLD);
            c.rect(155,y-12,7,24,over?WHITE:GOLD);
        }
        c.text(MONO,""+TwinDesk.SPEED[a.rate]+"x",225,y,18,PAPER,MID,86);
        c.rect(280,y-2,1040,5,COOL,.6f);
        c.rect(280,y-2,t*1040,5,PAPER);
        for(int i=0;i<2;i++){
            double delay=a.race.reaction(i);
            Tape tape=a.race.tape(i);
            for(var s:tape.splits()){
                float x=(float)(280+1040*(delay+s.time())/duration);
                c.diamond(x,y+(i==0?-9:10),5,i==0?ICE:GOLD,1);
            }
            float end=(float)(280+1040*(delay+tape.duration())/duration);
            c.rect(end-2,y+(i==0?-17:3),5,15,i==0?ICE:GOLD);
        }
        c.rect(278+1040*t,y-19,5,39,GOLD);
        c.text(MONO,Catalog.time(now),1406,y,17,PAPER,MID,150);
        text(t("SPACE Play    A / D Split    , / . Step    [ / ] Action    UP / DOWN Speed    I Inputs    H Hide    ESC Back",
                "空格 播放    A / D 分段    逗号 / 句号 单步    [ / ] 动作    ↑ ↓ 速度    I 操作    H 隐藏    Esc 返回"),
                137,y+32,16,COOL,915);
        String[] labels={t("B  Race left leg","B 同跑左段"),t("N  Race right leg","N 同跑右段")};
        if(a.stack())labels=new String[]{t("B  Race top leg","B 同跑上段"),t("N  Race bottom leg","N 同跑下段")};
        for(int i=0;i<2;i++){
            int lane=i;
            float x=1090+i*187;
            boolean overLane=hot(x,y+22,181,30,()->a.takeOver(lane));
            mid(labels[i],x+90,y+34,17,overLane?PAPER:i==0?ICE:GOLD,166);
        }
        if(inTimeline()){
            float x=280+fraction()*1040;
            c.slash(x-81,y-76,158,38,8,DARK,.94f);
            c.text(MONO,Catalog.time(duration*fraction()),x,y-57,17,PAPER,MID,144);
        }
    }

    private void board(){
        TwinResult r=a.result;
        int winner=r.winner;
        int accent=winner==0?ICE:winner==1?GOLD:PAPER;
        c.fill(DARK,.44f);
        c.quad(c.left,c.top,1004,c.top,797,c.bottom,c.left,c.bottom,DARK,1);
        c.quad(1004,c.top,1017,c.top,810,c.bottom,797,c.bottom,accent,1);
        c.gradient(c.left,c.top,c.span,c.height,DARK,.02f,.80f,true);
        c.grain(WHITE,.042f);
        c.title("CUTLINE",64,57,34,PAPER);
        text(" /  VERSUS",235,58,24,accent,147);
        text(Catalog.NAMES[set.mode()]+"   "+Catalog.number(set.course()+1),428,57,23,COOL,260);
        text(set.preview().title(a.options.zh),737,57,25,PAPER,350);
        small(t("[F2] 中文","[F2] EN"),1396,57,126,a::language);
        String who=winner<0?(winner==-1?t("TIE","平局"):t("BOTH OUT","双双失手")):
                r.tags[winner]+t(" WINS"," 获胜");
        c.text(TITLE,who,64,160,85,accent,LEFT,682);
        if(winner>=0){
            String note=r.clear(1-winner)?t("MARGIN","领先")+ "  "+r.difference():t("FINISH","冲线");
            c.slash(802,125,312,69,12,accent,1);
            mid(note,962,160,27,DARK,288);
        }
        if(r.event!=WATCH){
            c.slash(1212,124,311,71,16,DARK,.98f);
            mid(t("WINS","胜场"),1281,159,21,PAPER,112);
            c.text(MONO,""+a.wins[0],1373,159,27,ICE,MID,65);
            mid("/",1417,159,23,PAPER,25);
            c.text(MONO,""+a.wins[1],1463,159,27,GOLD,MID,65);
        }

        for(int i=0;i<2;i++){
            int color=i==0?ICE:GOLD;
            float x=62+i*752;
            c.slash(x,248,711,158,27,0x151b2b,.97f);
            c.slash(x+24,248,688,6,2,color,1);
            c.slash(x+19,268,142,52,10,color,1);
            c.text(TITLE,r.tags[i],x+94,292,28,DARK,MID,120);
            String clock=r.clear(i)?Catalog.time(r.time(i)):"DNF";
            c.text(MONO,clock,x+194,295,45,PAPER,LEFT,451);
            String reaction=t("START","起步")+"  "+Catalog.time(r.race.reaction(i));
            String run=t("RUN","赛段")+"  "+(r.clear(i)?Catalog.time(r.race.game(i).time()):"--");
            text(reaction,x+30,365,21,COOL,298);
            text(run,x+354,365,21,PAPER,315);
        }
        if(r.splits.isEmpty()){
            mid(t("No shared checkpoint. Press Enter to try again.","双方尚未通过同一处分段。按回车再来一次。"),785,543,27,COOL,1260);
        }else{
            chart(r);
        }
        int accent2=Catalog.ACCENTS[set.mode()];
        button(t("REMATCH","再来一局"),"ENTER",60,718,378,70,accent2,()->a.start(a.event));
        if(r.replayable()){
            button(t("REPLAY","同屏回看"),"V",469,718,292,70,PAPER,()->a.resultReplay(false));
            button(t("THIS SPLIT","看此段"),"SPACE",791,718,319,70,PAPER,()->a.resultReplay(true));
        }
        if(r.pending()||r.saved())
            button(r.pending()?t("EXPORT","导出"):t("OPEN","打开目录"),r.pending()?"X":"O",
                    1148,718,337,70,r.pending()?GOLD:MINT,a::share);
        small(t("[ESC] SELECT","[ESC] 选关"),53,846,167,a::room);
        small(t("[N] NEXT","[N] 下一关"),248,846,153,()->{a.course(1);a.start(a.event);});
        if(a.notice.isEmpty())right(t("Exported runs start on the first action. The race clock also includes the wait.",
                "对局从发令计时。导出的个人录像从第一次动作计时。"),1504,846,19,PAPER,1028);
    }

    private void chart(TwinResult r){
        int n=r.splits.size();
        float x0=68,w=1423,unit=1058f/n;
        c.slash(x0-18,437,w+25,231,36,DARK,.94f);
        text(t("GAP AT EACH SPLIT","分段累计差"),x0+49,471,20,PAPER,307);
        text(t("LEAD CHANGES","领先交替")+"   "+r.reversals,x0+433,472,19,COOL,266);
        right(t("LEFT / RIGHT   Select","← → 选段"),x0+1078,472,19,COOL,245);
        long scale=1;
        for(var p:r.splits)scale=max(scale,abs(p.gap()));
        float center=557;
        c.rect(x0+32,center-1,1062,2,PAPER,.43f);
        for(int i=0;i<n;i++){
            int selected=i;
            var p=r.splits.get(i);
            float x=x0+32+i*unit;
            boolean over=hot(x,493,unit,165,()->{a.leg=selected;a.tick();});
            long delta=p.gap();
            int color=delta==0?COOL:delta<0?ICE:GOLD;
            if(i==a.leg||over)c.rect(x+2,494,unit-4,159,color,i==a.leg?.16f:.09f);
            float h=max(3,55f*abs(delta)/scale),bw=min(unit*.65f,126);
            c.rect(x+(unit-bw)/2,delta<=0?center-h:center,bw,h,color,i==a.leg?1:.74f);
            c.text(MONO,p.label(),x+unit*.5f,636,16,i==a.leg?PAPER:COOL,MID,unit-6);
            if(i==a.leg)c.rect(x+4,651,unit-8,4,color);
        }
        arrow(1181,462,47,41,false,()->a.moveLeg(-1));
        arrow(1426,462,47,41,true,()->a.moveLeg(1));
        var at=r.splits.get(a.leg);
        mid(at.finish()?t("FINISH","冲线"):"# "+at.label(),1328,482,21,PAPER,161);
        long g=at.gap();
        int team=g==0?PAPER:g>0?GOLD:ICE;
        String ahead=g==0?t("TIE","平局"):r.tags[g<0?0:1]+t(" LEADS"," 领先");
        mid(ahead,1325,545,25,team,258);
        c.text(MONO,Catalog.time(abs(g)*.001),1325,607,26,PAPER,MID,265);
    }

    private void prompt(){
        boolean leave=panel==QUIT, retry=panel==RETRY;
        String heading=leave?t("EXIT VERSUS?","退出同屏竞速？"):retry?t("RESTART BOTH?","双方重新起跑？"):t("PAUSED","暂停");
        c.slash(453,150,690,602,69,DARK,.98f);
        c.slash(520,150,690,8,2,ICE,1);
        c.text(TITLE,heading,810,252,60,PAPER,MID,624);
        if(leave||retry){
            mid(leave?t("The game will close.","即将退出同屏竞速。"):
                    t("This round will not count.","本局不计入胜场。"),800,353,24,COOL,590);
            button(leave?t("QUIT","退出"):t("RESTART","重新起跑"),"ENTER",567,434,450,67,
                    leave?RED:GOLD,()->{if(leave)Gdx.app.exit();else a.restart();});
            button(t("BACK","返回"),"ESC",556,531,450,67,PAPER,()->a.show(NONE));
            return;
        }
        button(t("RESUME","继续比赛"),"ENTER",574,343,461,63,ICE,()->a.show(NONE));
        button(t("RESTART","重新起跑"),"R",562,424,461,63,GOLD,a::restart);
        if(a.canFinish()){
            button(t("END ROUND","提前结算"),"END",550,505,461,63,PAPER,a::finish);
            mid(t("A runner still racing will get DNF.","仍在比赛的玩家会记为未完赛。"),778,594,18,COOL,521);
        }else{
            small(t("[F1] KEYS","[F1] 键位"),550,548,195,()->a.show(KEYS));
            small(t("[F5] SETTINGS","[F5] 设置"),770,548,222,()->a.show(OPTIONS));
        }
        button(a.drill==null?t("SELECT COURSE","返回选关"):t("BACK TO REPLAY","回到录像"),"BACKSPACE",535,634,461,56,PAPER,a::leaveRun);
    }

    private void help(){
        c.slash(130,42,1285,811,72,DARK,1);
        c.text(TITLE,t("CONTROLS","操作指南"),250,120,49,PAPER,LEFT,553);
        small(t("[F2] 中文","[F2] EN"),951,120,150,a::language);
        small(t("[ESC] BACK","[ESC] 返回"),1157,120,176,a::back);
        if(page==REVIEW){
            String[][] guide={
                    {"SPACE",t("Play or pause","播放或暂停")},
                    {"A   /   D",t("Jump to the previous or next split in either lane","跳到任一视角的上一个或下一个分段")},
                    {"LEFT   /   RIGHT",t("Move one second","后退或前进一秒")},
                    {"UP   /   DOWN",t("Faster or slower","加速或减速")},
                    {",   /   .",t("Move 1/120 second","后退或前进一个物理步")},
                    {"[   /   ]",t("Previous or next input change","双方上一次或下一次动作变化")},
                    {"B   /   N",a.stack()?t("Race the same leg from the top or bottom run","取上段或下段，两人从同一起点比赛"):
                            t("Race the same leg from the left or right run","取左段或右段，两人从同一起点比赛")},
                    {"I",t("Show both sets of actions","显示双方的操作")},
                    {"TAB",t("Hold for both maps","按住查看双方地图")},
                    {"H",t("Hide playback controls","隐藏播放控制")},
                    {"HOME   /   END",t("First or last frame","跳到起点或终点")},
                    {"F4",t("Switch the split direction","切换分屏方向")},
                    {"F6",a.lesson==null?t("Choose a course, then press F6 for its lesson","在选关页按 F6 进入本关教学"):
                            t("Return to the key moment and restore the loop","回到教学时刻并恢复循环")}
            };
            for(int i=0;i<guide.length;i++){
                float y=211+i*48;
                c.text(MONO,guide[i][0],256,y,21,GOLD,LEFT,333);
                text(guide[i][1],635,y,22,WHITE,665);
            }
            return;
        }
        String[][] table={
                {t("Move","前进 / 后退"),"W   S","I   K","W   S"},
                {t("Steer","转向"),"A   D","J   L",t("Mouse","鼠标")},
                {t("Strafe","横向移动"),"Z   X","N   M","A   D"},
                {t("Look up / down","上下看"),"T   B",t("UP   DOWN","↑   ↓"),t("Mouse","鼠标")},
                {t("Jump","跳跃"),"SPACE",t("COMMA","逗号"),"SPACE"},
                {set.mode()==Session.PORT?t("Dash","突进"):t("Dash","冲刺"),"L SHIFT","R SHIFT","SHIFT"},
                {t("Slide","滑铲"),"C","/","C"},
                {set.mode()==Session.PORT?t("Jump (alt.)","跳跃（备用）"):t("Fire","开火"),
                        "F",t(".  or  ;","句号  或  ;"),t("Left click  /  F","左键  /  F")},
                {switch(set.mode()){
                    case Session.PORT->t("Dash (alt.)","突进（备用）");
                    case Session.BELL->t("Hook","钩索");
                    default->t("Throw","投掷");
                },"G",t("Enter  or  '","回车  或  '"),t("Right click  /  G","右键  /  G")},
                {switch(set.mode()){
                    case Session.PORT->t("Recover","复位");
                    case Session.BELL->t("Transform","化魔");
                    default->t("Retrieve","回收");
                },"E","O","E"},
                {t("Quick turn","快速掉头"),"Q","U","Q"}
        };
        text(t("TEST KEYS","键位测试"),256,201,22,COOL,268);
        c.centre("P1",656,201,23,ICE);
        c.centre("P2",887,201,23,GOLD);
        mid(t("GHOST RACE","单人追幽灵"),1171,201,23,WHITE,246);
        for(int i=0;i<table.length;i++){
            float y=250+i*43;
            if(i%2==0)c.slash(237,y-20,1094,40,6,MIDTONE,.87f);
            text(table[i][0],253,y,20,PAPER,302);
            if(keyLit(0,i))c.slash(550,y-20,201,40,8,ICE,1);
            if(keyLit(1,i))c.slash(769,y-20,227,40,8,GOLD,1);
            mid(table[i][1],656,y,21,keyLit(0,i)?DARK:ICE,193);
            mid(table[i][2],887,y,21,keyLit(1,i)?DARK:GOLD,225);
            mid(table[i][3],1171,y,21,PAPER,253);
        }
        text(t("Test both players here. If a key stays dark, release W or I briefly before a third press.",
                "可以同时试按。若有键没亮，按第三个键之前先短暂松开 W 或 I。"),218,753,20,WHITE,1132);
        text(t("Vertical assist is on for two players. Hold TAB for the map. F4 splits the screen. R restarts.",
                "双人同跑有上下瞄准辅助。按住 Tab 看地图，F4 换分屏方向，R 重开。"),214,801,19,COOL,1132);
    }

    // Do not merge left and right Shift here. The hardware check must match
    // the two actual banks during a race, including P2's alternate buttons.
    private static final int[][][] KEYS_BY_PLAYER={
        {{Keys.W,Keys.S},{Keys.A,Keys.D},{Keys.Z,Keys.X},{Keys.T,Keys.B},{Keys.SPACE},
                {Keys.SHIFT_LEFT},{Keys.C},{Keys.F},{Keys.G},{Keys.E},{Keys.Q}},
        {{Keys.I,Keys.K},{Keys.J,Keys.L},{Keys.N,Keys.M},{Keys.UP,Keys.DOWN},{Keys.COMMA},
                {Keys.SHIFT_RIGHT},{Keys.SLASH},{Keys.PERIOD,Keys.SEMICOLON},
                {Keys.ENTER,Keys.APOSTROPHE},{Keys.O},{Keys.U}}
    };
    static boolean keyLit(int side,int row){
        for(int key:KEYS_BY_PLAYER[side][row])if(Gdx.input.isKeyPressed(key))return true;
        return false;
    }
    private void settings(){
        Options opt=a.options;
        c.slash(245,48,1028,799,75,DARK,1);
        c.text(TITLE,t("SETTINGS","设置"),362,134,49,PAPER,LEFT,441);
        small(t("[F2] 中文","[F2] EN"),903,133,135,a::language);
        small(t("[ESC] BACK","[ESC] 返回"),1064,133,166,a::back);
        String[] labels={t("Split","分屏方向"),t("Graphics","画质"),t("Camera motion","镜头晃动"),
                t("View angle","基础视野"),t("Mouse sensitivity","鼠标灵敏度"),t("Music","音乐"),t("Sound","音效"),
                t("Rival ghost","对手幽灵"),t("Invert mouse Y","反转鼠标上下"),t("VSync","垂直同步")};
        String on=t("On","开"),off=t("Off","关");
        String[] values={a.stack()?t("Top / bottom","上下"):t("Left / right","左右"),
                switch(opt.quality){case 0->t("Low","低");case 1->t("Medium","中");default->t("High","高");},
                opt.motion+"%",opt.fov+"°",opt.sensitivity+"%",opt.music+"%",opt.effects+"%",
                opt.ghost?on:off,opt.invert?on:off,opt.vsync?on:off};
        for(int i=0;i<labels.length;i++){
            int row=i;
            float y=222+i*54;
            boolean focus=a.option==i;
            c.slash(344,y-24,886,49,7,focus?ICE:MIDTONE,focus?.16f:.76f);
            text(labels[i],379,y,22,focus?ICE:PAPER,390);
            arrow(791,y-21,53,43,false,()->a.adjust(row,-1));
            mid(values[i],995,y,23,focus?ICE:PAPER,241);
            arrow(1147,y-21,53,43,true,()->a.adjust(row,1));
        }
        mid(t("UP / DOWN   Choose       LEFT / RIGHT   Adjust       F11   Fullscreen","↑ ↓ 选择    ← → 调整    F11 全屏"),
                780,786,20,COOL,898);
    }
}
