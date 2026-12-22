package bell.breakline;

import bell.render.InkMesh;
import bell.render.Palette;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static bell.breakline.Breakline.*;
import static bell.breakline.Course.*;
import static bell.breakline.Raceworks.*;
import static java.lang.Math.*;

/** Large silhouettes are placed against individual sight lines. Small islands
 * and the industrial skyline are outside the racing area. */
final class Port {
    private enum Type { WIND, CRANE, SHIP, SILO, TOWER, PORTAL, FREIGHT, PIER, HALO }
    private record Site(Type type, float x, float z, float h, float yaw) {}
    private final Course course;
    private final List<Site> sites = new ArrayList<>();

    Port(Course c) {
        course=c;
        switch(c.index) {
            case 0 -> {
                wind(45,170,30,20); wind(50,133,45,29); wind(123,132,38,-24);
                wind(36,77,34,23); wind(130,62,43,32); wind(16,23,52,22);
                wind(104,2,38,-12); wind(99,217,35,165);
                crane(112,164,34,12); crane(42,39,27,148);
                ship(33,114,1.18f,-9); ship(123,190,.94f,21);
                portal(4,.69f,26);
                tower(8,156,22,-10); tower(114,32,18,-13);
                pier(80,189,.88f,0); pier(79,78,1,0);
            }
            case 1 -> {
                crane(24,146,34,167); crane(90,150,43,-8); crane(10,52,38,165);
                crane(154,62,42,22); crane(78,12,32,102);
                ship(22,183,1.17f,-15); ship(126,146,1.48f,61);
                ship(154,110,.96f,-12); ship(4,36,.96f,-27);
                wind(110,191,52,24); wind(151,11,47,-31);
                portal(0,.64f,23); portal(3,.46f,33); portal(8,.60f,30);
                pier(40,162,1,5); pier(53,71,1.25f,0); pier(97,79,1,-90);
                tower(73,68,34,-45); tower(96,132,30,160); tower(2,99,20,55);
            }
            case 2 -> {
                wind(129,155,43,-17); wind(127,26,39,-20); wind(14,168,55,12);
                ship(55,176,1.05f,26); ship(174,78,1.33f,-10);
                tower(67,157,45,19); tower(143,188,32,-17); tower(21,18,49,-33);
                tower(61,32,42,-4); tower(73,92,21,15);
                silo(47,146,24,10); silo(161,49,32,-7); silo(185,138,23,32);
                portal(6,.50f,29);
                crane(114,125,40,13); crane(9,99,34,177);
                pier(74,185,1,3); pier(143,54,.96f,33);
            }
            case 3 -> {
                crane(24,141,38,165); crane(82,141,43,18); crane(142,122,42,-25);
                crane(157,44,55,24); crane(98,9,52,123); crane(9,41,44,146);
                crane(84,66,35,-60);
                ship(9,181,1.53f,6); ship(114,158,1.3f,61); ship(109,59,.9f,80);
                silo(6,89,37,-8); silo(36,7,33,16); tower(180,98,45,19);
                tower(102,194,21,25); wind(166,166,60,-19); wind(134,1,49,24);
                portal(1,.62f,34); portal(3,.59f,40); portal(8,.45f,42);
                pier(35,168,.9f,-8); pier(74,116,.75f,90);
            }
            case 4 -> {
                tower(63,185,40,13); tower(128,167,51,-18); tower(154,184,24,12);
                tower(53,91,34,22); tower(5,112,56,-4); tower(130,20,61,-22);
                tower(11,170,26,-32); tower(159,103,47,30);
                wind(31,227,54,18); wind(39,9,49,-23); wind(190,123,54,80);
                crane(123,63,45,71); crane(32,166,38,182);
                ship(38,207,1.1f,58); ship(185,48,1.5f,-25);
                silo(170,158,27,37); silo(3,46,35,-8);
                portal(4,.49f,37); portal(10,.44f,46);
                pier(105,193,.83f,0); pier(73,109,1.23f,8);
            }
            case 5 -> {
                wind(21,183,37,31); wind(73,153,46,-26); wind(188,73,60,-55);
                wind(145,44,56,25); wind(40,46,46,34); wind(151,228,56,-34);
                wind(188,212,41,6); wind(68,5,47,-26);
                crane(83,220,34,17); crane(7,117,47,164); crane(195,133,58,-21);
                ship(17,213,1.18f,23); ship(149,154,1.04f,21);
                ship(133,12,1.07f,29); tower(65,73,46,-9); tower(124,139,24,32);
                tower(122,66,51,-18); tower(10,78,45,33);
                portal(7,.55f,47);
                halo(0,.52f); halo(1,.52f); halo(12,.14f); halo(13,.62f); halo(14,.71f);
                pier(59,201,.82f,0); pier(149,85,.92f,79);
            }
            default -> throw new IllegalArgumentException("Unknown course " + c.index);
        }
    }

    private void wind(float x,float z,float h,float yaw) { sites.add(new Site(Type.WIND,x,z,h,yaw)); }
    private void crane(float x,float z,float h,float yaw) { sites.add(new Site(Type.CRANE,x,z,h,yaw)); }
    private void ship(float x,float z,float h,float yaw) { sites.add(new Site(Type.SHIP,x,z,h,yaw)); }
    private void tower(float x,float z,float h,float yaw) { sites.add(new Site(Type.TOWER,x,z,h,yaw)); }
    private void silo(float x,float z,float h,float yaw) { sites.add(new Site(Type.SILO,x,z,h,yaw)); }
    private void pier(float x,float z,float h,float yaw) { sites.add(new Site(Type.PIER,x,z,h,yaw)); }
    private void portal(int n,float fraction,float h) {
        Leg leg=course.legs.get(n);
        float u=leg.length*fraction;
        Type type=leg.detourA==null ? Type.PORTAL : Type.FREIGHT;
        sites.add(new Site(type,leg.x(u,0),leg.z(u,0),h,leg.yawDegrees()));
    }
    private void halo(int n,float fraction) {
        Leg leg=course.legs.get(n);
        float u=leg.length*fraction;
        sites.add(new Site(Type.HALO,leg.x(u,0),leg.z(u,0),leg.y(u)+4.5f,leg.yawDegrees()));
    }

    void build(InkMesh m, Consumer<InkMesh> flush) {
        for (int i=0; i<sites.size(); i++) {
            Site site=sites.get(i);
            m.mat(InkMesh.METAL);
            m.push();
            m.translate(site.x,0,site.z);
            m.rotateY(site.yaw);
            if (site.type==Type.CRANE || site.type==Type.PORTAL || site.type==Type.FREIGHT) m.glow(.31f);
            switch (site.type) {
                case WIND -> windTower(m,site.h,i+1);
                case CRANE -> craneTower(m,site.h,i+1);
                case PORTAL -> cargoBridge(m,site.h,19);
                case FREIGHT -> cargoBridge(m,site.h,28);
                case SHIP -> vessel(m,site.h);
                case SILO -> tanks(m,site.h);
                case TOWER -> offices(m,site.h,i);
                case PIER -> quay(m,site.h,i);
                case HALO -> haloTower(m,site.h);
            }
            m.glow(0);
            m.pop();
            flush.accept(m);
        }
        if (course.index==4) Maglev.viaduct(m,flush);
        horizon(m,flush);
    }

    void animate(InkMesh m, float time) {
        m.mat(InkMesh.METAL);
        for (int i=0;i<sites.size();i++) {
            Site site=sites.get(i);
            if (site.type!=Type.WIND && site.type!=Type.CRANE && site.type!=Type.HALO) continue;
            m.push();
            m.translate(site.x,site.h,site.z);
            m.rotateY(site.yaw);
            if(site.type==Type.WIND) {
                m.translate(0,0,4.82f);
                m.rotateZ(i*37f+time*(17+(i%4)*3));
                rotor(m,site.h*.465f);
            }
            if(site.type==Type.CRANE) load(m,time,i);
            if(site.type==Type.HALO) {
                m.rotateZ((i%2==0 ? 42 : -42)*time);
                for (int j=0;j<12;j++) {
                    m.rotateZ(30);
                    m.quad(-1.9f,10.8f,1.32f,.58f,11,1.32f,
                            2.3f,14.1f,1.32f,-1.78f,14.3f,1.32f,j%2==0 ? YELLOW : RED);
                }
            }
            m.pop();
        }
        if (course.index==4) Maglev.express(m,time);
        birds(m,time);
    }

    private static void foot(InkMesh m,float x,float z,float size) {
        m.rod(x,-2,z,x,1.28f,z,size*1.35f,size,10,INK);
        m.rod(x,1.19f,z,x,1.72f,z,size,size,10,RED);
        m.rod(x,1.72f,z,x,2.15f,z,size,size*.93f,10,WHITE);
        // Wake broken into arcs around the waterline.
        m.push();
        m.translate(x,0,z);
        m.rotateX(-90);
        m.ring(0,0,.02f,size*1.42f,.34f,17,SEAFOAM);
        m.ring(0,0,.04f,size*1.53f,.09f,17,WHITE);
        m.pop();
    }

    private static void windTower(InkMesh m,float h,int number) {
        foot(m,0,0,4.9f);
        m.rod(0,1,0,0,h,0,2.8f,1.2f,12,WHITE);
        m.rod(0,1,0,0,6,0,3,2.75f,12,RED);
        m.rod(0,5.8f,0,0,6.45f,0,2.81f,2.78f,12,NAVY);
        m.rod(0,7,0,0,7.41f,0,3.66f,3.69f,12,YELLOW);
        for(int k=0;k<12;k++) {
            m.rotateY(30);
            m.box(3.44f,7.93f,0,.13f,1.12f,.13f,NAVY);
            m.box(3.41f,8.46f,0,.11f,.11f,2.01f,RED);
        }
        m.rod(0,h-3.33f,0,0,h-2.38f,0,1.57f,1.55f,12,RED);
        m.rod(0,h-2.32f,0,0,h-2,0,1.52f,1.51f,12,NAVY);
        m.box(0,h+.15f,-.46f,3.9f,3.48f,8.8f,WHITE);
        m.box(0,h-.87f,-.5f,4,1.61f,8.92f,BLUE);
        m.box(0,h+1.83f,-2.8f,3.32f,.83f,3.66f,INK);
        m.rod(0,h,3.45f,0,h,4.63f,1.83f,1.4f,10,INK);
        m.rod(0,h,4.6f,0,h,6.98f,1.56f,.25f,10,RED);
        m.box(0,h+2.38f,-2.1f,.48f,.44f,.48f,RED);
        m.rod(0,6,2.97f,0,14,2.53f,.11f,.11f,5,BLUE);
        m.rod(0,14,2.53f,0,h-2,1.65f,.11f,.09f,5,BLUE);
        m.box(0,h*.58f,2.15f,2.24f,2.23f,.15f,RED);
        digit(m,number/10,-.52f,h*.58f,2.26f,.72f,WHITE);
        digit(m,number%10,.52f,h*.58f,2.26f,.72f,WHITE);
    }

    private static void rotor(InkMesh m,float radius) {
        for(int i=0;i<3;i++) {
            m.rotateZ(120);
            m.rod(0,1.16f,0,0,3.4f,0,.57f,.67f,7,WHITE);
            float mid=radius*.45f, end=radius*.87f;
            m.quad(-.59f,2.78f,-.4f, .62f,2.78f,.29f,
                    .31f,mid,.42f,-1.64f,mid,-.2f,WHITE);
            m.quad(-1.64f,mid,-.2f,.31f,mid,.42f,.34f,end,.22f,-.57f,end,.07f,WHITE);
            m.quad(-.57f,end,.07f,.34f,end,.22f,.41f,radius,.16f,.02f,radius,.15f,RED);
            m.tri(-1.64f,mid,-.21f,-.57f,end,.07f,-.41f,mid,.22f,0xc3d5ea);
            m.rod(.42f,3.2f,.24f,.34f,end,.28f,.088f,.04f,4,NAVY);
        }
    }

    /** Suspended orange beam with actual diagonal steel webs. */
    private static void truss(InkMesh m,float from,float to,float y,float d,float h) {
        int bays=max(2,round((to-from)/4.8f));
        float width=(to-from)/bays;
        for(int s=-1;s<=1;s+=2) {
            float z=d*.5f*s;
            m.box((from+to)*.5f,y,z,to-from,.58f,.52f,RED);
            m.box((from+to)*.5f,y+h,z,to-from,.56f,.48f,RED);
            for(int k=0;k<bays;k++) {
                float x=from+width*k;
                m.rod(x,y+(k%2)*h,z,x+width,y+((k+1)%2)*h,z,.22f,.22f,5,RED);
                m.box(x,y+h*.5f,z,.26f,h,.26f,RUST);
            }
        }
        m.box((from+to)*.5f,y-.18f,0,to-from,.29f,d-.24f,NAVY);
        m.box((from+to)*.5f,y+h+.12f,0,to-from,.2f,d-.26f,RED);
    }

    private static void craneTower(InkMesh m,float h,int id) {
        foot(m,0,0,6.8f);
        for(int s=-1;s<=1;s+=2) {
            for(int t=-1;t<=1;t+=2)
                m.rod(s*4.39f,1,t*4.39f,s*2.01f,h,t*2.01f,.86f,.43f,5,RED);
            m.rod(s*3.86f,4,-3.86f,s*2.4f,h-4,2.4f,.26f,.26f,5,RUST);
            m.rod(s*3.86f,4,3.86f,s*2.4f,h-4,-2.4f,.26f,.26f,5,RUST);
            m.rod(-3.86f,4,s*3.86f,2.4f,h-4,s*2.4f,.26f,.26f,5,RED);
            m.rod(3.86f,4,s*3.86f,-2.4f,h-4,s*2.4f,.26f,.26f,5,RED);
        }
        m.box(0,h*.42f,0,8.3f,1.56f,8.3f,WHITE);
        m.box(0,h*.42f-.97f,0,8.4f,.43f,8.4f,INK);
        m.rod(0,h-5,0,0,h-2.93f,0,4.35f,4.35f,12,NAVY);
        m.rod(0,h-3,0,0,h,0,3.38f,3.76f,12,WHITE);
        truss(m,-25,11,h,4.8f,3.2f);
        // Braced A-frame with stays to the jib and the counterweight.
        for(int s=-1;s<=1;s+=2) {
            float z=s*2.37f;
            m.rod(-5,h+3,z,.55f,h+13,z,.45f,.28f,5,RED);
            m.rod(5.7f,h+3,z,.55f,h+13,z,.45f,.28f,5,RED);
            m.rod(.55f,h+12.7f,z,-24,h+3,z,.087f,.087f,4,INK);
            m.rod(.55f,h+12.7f,z,-14,h+3,z,.072f,.072f,4,INK);
            m.rod(.55f,h+12.7f,z,10,h+3,z,.13f,.13f,4,INK);
        }
        m.box(.55f,h+12.73f,0,.72f,.71f,5.15f,RED);
        for (int j=0;j<4;j++) m.box(6.53f+j*1.16f,h+.22f,0,1.03f,7.37f,5.89f,
                j%2==0 ? NAVY : STEEL);
        m.box(-4,h-1.85f,1,3.74f,3.9f,4.51f,WHITE);
        m.box(-4,h-1.74f,1,3.84f,1.53f,4.61f,INK);
        m.box(-4,h-1.7f,3.38f,3.35f,1.22f,.1f,BLUE);
        m.box(-4,h-.45f,1,4.43f,.51f,4.92f,YELLOW);
        m.box(-3.24f,h+1.63f,2.87f,4.51f,3.52f,.46f,RED);
        digit(m,id/10,-4.26f,h+1.6f,3.14f,1.21f,WHITE);
        digit(m,id%10,-2.23f,h+1.6f,3.14f,1.21f,WHITE);
    }

    private static void load(InkMesh m,float time,int id) {
        float drop=8+2*(float)sin(.56f*time+id);
        float x=-15+3*(float)sin(time*.25f+id);
        m.box(x,-.68f,0,3.5f,1.1f,4.71f,YELLOW);
        for(int s=-1;s<=1;s+=2) {
            m.rod(x-1.23f,-1,s*1.61f,x-.6f,-drop,s*1.61f,.075f,.075f,4,INK);
            m.rod(x+1.23f,-1,s*1.61f,x+.6f,-drop,s*1.61f,.075f,.075f,4,INK);
        }
        m.box(x,-drop,0,4.05f,.69f,4.76f,INK);
        m.box(x,-drop-1.84f,0,7.24f,3.13f,3.36f,id%2==0 ? YELLOW : RED);
        for(int i=0;i<8;i++)
            m.box(x-3.21f+i*.92f,-drop-1.84f,0,.12f,2.84f,3.53f,id%2==0 ? ORANGE : RUST);
    }

    private static void cargoBridge(InkMesh m,float h,float bank) {
        for(int s=-1;s<=1;s+=2) {
            float x=bank*s;
            foot(m,x,0,4.4f);
            for(int a=-1;a<=1;a+=2)
                m.rod(x,1,3.02f*a,x*.79f,h,2*a,1.45f,.97f,6,RED);
            m.rod(x,2,-3,x*.79f,h,2,.22f,.22f,5,INK);
            m.rod(x,2,3,x*.79f,h,-2,.22f,.22f,5,INK);
            m.rod(x*.88f,h-9,2,x*.47f,h,2,.61f,.61f,6,RED);
            m.rod(x*.88f,h-9,-2,x*.47f,h,-2,.61f,.61f,6,RED);
            m.box(x*.875f,h*.6f,0,3.8f,4,7.99f,WHITE);
            m.box(x*.875f,h*.6f,0,4,1.27f,8.09f,NAVY);
            m.box(x*.87f,h-4.8f,2.91f,3.64f,6.64f,.87f,RED);
            for(int i=0;i<3;i++) {
                float y=h-7+i*1.6f;
                m.quad(x*.87f-1.78f,y,3.38f,x*.87f+1.78f,y+.78f,3.38f,
                        x*.87f+1.78f,y+1.54f,3.38f,x*.87f-1.78f,y+.76f,3.38f,WHITE);
            }
        }
        truss(m,-bank-5,bank+5,h,5.1f,4.36f);
        m.box(0,h+2.15f,2.65f,12.65f,4.08f,.51f,RED);
        for(int i=0;i<7;i++) {
            float x=-5.83f+1.53f*i;
            m.quad(x,h+.72f,2.94f,x+.87f,h+.72f,2.94f,
                    x+2.41f,h+3.58f,2.94f,x+1.54f,h+3.58f,2.94f,i%2==0 ? WHITE : INK);
        }
    }

    private static void haloTower(InkMesh m,float h) {
        for(int s=-1;s<=1;s+=2) {
            foot(m,s*16,0,3.5f);
            m.rod(s*16,0,0,s*12,h,0,2,1.38f,6,RED);
            m.rod(s*14,h-12,0,s*8,h-8,0,.84f,.84f,6,NAVY);
        }
        m.translate(0,h,0);
        m.ring(0,0,0,15.2f,4.62f,40,INK);
        m.ring(0,0,.12f,15,3.77f,40,NAVY);
        m.ring(0,0,.32f,10.92f,.24f,40,CYAN);
        for(int i=0;i<24;i++) {
            m.rotateZ(15);
            m.box(0,15,0,3.93f,.87f,2.84f,i%3==0 ? WHITE : RED);
            m.box(0,10.99f,0,2.81f,.48f,2.37f,i%2==0 ? LEMON : INK);
        }
    }

    private static void vessel(InkMesh m,float size) {
        m.scale(size,size,size);
        m.mat(InkMesh.METAL);
        m.box(0,.8f,2.55f,10,3.05f,34,NAVY);
        m.box(0,2.56f,2.55f,10.3f,.54f,34.06f,RED);
        m.box(0,.01f,2.55f,10.1f,.4f,34.2f,INK);
        for(int s=-1;s<=1;s+=2) {
            m.quad(5*s,-.52f,-14.41f,0,-.52f,-21,0,3.46f,-23,5*s,2.77f,-14.41f,NAVY);
            m.quad(5.14f*s,2.37f,-14.43f,0,3,-23.1f,0,3.57f,-23.1f,5.14f*s,2.86f,-14.43f,RED);
            m.tri(5.5f*s,-.05f,-14,0,-.05f,-23,6.2f*s,-.05f,-12,WHITE);
            m.tri(5.5f*s,-.05f,1,6.4f*s,-.05f,22,5.2f*s,-.05f,12,SEAFOAM);
        }
        m.tri(5.1f,2.78f,-14.42f,-5.1f,2.78f,-14.42f,0,3.56f,-23,STEEL);
        m.box(0,4.89f,14,8.62f,4.12f,7,WHITE);
        m.box(0,7.58f,13.26f,9.3f,1.28f,4.23f,INK);
        m.box(0,8.42f,13.31f,10.3f,.53f,5.02f,WHITE);
        m.box(0,8,16.7f,2.46f,3.9f,2.3f,RED);
        m.rod(0,8.63f,12.48f,0,12.75f,12.48f,.24f,.09f,5,INK);
        m.box(0,11.4f,12.48f,3.3f,.26f,.26f,WHITE);
        for(int i=0;i<3;i++) for(int j=0;j<4;j++) {
            int tint=switch ((i*2+j)%4) { case 0->BLUE; case 1->RED; case 2->YELLOW; default->WHITE; };
            int n=(i+j*3)%2==0 ? 1 : 2;
            for(int k=0;k<n;k++) {
                float x=(i-1)*3.02f,y=4.17f+k*2.66f,z=-11.12f+j*5.98f;
                m.box(x,y,z,2.9f,2.54f,5.75f,tint);
                m.box(x,y+1.18f,z,2.97f,.2f,5.81f,Palette.tint(tint,.72f));
                m.box(x,y,z, .17f,2.56f,5.77f,Palette.tint(tint,.76f));
            }
        }
    }

    private static void offices(InkMesh m,float h,int id) {
        foot(m,0,0,7);
        m.mat(InkMesh.PLASTER);
        m.box(0,h*.5f,0,10.6f,h,8.2f,WHITE);
        m.box(0,h*.46f,0,10.78f,h*.78f,8.35f,0x6a879e);
        m.box(-4.8f,h*.49f,0,2.14f,h+.78f,10.08f,RED);
        m.box(3.75f,h*.49f,0,3.5f,h+1,9.1f,WHITE);
        m.mat(InkMesh.METAL);
        for(float y=4.34f;y<h-2;y+=3.12f) {
            m.box(0,y,0,11.25f,1.32f,8.85f,NAVY);
            m.box(0,y-.74f,0,11.54f,.27f,9.18f,STEEL);
        }
        m.box(0,h+1,0,8.37f,2.56f,5.55f,INK);
        m.box(0,h+2.48f,0,8.44f,.41f,6.04f,RED);
        m.rod(1,h+2.58f,0,1,h+9.73f,0,.25f,.09f,5,RED);
        m.box(1,h+9.53f,0,.41f,.41f,.41f,YELLOW);
        m.box(-1,h*.65f,4.74f,6.14f,7.22f,.64f,RED);
        digit(m,(id+1)/10,-2.53f,h*.65f,5.2f,2.15f,WHITE);
        digit(m,(id+1)%10,.53f,h*.65f,5.2f,2.15f,WHITE);
    }

    private static void tanks(InkMesh m,float h) {
        for(int i=-1;i<=1;i++) {
            float x=9*i,top=h-i*3;
            foot(m,x,0,4.1f);
            m.rod(x,.78f,0,x,top,0,3.88f,3.88f,12,WHITE);
            m.rod(x,top-.42f,0,x,top+.94f,0,4,3.4f,12,NAVY);
            m.rod(x,top+.94f,0,x,top+2,0,3.4f,1.72f,12,RED);
            m.rod(x,top-6.4f,0,x,top-3.51f,0,3.95f,3.95f,12,RED);
            m.rod(x,top-8,0,x,top-7.31f,0,3.96f,3.96f,12,BLUE);
            m.rod(x,1,4.14f,x,top-2,4.14f,.38f,.38f,6,YELLOW);
        }
        m.box(0,5.7f,4.2f,20,.77f,.83f,RED);
    }

    private static void quay(InkMesh m,float size,int id) {
        m.scale(size,size,size);
        m.box(0,.68f,0,12,3,27,NAVY);
        m.box(0,2.17f,0,12.4f,.53f,27.25f,WHITE);
        for(int s=-1;s<=1;s+=2)
            for(int k=0;k<6;k++) m.box(s*6.12f,1.36f,-11.2f+k*4.52f,.71f,2.15f,1.32f,INK);
        for(int i=0;i<3;i++) for (int j=0;j<3;j++) {
            int n=1+(i*2+j+id)%3;
            for(int k=0;k<n;k++) {
                int tint=switch((id+i+j*2+k)%4) {case 0->RED; case 1->WHITE; case 2->YELLOW; default->BLUE;};
                float x=3.35f*(i-1), z=(j-1)*8.07f, y=4.03f+k*3.1f;
                m.box(x,y,z,3.26f,3,7.87f,tint);
                for(int r=-2;r<=2;r++)
                    m.box(x,y,z+r*1.38f,3.31f,2.8f,.12f,Palette.tint(tint,.71f));
                m.box(x,y,z,2.98f,2.65f,7.93f,Palette.tint(tint,.86f));
            }
        }
    }

    private void horizon(InkMesh m, Consumer<InkMesh> flush) {
        float cx=course.width/2,cz=course.depth/2;
        for(int sector=0;sector<20;sector++) {
            m.push();
            m.translate(cx,0,cz);
            m.rotateY(sector*18);
            float r=(float)hypot(cx,cz)+28+(sector*31)%42;
            m.translate(0,0,-r);
            m.mat(InkMesh.PLAIN);
            int shade=sector%3==0 ? 0x3562a3 : 0x28507e;
            float h=7+(sector*47)%18;
            m.rod(0,-3,0,0,h*.71f,0,39,21,7,shade);
            m.rod(0,h*.68f,0,0,h,0,21,16,7,0x7185a8);
            for(int i=0;i<5;i++) {
                float x=(i-2)*8, top=h+3+(i*17+sector*13)%29;
                int color=i%2==0 ? 0xb5cae4 : NAVY;
                m.box(x,top*.5f,0,8.2f,top,7.28f,color);
                m.box(x,top-3,0,8.34f,1.47f,7.42f,RED);
                m.box(x,top+1,0,5.3f,3,4.8f,color);
            }
            m.pop();
            if(sector%5==4) flush.accept(m);
        }
    }

    private void birds(InkMesh m,float time) {
        m.mat(InkMesh.PLAIN);
        for(int i=0;i<24;i++) {
            float angle=i*2.513f+time*(.072f+i%3*.013f);
            float r=course.width*(.42f+.08f*(i%4));
            float x=course.width*.5f+(float)cos(angle)*r;
            float z=course.depth*.5f+(float)sin(angle)*r;
            m.push();
            m.translate(x,17+i%7*4.04f+(float)sin(angle*4+i),z);
            m.rotateY((float)-toDegrees(angle));
            float flap=(float)sin(time*5+i*2)*.37f;
            for(int s=-1;s<=1;s+=2) {
                m.tri(0,0,.48f,0,.012f,-.38f,.78f*s,.3f+flap,0,WHITE);
                m.tri(.53f*s,.19f+flap,-.11f,1.45f*s,flap*.8f,.67f,
                        .71f*s,.29f+flap,.12f,INK);
            }
            m.pop();
        }
    }
}
