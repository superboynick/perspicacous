package bell;

import bell.game.Run;
import bell.ui.Canvas;
import bell.workshop.MapReplay;

import static bell.Catalog.number;
import static bell.Catalog.time;
import static bell.KeyLayout.Action.*;
import static bell.Workshop.*;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static java.lang.Math.*;

/** A synchronized view of one actual race, using the editor's tile coordinates. */
final class ReviewPanel {
    private static final int PANEL=0x242739, INK=0x171925, GRAY=0x444858, CORAL=0xff6543;
    private static final int BEGIN=439, END=991;
    private static final String[] SPEEDS={"0.25x","0.5x","1x","2x"};
    private final Workshop a;
    private final Canvas c;
    private final MapBoard map;
    private final WorkshopUi ui;

    ReviewPanel(Workshop a,Canvas c,MapBoard board,WorkshopUi ui){
        this.a=a;
        this.c=c;
        this.map=board;
        this.ui=ui;
    }

    static int tickAt(float x,int length){
        return max(0,min(length,round((x-BEGIN)/(END-BEGIN)*length)));
    }
    private String t(String en,String zh){return a.t(en,zh);}

    void draw(){
        c.fill(BLACK,1);
        c.grain(0x83899f,.075f);
        ui.logo(32,56,47);
        c.slash(295,32,198,48,10,ICE,1);
        c.text(LABEL,t("ROUTE REVIEW","路线复盘"),400,56,24,BLACK,MID,172);
        c.text(TITLE,ui.name(),540,56,34,WHITE,LEFT,300);
        c.text(MONO,number(a.level+1)+"  /  "+a.slot.code(),1002,56,16,MUTED,RIGHT,180);
        ui.control(EXPORT_RUN,t("X   Export race","X   导出挑战"),1040,31,178,49,false);
        ui.control(FOLDER,t("O   Folder","O   目录"),1229,31,131,49,false);
        ui.control(Workshop.BACK,t("Esc   Edit map","Esc   回工坊"),1371,31,196,49,false);
        c.rect(32,104,1535,2,GRAY);
        tracks();
        map.draw(a.slot,0,0,0,false,a.review);
        keyboard();
        details();
        timeline();
        c.rect(32,846,1535,2,GRAY);
        String line=t("Click the route to seek     Space  Play     ,  .  One tick     [  ]  Input     A  D  Seal     Left  Right  1 sec     Up  Down  Speed",
                "点地图定位       空格播放       逗号 句号 单步       [  ] 跳动作       A  D 跳封印       左右 一秒       上下 变速");
        c.text(LABEL,a.noticeTime>0?a.notice:line,34,873,17,a.noticeTime>0?GOLD:MUTED,LEFT,1532);
    }

    private void tracks(){
        c.text(LABEL,t("RACES","选择路线"),32,147,23,WHITE,LEFT,208);
        c.text(MONO,"1 - 4",291,147,16,MUTED,RIGHT,110);
        for(WorkshopRace.Source origin:WorkshopRace.Source.values()){
            int i=origin.ordinal(),x=32,y=176+56*i;
            MapReplay run=a.race.get(origin);
            boolean on=a.race.source==origin;
            boolean hot=run!=null && ui.hit(SOURCE+i,x,y,259,49);
            int fg=on||hot?BLACK:run==null?0x757988:WHITE;
            c.rect(x,y,259,49,hot?WHITE:on?ICE:PANEL);
            c.text(MONO,""+(i+1),x+13,y+24,16,fg,LEFT,24);
            c.text(LABEL,ui.tag(origin),x+44,y+24,19,fg,LEFT,70);
            String value=run!=null?time(run.ticks()/(double)Run.HZ):"--:--.---";
            c.text(MONO,value,x+246,y+24,16,fg,RIGHT,124);
        }
        c.rect(32,414,259,2,GRAY);
        c.text(LABEL,t("INPUTS","当前按键"),32,451,22,WHITE,LEFT,155);
        c.text(MONO,"120 HZ",291,451,15,MUTED,RIGHT,95);
    }

    private void key(int bit,KeyLayout.Action action,int x,int y,int w,int color,String label){
        boolean held=(a.review.keys()&bit)!=0;
        c.rect(x,y,w,51,held?color:PANEL);
        c.rect(x,y+47,w,4,held?WHITE:GRAY);
        String binding=a.options.keys.label(action);
        if(label==null)c.text(MONO,binding,x+w*.5f,y+24,19,held?BLACK:WHITE,MID,w-12);
        else{
            c.text(MONO,binding,x+10,y+24,15,held?BLACK:color,LEFT,w*.39f);
            c.text(LABEL,label,x+w-10,y+24,17,held?BLACK:WHITE,RIGHT,w*.44f);
        }
    }

    private void keyboard(){
        key(WorkshopReview.FORWARD,RUN_FORWARD,120,483,82,ICE,null);
        key(WorkshopReview.LEFT,STRAFE_LEFT,32,541,82,ICE,null);
        key(WorkshopReview.BACK,RUN_BACK,120,541,82,ICE,null);
        key(WorkshopReview.RIGHT,STRAFE_RIGHT,208,541,83,ICE,null);
        key(WorkshopReview.FIRE,PRIMARY,32,609,126,GOLD,t("Fire","射击"));
        key(WorkshopReview.HOOK,SECONDARY,165,609,126,GOLD,t("Hook","钩索"));
        key(WorkshopReview.DASH,DASH,32,667,126,MINT,t("Dash","冲刺"));
        key(WorkshopReview.POWER,SPECIAL,165,667,126,CORAL,t("Demon","化魔"));
        key(WorkshopReview.JUMP,JUMP,32,725,126,ICE,t("Jump","跳跃"));
        key(WorkshopReview.SLIDE,SLIDE,165,725,126,ICE,t("Slide","滑铲"));
        key(WorkshopReview.TURN,TURN_AROUND,32,783,259,PLUM,t("Quick turn","快速掉头"));
    }

    private void details(){
        WorkshopReview review=a.review;
        Run r=review.scene.bell;
        int x=1143, w=424;
        c.text(MONO,time(r.time()),x,410,32,GOLD,LEFT,228);
        c.text(MONO,"/ "+time(review.length()/(double)Run.HZ),x+w,414,19,MUTED,RIGHT,180);
        float velocity=round(r.player.speed*10)/10f, height=round(r.player.y*10)/10f;
        c.rect(x,449,w,4,PANEL);
        c.rect(x,449,w*min(1,velocity/34),4,ICE);
        c.text(LABEL,t("Speed","速度"),x,490,18,MUTED,LEFT,82);
        c.text(MONO,velocity+" M/S",x+204,490,17,ICE,RIGHT,122);
        c.text(LABEL,t("Height","高度"),x+234,490,18,MUTED,LEFT,77);
        c.text(MONO,height+" M",x+w,490,17,WHITE,RIGHT,106);
        c.text(LABEL,t("Seals","封印"),x,535,18,MUTED,LEFT,83);
        c.text(MONO,r.count+" / "+r.taken.length,x+204,535,18,ICE,RIGHT,112);
        c.text(LABEL,t("Planks","破障"),x+234,535,18,MUTED,LEFT,85);
        c.text(MONO,r.maze.revision+" / "+r.maze.gates.size(),x+w,535,18,WHITE,RIGHT,104);
        ui.control(BEFORE,t("[    Previous input","[    上个动作"),x,575,207,48,false);
        ui.control(AFTER,t("]    Next input","]    下个动作"),x+217,575,207,48,false);
        ui.control(LAST_SEAL,t("A    Previous seal","A    上枚封印"),x,632,207,48,false);
        ui.control(NEXT_SEAL,t("D    Next seal","D    下枚封印"),x+217,632,207,48,false);
        ui.command(TAKE_OVER,"B",t("Practice from here","从此接手练习"),x,699,w,60,ICE);
        ui.command(CHALLENGE,"G",t("Race from the start","从起点竞速"),x,769,w,60,CORAL);
    }

    private void timeline(){
        WorkshopReview r=a.review;
        c.rect(BEGIN-14,782,END-BEGIN+28,50,PANEL);
        float span=(END-BEGIN)/(float)r.length();
        float x=BEGIN+span*r.tick();
        c.rect(BEGIN,803,END-BEGIN,7,GRAY);
        c.rect(BEGIN,803,x-BEGIN,7,ICE);
        float previous=-10;
        for(int i=r.nextAction(1);i>=0;i=r.nextAction(i+1)){
            float u=BEGIN+span*i;
            if(u-previous<2)continue;
            c.rect(u-1,791,2,10,GOLD);
            previous=u;
        }
        for(var split:r.tape.trace().splits){
            c.diamond(BEGIN+span*split.time()*Run.HZ,819,6,MINT,1);
        }
        if(ui.hit(SCRUB,BEGIN-14,782,END-BEGIN+28,50))
            c.rect(BEGIN+span*tickAt(a.mx,r.length())-1,785,2,44,WHITE,.6f);
        if(r.seeking())c.rect(BEGIN+span*r.target-1,785,2,44,GOLD);
        c.rect(x-5,787,10,40,BLACK);
        c.rect(x-3,789,6,36,WHITE);
        ui.control(TOGGLE,r.playing?t("Pause","暂停"):t("Play","播放"),314,782,101,50,r.playing);
        ui.control(RATE,SPEEDS[r.speed],1015,782,106,50,false);
    }

    void preview(){
        WorkshopReview r=a.review;
        int x=WorkshopUi.VIEW_X,y=WorkshopUi.VIEW_Y,w=WorkshopUi.VIEW_W,h=WorkshopUi.VIEW_H;
        c.slash(x,y,165,35,8,BLACK,.95f);
        c.text(MONO,"#"+r.tick()+" / "+r.length(),x+10,y+17,14,WHITE,LEFT,145);
        c.rect(x+w-96,y,96,35,ICE);
        c.text(LABEL,ui.tag(a.race.source),x+w-48,y+17,16,BLACK,MID,85);
        c.diamond(x+w*.5f,y+h*.5f,4,BLACK,1);
        c.diamond(x+w*.5f,y+h*.5f,2,WHITE,1);
        if(r.seeking()){
            c.rect(x,y+h-39,w,39,BLACK,.94f);
            c.text(LABEL,t("Seeking step ","正在定位到第 ")+r.target,x+w/2f,y+h-20,16,GOLD,MID,w-20);
        }
    }
}
