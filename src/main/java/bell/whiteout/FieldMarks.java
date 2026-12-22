package bell.whiteout;

import bell.render.InkMesh;
import bell.render.Palette;
import bell.whiteout.Valley.Solid;

import java.util.Random;
import java.util.function.Consumer;

import static bell.render.InkMesh.*;
import static bell.whiteout.SnowLandscape.*;
import static java.lang.Math.*;

/**
 * Broken tread marks show the scale and direction of travel without painting
 * a racing line. Windblown twigs and moraine collect along sheltering faces.
 */
final class FieldMarks {
    private final InkMesh m;
    private final Valley v;
    private final Random random;

    FieldMarks(InkMesh mesh,Valley valley) {
        m=mesh;
        v=valley;
        random=new Random(valley.index*121L+978L);
    }

    private float r(float a,float b) { return a+random.nextFloat()*(b-a); }

    void draw(Consumer<InkMesh> flush) {
        // A few segments of the rescue tractor's previous journey remain
        // visible. Countersteer at the bends widens each pair of tracks.
        switch (v.index) {
            case 0 -> {
                trail(39,87,39,76,38,70,37,64,31,59,24,55,23,49,23,42,25,35);
                trail(37,63,44,60,51,58,57,51,58,41,55,33,48,27,43,19,38,9);
            }
            case 1 -> {
                trail(15,107,16,97,16,89,17,82,16,76,14,66);
                trail(44,92,40,87,39,81,44,72,44,64,40,55,35,47,36,39,42,34);
                trail(50,32,56,28,65,27,70,24,73,16,73,6);
            }
            case 2 -> {
                trail(56,95,54,87,54,79,52,74,43,71,34,69,30,63,29,53,30,45);
                trail(52,74,63,70,70,66,75,63,79,57,83,50,88,46);
                trail(50,28,55,26,61,26,69,24,78,23,85,21);
            }
            case 3 -> {
                trail(70,131,71,123,72,117,71,111,70,104,66,101,57,99,44,95,34,90);
                trail(16,93,23,89,28,86,34,84,46,83,57,81,67,76,72,69);
                trail(17,12,21,18,24,26,27,34,34,40,37,52,47,54,57,51,64,43);
            }
            case 4 -> {
                trail(16,106,17,98,19,89,20,84,26,79,31,76,34,70,33,62);
                trail(75,100,63,97,54,92,51,83,56,70,63,63,74,57,83,52);
                trail(111,68,110,58,108,48,108,38,106,28,102,21,106,13);
            }
            case 5 -> {
                trail(61,140,63,132,64,123,66,117,75,113,83,108,90,101,95,95);
                trail(61,121,51,117,39,113,30,107,23,100,20,91,19,83,26,72);
                trail(107,77,101,65,94,57,89,51,86,43,81,35,76,26,75,16,63,9);
            }
        }
        flush.accept(m);
        for (int i=0;i<v.solids.size();i++) {
            accent(v.solids.get(i));
            if (i%9==8) flush.accept(m);
        }
        flush.accept(m);
    }

    private void trail(float... knots) {
        m.mat(PLAIN);
        float wheel=.80f;
        for (int i=0;i<knots.length-2;i+=2) {
            float x=knots[i],z=knots[i+1],dx=knots[i+2]-x,dz=knots[i+3]-z;
            float length=(float)hypot(dx,dz);
            dx/=length;
            dz/=length;
            float tread=.17f;
            for (int side=-1;side<=1;side+=2) {
                float offset=side*wheel;
                for (float t=0;t<length-.08f;t+=.38f) {
                    float f=min(length-t,.405f);
                    float ax=x+dx*t+dz*offset, az=z+dz*t-dx*offset;
                    if (random.nextFloat()<.14f) continue;
                    int ice=v.ice(ax,az) ? 0x45aac7 : 0xb9d3ed;
                    float noise=r(-.041f,.021f);
                    stripe(ax,az,dx,dz,f,tread+noise,ice,.022f);
                    if (random.nextBoolean()) {
                        int mark=v.ice(ax,az) ? 0x8bf9ff : 0x8caddb;
                        stripe(ax+dx*.22f,az+dz*.22f,dx,dz,.056f,tread-.025f,mark,.028f);
                    }
                    if (random.nextFloat()<.35f) {
                        float q=offset+side*r(.26f,.44f);
                        stripe(x+dx*t+dz*q,z+dz*t-dx*q,dx,dz,.26f,r(.014f,.052f),0x709bc1,.026f);
                    }
                }
                if (length>5 && random.nextFloat()<.67f) {
                    float t=r(1,length-1), o=side*r(2.45f,3.85f);
                    float xx=x+dx*t+dz*o,zz=z+dz*t-dx*o;
                    if (!v.ice(xx,zz)) {
                        cluster(xx,zz,r(.35f,.74f),false);
                        for (int j=0;j<4;j++) tuft(xx+r(-.61f,.61f),zz+r(-.66f,.66f),r(.15f,.49f));
                    }
                }
            }
        }
    }

    private void stripe(float x,float z,float dx,float dz,float length,float w,int color,float e) {
        float x1=x+dz*w,z1=z-dx*w,x2=x-dz*w,z2=z+dx*w;
        float x3=x2+length*dx,z3=z2+length*dz;
        float x4=x1+length*dx,z4=z1+length*dz;
        m.quad(x1,v.ground(x1,z1)+e,z1,x2,v.ground(x2,z2)+e,z2,
                x3,v.ground(x3,z3)+e,z3,x4,v.ground(x4,z4)+e,z4,color);
    }

    private void accent(Solid s) {
        random.setSeed(537L+s.seed);
        if (s.round) {
            for (int j=0;j<6;j++) {
                float a=r(0,6.28f), d=r(.43f,1.84f);
                float x=s.x+d*(float)cos(a), z=s.z+d*(float)sin(a);
                if (j%3==0) cluster(x,z,r(.37f,.92f),true);
                else tuft(x,z,r(.32f,.68f));
            }
            if (s.seed%4==0) shrub(s.x+.76f,s.z-.64f,r(.66f,1.4f));
        } else if (s.kind==Valley.Kind.RIDGE || s.kind==Valley.Kind.SHED) {
            for (int side=0;side<4;side++) {
                float edge=side%2==0 ? s.halfX : s.halfZ;
                float length=side%2==0 ? s.halfZ : s.halfX;
                float sign=side<2 ? 1 : -1;
                for (float t=-length+.28f;t<length;t+=r(1.35f,2.92f)) {
                    float reach=(edge+r(.26f,1.16f))*sign;
                    float dx=side%2==0 ? reach : t;
                    float dz=side%2==0 ? t : reach;
                    float x=s.x+dx*s.cos+dz*s.sin, z=s.z-dx*s.sin+dz*s.cos;
                    if (random.nextBoolean()) cluster(x,z,r(.58f,1.28f),true);
                    if (random.nextFloat()<.35f) shrub(x,z,r(.43f,.88f));
                    else for (int k=0;k<3;k++) tuft(x+r(-.45f,.45f),z+r(-.5f,.5f),r(.23f,.67f));
                }
            }
        }
    }

    private void cluster(float x,float z,float size,boolean cap) {
        m.mat(PLAIN);
        int count=cap ? 4 : 3;
        for (int i=0;i<count;i++) {
            float xx=x+r(-.43f,.43f)*size, zz=z+r(-.4f,.4f)*size;
            float width=r(.15f,.53f)*size, h=width*r(.56f,1.12f);
            float y=v.ground(xx,zz);
            m.rod(xx,y-.14f,zz,xx+.13f*size,y+h,zz-.08f*size,width,width*.64f,5,
                    random.nextBoolean() ? 0x243957 : 0x395372);
            if (cap && i<2) m.rod(xx+.09f*size,y+h*.86f,zz-.06f*size,
                    xx+.19f*size,y+h+.10f*size,zz-.08f*size,width*.78f,width*.48f,5,v.palette.paving());
        }
    }

    private void tuft(float x,float z,float h) {
        m.mat(LEAF);
        float y=v.ground(x,z)-.04f;
        int c=random.nextBoolean()?0xac5628:0x164948;
        if (random.nextFloat()<.41f) c=0x443142;
        for (int i=0;i<8;i++) {
            float dx=r(-.7f,.9f)*h,dz=r(-.82f,.82f)*h;
            int ink=i%4==0 ? 0xe29c4a : c;
            float a=r(-.21f,.21f)*h,b=r(-.16f,.16f)*h;
            m.tri(x+a,y,z+b,x+a+.112f*h,y,z+b+.11f*h,
                    x+dx,y+h*r(.44f,1.12f),z+dz,ink);
        }
        m.mat(PLAIN);
    }

    private void shrub(float x,float z,float h) {
        float y=v.ground(x,z);
        m.mat(LEAF);
        int pine=Palette.tint(v.palette.foliage(),r(.8f,1.12f));
        for (int i=0;i<7;i++) {
            float dx=h*r(-.94f,.94f), dz=h*r(-.87f,.87f), dy=h*r(.35f,1.01f);
            float tx=x+dx,tz=z+dz;
            m.rod(x,y-.03f,z,tx,y+dy,tz,h*.08f,.009f,3,0x593a33);
            m.tri(x,y,z,x+dx*.55f-.21f*h,y+dy*.73f,z+dz*.53f,tx,y+dy,tz,pine);
            m.tri(x,y,z,x+dx*.71f+.24f*h,y+dy*.81f,z+dz*.74f,tx,y+dy,tz,0x10373c);
            if (i%3==0) {
                m.tri(x+dx*.45f,y+dy*.74f,z+dz*.45f,x+dx*.65f+.22f*h,y+dy*.86f,z+dz*.66f,
                        tx,y+dy+.045f,tz,SKY);
            }
        }
        m.mat(PLAIN);
    }
}
