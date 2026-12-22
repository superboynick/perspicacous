package bell;

import bell.ui.Canvas;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static bell.Catalog.*;
import static java.lang.Math.*;

/** Typography and the three original cover illustrations, used between runs. */
final class ReelCards {
    private final Canvas c;
    ReelCards(Canvas canvas){c=canvas;}

    private void logo(float x,float y,float height) {
        for(int i=0;i<3;i++){
            c.slash(x+i*.263f*height,y-.47f*height,.168f*height,.94f*height,.345f*height,ACCENTS[i],1);
        }
        c.title("CUTLINE",x+height*1.2f,y,height,WHITE);
    }

    private static float enter(int frame,float start,float duration){
        float t=max(0,min(1,(frame-start)/duration));
        return 1-(1-t)*(1-t)*(1-t);
    }

    void halfSpeed(){
        c.begin();
        c.slash(724,93,144,32,6,BLACK,.88f);
        c.text(MONO,"0.5x",800,109,16,WHITE,MID,90);
        c.slash(734,100,5,18,4,ICE,1);
        c.slash(744,100,5,18,4,ICE,1);
        c.end();
    }

    void world(int mode,int frame) {
        c.begin();
        int col=ACCENTS[mode];
        c.fill(BLACK,1);
        c.grain(0x8c97bf,.067f);
        float angle=168;
        float x=686;
        c.poster(mode,x,0,948,900,angle,mode==0?.67f:mode==1?.69f:.72f,1);
        c.slash(x-13,0,13,900,angle,col,1);
        c.slash(x-34,0,7,900,angle,col,1);
        logo(72,82,40);
        float offset=65*(1-enter(frame,0,12));
        c.slash(74-offset,242,326,48,9,col,1);
        c.text(MONO,"WORLD   "+number(mode+1)+"   /   06 COURSES",98-offset,266,16,BLACK,LEFT,282);
        c.text(TITLE,NAMES[mode],72-offset,409,148,WHITE,LEFT,645);
        c.text(TITLE,CHINESE[mode],78-offset,561,48,col,LEFT,190);
        c.text(LABEL,tagline(mode,true),246-offset,563,29,WHITE,LEFT,455);
        for(int i=0;i<6;i++){
            float w=53*enter(frame,3+i*2,10);
            if(w>0)c.slash(77+i*65,796,w,9,4,col,1);
        }
        float swipe=enter(frame,0,11);
        if(swipe<1)c.quad(0,0,1940*(1-swipe),0,1730*(1-swipe),900,0,900,BLACK,1);
        c.end();
    }

    void title(int frame,int length){
        c.begin();
        c.fill(BLACK,1);
        c.grain(0x8c97bf,.067f);
        for(int i=0;i<3;i++){
            float l=-96+i*572;
            c.poster(i,l,0,565,536,103,i==0?.655f:i==1?.67f:.712f,1);
            c.slash(l,521,566,15,3,ACCENTS[i],1);
            float remain=1-enter(frame,3*i,14);
            if(remain>0)c.slash(l,0,568,536*remain,103*remain,BLACK,1);
        }
        float h=115, w=c.measure(TITLE,"CUTLINE",h)+h*1.2f;
        float lift=42*(1-enter(frame,6,18));
        logo(800-w*.5f,681+lift,h);
        c.text(MONO,"3 WORLDS     /     18 COURSES     /     FIRST-PERSON TIME TRIALS",
                800,808+lift,18,WHITE,MID,1210);
        if(frame>length-32)c.fill(BLACK,1-(length-1-frame)/31f);
        c.end();
    }
}
