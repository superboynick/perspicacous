package bell.whiteout;

import bell.render.InkMesh;
import bell.whiteout.Valley.Solid;

import java.util.Random;

import static bell.render.InkMesh.*;
import static java.lang.Math.*;

/** The two ice valleys have broken compression ridges alongside the river.
 * A thin faceted shell follows each solid, so the climbing surface stays flat. */
final class IceFace {
    private final InkMesh m;
    private final Random random;
    private final int crest,ice,deep,shadow;
    private final int snow;
    private IceFace(InkMesh m,Valley v, Solid rock) {
        this.m=m;
        random=new Random(rock.seed*9889L);
        boolean polar=v.index==5;
        crest=polar?0x8abadf:0x96edff;
        ice=polar?0x3669ac:0x258db9;
        deep=polar?0x193773:0x175c95;
        shadow=polar?0x132349:0x113368;
        snow=v.palette.paving();
    }
    private float r(float a,float b){return a+(b-a)*random.nextFloat();}

    static void ridge(InkMesh mesh,Valley valley,Solid s){
        new IceFace(mesh,valley,s).draw(s.halfX,s.halfZ,s.top-s.floor);
    }

    private void draw(float w,float d,float h) {
        m.mat(PLAIN);
        m.box(0,h*.5f-1,0,w*2,h+1.72f,d*2,shadow);
        m.box(0,h-.09f,0,w*2+.01f,.18f,d*2+.01f,snow);
        for(int side=0;side<4;side++){
            m.push();
            m.rotateY(90*side);
            float width=side%2==0?w:d;
            m.translate(0,0,side%2==0?d:w);
            float l=-width;
            while(l<width){
                float right=min(width,l+r(1.42f,3.6f));
                if(width-right<.68f)right=width;
                seam(l,right,h);
                l=right;
            }
            m.pop();
        }
    }

    private void seam(float l,float b,float h){
        float w=b-l;
        float x=l+w*r(.18f,.84f);
        float y=h*r(.27f,.77f);
        float offset=min(w*.38f,h*.18f);
        float footX=max(l,x-offset);
        float a=h-r(.04f,.32f),c=h-r(.01f,.26f);
        float edge=r(.63f,1.33f);
        m.tri(l,-1.3f,.012f,x,y,.17f,l,a,.027f,random.nextBoolean()?ice:deep);
        m.tri(l,-1.3f,.012f,footX,-1.3f,.12f,x,y,.17f,deep);
        m.tri(footX,-1.3f,.12f,b,-1.3f,.01f,x,y,.17f,shadow);
        m.tri(x,y,.17f,b,-1.3f,.01f,b,c,.02f,deep);
        m.tri(x,y,.17f,b,c,.02f,l,a,.027f,random.nextBoolean()?ice:crest);
        // An angled glint and a dark break split the wide face. Their
        // common end follows the real apex of the slab.
        m.tri(x,y,.174f,l,a,.03f,l+.26f*w,a-.03f,.037f,crest);
        m.tri(x,y,.175f,b,c,.026f,b-.18f*w,c-.094f,.051f,deep);
        m.tri(x,y,.18f,footX,-.65f,.153f,footX+.13f,-.58f,.16f,ice);
        m.quad(l,a,.042f,b,c,.047f,b,h+.052f,.088f,l,h+.02f,.072f,snow);
        m.quad(l,h+.02f,.072f,b,h+.052f,.088f,b,h-.03f,-.44f,l,h-.05f,-.48f,snow);
        m.tri(l,h,.11f,l+w*.94f,h-.11f,.11f,l+w*.4f,h-edge,.16f,snow);
        if(random.nextBoolean()){
            float mx=l+.59f*w;
            m.tri(mx,h-.11f,.11f,mx+.16f,h-.09f,.13f,mx+.18f,h-edge*1.65f,.179f,crest);
        }
        // Short triangular snow fans stay inside the player's clearance.
        float centre=l+w*.73f;
        float top=r(.38f,.84f);
        m.tri(l,-1,.195f,b,-1,.195f,centre,top,.182f,crest);
        m.tri(l,-1,.202f,centre,top,.19f,l,top*.47f,.18f,snow);
        m.tri(b,top*.39f,.18f,centre,top,.19f,b,-1,.202f,snow);
    }
}
