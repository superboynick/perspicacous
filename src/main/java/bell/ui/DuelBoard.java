package bell.ui;

import bell.Cutline;
import bell.Duel;
import bell.RecordBook;
import bell.Session;
import bell.game.Trace;

import static bell.Catalog.*;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;

/** Pass the keyboard here. The second runner sees a trace of the first clear. */
final class DuelBoard {
    private final Canvas c;
    private final RouteMap maps;
    private boolean zh;
    private int accent;
    private String action;

    DuelBoard(Canvas canvas,RouteMap maps){c=canvas;this.maps=maps;}
    private String t(String en,String cn){return zh?cn:en;}
    private static String player(int id){return "P"+(id+1);}
    String action(){return action;}

    void draw(Cutline app){
        Duel duel=app.duel;
        zh=app.options.zh;
        accent=ACCENTS[duel.mode];
        boolean ready=duel.phase()==Duel.Phase.READY;
        boolean completed=duel.phase()==Duel.Phase.COMPLETE;
        boolean lost=duel.phase()==Duel.Phase.LOST;
        Session course=app.catalog.preview(duel.mode,duel.level);
        c.background(duel.mode);
        if(!ready)c.fill(BLACK,.66f);
        c.quad(c.left,c.top,898,c.top,731,c.bottom,c.left,c.bottom,BLACK,.98f);
        c.slash(92,64,544,46,8,accent,1);
        c.text(LABEL,NAMES[duel.mode]+"    /    "+number(duel.level+1)+"    "+course.title(zh),
                118,87,22,BLACK,LEFT,499);
        String next=player(duel.player());
        String headline,tip,more;
        if(ready){
            headline=t("LOCAL DUEL","同机对决");
            tip=t("Take turns on one keyboard. Your first clear counts.",
                    "两人轮流跑同一关，第一次过关就锁定成绩。");
            more=app.options.ghost?t("P2 chases P1's ghost. Personal records are untouched.",
                    "后手追逐先手的幽灵。对决不写入个人纪录。"):
                    t("Ghosts are off. Split times stay visible. No personal records.",
                    "幽灵已关闭，分段差仍可见。对决不写入个人纪录。");
            action=t("P1   START     [ENTER]","P1   开跑     [回车]");
        }else if(completed){
            int winner=duel.winner();
            headline=winner<0?t("DRAW","平局"):player(winner)+t(" WINS","   获胜");
            tip=winner<0?t("Equal to the millisecond. No point this round.","两人成绩精确到毫秒相同，本轮双方都不加分。"):
                    t("Won by ","领先 ")+diff(duel.gap()).substring(1)+t(" seconds."," 秒。");
            more=t("Switch order for the next round. ","下一轮交换顺序，")+next+t(" goes first."," 先跑。");
            action=t("REMATCH     [ENTER]","交换顺序再来一轮     [回车]");
        }else if(lost){
            headline=next+t(" RETRY","   重试");
            tip=t("Stay on the same turn. Only a clear locks your time.",
                    "还是你的回合。只有过关才会锁定成绩。");
            more=duel.opponent()!=null?t("The first runner's time and route are safe.",
                    "先手的成绩和路线已保留。"):t("Retries do not add time.","重试不累计用时。");
            action=next+t("   RETRY     ","   重试     ")+app.options.keys.retryLabel();
        }else{
            headline=next+t(" UP NEXT","   接棒");
            tip=t("Pass the keyboard. Move to start the clock.","把键鼠交给下一位。开始行动才计时。");
            more=app.options.ghost?t("Race the first runner's ghost. Negative splits mean you lead.",
                    "追逐先手的幽灵。左上角的分段差为负时，你在领先。"):
                    t("Ghosts are off. Watch the split times in the upper left.",
                    "幽灵已关闭，左上角仍会显示分段差。");
            action=next+t("   START     [ENTER]","   开跑     [回车]");
        }
        c.text(TITLE,headline,92,212,zh?87:111,WHITE,LEFT,645);
        for(int p=0;p<2;p++){
            RecordBook.Best result=duel.result(p);
            boolean hot=completed?duel.winner()==p:duel.player()==p;
            float y=323+p*88, x=100-12*p;
            int color=hot?accent:MUTED;
            c.slash(x,y,577,72,12,NAVY,.97f);
            c.slash(x,y,103,72,12,color,1);
            c.text(TITLE,player(p),x+56,y+36,39,BLACK,MID,78);
            String role=p==duel.first()?t("FIRST","先手"):t("SECOND","后手");
            c.text(LABEL,role,x+136,y+37,20,color,LEFT,109);
            String clock=result!=null?time(result.time()):hot?t("YOUR TURN","轮到你了"):t("WAITING","等待接棒");
            c.text(result!=null?MONO:LABEL,clock,x+553,y+36,result!=null?30:24,
                    hot?accent:WHITE,RIGHT,293);
        }
        c.text(LABEL,tip,96,537,zh?23:25,WHITE,LEFT,627);
        c.text(LABEL,more,96,577,zh?21:23,MUTED,LEFT,622);
        c.slash(997,64,486,55,9,BLACK,.96f);
        c.text(LABEL,t("ROUND ","第 ")+number(duel.round())+t(""," 轮"),1028,92,22,accent,LEFT,152);
        c.text(MONO,"P1   "+duel.wins(0)+" - "+duel.wins(1)+"   P2",1454,91,20,WHITE,RIGHT,258);
        if(!ready) routes(app.game,duel);
    }

    private void routes(Session game,Duel duel){
        boolean firstOnly=duel.phase()==Duel.Phase.HANDOFF;
        Trace other=firstOnly||duel.opponent()==null?null:duel.opponent().trace();
        int current=firstOnly?duel.first():duel.player();
        c.slash(844,178,650,567,52,BLACK,.91f);
        c.text(LABEL,t("ROUTES","跑动路线"),919,224,24,WHITE,LEFT,190);
        c.text(MONO,Math.round(game.player.travel)+" M",1485,224,20,accent,RIGHT,273);
        maps.draw(game,other,898,263,562,383,false,true);
        c.line(929,694,996,694,4,WHITE,1);
        c.label(player(current),1018,694,22,WHITE);
        if(other!=null){
            c.line(1208,694,1275,694,5,CourseChart.REFERENCE,1);
            c.label(player(duel.first()),1296,694,22,CourseChart.REFERENCE);
        }
    }
}
