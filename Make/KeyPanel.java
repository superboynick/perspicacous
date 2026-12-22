package bell;

import bell.ui.Canvas;
import bell.ui.LiveMap;
import java.util.Locale;
import static bell.KeyRun.Key;
import static bell.Session.*;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static java.lang.Math.*;

/** Sidebar, replay controls and changing bilingual coaching. Nothing covers the game view. */
final class KeyPanel {
    private static final int PAPER=0xfff5df,STONE=0x373749,BRIGHT=0xffffff,ASH=0xbdc3d1,INK=0x0d0d17;
    private static final int[] LIMIT={3,5,6};
    private final Canvas c;
    private final LiveMap map;
    private int accent;

    KeyPanel(Canvas canvas){
        c=canvas;
        map=new LiveMap(c);
    }
    void paint(KeyRun shot,int local){
        int mode=shot.mode, tick=shot.time[local], held=shot.forFrame(local);
        Session game=shot.replay.session();
        accent=Catalog.ACCENTS[mode];
        boolean intro=local<KeyRun.INTRO, end=local>=KeyRun.INTRO+shot.playFrames;
        int source=intro?-1:end?(shot.tape.ticks()+1)/2:(tick-1)/2;
        var note=ClearCards.note(mode,source);
        if(shot.id==3)note=sprint(source);
        c.begin();
        panel(shot,game,local,tick,end);
        c.rect(0,720,1600,180,INK);
        c.rect(0,720,1600,5,STONE);
        c.rect(0,720,1600f*(local+1)/shot.length,5,accent);
        keyboard(shot,local,held);
        c.slash(451,754,3,118,17,STONE,1);
        c.text(HAN,note.zh(),498,788,38,PAPER,LEFT,802);
        c.text(LABEL,note.en(),498,851,23,ASH,LEFT,805);
        c.slash(1332,747,220,50,9,accent,1);
        c.text(LABEL,"KEYS ONLY",1446,771,27,BLACK,MID,181);
        String badge=intro?"READY":end?"CLEAR "+game.grade(game.time()):
                shot.advance(local)==1 && tick<shot.tape.ticks()?"0.5x":"1x";
        c.text(MONO,badge,1446,843,26,BRIGHT,MID,210);
        if(shot.id==3 && local>=shot.length-24)c.fill(INK,(local-shot.length+24)/23f);
        c.end();
    }
    private ClearCards.Note sprint(int f){
        if(f<0)return new ClearCards.Note(-1,"同样五投，试一次全速","Same five throws. Watch a full-speed S run.");
        if(f<118)return new ClearCards.Note(0,"转向后，边跑边投","Throw as you run out of each turn.");
        if(f<244)return new ClearCards.Note(118,"贴着车辙，连过两根横木","Follow the tracks and vault both logs.");
        if(f<345)return new ClearCards.Note(244,"沿小路切向黄箱","Cut through the gap to the yellow box.");
        if(f<432)return new ClearCards.Note(345,"第四投，翻箱时接枪","Throw and catch while vaulting the box.");
        if(f<529)return new ClearCards.Note(432,"提前掉头，冲进绿门","Turn early. Catch the last tool on the way out.");
        return new ClearCards.Note(529,"下一局挑战 7.942 秒","Try the 7.942-second ghost next.");
    }
    private void panel(KeyRun shot,Session game,int local,int tick,boolean end){
        int mode=shot.mode;
        c.rect(1280,0,320,720,INK);
        c.poster(mode,1280,0,320,221,0,mode==BELL?.657f:mode==SNOW?.668f:.705f,1);
        c.gradient(1280,67,320,155,INK,0,1,true);
        c.rect(1280,0,4,720,accent);
        c.slash(1298,16,96,40,8,BLACK,1);
        c.slash(1301,19,90,34,7,accent,1);
        c.text(MONO,(mode+1)+" - 1",1349,36,16,INK,MID,76);
        c.text(TITLE,ClearCards.EN[mode],1302,165,42,PAPER,LEFT,276);
        c.text(HAN,Catalog.CHINESE[mode]+"   /   "+ClearCards.CN[mode],1305,216,20,accent,LEFT,270);
        c.rect(1296,250,292,296,NAVY);
        map.paint(game,1299,253,286,290);
        c.rect(1296,249,292,2,STONE);
        c.text(MONO,"0"+(shot.id+1)+" / 04",1303,572,14,ASH,LEFT,126);
        c.text(HAN,"模拟键盘",1575,571,15,ASH,RIGHT,132);
        c.rect(1302,595,274,2,STONE);
        if(end){
            c.text(HAN,"通过时间",1304,627,19,accent,LEFT,124);
            c.text(MONO,String.format(Locale.ROOT,"%.3f",game.time())+" s",1303,677,29,PAPER,LEFT,270);
            return;
        }
        int count=shot.count;
        int limit=LIMIT[mode];
        c.text(HAN,mode==BELL?"已破封印":mode==SNOW?"击落无人机":"通过计时门",1304,627,18,ASH,LEFT,160);
        c.text(MONO,count+" / "+limit,1576,626,20,accent,RIGHT,102);
        float gap=8,width=(272-gap*(limit-1))/limit;
        for(int i=0;i<limit;i++){
            float x=1303+(width+gap)*i;
            boolean on=i<count;
            c.slash(x,657,width-2,29,5,on?accent:STONE,1);
            if(on && i==count-1 && local-shot.done<18)c.slash(x,657,width-2,29,5,BRIGHT,1-(local-shot.done)/18f);
        }
    }
    private void keyboard(KeyRun shot,int frame,int held){
        key(shot,frame,held,Key.Q,29,741,63);
        key(shot,frame,held,Key.W,99,741,63);
        key(shot,frame,held,Key.E,169,741,63);
        c.text(LABEL,"CUTLINE",322,761,22,ASH,MID,117);
        key(shot,frame,held,Key.A,42,790,63);
        key(shot,frame,held,Key.S,112,790,63);
        key(shot,frame,held,Key.D,182,790,63);
        key(shot,frame,held,Key.F,252,790,63);
        key(shot,frame,held,Key.G,322,790,63);
        key(shot,frame,held,Key.SPACE,61,839,185);
        key(shot,frame,held,Key.LEFT,253,839,68);
        key(shot,frame,held,Key.RIGHT,328,839,68);
    }
    private void key(KeyRun shot,int frame,int held,Key key,float x,float y,float w){
        int since=frame-shot.pressedAt[key.ordinal()];
        boolean active=key.in(held);
        float high=active?3:0;
        boolean full=key==Key.SPACE;
        c.rect(x,y+4,w,40,active?accent:0x3c4052);
        c.rect(x,y+high,w,40,active?accent:0x242634);
        if(!active && since<16){
            float alpha=1-since/16f;
            c.rect(x-2,y-2,w+4,46,accent,alpha);
            c.rect(x+1,y+1,w-2,38,0x242634);
        }
        int text=active?INK:0xd1d5df;
        if(key==Key.LEFT ||key==Key.RIGHT){
            int sign=key==Key.LEFT?-1:1;
            float cx=x+w/2,cy=y+20+high;
            c.line(cx-12*sign,cy,cx+10*sign,cy,3.6f,text,1);
            for(int dy:new int[]{-1,1})c.line(cx+3*sign,cy+dy*8,cx+12*sign,cy,3.6f,text,1);
        }else c.text(MONO,key.name(),x+w*.5f,y+20+high,full?17:20,text,MID,w-7);
    }
}
