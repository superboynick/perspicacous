package bell.render;

import static bell.render.InkMesh.*;

/** Recurved jade knife. Coordinates are in centimetres from the grip.
 * World pickups, the attacking hand, guards and the thrown knife share it. */
final class Moonblade {
    private static final int DARK=0x061d31,TEAL=0x14dcc2,JADE=0x05a599,
            MINT=0x40ffe5,GLINT=0xdcfff5,GOLD=0xffb43b,INK=0x131125;
    private static final float[][] EDGES={
            {-2.9f,7.9f,  0,8.1f, 2.41f,7.9f},
            {-4.5f,10.6f, -.23f,10.9f, 3.68f,10.3f},
            {-4.02f,13.3f, .25f,13.4f, 3.25f,12.8f},
            {-3.43f,17.52f, .79f,17.5f, 4.37f,16.51f},
            {-4.52f,22.4f, .48f,22.61f, 4.35f,21.6f},
            {-6.17f,26.7f, -1.34f,26.21f, 2.67f,25.8f},
            {-7.54f,29.55f, -4.25f,29.79f, -.01f,29.11f},
            {-12.8f,36.74f, -12.8f,36.74f, -12.8f,36.74f}
    };

    static void tip(InkMesh m,float[] points,int at,float width){
        float[] tip=EDGES[EDGES.length-1];
        for(int i=0;i<3;i++){
            float f=1-(i==0?0:i==1?.055f:.17f)*width;
            m.point(tip[0]*f,tip[1]*f,0,points,at+i*3);
        }
    }

    /** Short tangential strokes follow the rotating tip. Leave the centre
     * open so distant targets remain visible behind the spinning weapon. */
    static void spin(InkMesh m,float strength) {
        m.glow(1);
        for(int i=0;i<2;i++){
            m.push();
            m.rotateZ((i==0?109:102)-strength*3);
            float radius=i==0?39:33;
            float width=i==0?2.5f:1.1f;
            float turn=(i==0?10:8)*strength;
            float x=(float)Math.cos(Math.toRadians(turn)),y=-(float)Math.sin(Math.toRadians(turn));
            for(int j=0;j<6;j++){
                float a=strength*(1-j/6f);
                float b=strength*(1-(j+1)/6f);
                m.quad(radius,0,0,radius-width*a,0,0,(radius-width*b)*x,(radius-width*b)*y,0,
                        radius*x,radius*y,0,j==0?GLINT:i==0?MINT:TEAL);
                m.rotateZ(-turn);
            }
            m.pop();
        }
        m.glow(0);
    }

    static void draw(InkMesh m){
        m.mat(METAL);
        m.rod(0,-7.4f,0,0,7.8f,0,1.51f,1.33f,7,INK);
        for(int i=0;i<8;i++){
            m.rod(0,-6.86f+i*1.61f,0,0,-5.69f+i*1.61f,0,1.63f,1.52f,7,i%3==0?0xc3241a:0x642120);
        }
        m.ring(0,-8.85f,0,2.26f,.88f,9,GOLD);
        m.rod(0,-7.8f,0,0,-6.1f,0,1.95f,1.77f,7,GOLD);
        m.rod(0,5.32f,0,0,8.63f,0,2.74f,3.36f,6,DARK);
        m.rod(-6.48f,9.67f,0,-3.24f,7.14f,0,.16f,1.42f,5,GOLD);
        m.rod(-3.24f,7.14f,0,4.76f,6.92f,0,1.42f,1.29f,5,GOLD);
        m.rod(4.76f,6.92f,0,6.33f,5.12f,0,1.29f,.09f,5,0xffe693);
        m.mat(PLAIN);
        for(int side=-1;side<=1;side+=2){
            m.push();m.scale(1,1,side);
            for(int i=0;i<EDGES.length-1;i++){
                float[] a=EDGES[i],b=EDGES[i+1];
                float u=1.16f,v=i==EDGES.length-2?0:1.16f;
                m.glow(.85f);
                m.quad(a[0],a[1],0,a[2],a[3],u,b[2],b[3],v,b[0],b[1],0,i%3==0?JADE:TEAL);
                m.tri(a[2],a[3],u,a[4],a[5],0,b[4],b[5],0,i%2==0?0x046d75:0x008387);
                m.tri(a[2],a[3],u,b[4],b[5],0,b[2],b[3],v,i%2==0?0x004b64:0x07556b);
                m.glow(.99f);
                m.quad(a[0],a[1],.075f,b[0],b[1],.075f,
                        b[0]*.70f+b[2]*.30f,b[1]*.70f+b[3]*.30f,v*.30f+.075f,
                        a[0]*.70f+a[2]*.30f,a[1]*.70f+a[3]*.30f,u*.30f+.075f,
                        i>4||i==2?GLINT:MINT);
                m.rod(a[4],a[5],0,b[4],b[5],0,.123f,.115f,3,MINT);
            }
            m.glow(1);
            m.tri(-1.6f,11,1.12f,.21f,19.32f,1.28f,.05f,12.21f,1.32f,GLINT);
            m.tri(-2.55f,23.23f,1.15f,-7.46f,30.32f,.75f,-2.84f,26.64f,1.15f,MINT);
            for(int j=0;j<3;j++){
                float y=18.8f+1.79f*j;
                m.tri(.62f,y,1.23f,2.26f,y+.9f,1.37f,.64f,y+.66f,1.21f,GLINT);
            }
            m.glow(.34f);
            m.rod(0,7.3f,1,0,7.3f,2.25f,2.6f,2.16f,6,DARK);
            m.ring(0,7.3f,2.32f,1.67f,.57f,9,GOLD);
            m.glow(1);m.rod(0,7.3f,2.01f,0,7.3f,2.86f,1.42f,.72f,4,GLINT);
            m.pop();
        }
        m.glow(0);m.mat(PLAIN);
    }
}
