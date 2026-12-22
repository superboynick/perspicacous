package bell;

import bell.ui.Canvas;
import java.util.Locale;

import static bell.TwinDesk.Page.*;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static com.badlogic.gdx.Input.Keys.*;
import static java.lang.Math.*;

/** Bilingual captions, synchronized key highlights and title cards.
 * The two 3D views and menus are drawn as usual before this pass. */
final class DuetBoard {
    private final Duet a;
    private Canvas c;
    private int f;
    private final int[] keyPulse={-50,-50};
    private static final int[] swipes={240,960,1260,1800,2160,2400,2640,3460};
    DuetBoard(Duet app){a=app;}
    private static float ease(float h){
        h=max(0,min(1,h));
        return h*h*(3-2*h);
    }
    private float kick(int begin,int end){
        return 80f*(ease((f-begin)/9f)-1+1-ease((end-f)/9f));
    }
    private void label(String s,float x,float y,float height,int rgb,float width){
        c.text(LABEL,s,x,y,height,rgb,MID,width);
    }
    private void code(String s,float x,float y,float height,int rgb,float width){
        c.text(MONO,s,x,y,height,rgb,MID,width);
    }
    private void labelPair(int start,int end,String key,String title,String en,int color,float y){
        float shift=kick(start,end);
        float x=800+shift;
        c.slash(x-282,y-40,559,84,18,BLACK,.94f);
        c.slash(x-293,y-40,8,84,18,color,1);
        c.slash(x-282,y-40,131,84,18,color,1);
        c.text(TITLE,key,x-207,y,36,BLACK,MID,106);
        label(title,x+57,y-12,30,WHITE,388);
        label(en,x+57,y+22,17,color,386);
    }
    private void logo(float x,float y,float size){
        c.slash(x-346*size,y-62*size,675*size,127*size,35*size,BLACK,.98f);
        for(int i=0;i<3;i++)c.slash(x+(-396+i*19)*size,y-62*size,14*size,127*size,35*size,
                i==0?RED:i==1?ICE:GOLD,1);
        c.text(TITLE,"CUTLINE",x-167*size,y,86*size,WHITE,MID,303*size);
        c.text(TITLE,"VERSUS",x+156*size,y,86*size,GOLD,MID,302*size);
    }
    private void title(){
        float x=805+kick(0,116);
        float y=639+((f<7)?(7-f)*5:0);
        logo(x,y,1.03f);
        c.slash(x-277,y+72,529,52,15,ICE,1);
        label("一台电脑    两位玩家",x-125,y+97,25,BLACK,260);
        label("SPLIT SCREEN",x+126,y+97,26,BLACK,193);
    }
    private void keyboard(){
        for(int i=0;i<2;i++){
            boolean jump=a.held[i==0?SPACE:COMMA];
            boolean forward=a.held[i==0?W:I];
            if(a.held[i==0?com.badlogic.gdx.Input.Keys.E:O])keyPulse[i]=f;
            boolean pair=f<960;
            float x=f<960?400+800*i:326+948*i;
            float y=736;
            int ink=i==0?ICE:GOLD;
            int w=pair?358:270;
            c.slash(x-w*.5f-15,y-32,w+18,64,11,BLACK,.95f);
            float u=x-w*.5f-4;
            for(int b=0;b<(pair?3:2);b++){
                boolean active=b==0?forward:b==1?jump:f-keyPulse[i]<11;
                float width=b==1?177:76;
                int fill=active?ink:0x373749;
                String text=b==0?(i==0?"W":"I"):b==1?(i==0?"SPACE":"COMMA"):(i==0?"E":"O");
                c.slash(u,y-24,width,48,8,fill,1);
                code(text,u+width*.5f+4,y,b==1?23:25,active?BLACK:WHITE,width-8);
                u+=width+10;
            }
        }
    }
    private void focus(int start,int end,float x,float y,float w,float h,int ink){
        float b=3+2*(float)sin((f-start)*PI/26);
        float d=9+min(18,abs(kick(start,end)));
        x-=d;y-=d;w+=2*d;h+=2*d;
        for(int i=0;i<2;i++)for(int j=0;j<2;j++){
            float u=x+i*w,v=y+j*h;
            int side=i==0?1:-1,top=j==0?1:-1;
            c.line(u,v,u+side*33,v,b+3,BLACK,1);
            c.line(u,v,u,v+top*23,b+3,BLACK,1);
            c.line(u,v,u+side*32,v,b,ink,1);
            c.line(u,v,u,v+top*22,b,ink,1);
        }
    }
    private int stepTime(int lane,int ordinal){
        var tape=a.race.tape(lane);
        return round(tape.splits().get(ordinal-1).time()*120);
    }
    private void order(){
        int saved=0;
        for(int i=0;i<2;i++){
            var run=a.race.game(i);
            var hits=run.trace.splits;
            float x=i*800+400,y=173;
            int ink=i==0?ICE:GOLD;
            c.slash(x-222,y-34,435,68,12,BLACK,.94f);
            c.slash(x-231,y-34,7,68,12,ink,1);
            for(int n=2;n<5;n++){
                float u=x-165+(n-2)*74;
                boolean hit=hits.size()>n;
                c.slash(u-27,y-24,48,48,7,hit?ink:0x454558,1);
                String id=hit?String.valueOf(hits.get(n).seal()+1):"?";
                code(id,u,y,24,hit?BLACK:WHITE,42);
                if(n<4)c.arrow(u+37,y,6,true,WHITE);
            }
            int count=stepTime(i,5)-stepTime(i,3);
            saved+=i==1?count:-count;
            double elapsed=hits.size()<5?max(0,run.time()-stepTime(i,3)/120d):count/120d;
            code(String.format(Locale.ROOT,"%.3f",elapsed),x+111,y,27,WHITE,155);
            label("S",x+190,y,18,ink,18);
        }
        if(a.race.game(1).trace.splits.size()>=5){
            if(saved!=296)throw new AssertionError("Missing handoff");
            labelPair(2096,2160,"296","最后两架快 2.467 秒","TICKS SAVED  /  DRONES 3 TO 5",ICE,699);
        }else labelPair(1800,2083,"03","打完 3 号，先打谁？","AFTER THE THIRD HIT",GOLD,699);
    }
    private void outro(){
        c.fill(BLACK,1);
        for(int i=0;i<3;i++){
            float slide=ease((f-3460-i*3)/16f);
            float x=-165+i*598-300*(1-slide);
            c.poster(i,x,0,581,900,186,i==0?.56f:i==1?.62f:.655f,.89f);
            c.slash(x,869,581,31,7,i==0?RED:i==1?ICE:GOLD,1);
        }
        c.fill(BLACK,.08f);
        float y=433+64*(1-ease((f-3470)/12f));
        logo(820,y,1.5f);
        if(f>=3476){
            c.slash(431,y+110,728,80,16,WHITE,1);
            c.slash(431,y+110,332,80,16,ICE,1);
            code("Versus.exe",601,y+149,33,BLACK,303);
            code("3",848,y+149,33,BLACK,51);
            c.arrow(906,y+149,12,true,BLACK);
            label("ENTER",1040,y+149,37,BLACK,175);
        }
    }
    private void swipe(int at){
        int delta=f-at;
        if(abs(delta)>=7)return;
        float x=800-212-1770*(delta/7f);
        int ink=at==2160||at==3460?RED:at==1260||at==1800?ICE:GOLD;
        c.slash(x-146,0,272,900,424,BLACK,1);
        c.slash(x-182,0,21,900,424,ink,1);
        c.slash(x+138,0,121,900,424,ink,1);
        c.slash(x+271,0,14,900,424,WHITE,1);
    }
    void paint(){
        f=a.f;c=a.canvas;c.begin();
        if(f<116)title();
        if(f>=247&&f<337)focus(247,337,42,691,572,100,GOLD);
        if(f>444&&f<960){
            keyboard();
            if(f>=564)labelPair(564,960,"E / O","每次过门后轻点一次","RESET AT EACH GATE",GOLD,166);
        }
        if(f>=962&&f<1067)labelPair(962,1067,"05","最后一段","CUT TO THE LAST GATE",ICE,167);
        if(f>=1270&&f<=1357)focus(1270,1357,1224,576,306,59,ICE);
        if(f>=1800&&f<2160)order();
        if(f>=2160&&f<2400)labelPair(2160,2400,"Q + E","两枚封印，掉头化魔","TURN  /  TRANSFORM",RED,166);
        if(f>=2400&&f<2640){
            c.slash(516,424,558,52,14,BLACK,.96f);
            c.slash(516,424,82,52,14,GOLD,1);
            code("F4",565,450,21,BLACK,60);
            label("上下分屏    蹬墙过门",733,450,23,WHITE,238);
            label("WALL RUN",968,450,25,GOLD,164);
        }
        if(f>=2640&&f<2760){
            labelPair(2640,2760,"B","从同一起点再比一段","REPLAY  /  RACE GATE 01",ICE,192);
            focus(2640,2760,1093,862,168,23,ICE);
        }
        if(f>2760&&f<3360&&(a.page==RUN||a.page==READY))keyboard();
        if(f>=2910&&f<3060)
            labelPair(2910,3060,"P1","起步落后 0.242 秒","29 TICKS LATE",GOLD,719);
        if(f>=3060&&f<3175)labelPair(3060,3175,"R","再试，同时起跑","RETRY  /  START TOGETHER",ICE,695);
        if(f>=3360&&f<3460)labelPair(3360,3460,"TIE","两人都是 1.950 秒","GATE 01  /  MATCHED",GOLD,703);
        if(f>=3460)outro();
        for(int at:swipes)swipe(at);
        if(f>=3582)c.fill(BLACK,ease((f-3582)/17f));
        c.end();
    }
}
