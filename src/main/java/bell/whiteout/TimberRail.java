package bell.whiteout;

import bell.render.InkMesh;

import static bell.render.InkMesh.PLAIN;
import static bell.render.InkMesh.SKYLINE;
import static java.lang.Math.*;

/** Deadfall's unmanned timber line. The track and its portals lie outside
 * the east bank. Only the trains move, on the renderer's pausable clock. */
final class TimberRail {
    private static final int INK=0x0b192d, STEEL=0x26445e, EDGE=0x487293;
    private static final int SNOW=0xfffaff, HOT=0xff5a0d, RED=0xb63112, GOLD=0xffc825;
    private static final int LAMP=0xfffdba, ICE=0x72eafa;
    private static final float SPEED=9, SPACING=158;
    private static final int NORTH=-24, SOUTH=168;
    private static final float START=66, HIDDEN=NORTH-18;

    private TimberRail() {}

    private static void track(InkMesh m,Valley v) {
        m.push();
        // Keep the deck above the tallest firs at the uphill end.
        m.translate(v.width+9.35f,32.8f,0);
        m.rotateX(1.76f);
        m.mat(SKYLINE);
        m.glow(0);
    }

    private static void finish(InkMesh m) {
        m.pop();
        m.glow(0);
        m.mat(PLAIN);
    }

    static void bridge(InkMesh m,Valley v) {
        if(v.index!=3)return;
        track(m,v);
        float span=SOUTH-NORTH, mid=(NORTH+SOUTH)*.5f;
        m.box(0,-.57f,mid,4.4f,.86f,span,INK);
        m.box(0,-.24f,mid,4.62f,.2f,span,SNOW);
        for(int side=-1;side<=1;side+=2) {
            float x=side*2.03f;
            m.box(1.22f*side,-.07f,mid,.19f,.15f,span,EDGE);
            m.box(x,-4.5f,mid,.56f,.48f,span,INK);
            m.box(x,-4.22f,mid,.52f,.13f,span,EDGE);
            for(int z=NORTH;z<SOUTH;z+=8) {
                // Two diagonals per bay make an open Warren truss.
                for(int i=0;i<2;i++) {
                    m.push();
                    m.translate(x,-2.62f,z+2+i*4);
                    m.rotateX(i==0?42:-42);
                    m.box(0,0,0,.38f,.40f,5.6f,STEEL);
                    m.box(.035f*side,.19f,0,.40f,.085f,5.58f,EDGE);
                    m.pop();
                }
                m.box(x,-2.66f,z,.44f,3.68f,.4f,INK);
                m.box(x,-.78f,z,.85f,.78f,.94f,HOT);
            }
        }
        for(int z=NORTH;z<=SOUTH;z+=32) {
            m.box(0,-5.05f,z,6.8f,.95f,4.72f,STEEL);
            m.box(0,-4.71f,z,7.05f,.24f,4.95f,SNOW);
            for(int side=-1;side<=1;side+=2) {
                float x=side*2.16f;
                m.rod(x*1.65f,-42,z,x,-5.4f,z,2.15f,1.35f,4,STEEL);
                m.box(x,-6.1f,z,2.46f,.64f,2.67f,GOLD);
                m.rod(x,-11,z,x,-4.72f,z+side*7.4f,.81f,.5f,4,INK);
                m.rod(x,-11,z,x,-4.72f,z-side*7.4f,.81f,.5f,4,INK);
            }
        }
        portal(m,NORTH,-1);
        portal(m,SOUTH,1);
        finish(m);
    }

    private static void portal(InkMesh m,float z,int side) {
        // The dark throat hides the loop at each end of the track.
        m.push();
        m.translate(0,0,z);
        if(side<0)m.rotateY(180);
        m.box(0,-20,14,15,40,29,STEEL);
        // A cut through the ridge. The crowns lean out over the approach
        // but the lower scree and the orange posts leave the tracks clear.
        crag(m,2,24,23,17);
        crag(m,-11,14,14,10);
        crag(m,13,12,13,13);
        m.box(0,3,8,11,7,1,INK);
        for(int i=-1;i<=1;i+=2) {
            m.box(i*5.5f,3,11,4.13f,6,23,0x132e48);
            m.box(i*3.58f,3,-.42f,.67f,6,1.1f,HOT);
        }
        m.box(0,6.8f,11,15,2,23,0x153853);
        for(int j=-1;j<=1;j++)m.box(j*1.56f,6.77f,-.53f,.8f,.52f,.11f,GOLD);
        m.box(0,7.8f,11,16,.83f,24,SNOW);
        m.pop();
    }

    private static void crag(InkMesh m,float x,float z,float width,float top) {
        m.rod(x,-41,z,x,top-6,z,width+5,width*.6f,7,0x316582);
        m.rod(x,top-6,z,x-2,top,z-1,width*.6f,width*.18f,7,0x6f9cbd);
        m.rod(x-.8f,top-3,z-.45f,x-2,top+.61f,z-1,width*.45f,width*.18f,7,SNOW);
    }

    static void train(InkMesh m,Valley v,float seconds) {
        if(v.index!=3)return;
        track(m,v);
        // The next driverless freight can enter before the last wagon
        // of the previous one disappears into the south portal.
        float z=HIDDEN+(START-HIDDEN+SPEED*seconds)%SPACING;
        consist(m,z,seconds);
        consist(m,z+SPACING,seconds);
        finish(m);
    }

    private static void consist(InkMesh m,float z,float seconds) {
        for(int i=0;i<4;i++) {
            float car=z-10.6f*i;
            if(car<NORTH-11 || car>SOUTH+(i==0?21:11))continue;
            m.push();
            m.translate(0,0,car);
            m.box(0,.8f,0,3.78f,.48f,10.25f,INK);
            m.box(0,.69f,-5.28f,.53f,.35f,.55f,STEEL);
            for(int end=-1;end<=1;end+=2) {
                m.box(0,.37f,end*3.08f,3.23f,.74f,2.62f,INK);
                m.box(0,.44f,end*3.08f,3.41f,.31f,2.29f,EDGE);
            }
            if(i==0) {
                m.translate(0,-.16f,0);
                m.scale(1,1.17f,1);
                engine(m,seconds,car);
            } else wagon(m,i);
            m.pop();
        }
    }

    // Local +Z faces down the valley. A wedge-shaped cab and snowplough
    // give the engine a distinct silhouette from both banks.
    private static void engine(InkMesh m,float seconds,float car) {
        m.mat(PLAIN);
        m.glow(.74f);
        m.box(0,1.52f,0,3.81f,1.1f,9.94f,HOT);
        m.box(0,2.61f,-1.76f,3.54f,1.62f,6.21f,RED);
        m.box(0,3.45f,-1.77f,3.67f,.27f,6.31f,SNOW);
        m.box(0,2.95f,2.11f,3.87f,2.36f,3.36f,HOT);
        m.box(0,3.52f,2.11f,3.95f,.94f,3.45f,INK);
        m.box(0,4.21f,2.25f,4.15f,.4f,3.93f,HOT);
        m.box(0,4.42f,2.14f,4.05f,.17f,3.91f,SNOW);
        m.box(0,2.59f,4.28f,3.92f,1.07f,1.56f,GOLD);
        m.box(0,2.02f,4.44f,4.06f,.39f,1.38f,INK);
        m.box(0,1.26f,0,4.03f,.23f,10.14f,GOLD);
        m.push();
        m.translate(0,3.5f,4.07f);
        m.rotateX(-24);
        m.box(0,0,0,3.82f,1.47f,.48f,INK);
        m.box(0,0,.27f,3.57f,1.07f,.06f,ICE);
        m.box(0,0,.32f,.19f,1.09f,.08f,INK);
        m.pop();
        m.push();
        m.translate(0,.75f,5.01f);
        m.rotateX(-23);
        m.box(0,0,0,4.27f,1.13f,.43f,RED);
        m.box(0,-.37f,.16f,4.32f,.28f,.27f,STEEL);
        m.pop();
        for(int side=-1;side<=1;side+=2) {
            m.box(side*1.99f,3.53f,2.5f,.07f,.74f,1.91f,ICE);
            m.box(side*1.81f,2.58f,-1.56f,.12f,1.17f,3.02f,INK);
            for(int j=0;j<3;j++) {
                float x=side*1.9f, a=-2.86f+j*.85f;
                m.quad(x,2.12f,a,x,2.12f,a+.34f,x,3.04f,a+.77f,x,3.04f,a+.43f,GOLD);
            }
            m.glow(1);
            m.box(side*1.43f,2.57f,5.105f,.61f,.48f,.12f,LAMP);
            m.glow(.74f);
        }
        m.glow(0);
        m.mat(SKYLINE);
        m.rod(0,3.43f,-2.7f,0,4.35f,-2.7f,.52f,.43f,6,INK);
        // Wind carries each puff up and back, away from the advancing cab.
        for(int i=0;i<6;i++) {
            float f=(seconds*.61f+i/6f)%1f;
            float x=(float)sin(f*9)*.35f, y=4.81f+f*3.56f, z=-2.7f-16*f;
            float gap=min(car+z-NORTH,SOUTH-car-z);
            if(gap<=0)continue;
            float r=1.45f*(float)sin(sqrt(f)*PI)*min(1,gap*.5f);
            m.rod(x,y-r*.56f,z,x+.11f,y+r*.6f,z-r*.46f,r,r*.69f,5,0xc1e1f1);
            m.rod(x+.11f,y+r*.6f,z-r*.46f,x,y+r,z-r*.6f,r*.69f,0,5,SNOW);
        }
    }

    // One hexagonal prism per log, with the cut faces coloured directly.
    private static void trunk(InkMesh m,float x,float y,float z,int bark) {
        final float r=.59f, h=.51f;
        float a=z-4.78f,b=z+4.78f;
        for(int s=-1;s<=1;s+=2) {
            float u=x+s*r,v=x+s*r*.5f,t=s<0?a:b;
            m.quad(u,y,a,u,y,b,v,y+h,b,v,y+h,a,bark);
            m.quad(u,y,a,u,y,b,v,y-h,b,v,y-h,a,bark);
            m.quad(x-r,y,t,x+r,y,t,x+r*.5f,y+h,t,x-r*.5f,y+h,t,0xffae59);
            m.quad(x-r,y,t,x+r,y,t,x+r*.5f,y-h,t,x-r*.5f,y-h,t,0xe4833e);
        }
        m.quad(x-r*.5f,y+h,a,x+r*.5f,y+h,a,x+r*.5f,y+h,b,x-r*.5f,y+h,b,bark);
        m.quad(x-r*.5f,y-h,a,x+r*.5f,y-h,a,x+r*.5f,y-h,b,x-r*.5f,y-h,b,bark);
    }

    private static void wagon(InkMesh m,int car) {
        // Six angular trunks, packed three, two, one. Bright cut faces
        // and the same orange tie-downs as the logs on the ground.
        m.mat(PLAIN);
        m.glow(.44f);
        for(int row=0;row<3;row++)for(int j=0;j<3-row;j++) {
            float x=(j-1+row*.5f)*1.13f,y=1.61f+row*.97f;
            float z=(j+row+car)%3*.22f-.22f;
            trunk(m,x,y,z,(j+row)%2==0?0x9b492b:0x5f2e30);
        }
        m.glow(.72f);
        for(int end=-1;end<=1;end+=2) {
            float z=3.41f*end, a=z-.22f,b=z+.22f;
            for(int side=-1;side<=1;side+=2) {
                float x=side*1.81f,w=side*.37f;
                m.quad(x,.83f,a,x,.83f,b,x,2.72f,b,x,2.72f,a,HOT);
                m.quad(x,2.72f,a,x,2.72f,b,w,4.2f,b,w,4.2f,a,GOLD);
            }
            m.quad(-.37f,4.2f,a,-.37f,4.2f,b,.37f,4.2f,b,.37f,4.2f,a,GOLD);
        }
        m.glow(0);
        m.mat(SKYLINE);
        m.rod(0,4.04f,-4.39f,0,4.04f,4.44f,.31f,.28f,5,SNOW);
    }
}
