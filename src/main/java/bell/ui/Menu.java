package bell.ui;

import bell.*;
import bell.breakline.Breakline;
import bell.game.Chain;
import bell.game.Run;
import bell.whiteout.Whiteout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import static bell.Catalog.*;
import static bell.Cutline.*;
import static bell.KeyLayout.Action.*;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static java.lang.Math.*;

/** Immediate-mode navigation. The visible controls publish their own hit areas. */
public final class Menu {
    public static final int ONLINE_RACE=126;
    private final Canvas c;
    private final RouteMap maps;
    private Cutline a;
    private boolean zh;
    private int accent;
    private record Hit(int id,float x,float y,float w,float h,float skew) {}
    private final List<Hit> targets=new ArrayList<>();

    public Menu(Canvas canvas){c=canvas;maps=new RouteMap(canvas);}
    public void clear(){targets.clear();}
    private void target(int id,float x,float y,float w,float h){
        targets.add(new Hit(id,x,y,w,h,0));
    }

    public int hit(float x,float y) {
        for(int i=targets.size()-1;i>=0;i--) {
            Hit b=targets.get(i);
            float l=b.x+b.skew*(1-(y-b.y)/b.h);
            if(x>=l && x<=l+b.w && y>=b.y && y<=b.y+b.h)return b.id;
        }
        return -1;
    }

    public void draw(Cutline app) {
        clear();
        a=app;zh=a.options.zh;accent=ACCENTS[a.mode];
        switch(a.page){
            case TITLE_SCREEN -> titleScreen();
            case HOME -> home();
            case COURSES -> courses();
            case CIRCUIT -> circuit();
            case PAUSE -> pause();
            case HELP -> help();
            case SETTINGS -> settings();
            case KEYS -> keyboard();
            case RESULTS -> results();
            case QUIT, END_CIRCUIT -> quit();
            default -> { }
        }
    }

    private String t(String en,String cn){return zh?cn:en;}
    private static String caps(String s){return s.toUpperCase(Locale.ROOT);}

    private void logo(float x,float y,float size){
        float u=size/45;
        for(int i=0;i<3;i++)
            c.slash(x+i*13*u,y-size*.45f,8*u,size*.9f,14*u,ACCENTS[i],1);
        c.title("CUTLINE",x+58*u,y,size,WHITE);
    }

    private void nav(int id,String text,float x,float y,float w,boolean onDark){
        boolean hot=a.hover==id;
        int col=onDark?WHITE:BLACK;
        if(hot)c.slash(x,y,w,44,8,onDark?WHITE:BLACK,1);
        c.text(LABEL,text,x+w*.5f+4,y+22,19,hot?(onDark?BLACK:WHITE):col,MID,w-14);
        target(id,x,y,w+8,44);
    }

    private void raceShortcut(float x,float y,float w) {
        boolean hot=a.hover==ONLINE_RACE;
        c.slash(x,y,w,44,9,hot?WHITE:GOLD,1);
        c.slash(x+7,y+5,39,34,7,BLACK,1);
        c.text(MONO,"N",x+30,y+22,17,hot?WHITE:GOLD,MID,26);
        c.text(LABEL,t("BREAKLINE   /   1 V 1","断层   /   双机竞速"),x+62,y+22,18,BLACK,LEFT,w-70);
        targets.add(new Hit(ONLINE_RACE,x,y,w,44,9));
    }

    private void titleScreen() {
        int id=Session.DEPTHS;
        c.background(id);
        c.gradient(c.left,c.top,733-c.left,c.height,0x050710,.68f,0,false);
        // Keep the hand, bell and mask clear. All controls stay on the binding.
        logo(75,68,38);
        float x=76;
        int red=0xff4524, paper=0xffefd6;
        c.text(TITLE,"LAST",x,211,163,paper,LEFT,432);
        c.text(TITLE,"BELL",x,396,171,red,LEFT,435);
        c.slash(426,330,69,110,9,red,1);
        c.text(HAN,"终",465,360,36,BLACK,MID,48);
        c.text(HAN,"钟",460,405,36,BLACK,MID,48);
        int floor=a.nextFloor();
        int cleared=a.scores.completed(id);
        String name=caps(a.catalog.preview(id,floor).title(zh));
        c.text(LABEL,t("THE DEPTHS","地下牢城"),x+6,519,zh?22:25,paper,LEFT,237);
        c.line(268,519,465,519,2,0xa29c9f,.72f);
        for(int i=0;i<COUNTS[id];i++)
            c.diamond(283+33*i,519,9,a.scores.time(id*100+i)>0?ICE:i==floor?red:0x656273,1);
        String enter=cleared==0?t("ENTER","进入"):cleared<COUNTS[id]?t("CONTINUE","继续"):t("REPLAY","重跑");
        String[] items={enter+"    "+number(floor+1)+"   "+name,t("SELECT FLOOR","地牢选关"),t("OTHER COURSES","其他关卡")};
        String[] binds={"ENTER","1","TAB"};
        for(int i=0;i<3;i++) {
            boolean on=a.choice==i;
            float y=569+i*65,l=71-i*7;
            if(on){
                c.slash(l,y,418,57,12,red,1);
                c.slash(l-11,y,6,57,12,red,1);
                c.slash(l+424,y,4,57,12,red,1);
            }
            c.text(LABEL,items[i],l+25,y+28,zh?21:27,on?BLACK:paper,LEFT,298);
            c.text(MONO,binds[i],l+392,y+28,15,on?BLACK:MUTED,RIGHT,90);
            target(i,l-6,y,441,60);
        }
        c.gradient(c.left,778,c.span,c.bottom-778,0x070714,0,.89f,true);
        nav(MANUAL,t("F1   CONTROLS","F1   操作"),42,809,154,true);
        nav(OPTIONS,t("O   SETTINGS","O   设置"),203,809,147,true);
        nav(LANGUAGE,t("L   中文","L   ENGLISH"),356,809,144,true);
        raceShortcut(545,809,242);
        nav(LEAVE,t("ESC   QUIT","ESC   退出"),1391,809,148,true);
    }

    private void home(){
        c.fill(BLACK,1);
        c.grain(0x7784a8,.067f);
        logo(52,58,47);
        c.text(MONO,number(a.scores.finished())+" / "+TOTAL,338,49,14,WHITE,LEFT,0);
        c.text(LABEL,t("COURSES CLEARED","已通关"),338,75,13,MUTED,LEFT,143);
        nav(TO_TITLE,t("<   THE DEPTHS","<   返回地牢"),557,35,183,true);
        raceShortcut(750,35,200);
        nav(MANUAL,t("[F1]  CONTROLS","[F1]  操作"),966,35,160,true);
        nav(OPTIONS,t("[O]  SETTINGS","[O]  设置"),1147,35,155,true);
        nav(LANGUAGE,t("中文","ENGLISH"),1321,35,95,true);
        nav(LEAVE,t("QUIT","退出"),1449,35,91,true);
        float top=116,h=656,slant=86,w=462,gap=15;
        for(int mode=0;mode<3;mode++) {
            int theme=ACCENTS[mode];
            boolean selected=a.choice==mode;
            float x=49+mode*(w+gap);
            float sy=top+(selected?-11:9);
            float sh=h+(selected?21:-15);
            float focus=mode==0?.66f:mode==1?.678f:.72f;
            if(selected)c.slash(x-6,sy-6,w+12,sh+12,slant,theme,1);
            c.poster(mode,x,sy,w,sh,slant,focus,selected?1:.79f);
            float b=sy+sh;
            // A diagonal title strip keeps the faces and both lower controls clear.
            c.quad(x+22,b-162,x+w+27,b-207,x+w,b,x,b,BLACK,selected?.91f:.94f);
            c.line(x+22,b-162,x+w+27,b-207,selected?6:3,theme,1);
            c.slash(x+slant+9,sy+12,62,43,7,BLACK,.98f);
            c.text(MONO,number(mode+1),x+slant+43,sy+33,19,theme,MID,47);
            c.text(TITLE,NAMES[mode],x+32,b-105,mode==2?57:61,selected?theme:WHITE,LEFT,w-52);
            String line=zh?CHINESE[mode]+"  /  "+tagline(mode,true):tagline(mode,false);
            c.text(LABEL,line,x+34,b-48,zh?19:22,WHITE,LEFT,w-89);
            if(selected) c.arrow(x+w-35,b-49,12,true,theme);
            int done=a.scores.completed(mode);
            for(int j=0;j<6;j++) c.slash(x+28+j*28,b-19,22,5,2,j<done?theme:0x4d505f,1);
            targets.add(new Hit(mode,x,sy,w,sh,slant));
        }
        c.text(MONO,"1   2   3",54,837,15,0xe8edf2,LEFT,0);
        for(int i=0;i<3;i++)target(i,35+52*i,812,49,48);
        c.label(t("PICK A WORLD","选择世界"),196,836,19,MUTED);
        c.text(LABEL,t("Drop a .ctape file here to race a friend","拖入 .ctape 录像，挑战好友的路线"),801,837,18,MUTED,MID,684);
        c.text(LABEL,t("ENTER  /  SELECT","回车  /  进入"),1532,837,23,accent,RIGHT,320);
        c.arrow(1552,837,10,true,accent);
        target(a.choice,1320,809,260,53);
    }

    private void courses() {
        c.background(a.mode);
        boolean dungeon=a.mode==Session.DEPTHS;
        if (dungeon)c.gradient(c.left,c.top,1010-c.left,c.height,0x080a15,.95f,0,false);
        else c.gradient(c.left,c.top,c.span*.55f,c.height,0xfff7dc,a.mode==0?.18f:.07f,0,false);
        c.rect(c.left,c.top,c.span,82-c.top,BLACK,.97f);
        nav(BACK,t("<   BACK","<  返回"),55,20,113,true);
        nav(PREVIOUS,"<",218,20,48,true);
        c.text(MONO,dungeon?t("DUNGEON","地牢"):number(a.mode+1)+"  /  03",351,42,15,WHITE,MID,152);
        nav(NEXT,">",437,20,48,true);
        if(a.mode==Session.PORT)raceShortcut(666,20,248);
        nav(MANUAL,t("[F1]  CONTROLS","[F1]  操作"),1122,20,154,true);
        nav(OPTIONS,t("SETTINGS","设置"),1292,20,123,true);
        nav(LANGUAGE,t("中文","ENGLISH"),1433,20,104,true);
        c.text(TITLE,NAMES[a.mode],74,179,104,dungeon?WHITE:BLACK,LEFT,613);
        if (zh) {
            c.slash(80,253,96,41,7,BLACK,1);
            c.centre(CHINESE[a.mode],131,274,23,accent);
        }
        c.text(LABEL,objective(a.mode,zh),zh?200:80,274,zh?19:23,dungeon?WHITE:BLACK,LEFT,zh?472:601);
        c.slash(67,322,636,441,42,BLACK,.94f);
        c.text(MONO,t("STAGE","赛道"),138,350,14,MUTED,LEFT,0);
        c.text(MONO,t("S TIME","目标 S"),495,350,14,GOLD,MID,88);
        c.text(MONO,t("BEST","纪录"),635,350,14,MUTED,MID,0);
        for(int i=0;i<COUNTS[a.mode];i++) {
            Session s=a.catalog.preview(a.mode,i);
            float y=374+i*62,x=102-i*5.9f;
            boolean hot=i==a.choice;
            if(hot) c.slash(x-14,y,637,56,8,accent,1);
            else if(i==a.hover)c.slash(x-14,y,637,56,8,accent,.18f);
            else c.rect(x+7,y+55,571,1,0xbcc0dd,.24f);
            int col=hot?BLACK:WHITE;
            c.text(MONO,number(i+1),x+13,y+28,15,hot?BLACK:accent,LEFT,0);
            c.text(LABEL,caps(s.title(zh)),x+61,y+28,zh?22:25,col,LEFT,246);
            c.text(MONO,s.target()+"s",x+391,y+28,17,hot?BLACK:GOLD,MID,93);
            double best=a.scores.time(s.key());
            c.text(MONO,best>0?time(best):"--:--.---",x+562,y+28,15,hot?BLACK:best>0?WHITE:MUTED,RIGHT,146);
            if(hot)c.arrow(x+596,y+28,10,true,BLACK);
            else if(best>0)c.text(TITLE,s.grade(best),x+589,y+28,22,best<=s.target()?GOLD:WHITE,MID,0);
            target(i,x-11,y,632,59);
        }
        if(dungeon)loadout();
        c.slash(55,789,378,60,10,BLACK,.98f);
        String course=number(a.level+1);
        c.text(LABEL,t("ENTER   RUN  ","回车   开跑  ")+course,76,819,22,accent,LEFT,147);
        c.text(LABEL,dungeon?t("UNARMED","徒手开场"):t("1-6  /  QUICK START","数字键 1-6   开始"),414,819,17,WHITE,RIGHT,179);
        target(a.choice,55,789,388,60);
        boolean routes=WellRoute.available(a.mode,a.level);
        if(routes)routePicker();
        else if(dungeon){
            nav(MANUAL,t("F1    MOVEMENT  /  COMBAT","F1    移动与战斗操作"),453,797,425,true);
        }else{
            boolean over=a.hover==MARATHON;
            c.slash(453,789,425,60,10,over?accent:BLACK,.98f);
            c.text(LABEL,t("M   SIX-COURSE RUN","M   六关联跑"),477,819,20,over?BLACK:accent,LEFT,212);
            CircuitBook.Result full=a.circuits.best(a.mode);
            c.text(MONO,full==null?"--:--.---":time(full.total()),858,819,16,over?BLACK:WHITE,RIGHT,149);
            target(MARATHON,453,789,435,60);
        }
        boolean guide=a.hover==DEMO;
        c.slash(899,789,297,60,10,guide?WHITE:accent,1);
        c.tri(924,809,924,829,939,819,BLACK,1);
        String action=routes?t("V   WATCH","V  看示范"):t("V  S ROUTE ","V  S 示范 ")+course;
        c.text(LABEL,action,947,819,18,BLACK,LEFT,100);
        c.slash(1057,799,128,40,6,BLACK,.96f);
        c.text(MONO,GuideRuns.clock(a.mode,a.level,a.wellRoute()),1124,819,15,guide?WHITE:accent,MID,117);
        target(DEMO,899,789,307,60);
        if(a.canReplay())watchButton(1222,795,310,t("T   PERSONAL BEST  /  ","T   最佳回放  /  ")+course);
        else {
            c.slash(1216,789,321,60,10,BLACK,.96f);
            boolean hasTime=a.scores.time(a.mode*100+a.level)>0;
            String hint=hasTime?t("NO RECORDING FOR THIS BEST","本关最佳录像不可用"):
                    t("SET A TIME TO UNLOCK REPLAY","通关后可回放个人最佳");
            c.text(LABEL,hint,1380,819,17,MUTED,MID,292);
        }
    }

    private void routePicker(){
        WellRoute selection=a.wellRoute();
        c.slash(453,789,425,60,10,BLACK,.98f);
        nav(PREV_ROUTE,"<  Q",459,797,68,true);
        nav(NEXT_ROUTE,"E  >",805,797,68,true);
        String index=number(selection.ordinal()+1)+" / "+number(WellRoute.COUNT);
        c.text(MONO,index,592,819,14,accent,MID,93);
        c.text(LABEL,caps(selection.title(zh)),719,819,zh?20:19,WHITE,MID,155);
        target(DEMO,536,789,266,60);
    }

    private void loadout() {
        c.text(LABEL,t("WEAPON","武器"),129,478,17,MUTED,LEFT,144);
        c.text(LABEL,t("LMB","左键")+"   /   "+a.options.keys.label(PRIMARY),319,478,17,MUTED,LEFT,143);
        c.text(LABEL,t("RMB","右键")+"   /   "+a.options.keys.label(SECONDARY),491,478,17,MUTED,LEFT,185);
        gear(526,WHITE,t("FISTS","徒手"),t("Punch","出拳"),t("Kick or grapple","飞踢或钩索"));
        gear(579,ICE,t("MOONBLADE","月刃"),t("Slash","挥砍"),t("Throw blade","投刀"));
        gear(632,GOLD,t("PISTOL","手枪"),t("Fire or bash","开火或砸击"),t("Disarm by throw","投枪缴械"));
        c.line(117,667,672,667,1,MUTED,.54f);
        c.text(LABEL,t("Run over a weapon with empty hands to catch it.","空手靠近就能接武器。枪里还剩几发，接到手里就有几发。"),
                116,694,zh?17:19,WHITE,LEFT,539);
        c.text(LABEL,t("A dropped pistol keeps its remaining rounds.","从高处踩中敌人，按住跳跃可借力弹起。"),
                113,725,zh?17:19,MUTED,LEFT,536);
    }

    private void gear(float y,int color,String name,String attack,String alt) {
        c.diamond(119,y,6,color,1);
        c.text(LABEL,name,142,y,zh?21:20,color,LEFT,157);
        c.text(LABEL,attack,319,y,zh?20:21,WHITE,LEFT,159);
        c.text(LABEL,alt,491,y,zh?20:21,WHITE,LEFT,194);
    }

    private void watchButton(float x,float y,float width,String label){
        boolean hot=a.hover==WATCH;
        c.slash(x-4,y-4,width+8,55,9,BLACK,.98f);
        c.slash(x,y,width,47,9,hot?WHITE:accent,1);
        c.tri(x+24,y+13,x+24,y+34,x+40,y+23,BLACK,1);
        c.text(LABEL,label,x+55,y+23,19,BLACK,LEFT,width-69);
        target(WATCH,x,y,width+9,47);
    }

    private void option(int id,String name,float x,float y,float w,boolean selected) {
        int bg=selected?accent:0x252635;
        c.slash(x,y,w,59,10,bg,selected?1:.96f);
        c.text(LABEL,name,x+30,y+29,zh?22:25,selected?BLACK:WHITE,LEFT,w-70);
        if(selected)c.arrow(x+w-26,y+29,9,true,BLACK);
        target(id,x,y,w+10,59);
    }

    private void circuit() {
        boolean complete=a.circuit!=null&&a.circuit.complete();
        CircuitBook.Result old=complete&&a.circuit.record?a.circuit.previous:a.circuits.best(a.mode);
        CircuitBook.Result result=complete?a.circuit.result():old;
        c.background(a.mode);
        c.fill(BLACK,.55f);
        c.quad(c.left,c.top,856,c.top,686,c.bottom,c.left,c.bottom,BLACK,.94f);
        nav(BACK,t("<   COURSES","<  选关"),41,30,154,true);
        c.text(LABEL,NAMES[a.mode],248,53,25,accent,LEFT,407);
        c.text(TITLE,complete?t("FINISHED","全程完赛"):t("CIRCUIT","六关联跑"),
                89,187,zh?79:110,WHITE,LEFT,629);
        int target=0;
        for(int i=0;i<COUNTS[a.mode];i++)target+=a.catalog.preview(a.mode,i).target();
        c.text(LABEL,complete?t("TOTAL TIME","全程用时"):t("PERSONAL BEST","全程最佳"),
                97,314,22,accent,LEFT,325);
        if(complete){
            int grade=result.total()<=target?GOLD:WHITE;
            String rank=result.total()<=target?"S":result.total()<=target*1.30?"A":result.total()<=target*1.75?"B":"C";
            c.slash(602,271,82,79,15,grade,1);
            c.text(TITLE,rank,650,311,53,BLACK,MID,72);
        }
        c.text(MONO,result==null?"--:--.---":time(result.total()),91,406,60,WHITE,LEFT,610);
        if(complete){
            c.text(LABEL,a.circuit.record?t("NEW CIRCUIT RECORD","刷新全程纪录"):
                    t("BEST    ","全程最佳    ")+time(old.total()),97,498,24,a.circuit.record?MINT:WHITE,LEFT,405);
            if(old!=null)c.text(MONO,diff(result.total()-old.total())+"s",661,498,18,
                    deltaColor(result.total()-old.total()),RIGHT,186);
            c.text(LABEL,t("RETRIES   ","重试次数   ")+result.retries(),99,549,18,MUTED,LEFT,400);
        } else {
            c.text(LABEL,t("Run all six courses in order. Every attempt counts.","依次跑完六关。即使重试，已经用掉的时间也会保留。"),96,497,20,WHITE,LEFT,615);
            c.text(LABEL,t("Pauses and menus stop the clock. Leaving ends the run.","暂停和选单不计时。返回选关会结束本次连跑。"),96,546,20,MUTED,LEFT,604);
        }
        option(0,complete?t("COURSE SELECT","返回选关"):t("START CIRCUIT    [M]","开始连跑   [M]"),97,644,493,a.choice==0);
        option(1,complete?t("RUN AGAIN    ","再跑一次   ")+a.options.keys.retryLabel():t("BACK","返回选关"),83,728,493,a.choice==1);

        c.slash(853,121,643,579,48,BLACK,.94f);
        c.text(LABEL,t("COURSE","赛道"),947,166,18,MUTED,LEFT,240);
        c.text(LABEL,t("S TARGET","S 目标"),1275,166,18,GOLD,MID,135);
        c.text(LABEL,complete?t("THIS RUN","本次"):t("BEST RUN","最佳全程"),1454,166,18,WHITE,RIGHT,136);
        for(int i=0;i<COUNTS[a.mode];i++){
            float y=231+i*71;
            Session s=a.catalog.preview(a.mode,i);
            float l=927-i*6;
            c.rect(l,y-32,538,1,WHITE,.21f);
            c.text(MONO,number(i+1),l,y,17,accent,LEFT,52);
            c.text(LABEL,caps(s.title(zh)),l+52,y,zh?20:23,WHITE,LEFT,237);
            c.text(MONO,s.target()+"s",1275,y,16,GOLD,MID,68);
            double t=result==null?0:result.leg(i);
            c.text(MONO,t>0?time(t):"--:--.---",1454,y,15,t>0&&t<=s.target()?MINT:WHITE,RIGHT,138);
            if(result!=null && result.attempts(i)>1)c.text(LABEL,
                    t("RETRIES  ","重试  ")+(result.attempts(i)-1),l+52,y+21,11,MUTED,LEFT,150);
        }
        c.slash(866,620,604,52,9,accent,1);
        c.text(LABEL,t("S TARGET    /    ALL SIX","全程 S 目标"),898,645,21,BLACK,LEFT,302);
        c.text(MONO,time(target),1454,645,20,BLACK,RIGHT,213);
        if(a.canReplay())watchButton(1074,750,376,t("T  REPLAY LAST COURSE","T   观看最后一关"));
    }

    private void pause(){
        c.fill(BLACK,.53f);
        c.quad(c.left,c.top,708,c.top,553,c.bottom,c.left,c.bottom,BLACK,.96f);
        c.text(TITLE,t("PAUSE","暂停"),96,174,zh?83:106,WHITE,LEFT,0);
        c.text(LABEL,number(a.level+1)+"  /  "+caps(a.game.title(zh)),101,276,25,accent,LEFT,443);
        String retry=t("RESTART     ","重新开始  ")+a.options.keys.retryLabel();
        String[] labels=zh?new String[]{"继续",retry,"操作说明","设置","选关"}
                :new String[]{"RESUME",retry,"CONTROLS","SETTINGS","COURSE SELECT"};
        if(a.circuit!=null)labels[4]=t("END CIRCUIT","结束连跑，返回选关");
        for(int i=0;i<labels.length;i++)option(i,labels[i],106-i*10,333+i*75,425,a.choice==i);
        c.mono(time(a.circuit==null?a.game.time():a.circuit.elapsed(a.game)),84,771,26,WHITE);
        c.label(a.circuit==null?t("CLOCK STOPPED","计时暂停"):t("CIRCUIT PAUSED","全程计时暂停"),87,817,17,MUTED);
    }

    private void help() {
        c.fill(BLACK,1);
        c.poster(a.mode,851,c.top,c.right-846,c.height,0,a.mode==0?.671f:a.mode==1?.69f:.729f,1);
        c.quad(c.left,c.top,1007,c.top,853,c.bottom,c.left,c.bottom,BLACK,.966f);
        nav(BACK,t("<   BACK","<  返回"),46,34,120,true);
        nav(PREVIOUS,"<",493,34,55,true);
        c.text(LABEL,NAMES[a.mode],677,56,25,accent,MID,225);
        nav(NEXT,">",804,34,55,true);
        c.text(TITLE,t("CONTROLS","操作指南"),78,152,zh?66:83,WHITE,LEFT,801);
        c.text(LABEL,objective(a.mode,zh),84,245,zh?23:28,accent,LEFT,770);
        String[][] rows=controls(a.mode,zh,a.options.keys);
        for(int i=0;i<rows.length;i++) {
            float y=314+54*i;
            c.slash(83,y-19,190,38,6,0x343443,1);
            c.text(MONO,rows[i][0],181,y,16,accent,MID,170);
            c.text(LABEL,rows[i][1],308,y,zh?19:23,WHITE,LEFT,523);
        }
        c.text(LABEL,t("Move or act to start the clock. Looking around is free.",
                "移动或使用技能才会起表，可以先观察路线。"),78,815,zh?18:21,MUTED,LEFT,744);
        if(a.mode==Session.DEPTHS)c.text(LABEL,t("COURSE SELECT     Q / E   Route     V   Watch     T   Your best",
                "选关按 Q / E 切换路线，V 看示范，T 回放个人最佳。"),78,852,zh?18:21,accent,LEFT,744);
        else c.text(LABEL,t("COURSE SELECT     M   Circuit     /     V   S route     /     T   Your best",
                "选关时按 M 六关联跑，V 观看示范，T 回放个人最佳。"),78,852,zh?18:21,accent,LEFT,744);
    }

    private static String[][] controls(int mode,boolean zh,KeyLayout k) {
        String move=zh?"跑动，自带加速":"Run at full speed";
        String look=(zh?"转向与瞄准，键盘可用  ":"Look and aim. Keyboard   ")+k.lookKeys();
        if(!k.changed(LOOK_UP) && !k.changed(LOOK_LEFT) && !k.changed(LOOK_DOWN) && !k.changed(LOOK_RIGHT))
            look=zh?"转向与瞄准，方向键也可使用":"Look and aim. Arrow keys also work";
        String slide=k.label(SLIDE)+" / "+k.label(SLIDE_ALT);
        String jump=zh?"跳跃，按住 "+slide+" 滑铲":"Jump. Hold "+slide+" to slide";
        String turn=zh?"掉头，按住 "+k.label(MAP)+" 查看地图":"Turn around / Hold "+k.label(MAP)+" for the map";
        String end=zh?"立即重开，暂停时计时停止":"Restart instantly / Pause the clock";
        String[] motion={k.movement(zh),move},camera={"MOUSE",look};
        String[] pivot={k.label(TURN_AROUND)+"  /  "+k.label(MAP),turn},restart={k.label(RETRY)+"  /  ESC",end};
        String left="LMB  /  "+k.label(PRIMARY),right="RMB  /  "+k.label(SECONDARY);
        if(mode==Session.DEPTHS) return new String[][]{
            motion,camera,{k.label(JUMP),zh?"踩杀时按住再跳，"+slide+" 滑铲":"Hold to bounce off a stomp. "+slide+" slides"},
            {k.label(DASH),zh?"冲刺中可以转弯，撞碎敌人或木门":"Steer a dash through enemies or timber"},
            {left,zh?"出拳、挥刀、开枪。空枪可近身砸击":"Punch, slash, fire or bash with an empty gun"},
            {right,zh?"空手飞踢或钩索，持武器时投掷":"Kick or hook unarmed. Throw a held weapon"},
            {k.label(SPECIAL),zh?"蓄满后化魔，撞碎敌人并加速":"At full charge, transform to rush through foes"},
            pivot,restart};
        if (mode==0) return new String[][]{
            motion,camera,{k.label(JUMP),jump},{k.label(DASH),zh?"冲刺，穿过敌人或撞破木障":"Dash through spirits and timber gates"},
            {left,zh?"射击，11 米内可击破封印":"Fire. Break seals within 11 m"},
            {right,zh?"牵引至 22 米内的封印或金环":"Zip to seals or gold rings within 22 m"},
            {k.label(SPECIAL),zh?"蓄满后化魔，撞碎敌人并加速":"Transform at full charge. Rush through foes"},
            pivot,restart};
        if (mode==1)return new String[][]{
            motion,camera,{k.label(JUMP),jump},{k.label(DASH),zh?"喷射冲刺，靠近条纹松树时借力弹跃":"Jet forward or kick off a striped pine"},
            {left,zh?"开火，空手可近距离释放磁力":"Fire or pulse with the empty glove"},
            {right,zh?"投掷整把武器，命中后夺取下一把":"Throw a weapon to steal another"},
            {k.label(SPECIAL),zh?"吸取掉落的装备":"Pull a dropped tool into your hand"},
            pivot,restart};
        return new String[][]{
            motion,camera,{k.label(JUMP)+" / "+left,zh?"跳跃，长按可在黄边自动起跳":"Jump. Hold to leap at yellow edges"},
            {k.label(DASH)+" / "+right,zh?"消耗半格能量突进":"Burst using half a charge"},
            {slide,zh?"滑过低矮的扫描门":"Slide beneath low scanners"},
            {k.label(RUN_FORWARD),zh?"正对磁轨或跑墙加速，按 "+k.label(JUMP)+" 跳出":"Ride a rail or wall. "+k.label(JUMP)+" to detach"},
            {k.label(SPECIAL),zh?"返回上一个计时门，时间继续":"Recover at the last gate. Clock keeps running"},
            pivot,restart};
    }

    private void settings() {
        c.fill(BLACK,.975f);
        c.grain(0x696582,.078f);
        nav(BACK,t("<   BACK","<  返回"),42,30,120,true);
        c.text(TITLE,t("SETTINGS","设置"),253,76,zh?56:64,WHITE,LEFT,612);
        option(KEYBOARD,t("KEY BINDINGS    [K]","键盘布局    [K]"),1050,43,322,a.choice==KEYBOARD);
        Options o=a.options;
        String[] names=zh?new String[]{"鼠标灵敏度","垂直视野","镜头动感","音乐","音效","渲染精度","全屏","垂直同步","路线引导","最佳幽灵","反转鼠标纵轴","帧率显示","语言"}
                :new String[]{"MOUSE SENSITIVITY","VERTICAL FOV","CAMERA MOTION","MUSIC","EFFECTS","RENDER SCALE","FULLSCREEN","V-SYNC","ROUTE GUIDE","BEST GHOST","INVERT MOUSE Y","FPS COUNTER","LANGUAGE"};
        String quality=switch(o.quality){case 0->"720p";case 1->"1080p";default->t("HIGH","高");};
        String[] values={o.sensitivity+"%",o.fov+"°",o.motion+"%",o.music+"%",o.effects+"%",quality,
                toggle(o.fullscreen),toggle(o.vsync),toggle(o.guide),toggle(o.ghost),toggle(o.invert),toggle(o.showFps),zh?"简体中文":"ENGLISH"};
        float[] amounts={o.sensitivityPosition(),(o.fov-55)/40f,o.motion*.01f,o.music*.01f,o.effects*.01f};
        for(int i=0;i<SETTINGS_COUNT;i++){
            boolean hot=a.choice==i;
            float y=154+i*53;
            if(hot)c.slash(227,y-23,1156,47,8,accent,1);
            else c.rect(243,y+26,1112,1,WHITE,.16f);
            int ink=hot?BLACK:WHITE;
            c.text(LABEL,names[i],260,y,zh?20:23,ink,LEFT,435);
            if(i<5) {
                c.rect(795,y-3,520,6,hot?WHITE:0x383a4f);
                c.rect(795,y-3,520*amounts[i],6,hot?BLACK:accent);
                c.slash(787+520*amounts[i],y-11,12,22,5,hot?BLACK:accent,1);
                c.text(MONO,values[i],765,y,17,ink,RIGHT,116);
            } else {
                c.text(LABEL,values[i],1050,y,zh?19:22,hot?BLACK:accent,MID,431);
                c.arrow(802,y,8,false,ink); c.arrow(1300,y,8,true,ink);
            }
            target(i,236,y-25,1149,52);
        }
        c.text(MONO,t("ESC   BACK     F11   FULLSCREEN     L   LANGUAGE","Esc 返回    F11 全屏    L 切换语言"),252,861,15,MUTED,LEFT,726);
        c.text(LABEL,t("ARROWS  /  CLICK TO CHANGE","方向键或鼠标调整"),1359,861,17,MUTED,RIGHT,360);
    }

    private String toggle(boolean b){return b?t("ON","开"):t("OFF","关");}

    private void keyboard(){
        c.fill(BLACK,1);
        c.grain(0x696582,.08f);
        nav(BACK,a.listening?t("<  CANCEL","<  取消"):t("<  SETTINGS","<  设置"),39,33,144,true);
        c.text(TITLE,t("KEY BINDINGS","键盘布局"),225,73,zh?50:56,WHITE,LEFT,640);
        KeyLayout keys=a.options.keys;
        c.text(LABEL,keys.custom()?t("CUSTOM","自定义"):t("DEFAULT","默认"),1384,76,22,accent,RIGHT,242);
        c.text(LABEL,t("MOVEMENT","移动"),224,151,21,accent,LEFT,510);
        c.text(LABEL,t("ACTIONS   /   AIM","动作与转向"),833,151,21,accent,LEFT,520);
        int rows=KeyLayout.COUNT/2;
        for(int i=0;i<KeyLayout.COUNT;i++){
            float x=i<rows?211:820,y=203+(i%rows)*55;
            boolean hot=a.choice==i;
            boolean listening=hot&&a.listening;
            int fill=listening?GOLD:hot?accent:NAVY;
            KeyLayout.Action action=KeyLayout.action(i);
            c.slash(x,y-23,556,47,8,fill,hot?1:.91f);
            c.text(LABEL,action.title(zh),x+24,y,zh?19:23,hot?BLACK:WHITE,LEFT,330);
            c.slash(x+395,y-17,143,35,6,hot?BLACK:0x303344,1);
            c.text(MONO,listening?t("PRESS KEY","请按键"):keys.label(action),x+470,y,17,
                    listening?GOLD:keys.changed(action)||hot?accent:WHITE,MID,125);
            target(i,x,y-26,564,53);
        }
        String help;
        if(a.listening)help=a.reservedKey?t("Choose a single available key or press Esc to cancel.","请换一个可用的单键，或按 Esc 取消。"):
                t("Press a key to bind it. Esc cancels.","按下要使用的按键，按 Esc 取消。");
        else if(a.confirmDefaults)help=t("Press again to reset all bindings. Esc cancels.","再按一次恢复全部默认键位，按 Esc 取消。");
        else help=t("Click an action or press Enter. Assigned keys swap places.","点击动作或按回车改键。已有用途的按键会互换。");
        c.text(LABEL,help,218,719,zh?19:22,a.listening||a.confirmDefaults?GOLD:WHITE,LEFT,779);
        option(KeyLayout.COUNT,a.confirmDefaults?t("CONFIRM RESET","确认恢复"):t("RESTORE DEFAULTS","恢复默认键位"),
                1042,691,337,a.choice==KeyLayout.COUNT);
        c.rect(218,781,1165,1,MUTED,.42f);
        c.text(LABEL,t("FIXED    ESC / P   Pause      F1   Controls      F3   FPS      F11   Fullscreen      L   Language",
                "固定按键    Esc / P  暂停      F1  操作      F3  帧率      F11  全屏      L  语言"),218,811,18,MUTED,LEFT,1163);
        c.text(LABEL,t("Either Shift or Ctrl key works. Mouse buttons stay active. Menus and replays have their own shortcuts.",
                "Shift、Ctrl 左右通用。鼠标左右键始终可用。菜单和回放有各自的快捷键。"),218,849,17,MUTED,LEFT,1163);
    }

    private void results() {
        Session s=a.game;
        boolean won=s.state()==Run.State.CLEARED;
        boolean last=a.level+1==COUNTS[a.mode];
        int theme=won?accent:RED;
        c.fill(BLACK,.83f);
        c.quad(c.left,c.top,883,c.top,696,c.bottom,c.left,c.bottom,BLACK,.87f);
        c.slash(78,56,459,45,9,theme,1);
        c.text(LABEL,NAMES[a.mode]+"   /   "+number(a.level+1)+"    "+caps(s.title(zh)),105,79,21,BLACK,LEFT,404);
        c.text(TITLE,won?t("CLEAR","过关"):t("CAUGHT","失手"),84,208,zh?98:140,WHITE,LEFT,496);
        if(won) {
            c.slash(577,127,152,164,25,theme,1);
            c.text(TITLE,s.grade(s.time()),666,210,116,BLACK,MID,125);
        }
        c.text(MONO,time(s.time()),89,374,65,theme,LEFT,650);
        RecordBook.Best best=a.record?a.previous:a.scores.best(s.key());
        double old=best==null?0:best.time();
        if(a.record) c.text(LABEL,t("NEW PERSONAL BEST","刷新个人纪录"),96,452,26,MINT,LEFT,369);
        else c.text(LABEL,t("BEST","个人纪录")+"   "+(old>0?time(old):"--:--.---"),96,452,23,WHITE,LEFT,390);
        if(won&&old>0)c.text(MONO,diff(s.time()-old)+"s",708,452,22,deltaColor(s.time()-old),RIGHT,224);
        c.text(LABEL,t("S TARGET","S 目标")+"   "+time(s.target()),96,513,22,MUTED,LEFT,475);
        if(won && a.suggestedLeg()!=null)trainingLink(s,a.suggestedLeg());
        c.text(LABEL,t("ROUTE","路线复盘"),889,84,31,WHITE,LEFT,215);
        if(a.canReplay()) watchButton(1115,60,199,t("T   REPLAY","T   本局回放"));
        c.text(MONO,Math.round(s.player.travel)+" M",1495,87,20,theme,RIGHT,282);
        maps.draw(s,a.resultOpponent(),892,144,593,386,false,true,a.suggestedRoute(),GOLD);
        c.text(LABEL,stats(s),889,582,21,WHITE,LEFT,615);
        if(a.resultOpponent()!=null){
            String legend=a.racingRival()?t("RIVAL","对手路线"):
                    a.benchmark!=null || a.resultReference()==RaceSplits.Reference.GUIDE?
                    t("S ROUTE","示范路线"):t("PREVIOUS BEST","之前的最佳路线");
            c.line(894,627,939,627,3,WHITE,1);
            c.text(LABEL,t("THIS RUN","本次路线"),955,627,17,WHITE,LEFT,164);
            c.line(1130,627,1175,627,5,CourseChart.REFERENCE,1);
            c.text(LABEL,legend,1191,627,17,CourseChart.REFERENCE,LEFT,147);
            if(a.suggestedRoute()!=null){
                c.line(1355,627,1396,627,6,GOLD,1);
                c.text(LABEL,t("TRAIN","练习段"),1412,627,17,GOLD,LEFT,86);
            }
        }
        if(a.benchmark!=null) {
            double rival=a.benchmark.time();
            String label=a.racingRival()?t("RIVAL   ","对手用时   "):t("S ROUTE   ","示范用时   ");
            c.text(LABEL,label+time(rival),890,670,21,accent,LEFT,336);
            if(won)c.text(MONO,diff(s.time()-rival)+"s",1490,670,20,deltaColor(s.time()-rival),RIGHT,241);
        }
        String exit=a.circuit==null?t("COURSE SELECT","选择关卡"):t("END CIRCUIT","结束连跑，返回选关");
        if(won) {
            option(0,last?(a.mode==Session.DEPTHS?t("TITLE SCREEN","返回标题"):t("WORLDS","返回世界")):t("NEXT COURSE","下一关"),91,620,490,a.choice==0);
            String retry=t("RETRY   ","重跑   ")+a.options.keys.retryLabel();
            option(1,a.circuit==null?retry:retry+t("    ADD TIME","    用时累计"),80,696,490,a.choice==1);
            option(2,exit,69,772,490,a.choice==2);
        } else {
            option(0,t("RETRY   ","重跑   ")+a.options.keys.retryLabel(),91,620,490,a.choice==0);
            option(1,exit,80,696,490,a.choice==1);
        }
        if(a.circuit!=null){
            c.text(LABEL,t("CIRCUIT   /   TOTAL","连跑   /   累计用时"),891,709,18,MUTED,LEFT,430);
            c.text(MONO,time(a.circuit.elapsed(s)),889,773,36,accent,LEFT,527);
            c.text(LABEL,t("All retries count toward your total.","重试产生的时间也计入全程。"),891,827,17,WHITE,LEFT,536);
        } else if(a.replayHits()>0){
            combatReview(s.bell.chainMoves);
        } else if(won&&last) {
            c.text(TITLE,NAMES[a.mode],888,735,56,theme,LEFT,604);
            c.text(LABEL,t("COURSES CLEARED","已通关")+"    "+a.scores.completed(a.mode)+" / "+COUNTS[a.mode],
                    891,799,23,WHITE,LEFT,574);
        } else if(won) {
            c.text(LABEL,t("UP NEXT","下一关"),891,731,18,MUTED,LEFT,0);
            c.text(TITLE,caps(a.catalog.preview(a.mode,a.level+1).title(zh)),889,793,zh?37:54,WHITE,LEFT,611);
        } else {
            String hint;
            if(s.bell!=null)hint=t("Dash through a hunter to break its mask.","冲刺撞碎追猎者的面具。");
            else if(s.other instanceof Whiteout snow && snow.count()==0)
                hint=t("Fire with LMB when the cross turns cyan. Strafe to dodge.",
                        "准星变青时按左键开火，左右移动躲避来袭火力。");
            else hint=t("Throw an empty tool at a drone to take its weapon.","把空枪掷向敌机，就能夺取下一把武器。");
            c.text(LABEL,hint,890,739,22,theme,LEFT,606);
        }
    }

    private void trainingLink(Session race,RaceSplits.Row row){
        boolean hot=a.hover==TRAIN_LEG;
        int bg=hot?WHITE:GOLD;
        c.slash(88,549,619,53,10,hot?0x3c3f51:0x252738,1);
        c.slash(88,549,172,53,10,bg,1);
        String button=a.legBinding()+t("   TRAIN LEG","   练这段");
        c.text(LABEL,button,178,575,20,BLACK,MID,146);
        String leg=ReplaySplits.title(a,race,row);
        String ref=ReplaySplits.reference(a,a.resultReference());
        c.text(LABEL,leg+t("   vs   ","    对比   ")+ref,283,575,18,WHITE,LEFT,276);
        c.text(MONO,diff(row.segmentDelta())+"s",687,575,19,GOLD,RIGHT,118);
        targets.add(new Hit(TRAIN_LEG,88,549,619,53,10));
    }

    private void combatReview(Chain chain){
        int count=chain.recentCount();
        float gap=10,w=(600-(count-1)*gap)/count;
        c.text(LABEL,t("HIT REPLAY","动作回放"),891,711,21,WHITE,LEFT,174);
        c.text(LABEL,t("0.5x    NUMBER TO WATCH     B  IN REPLAY","0.5x    按数字慢放    回放中 B 接手"),
                1490,711,18,MUTED,RIGHT,400);
        for(int i=0;i<count;i++){
            Chain.Defeat hit=chain.recent(i);
            int id=REPLAY_HIT+i;
            boolean hot=a.hover==id;
            float x=884+(w+gap)*i;
            int mark=switch(hit.by()){
                case CUT,KNIFE -> MINT;
                case SHOT,HEAD,THROW,BASH -> GOLD;
                default -> 0xff5b38;
            };
            c.slash(x,738,w,95,12,hot?WHITE:0x252738,1);
            c.slash(x+9,738,29,25,3,mark,1);
            c.text(MONO,a.hitBinding(i),x+25,751,17,BLACK,MID,22);
            c.text(LABEL,Hud.hitName(hit.by(),zh),x+w*.5f+6,778,zh?25:20,hot?BLACK:WHITE,MID,w-16);
            c.text(MONO,time(hit.time()),x+w*.5f+3,812,17,hot?BLACK:mark,MID,w-12);
            targets.add(new Hit(id,x,738,w,95,12));
        }
    }

    private String stats(Session s){
        if(s.mode==Session.DEPTHS){
            Run r=s.bell;
            return t("SEALS ","封印 ")+r.count+"/"+r.taken.length+
                    t("     KILLS ","     击倒 ")+r.kills+t("     CATCHES ","     接武器 ")+r.chainMoves.weapons.catches+
                    t("     HITS TAKEN ","     受击 ")+r.hitsTaken;
        }
        if(s.bell!=null)return t("SEALS ","封印 ")+s.bell.count+" / "+s.bell.taken.length+
                t("     DASHES ","     冲刺 ")+s.bell.dashes+t("     GRAPPLES ","     牵引 ")+s.bell.grapples;
        if(s.other instanceof Breakline b)return t("GATES ","计时门 ")+b.gates+"/"+b.gateCount()+
                t("     FALLS ","     掉落 ")+b.falls+t("     WALL RUNS ","     跑墙 ")+b.walls;
        Whiteout w=(Whiteout)s.other;
        return t("DRONES ","击落 ")+w.count()+" / "+w.total()+t("     SHIELDS LEFT ","     剩余护盾 ")+w.player.hearts;
    }

    private void quit(){
        c.fill(BLACK,1);
        c.grain(0x8895c1,.063f);
        logo(667,247,56);
        boolean ending=a.page==Page.END_CIRCUIT;
        c.text(TITLE,ending?t("END THIS CIRCUIT?","结束本次连跑？"):t("LEAVE THE GAME?","退出游戏？"),800,422,80,WHITE,MID,1234);
        if(ending)c.text(LABEL,t("You keep your course records but lose this circuit's progress.",
                "已获得的单关纪录会保留。本次连跑进度将会丢失。"),800,513,zh?22:26,accent,MID,1234);
        option(0,t("STAY","返回"),433,585,334,a.choice==0);
        option(1,ending?t("END CIRCUIT","结束连跑"):t("QUIT","退出游戏"),815,585,334,a.choice==1);
    }
}
