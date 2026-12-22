package bell.whiteout;

import bell.render.InkMesh;
import java.util.function.Consumer;

import static bell.render.InkMesh.*;
import static bell.whiteout.SnowLandscape.*;
import static java.lang.Math.*;

/**
 * Beyond the skiable basin, the crest of the dam, the tram terminus and
 * the broken transmitter give a different bearing in each valley. Static
 * pieces are submitted once when the course is loaded.
 */
final class BasinSkyline {
    private final InkMesh m;
    private final Valley v;
    private static final int ICE=0x68dffc, INDIGO=0x293f69, RUST=0xd22f22, BRIGHT=0xffeb91;
    BasinSkyline(InkMesh mesh,Valley valley) { m=mesh; v=valley; }

    void build(Consumer<InkMesh> flush) {
        m.mat(SKYLINE);
        m.push();
        switch(v.index){
            case 1 -> { m.translate(36,0,-14); spillway(); }
            case 4 -> { m.translate(39,0,-18); m.rotateY(-9); m.scale(1.26f,1.24f,1.26f); terminal(); }
            case 5 -> { m.translate(67,0,-19); m.scale(-1.21f,1.16f,1.06f); m.rotateY(-7); transmitter(); }
            default -> { }
        }
        m.pop();
        m.mat(PLAIN);
        m.glow(0);
        if(m.size()>0)flush.accept(m);
    }

    // Flood gates, concrete piers and sheets of ice descending to the river.
    private void spillway() {
        m.box(0,12,-3,133,33,10,0x345371);
        m.box(0,28,2,133,3.4f,3.9f,0x162c4c);
        m.box(0,30,2,134,.86f,4.5f,WHITE);
        for(int i=-3;i<=3;i++){
            float x=i*17;
            m.box(x,14,2,14,24,2,0x103156);
            m.box(x,24,3.12f,14,1,1,AMBER);
            for(int j=0;j<5;j++){
                m.box(x,18+j,3.24f,13,.4f,.63f,STEEL_BLUE);
            }
            for(int j=0;j<8;j++){
                float u=x-7+j*1.75f;
                float top=18+(float)cos(i*17+j*3.29)*2.5f;
                int paint=j%3==0?0xe5fdff:j%2==0?ICE:0x2588d4;
                m.quad(u,top,3.68f,u+1.86f,top-1,3.69f,u+2,1,9.77f,u-.2f,1,9.78f,paint);
                m.tri(u,top,3.76f,u+1.7f,top-.96f,3.75f,u+.6f,top-6.7f,6.32f,WHITE);
                m.rod(u,27,3.82f,u+.04f,24+(float)sin(i*3.2+j)*2.7f,3.9f,.61f,.02f,4,SKY);
            }
        }
        for(int i=-4;i<4;i++){
            float x=i*17+8.5f;
            m.box(x,16,3,3.5f,33,5.25f,0x7696b2);
            m.box(x,30,3.3f,4.27f,3,5.8f,INDIGO);
            m.box(x,31.52f,3.3f,4.6f,.65f,6.2f,WHITE);
            m.box(x,28,5.7f,2.3f,1.83f,.4f,HOT);
            m.box(x,19,5.66f,1,15,.42f,WHITE);
            m.rod(x,16,5,x,0,9,1.35f,2.5f,5,BLUE);
        }
        for(int i=-1;i<=1;i+=2){
            m.push();
            m.translate(i*35,31.2f,0);
            m.box(0,2.5f,0,17,5,7,INDIGO);
            m.box(0,3.25f,0,17.6f,3.7f,8.4f,HOT);
            m.box(0,3,4.25f,15.4f,2.1f,.26f,INK);
            for(int j=0;j<6;j++)m.box(-6.5f+j*2.55f,3,4.53f,1.96f,1.27f,.1f,ICE);
            m.box(0,5.34f,0,18.8f,.83f,9.6f,WHITE);
            for(int j=0;j<2;j++) {
                float h=9+j*3;
                m.box(j*4,h*.5f+4,0,.38f,h,.38f,INK);
                m.box(j*4,h+4,0,.84f,.8f,.84f,RUST);
            }
            m.pop();
        }
    }

    private static final int STEEL_BLUE=0x437293;

    // The upper station is open below the glazed gallery. Its roof folds
    // up at the corners, silhouetted against the aurora in Twin Lines.
    private void terminal() {
        for(int side=-1;side<=1;side+=2) {
            float x=side*9;
            m.rod(x*1.4f,0,0,x,24,0,4.81f,2.13f,5,INK);
            m.rod(x*1.4f,0,1,x,24,1.2f,3.4f,1.3f,5,RUST);
            m.rod(0,10,0,x,23,0,.91f,.72f,4,STEEL_BLUE);
            m.rod(x*.84f,8,0,-x*.84f,23,0,.48f,.43f,4,INDIGO);
        }
        m.box(0,22,0,32,2.27f,11,INK);
        m.box(0,23,0,34,.65f,12.4f,HOT);
        m.box(0,27,0,30,8,10,0x13244f);
        m.box(0,24,0,31.3f,1,10.32f,0x13829d);
        m.box(0,30,0,32.85f,.73f,11.6f,0x0fbfc6);
        for(int side=0;side<4;side++){
            m.push();
            m.rotateY(90*side);
            boolean longSide=side%2==0;
            int n=longSide?12:4;
            for(int i=0;i<n;i++){
                float x=(i-n*.5f+.5f)*2.4f;
                m.box(x,27.25f,longSide?5.1f:15.1f,1.93f,3.37f,.16f,
                        (i+side)%5==0?0xff8c22:BRIGHT);
            }
            m.pop();
        }
        for(int side=-1;side<=1;side+=2) {
            m.push();m.translate(8.6f*side,32,0);m.rotateZ(side*15);
            m.box(0,0,0,20.5f,1.76f,15,0x153260);
            m.box(0,1,0,20.65f,.88f,15.43f,WHITE);
            m.box(0,-.31f,7.61f,20.6f,.56f,.33f,HOT);
            m.pop();
        }
        for(int i=0;i<3;i++){
            float h=i==1?14:7;
            m.box(i*1.8f-1.8f,31+h*.5f,0,.33f,h,.33f,INK);
            m.box(i*1.8f-1.8f,31+h,0,.77f,1.18f,.77f,RUST);
        }
    }

    // The top section has folded over the north ridge. The lower truss
    // stays upright, with severed stays sagging below the antenna.
    private void transmitter(){
        m.box(0,7,0,24,17,21,INDIGO);
        m.box(0,14,0,26,2,23,HOT);
        m.box(0,15.3f,0,26.4f,1,23.5f,WHITE);
        m.translate(0,15,0);
        mast(5,7,3.45f);
        m.translate(0,34,0);
        m.box(0,0,0,14.2f,2.7f,13,INK);
        m.box(0,1.14f,0,14.5f,.83f,13.34f,WHITE);
        for(int i=-2;i<=2;i++) m.box(i*2.83f,0,6.55f,1.42f,1.4f,.4f,BRIGHT);
        m.rotateZ(-53);
        mast(4,3.5f,1.48f);
        m.rod(0,25,0,0,46,0,1.61f,.28f,7,INK);
        for(int i=0;i<5;i++){
            float span=8-i*1.15f;
            m.box(0,29.3f+i*3,0,span,.65f,1.25f,i%2==0?WHITE:RUST);
        }
        m.box(0,45,0,1.16f,1.51f,1.16f,HOT);
        m.push();
        m.translate(2.86f,17.7f,0);
        m.rotateZ(25);m.rotateY(28);
        m.rod(-6,0,0,2,0,0,.84f,.77f,6,INDIGO);
        m.rod(0,0,-1,0,0,1,5,8.8f,12,SKY);
        m.ring(0,0,1.03f,8.8f,2.01f,12,WHITE);
        m.ring(0,0,1.12f,5,.31f,12,INDIGO);
        for(int i=0;i<3;i++){
            m.rotateZ(120);
            m.rod(0,6,1,0,0,5.3f,.22f,.18f,4,INDIGO);
        }
        m.rod(0,0,5,0,0,6,1.4f,.7f,7,HOT);
        m.pop();
        m.rotateZ(53);
        for(int i=0;i<3;i++){
            float x=-3.3f+i*4.1f;
            float height=21+i*3;
            float px=x,py=0;
            for(int j=1;j<=14;j++){
                float a=j/14f;
                float nx=x+(20-x)*a;
                float ny=17*a-height*4*a*(1-a);
                m.rod(px,py,1.7f,nx,ny,1.7f,.22f,.22f,4,INK);
                px=nx;py=ny;
            }
        }
    }

    private void mast(int levels,float base,float end) {
        for(int face=0;face<4;face++) {
            m.push();
            m.rotateY(90*face);
            for(int level=0;level<levels;level++){
                float y=level*7;
                float a=base+(end-base)*level/levels;
                float b=base+(end-base)*(level+1)/levels;
                int paint=level%2==0?RUST:WHITE;
                m.rod(-a,y,a,-b,y+7,b,.85f,.8f,5,paint);
                m.rod(-a,y,a,b,y+7,b,.39f,.39f,4,paint);
                m.rod(a,y,a,-b,y+7,b,.39f,.39f,4,paint);
                m.box(0,y,a,a*2+1,.83f,1.23f,INDIGO);
            }
            m.pop();
        }
    }
}
