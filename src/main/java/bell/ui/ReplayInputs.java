package bell.ui;

import bell.Catalog;
import bell.Cutline;
import bell.Session;
import bell.Tape;
import bell.game.Commands;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static java.lang.Math.*;

/** A strip of recorded simulation inputs, centred on the last executed tick.
 * Time spent stalled has no extra input. A click uses the tape's race clock
 * to get back to the chosen tick, including any stalls before it. */
final class ReplayInputs {
    private static final int SIDE=60, SAMPLES=SIDE*2+1, ROWS=7;
    private static final float GRAPH=256, FIRST=66, STEP=25, CELL=2.35f;
    private static final float WIDTH=558, HEIGHT=287;
    private final Canvas c;
    private final Tape.InputTrack track;
    private final Commands input=new Commands(), scan=new Commands();
    private final int[] actions=new int[SAMPLES], held=new int[SAMPLES], starts=new int[SAMPLES];
    private int cursor=-1;

    ReplayInputs(Canvas canvas,Tape tape) {
        c=canvas;
        track=tape.inputs();
    }

    private float x(){return c.left+35;}
    private float y(){return c.top+99;}

    /** A negative value is outside the graph, including empty columns before
     * the start and after the finish. */
    int target(int tick,float mouseX,float mouseY){
        float dx=mouseX-x()-GRAPH, dy=mouseY-y()-FIRST;
        if(dx<0 || dx>=SAMPLES*CELL || dy<0 || dy>=STEP*ROWS)return -1;
        read(tick);
        int row=1<<(int)(dy/STEP), col=(int)(dx/CELL);
        // A single tick is about one pixel in the smallest window. Include
        // the two neighbouring columns covered by the diamond on either side.
        for(int d=0;d<=2;d++){
            if(col-d>=0 && (starts[col-d]&row)!=0)return tick+col-d-SIDE;
            if(col+d<SAMPLES && (starts[col+d]&row)!=0)return tick+col+d-SIDE;
        }
        int picked=tick+col-SIDE;
        return picked<0 || picked>track.ticks()?-1:picked;
    }

    private static int buttons(Commands cmd){
        return (cmd.fire?1:0) | (cmd.grapple?2:0) | (cmd.jump?4:0) | (cmd.dash?8:0)
                | (cmd.slide?16:0) | (cmd.transform?32:0) | (cmd.turn?64:0);
    }

    private static int holds(Commands cmd){
        return (cmd.heldRight?2:0) | (cmd.heldJump?4:0) | (cmd.heldShift?8:0);
    }

    /** Skip a long press as one action. Separate commands that start on
     * the same tick share one stop, even when the display skips that tick. */
    int nextAction(int tick,int direction){
        for(int i=tick+direction;i>0 && i<=track.ticks();i+=direction){
            track.read(i,scan);
            if(scan.firePressed)return i;
            int active=buttons(scan)|holds(scan);
            if(active==0)continue;
            track.read(i-1,scan);
            if((active & ~(buttons(scan)|holds(scan)))!=0)return i;
        }
        return direction<0?0:track.ticks();
    }

    private void read(int tick){
        if(cursor==tick)return;
        cursor=tick;
        track.read(tick-SIDE-1,input);
        int before=buttons(input)|holds(input);
        for(int i=0;i<SAMPLES;i++){
            track.read(tick-SIDE+i,input);
            actions[i]=buttons(input);
            held[i]=holds(input);
            int now=actions[i]|held[i];
            // Two consecutive held samples can contain a release and a new press.
            starts[i]=(now & ~before) | (input.firePressed?1:0);
            before=now;
        }
        track.read(tick,input);
    }

    private static String label(Cutline a,int mode,int row){
        return switch(row) {
            case 0 -> mode==Session.DEPTHS?a.t("ATTACK","攻击"):
                    mode==Session.PORT?a.t("M1  JUMP","左键跳跃"):a.t("FIRE","开火");
            case 1 -> mode==Session.DEPTHS?a.t("THROW / HOOK","投掷或钩索"):
                    Session.bellMode(mode)?a.t("HOOK","钩索"):
                    mode==Session.SNOW?a.t("THROW","投掷"):a.t("M2  DASH","右键冲刺");
            case 2 -> a.t("JUMP","跳跃");
            case 3 -> a.t("DASH","冲刺");
            case 4 -> a.t("SLIDE","滑铲");
            case 5 -> Session.bellMode(mode)?a.t("DEMON","化魔"):
                    mode==Session.SNOW?a.t("PULL","磁吸"):a.t("RECOVER","回正");
            default -> a.t("TURN","掉头");
        };
    }

    private void stick(Cutline a,float cx,float cy,int accent){
        float dx=input.strafe,dy=-input.forward;
        float length=(float)sqrt(dx*dx+dy*dy);
        float scale=44/max(1,length);
        c.circle(cx,cy,46,2,0x646878,1);
        c.line(cx-45,cy,cx+45,cy,1.5f,MUTED,.4f);
        c.line(cx,cy-45,cx,cy+45,1.5f,MUTED,.4f);
        c.text(LABEL,a.t("FORWARD","前进"),cx,cy-61,15,MUTED,MID,118);
        c.text(LABEL,a.t("BACK","后退"),cx,cy+61,15,MUTED,MID,118);
        c.tri(cx-56,cy-6,cx-65,cy,cx-56,cy+6,MUTED,1);
        c.tri(cx+56,cy-6,cx+65,cy,cx+56,cy+6,MUTED,1);
        float tx=cx+dx*scale,ty=cy+dy*scale;
        if(length>0)c.line(cx,cy,tx,ty,5,accent,1);
        c.diamond(tx,ty,9,BLACK,1);
        c.diamond(tx,ty,6.5f,length>0?accent:WHITE,1);
    }

    void draw(Cutline a,int mode,int tick,int accent,float mx,float my){
        read(tick);
        float x=x(),y=y(),graph=x+GRAPH,top=y+FIRST,mid=graph+(SIDE+.5f)*CELL;
        c.rect(x,y,WIDTH,HEIGHT,BLACK,.93f);
        c.slash(x,y,147,42,9,accent,1);
        c.text(LABEL,a.t("I   INPUTS","I   操作"),x+75,y+21,22,BLACK,MID,125);
        c.text(MONO,"#"+tick+"  /  "+track.ticks(),x+172,y+21,19,WHITE,LEFT,232);
        c.text(MONO,"120 Hz",x+538,y+21,17,MUTED,RIGHT,102);
        c.rect(x+156,y+54,1,184,WHITE,.18f);
        stick(a,x+77,top+STEP*ROWS*.5f,accent);
        c.text(MONO,"-60",graph,y+53,13,MUTED,LEFT,70);
        c.text(MONO,"+60",graph+CELL*SAMPLES,y+53,13,MUTED,RIGHT,70);
        c.tri(mid-6,top-10,mid+6,top-10,mid,top-2,WHITE,1);
        for(int r=0;r<ROWS;r++) {
            int bit=1<<r;
            float at=top+STEP*r;
            boolean active=(actions[SIDE]&bit)!=0, down=(held[SIDE]&bit)!=0;
            if(active)c.slash(x+163,at,81,STEP-3,5,accent,1);
            else if(down)c.rect(x+164,at+5,3,STEP-12,accent);
            c.text(LABEL,label(a,mode,r),x+207,at+11,16,active?BLACK:down?accent:WHITE,MID,74);
            c.rect(graph,at,CELL*SAMPLES,STEP-3,0x303344,.95f);
            for(int i=0;i<SAMPLES;i++){
                float start=graph+i*CELL;
                if((held[i]&bit)!=0)c.rect(start,at+16,CELL+.1f,3,WHITE,.81f);
                if((actions[i]&bit)!=0)c.rect(start,at+3,CELL+.1f,12,accent,i<=SIDE?1:.65f);
            }
        }
        for(int col=0;col<SAMPLES;col+=30){
            float gx=graph+(col+.5f)*CELL;
            c.line(gx,top,gx,top+ROWS*STEP-3,col==SIDE?2.3f:1,WHITE,col==SIDE?.86f:.16f);
        }
        int pick=target(tick,mx,my);
        if(pick>=0) {
            float point=mid+(pick-tick)*CELL;
            c.rect(point-1.5f,top,3,ROWS*STEP-3,WHITE,.7f);
        }
        for(int i=0;i<SAMPLES;i++)if(starts[i]!=0){
            for(int r=0;r<ROWS;r++)if((starts[i]&(1<<r))!=0){
                float dx=graph+(i+.5f)*CELL, dy=top+r*STEP+9;
                c.diamond(dx,dy,8,BLACK,1);
                c.diamond(dx,dy,6,i==SIDE?WHITE:accent,1);
            }
        }
        c.rect(x+17,y+248,WIDTH-34,1,WHITE,.17f);
        c.diamond(x+23,y+266,7,accent,1);
        c.text(LABEL,a.t("ACTION","动作"),x+35,y+266,15,WHITE,LEFT,87);
        c.rect(x+125,y+266,18,3,WHITE);
        c.text(LABEL,a.t("HELD","按住"),x+152,y+266,15,WHITE,LEFT,80);
        String hint=pick<0?a.t("[ / ]   ACTION    , / .   TICK","[ / ]  切换动作    , / .  前后单步"):
                a.t("GO TO   #","定位到   #")+pick+"    "+Catalog.time(track.timeAt(pick));
        c.text(LABEL,hint,x+538,y+266,16,WHITE,RIGHT,302);
    }
}
