package bell.whiteout;

import bell.ui.Canvas;

import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.LABEL;
import static bell.whiteout.CombatSight.State;
import static java.lang.Math.*;

/** Snow-only combat readouts, drawn over the shared white cross and hit marks. */
public final class CombatOverlay {
    private final CombatSight sight=new CombatSight();

    public void draw(Canvas c,Whiteout game,float fov,String weapon,boolean zh) {
        sight.scan(game,fov,c.span/c.height);
        if (sight.shot) {
            // Four inward-facing wedges replace the straight white arms.
            for (int i=0;i<4;i++) {
                float x=i==0?-1:i==1?1:0, y=i==2?-1:i==3?1:0;
                wedge(c,x,y,3,17,6,BLACK);
                wedge(c,x,y,5,15,3.6f,ICE);
            }
            c.diamond(800,450,c.atLeastPixels(2.1f,1.1f),ICE,1);
        }
        if (sight.hurl) {
            for (int s=-1;s<=1;s+=2) {
                c.arrow(800+s*28,450,9,s<0,BLACK);
                c.arrow(800+s*28,450,5.6f,s<0,GOLD);
            }
        }
        if (sight.danger>0) warning(c);
        equipment(c,game,weapon,zh);
    }

    private void wedge(Canvas c,float x,float y,float start,float end,float width,int color) {
        float bx=800+x*end,by=450+y*end;
        c.tri(800+x*start,450+y*start,bx+y*width,by-x*width,bx-y*width,by+x*width,color,1);
    }

    private void warning(Canvas c) {
        float dx=sight.side,dy=sight.down;
        float r=151-31*sight.danger;
        for (int i=0;i<2;i++) {
            float x=800+dx*r,y=450+dy*r;
            chevron(c,x,y,18,5.6f,BLACK);
            chevron(c,x,y,15,2.8f,i==1 && sight.danger>.8f ? WHITE : RED);
            r+=26-12*sight.danger;
        }
    }

    private void chevron(Canvas c,float x,float y,float width,float half,int color) {
        float dx=sight.side,dy=sight.down;
        for (int s=-1;s<=1;s+=2) {
            float tx=x-dx*width*.62f+dy*width*s, ty=y-dy*width*.62f-dx*width*s;
            c.quad(x+dx*half,y+dy*half,tx+dx*half,ty+dy*half,
                    tx-dx*half,ty-dy*half,x-dx*half,y-dy*half,color,1);
        }
    }

    private void equipment(Canvas c,Whiteout game,String weapon,boolean zh) {
        Magnet m=game.magnet;
        float x=c.right-256,y=c.bottom-39;
        State state=sight.state;
        boolean gold=state==State.EMPTY || state==State.THROWN;
        int color=gold ? GOLD : ICE;
        String label=switch (state) {
            case EMPTY -> zh ? "空仓" : "EMPTY";
            case THROWN -> zh ? "投出" : "FLIGHT";
            case INBOUND -> zh ? "接回" : "RETURN";
            case REISSUE -> zh ? "补发" : "AUTO";
            case LOADED -> "";
        };
        if (!label.isEmpty()) {
            c.slash(x,y-89,71,34,7,color,1);
            c.text(LABEL,label,x+39,y-72,16,BLACK,MID,57);
        }
        c.slash(x,y-43,219,50,9,BLACK,.93f);
        c.text(LABEL,weapon,c.right-53,y-20,24,gold ? GOLD : WHITE,RIGHT,181);
        c.slash(x-7,y-43,7,50,9,color,1);
        c.slash(x-2,y+8,219,9,2,BLACK,.94f);
        if (state==State.INBOUND || state==State.THROWN) {
            // Motion indicates direction. A tracking throw has no fixed duration.
            int phase=game.ticks/8%6;
            for (int i=0;i<12;i++) {
                float alpha=1-((phase-i+12)%6)*.16f;
                c.slash(x+(gold?i:11-i)*18,y+10,15,5,gold?3:-3,color,alpha);
            }
        } else if (state==State.REISSUE) {
            c.slash(x,y+10,215*min(1,m.empty/Magnet.REISSUE_TIME),5,2,ICE,1);
        } else {
            int slots=Magnet.capacity(m.mode);
            float width=218f/slots;
            for (int i=0;i<slots;i++)
                c.slash(x+width*i,y+10,width-4,5,2,i<m.ammo?ICE:gold?GOLD:MUTED,i<m.ammo?1:.34f);
        }
    }
}
