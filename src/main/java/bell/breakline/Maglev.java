package bell.breakline;

import bell.render.InkMesh;

import java.util.function.Consumer;

import static bell.breakline.Breakline.*;
import static bell.breakline.Raceworks.*;

/** The train line passes above the first rail and beside the upper return road. */
final class Maglev {
    private static final float HEIGHT=27.5f, Z=138, SPACING=224;

    private Maglev() {}

    static void viaduct(InkMesh m, Consumer<InkMesh> flush) {
        // A 40 metre central span keeps both the rail and the detour below clear.
        for(int span=-5;span<=5;span++) {
            m.mat(InkMesh.METAL);
            m.push();
            m.translate(74+40*span,HEIGHT,Z);
            m.box(20,-1.03f,0,40,1.44f,3.29f,NAVY);
            m.box(20,-.46f,0,40,.79f,5.27f,WHITE);
            m.box(20,-.19f,0,40,.36f,5.37f,INK);
            for (int s=-1;s<=1;s+=2) {
                m.box(20,-.57f,s*2.66f,40,.33f,.1f,RED);
                m.box(20,.15f,s*1.3f,40,.3f,.28f,STEEL);
                m.glow(.79f);
                m.box(20,.33f,s*1.31f,40,.07f,.29f,CYAN);
                for(int k=0;k<5;k++) m.box(4+k*8,-.49f,s*2.74f,2.1f,.19f,.12f,LEMON);
                m.glow(0);
                m.rod(0,-9,0,7*s,-1.47f,0,.93f,.68f,6,RED);
            }
            m.rod(0,-HEIGHT-1,0,0,-2,0,2.6f,1.58f,8,WHITE);
            m.rod(0,-HEIGHT-1,0,0,-HEIGHT+3.8f,0,3.71f,3.1f,8,NAVY);
            m.rod(0,-HEIGHT+3.8f,0,0,-HEIGHT+5.1f,0,3.12f,2.83f,8,RED);
            m.box(0,-2.1f,0,5.1f,1.2f,4.77f,RED);
            m.box(0,-8.91f,0,4.65f,2,4.65f,INK);
            m.box(0,-8.55f,0,4.7f,.76f,4.73f,YELLOW);
            m.pop();
            flush.accept(m);
        }
    }

    static void express(InkMesh m, float time) {
        float phase=(time*37.3f+14)%SPACING;
        m.mat(InkMesh.METAL);
        for(int train=-1;train<=1;train++) {
            float x=96+train*SPACING-phase;
            if (x<-184 || x>345) continue;
            m.push();
            m.translate(x,HEIGHT+.39f,Z);
            for(int i=-2;i<=2;i++) {
                m.push();
                m.translate(i*16.15f,0,0);
                car(m,i);
                m.pop();
            }
            m.pop();
        }
    }

    private static void car(InkMesh m, int index) {
        m.box(0,.29f,0,15.6f,.56f,3.24f,INK);
        m.box(0,1.77f,0,15.67f,2.8f,3.71f,WHITE);
        m.box(0,1.15f,0,15.7f,.41f,3.82f,BLUE);
        m.box(0,2.19f,0,15.73f,1.12f,3.77f,NAVY);
        m.box(0,3.14f,0,15.76f,.31f,3.85f,YELLOW);
        m.box(1.4f,3.37f,0,6.25f,.33f,2.27f,STEEL);
        if (index<2) m.box(8,1.63f,0,.58f,2.71f,3.13f,INK);
        m.glow(.53f);
        for (int s=-1;s<=1;s+=2) {
            float z=s*1.904f;
            for(int i=-3;i<=3;i++) {
                float x=i*1.69f;
                m.quad(x-.7f,1.78f,z,x+.54f,1.78f,z,x+.69f,2.54f,z,x-.54f,2.54f,z,
                        (index+i)%3==0 ? LEMON : SEAFOAM);
            }
            for(int end=-1;end<=1;end+=2) {
                float x=end*6.78f;
                m.quad(x-.59f,.59f,z,x+.59f,.59f,z,x+.59f,2.84f,z,x-.59f,2.84f,z,RED);
                m.quad(x-.4f,1.69f,z*1.01f,x+.4f,1.69f,z*1.01f,
                        x+.4f,2.57f,z*1.01f,x-.4f,2.57f,z*1.01f,INK);
            }
        }
        m.glow(0);
        if (Math.abs(index)!=2) return;
        if (index<0) m.rotateY(180);
        // The two cabs have identical tapered profiles and different running lights.
        m.translate(7.8f,0,0);
        for (int s=-1;s<=1;s+=2) {
            float z=s*1.85f,tip=s*.78f;
            m.quad(0,.4f,z,5.66f,.41f,tip,5.41f,1.45f,tip,0,1.54f,z,WHITE);
            m.quad(0,1.54f,z,5.41f,1.45f,tip,2.45f,2.94f,s*1.39f,0,3.19f,z,NAVY);
            m.tri(0,2.78f,z*1.01f,2.46f,2.96f,1.4f*s,0,3.3f,z,YELLOW);
            m.quad(0,.86f,z*1.01f,5.68f,.61f,tip,5.62f,.89f,tip,0,1.33f,z*1.01f,BLUE);
            m.glow(.98f);
            m.rod(4.19f,1.48f,1.16f*s,5.43f,1.19f,.76f*s,.18f,.16f,5,index<0 ? LEMON : RED);
            m.glow(0);
        }
        m.quad(0,3.26f,-1.87f,0,3.26f,1.87f,2.48f,2.96f,1.39f,2.48f,2.96f,-1.39f,YELLOW);
        m.quad(2.45f,2.94f,-1.39f,2.45f,2.94f,1.39f,5.41f,1.45f,.78f,5.41f,1.45f,-.78f,INK);
        m.quad(5.41f,1.45f,-.78f,5.41f,1.45f,.78f,5.66f,.41f,.78f,5.66f,.41f,-.78f,WHITE);
        m.quad(0,.42f,-1.85f,0,.42f,1.85f,5.66f,.41f,.78f,5.66f,.41f,-.78f,INK);
    }
}
