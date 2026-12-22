package bell;

import bell.ui.Canvas;
import static bell.Catalog.*;
import static bell.FirstMoves.*;
import static bell.OpeningInput.*;
import static bell.Session.*;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;

/** The game keeps its full 1280 x 720 viewport, including the original clock. */
final class MovesLayout {
    private final Canvas c;
    private static final String[][] LABELS={
            {"发射钩索","连续开火","击破封印"},
            {"击落无人机","接回武器","越过横木"},
            {"直行过门","向右移动","松开双键"}
    };
    private static final String[][] STAGES={
            {"HOOK","KEEP FIRING","SEAL BROKEN"},
            {"DRONE DOWN","CATCH","VAULT"},
            {"GATE 1","GATE 2","GATE 3"}
    };
    private static final int[][] MARKS={{1,2,23},{41,66,108},{234,549,913}};
    private int accent;

    MovesLayout(Canvas c){this.c=c;}

    void draw(int mode,int f,int tick,int held){
        accent=ACCENTS[mode];
        c.begin();
        rail(mode,tick);
        c.rect(0,720,1600,180,BLACK);
        c.rect(0,720,1600,5,NAVY);
        int length=START[mode+1]-START[mode];
        c.rect(0,720,1600f*(f+1)/length,5,accent);
        int second=mode==BELL?G:mode==SNOW?G:tick>TURN?D:SPACE;
        int first=mode==BELL?F:W;
        key(48,105,first,held,tick);
        c.text(MONO,"+",187,812,26,MUTED,MID,50);
        key(218,142,second,held,tick);
        c.slash(407,764,3,92,18,NAVY,1);
        if(mode==BELL)bell(tick);
        else if(mode==SNOW)snow(tick);
        else port(tick);
        String rate=rate(mode,tick);
        c.slash(1310,774,242,70,13,accent,1);
        c.text(MONO,rate,1438,809,23,BLACK,MID,198);
        if(mode==PORT && f>length-36)c.fill(BLACK,(f+36-length)/35f);
        c.end();
    }

    private String rate(int mode,int tick){
        if(tick==0)return "READY";
        if(mode==BELL){
            if(tick==23 || tick==118)return "PAUSE";
            return tick<23?"0.125x":"0.5x";
        }
        if(mode==SNOW)return tick==41 || tick==66?"PAUSE":"0.25x";
        return tick==550 || tick==914 || tick==934 || tick==1112?"PAUSE":"1x";
    }

    private void rail(int mode,int tick){
        c.rect(1280,0,320,720,BLACK);
        c.poster(mode,1280,0,320,272,0,mode==0?.655f:mode==1?.67f:.712f,1);
        c.gradient(1280,162,320,110,BLACK,0,1,true);
        c.slash(1296,21,114,49,11,BLACK,1);
        c.slash(1300,25,106,41,9,accent,1);
        c.text(MONO,(mode+1)+" - 1",1358,45,18,BLACK,MID,95);
        c.text(TITLE,NAMES[mode],1306,248,57,WHITE,LEFT,260);
        c.text(LABEL,CHINESE[mode],1308,313,25,accent,LEFT,93);
        c.text(MONO,"FIRST MOVES",1571,313,14,WHITE,RIGHT,162);
        c.rect(1308,350,262,2,NAVY);
        for(int i=0;i<3;i++){
            boolean hit=tick>=MARKS[mode][i];
            int col=hit?accent:MUTED;
            int top=375+i*83;
            if(i!=2)c.line(1326,top+31,1326,top+96,3,NAVY,1);
            c.diamond(1326,top+23,15,col,1);
            if(!hit)c.diamond(1326,top+23,10,BLACK,1);
            c.text(LABEL,LABELS[mode][i],1364,top+11,23,hit?WHITE:MUTED,LEFT,199);
            c.text(MONO,STAGES[mode][i],1365,top+40,14,col,LEFT,195);
        }
        c.rect(1308,634,262,2,NAVY);
        for(int j=0;j<3;j++)c.slash(1309+j*9,663,6,31,10,ACCENTS[j],1);
        c.title("CUTLINE",1351,678,31,WHITE);
        c.text(MONO,number(mode+1)+"/03",1572,678,15,MUTED,RIGHT,72);
    }

    private void key(int x,int w,int id,int mask,int tick){
        String label=switch(id){case W->"W";case D->"D";case G->"G";case SPACE->"SPACE";default->"F";};
        boolean down=(mask&id)!=0;
        int y=down?772:763;
        c.rect(x,775,w,88,NAVY);
        c.rect(x,y,w,88,down?accent:tick==0?WHITE:MUTED);
        c.text(TITLE,label,x+w*.5f,y+45,48,BLACK,MID,w-26);
    }

    private void caption(String zh,String en){
        c.text(LABEL,zh,462,788,36,WHITE,LEFT,792);
        c.text(LABEL,en,463,842,20,accent,LEFT,794);
    }

    private void bell(int t){
        if(t==0)caption("开局不转头，按住 F 和 G","HOLD BOTH KEYS WITHOUT MOVING THE MOUSE");
        else if(t<23)caption("沿钩索接近目标，连续开火","KEEP FIRING WHILE THE HOOK PULLS YOU IN");
        else if(t==23)caption("第 2 枪命中，击破青色封印","THE SECOND SHOT BREAKS THE CYAN SEAL");
        else caption("封印碎了就松手","RELEASE BOTH KEYS WHEN THE SEAL BREAKS");
    }

    private void snow(int t){
        if(t==0)caption("开局不转头，按住 W 和 G","HOLD BOTH KEYS WITHOUT MOVING THE MOUSE");
        else if(t<41)caption("向前跑，沿金线投枪","RUN FORWARD AND THROW ALONG THE GOLD ARC");
        else if(t<66)caption("击落第一架，青线指向回程","DRONE DOWN. FOLLOW THE CYAN RETURN ARC");
        else if(t<108)caption("自动接枪，继续向前跑","CATCH THE WEAPON AND KEEP RUNNING");
        else if(t<147)caption("自动越过横木，不用按空格","VAULT THE LOG WITHOUT PRESSING SPACE");
        else caption("落地后松手","RELEASE BOTH KEYS AFTER LANDING");
    }

    private void port(int t){
        if(t==0)caption("开局不转头，按住 W 和空格","HOLD W AND SPACE WITHOUT MOVING THE MOUSE");
        else if(t<234)caption("起步跳一下，继续按住","KEEP HOLDING BOTH KEYS AFTER THE FIRST JUMP");
        else if(t<549)caption("直行，看顶部的过门数","KEEP STRAIGHT AND WATCH THE GATE COUNTER");
        else if(t<=TURN)caption("看到 2/6，按住 W，空格换成 D","AT 2/6 KEEP W HELD AND SWITCH FROM SPACE TO D");
        else if(t<913)caption("向右移动，不用转头","STRAFE RIGHT WITHOUT TURNING THE CAMERA");
        else if(t<=STRAIGHT)caption("看到 3/6，先松 D，再松 W","AT 3/6 RELEASE D FIRST, THEN W");
        else if(t<=STOP)caption("松开 D，W 再多按一下","RELEASE D AND HOLD W JUST A LITTLE LONGER");
        else caption("停在平台，按 R 再试一次","STOP ON THE PLATFORM. PRESS R TO RETRY");
    }
}
