package bell.whiteout;

import bell.render.InkMesh;
import static bell.whiteout.ArsenalGlove.*;

/**
 * Interchangeable alpine rescue equipment. Kept together so the first-person
 * models and spinning pickups always share a colour, silhouette and grip.
 * Local length units are centimetres with the business end pointing down -Z.
 */
public final class Arsenal {
    private static final int SPARK = 1, FAN = 2, ARC = 3;
    private static final int VOID = 0x0a1229, STEEL = 0x48648b;
    private static final int LIME = 0xbdea0f, LINER = 0x739622;
    private static final int PUNCH = 0xff4424, RUBY = 0xba2543;
    private static final int PURPLE = 0x5141ea, VIOLET = 0x8c71ff;

    private InkMesh m;
    private float kick, time, power;
    private int ammo;
    private boolean pickup;

    public void draw(InkMesh mesh, int mode, int ammo, float time, float stride,
                     float run, float slide, float kick, float toss, float catchIn,
                     float boost, float swayX, float swayY) {
        this.m = mesh;
        this.ammo = ammo;
        this.kick = kick;
        this.time = time;
        this.power = boost;
        pickup = false;
        m.glow(0);
        m.mat(0);
        if (mode == 0) {
            // Empty hands can still pulse a nearby drone with the wrist magnet.
            for (int side=-1;side<=1;side+=2)
                free(m,side,time,stride,run,slide,Math.max(toss,kick),Math.max(boost,kick),swayX,swayY);
            if (kick>.05f) pulse();
        } else {
            equip(mode,stride,run,slide,catchIn,swayX,swayY);
        }
        m.glow(0);
        m.mat(0);
        m = null;
    }

    /** Drop origin is the equipment centre of mass, excluding the hands. */
    public void drop(InkMesh mesh, int mode) {
        m = mesh;
        ammo = mode==SPARK ? 3 : 2;
        pickup = true;
        power = 1;
        kick = time = 0;
        m.glow(0);
        m.mat(0);
        m.push();
        float scale = mode==SPARK ? .0235f : mode==FAN ? .0197f : .0156f;
        m.scale(scale,scale,scale);
        m.translate(0,mode==SPARK ? 4.5f : mode==FAN ? 4.2f : 2.6f,
                    mode==SPARK ? 11.645f : mode==FAN ? 16.995f : 24.41f);
        if (mode >= SPARK && mode <= ARC) build(mode);
        m.pop();
        m.glow(0);
        m.mat(0);
        m = null;
    }

    private void equip(int mode,float stride,float run,float slide,float catchIn,float sx,float sy) {
        boolean shortArm = mode==SPARK;
        float swing = sin(stride) * run, bob = sin(2*stride-.5f) * run;
        // The newly caught shell seats with a short overshoot, independent of aim.
        float catchPose = catchIn*catchIn - .18f*sin(5.4f*catchIn)*(1-catchIn);
        float impulse = kick*(2-kick);
        float lift = shortArm ? 7 : mode==FAN ? 6 : 3.8f;
        float roll = slide * (shortArm ? 26 : 17);
        float x = shortArm ? .211f - .008f*slide : mode==FAN ? .235f : .226f;
        float y = shortArm ? -.124f : mode==FAN ? -.145f : -.137f;
        float z = shortArm ? -.415f : mode==FAN ? -.452f : -.443f;
        m.push();
        m.translate(x + .011f*swing - .017f*slide + .006f*sx + .031f*catchPose,
                    y + .006f*bob - .019f*slide + .005f*sy - .132f*catchPose
                       + .002f*sin(time*2.61f) + .004f*impulse,
                    z + (mode==FAN?.025f:.015f)*impulse - .066f*catchPose + .004f*run);
        float aim = mode==ARC ? 4.3f : mode==FAN ? 5.4f : 7;
        m.rotateY(aim + 1.22f*sx + .97f*swing - 1.8f*slide + 4*catchPose);
        m.rotateX(1.3f + 1.52f*sy + lift*impulse - 7*catchPose - 2*power);
        m.rotateZ((shortArm?4:1) + roll + 1.9f*swing - 22*catchPose + 2.3f*sx + 2*impulse);
        m.scale(.01f,.01f,.01f);
        trigger(m,power,time,slide);
        if (!shortArm) brace(m,mode==FAN ? -20.5f : -24.5f,power,time);
        build(mode);
        m.pop();
    }

    private void build(int mode) {
        m.rod(0,-3,-2, 0,-14,1, 3.42f,3.07f,6, NAVY);
        m.rod(0,-12.42f,.61f, 0,-14.2f,1, 3.44f,3.6f,6, SNOW);
        switch (mode) {
            case SPARK -> spark();
            case FAN -> fan();
            case ARC -> arc();
            default -> { }
        }
    }

    /** Compact signal unit. The moving yellow shell surrounds a fixed neon core. */
    private void spark() {
        slab(0,0,-25.7f,2.6f,4.63f,4.26f,1.4f,NAVY);
        slab(0,0,-26.9f,-23.4f,4.87f,4.61f,1.61f,SNOW);
        m.rod(0,0,-27.8f, 0,0,-26.76f, 3.69f,3.54f,8, VOID);
        m.glow(.93f);
        m.rod(0,0,-28.11f, 0,0,-27.73f, 2.61f,2.61f,8, ICE);
        m.glow(0);
        slab(0,0,-24.4f,-23.2f,5.07f,4.81f,1.66f,LIME);
        m.push();
        m.translate(0,0,3.19f*kick*kick);
        slab(0,.61f,-22.39f,-3.21f,4.94f,4.4f,1.77f,LIME);
        slab(0,.61f,-4.42f,1,5.19f,4.61f,1.88f,SNOW);
        if (!pickup) {
            m.box(0,5.21f,-14.68f,4.72f,.47f,14.27f,NAVY);
            m.box(0,5.46f,-14.68f,3.06f,.24f,13.84f,MID);
            m.glow(.9f);
            m.box(0,5.63f,-14.68f,1.19f,.18f,12.73f,ICE);
            m.glow(0);
            m.box(0,5.47f,-21.67f,1.63f,1.81f,1.5f,VOID);
            m.box(0,5.72f,-20.86f,.91f,1.08f,.26f,CITRON);
        }
        for(int i=-1;i<=1;i+=2) {
            m.push();
            m.scale(i,1,1);
            m.box(4.92f,.18f,-14.4f,.46f,4.04f,14.31f,LINER);
            m.box(5.14f,.24f,-14.61f,.29f,3.67f,13.36f,NAVY);
            m.glow(.88f);
            m.box(5.39f,.62f,-17.75f,.29f,1.65f,5.34f,ICE);
            m.glow(0);
            if (!pickup) {
                for (int j=0;j<3;j++) {
                    m.push();
                    m.translate(5.67f,.63f,-20.43f+j*2.3f);
                    m.rotateX(28);
                    m.box(0,0,0,.79f,4.7f,1.16f,CITRON);
                    m.pop();
                }
                m.box(2.41f,5.65f,-4.2f,1.52f,2.5f,3.14f,NAVY);
                m.box(2.41f,6.02f,-2.47f,.94f,.91f,.53f,ICE);
                m.box(5.14f,.23f,-1.57f,.44f,2.74f,2.41f,MID);
                m.box(5.39f,.23f,-1.58f,.14f,.79f,2.04f,FIRE);
                for(int j=0;j<4;j++)
                    m.box(2.92f,5.16f,-15.2f+j*1.9f,.97f,.31f,.96f,LINER);
            }
            // Split lightning mark, also visible when tumbling in the air.
            m.tri(5.48f,-1.59f,-10.54f, 5.48f,.54f,-13.43f, 5.48f,.55f,-9.77f,CITRON);
            m.tri(5.48f,2.13f,-11.74f, 5.48f,.06f,-11.64f, 5.48f,-.13f,-8.16f,CITRON);
            m.pop();
        }
        m.pop();
        slab(0,.11f,.89f,3.68f,4.88f,4.39f,1.52f,NAVY);
        slab(0,.11f,3.63f,4.24f,4.61f,4.11f,1.53f,CITRON);
        slab(0,.11f,4.21f,4.82f,4.26f,3.65f,1.43f,VOID);
        if (!pickup) {
            cells(0,.46f,4.96f,3,1.51f,3.55f);
            for(int i=-1;i<=1;i+=2) {
                m.rod(3.47f*i,-1.86f,4.68f, 3.47f*i,-1.86f,5.03f,.45f,.39f,6,STEEL);
                m.box(1.19f*i,-2.32f,4.94f,1.72f,.39f,.25f,SNOW);
            }
            if (kick > .56f) burst(0,-28.2f,1,6,CITRON);
        }
    }

    /** Twin wide nozzles, each charged cell powering one circular shutter. */
    private void fan() {
        slab(0,-1.05f,-29,1.03f,7.86f,4.93f,1.7f,VOID);
        slab(0,-.75f,-13.4f,1.8f,8.57f,5.38f,2.22f,PUNCH);
        slab(0,-.75f,-9.86f,-8.64f,8.87f,5.66f,2.36f,SNOW);
        slab(0,-.41f,-36.8f,-32.06f,8.53f,4.92f,2.61f,RUBY);
        for(int i=-1;i<=1;i+=2) {
            m.push();
            m.scale(i,1,1);
            float x=4.13f;
            // Open cooling jacket around each capacitive barrel.
            coil(x,.83f,-37.79f,-12.37f,3.84f,8,NAVY);
            coil(x,.83f,-38.4f,-35.61f,4.01f,8,SNOW);
            m.glow(.95f);
            coil(x,.83f,-38.65f,-38.32f,2.71f,8,ICE);
            m.glow(0);
            coil(x,.83f,-34.81f,-32.76f,4.13f,8,PUNCH);
            m.push();
            m.translate(0,0,2.6f*kick);
            coil(x,.83f,-31.11f,-13.58f,4.08f,8,STEEL);
            m.box(x,4.61f,-21.87f,4.19f,1.69f,17.3f,PUNCH);
            m.box(x,5.52f,-23.51f,1.87f,.36f,12.65f,VOID);
            m.glow(.94f);
            m.box(x,5.72f,-24.07f,.75f,.16f,10.47f,ICE);
            m.box(8.15f,.8f,-22.8f,.31f,2.61f,12.84f,ICE);
            m.glow(0);
            if (!pickup) {
                for(int j=0;j<4;j++) {
                    m.push();
                    m.translate(8.42f,.51f,-28.94f+3.43f*j);
                    m.rotateX(-19);
                    m.box(0,0,0,.79f,5.94f,1.74f,j==0 ? SNOW : RUBY);
                    m.pop();
                }
            }
            m.pop();
            m.box(8.63f,-.38f,-3.63f,.39f,4.26f,8.17f, RUBY);
            for(int j=0;j<3;j++) {
                m.push();
                m.translate(8.87f,-.29f,-6.87f+2.37f*j);
                m.rotateX(-29);
                m.box(0,0,0,.37f,3.61f,1.04f,j==2?FIRE:SNOW);
                m.pop();
            }
            // The circular end caps indicate remaining shots independently.
            int idx=i<0 ? 1 : 2;
            int sides=pickup ? 6 : 12;
            coil(x,0,1.22f,4.26f,4.21f,sides,NAVY);
            coil(x,0,3.73f,4.66f,3.81f,sides,SNOW);
            if (!pickup) {
                coil(x,0,4.56f,5.15f,3.16f,sides,VOID);
                m.glow(1);
                coil(x,0,5.14f,5.43f,2.61f,sides,ammo>=idx ? ICE : RUBY);
                m.glow(0);
                coil(x,0,5.41f,5.67f,1.87f,8,NAVY);
                m.push();
                m.translate(x,0,5.73f);
                m.rotateZ(-17 + 90*kick);
                m.box(0,0,0,2.44f,.71f,.29f,ammo>=idx?SNOW:PUNCH);
                if (ammo>=idx) m.box(0,0,.07f,.71f,2.44f,.29f,SNOW);
                m.pop();
                if (kick>.56f) burst(x,-38.91f,.74f,5,PUNCH);
            }
            m.pop();
        }
        // Dorsal lift handle and twin racing chevrons.
        m.box(0,4.33f,-6,4.29f,2.71f,10.21f,SNOW);
        for (int i=-1;i<=1;i+=2) {
            m.quad(0,5.77f,-9.76f, 1.6f*i,5.77f,-7.47f, 1.6f*i,5.77f,-5.72f, 0,5.77f,-8,NAVY);
            m.quad(0,5.77f,-6.65f, 1.6f*i,5.77f,-4.35f, 1.6f*i,5.77f,-2.6f, 0,5.77f,-4.94f,PUNCH);
        }
    }

    /** Long split rails around a live arc. The rail gap widens on discharge. */
    private void arc() {
        slab(0,-2.14f,-31,2.11f,5.12f,3.31f,1.26f,NAVY);
        slab(0,.06f,-19.5f,2.38f,5.58f,4.85f,1.78f,PURPLE);
        slab(0,-.22f,-17.66f,-12.36f,5.82f,5.06f,1.86f,SNOW);
        slab(0,-.22f,-6.64f,-3.89f,5.84f,5.08f,1.86f,VIOLET);
        m.box(0,5.07f,-1.09f,5.78f,.53f,5.5f,NAVY);
        m.box(0,5.41f,-1.18f,4.08f,.23f,3.81f,MID);
        for(int b=-1;b<=1;b++)
            m.box(0,5.6f,-1.18f+1.17f*b,3.04f,.21f,.61f,b==1?ICE:STEEL);
        for (int i=-1;i<=1;i+=2) {
            m.push();
            m.scale(i,1,1);
            m.translate(0,0,4.85f*kick*kick);
            m.rotateY(-1.2f*kick);
            // Light runs along the open channels; navy outside edges preserve contrast on snow.
            slab(3.51f,0,-54,-19,1.52f,2.65f,.71f,MID);
            slab(3.53f,0,-53,-49,1.83f,3.01f,.77f,PURPLE);
            m.box(3.53f,2.69f,-34.26f,2.51f,.69f,27.47f,SNOW);
            m.glow(.92f);
            m.box(2.02f,1.14f,-37.06f,.54f,2.11f,32.61f,ICE);
            m.box(5.06f,.33f,-35.6f,.46f,1.21f,23.5f,ICE);
            m.glow(0);
            if (!pickup) {
                for(int j=0;j<4;j++) {
                    m.push();
                    m.translate(5.07f,.27f,-44.02f+5.23f*j);
                    m.rotateX(35);
                    m.box(0,0,0,.73f,5.31f,2.31f,j==0 ? SNOW : PURPLE);
                    m.pop();
                }
                m.tri(3.03f,3.34f,-47.72f, 4.37f,3.34f,-47.72f, 3.65f,3.34f,-40.77f, BLUE);
            }
            m.pop();
        }
        // A small neon gauge sits just above the cooling fins.
        m.rod(0,5.47f,-11.28f, 0,5.47f,-7.54f, 3.56f,3.56f,8,VOID);
        if (!pickup) {
            m.rod(0,5.47f,-7.61f, 0,5.47f,-6.89f, 3.17f,3.17f,8,STEEL);
            m.rod(0,5.47f,-6.86f, 0,5.47f,-6.77f, 2.79f,2.79f,8,NAVY);
            m.glow(1);
            m.ring(0,5.47f,-6.65f,2.49f,.46f,12,ammo>0?ICE:PUNCH);
            m.box(0,6.36f,-6.53f,.49f,.49f,.16f,SNOW);
            m.glow(0);
            // Irregular, animated zigzag through the split barrel.
            if (ammo>0 || kick>.2f) {
                m.glow(1);
                float x=0, y=2.27f;
                for (int j=0;j<8;j++) {
                    float z=-21.6f-4.1f*j;
                    float nx=.97f*sin(time*39+j*4.11f);
                    float ny=2.46f+.53f*sin(time*21+j*6.94f);
                    float width=.18f+.16f*power+.53f*kick;
                    m.quad(x-width,y,z, x+width,y,z, nx+width,ny,z-4.13f, nx-width,ny,z-4.13f, ICE);
                    x=nx;
                    y=ny;
                }
                m.glow(0);
            }
        }
        slab(0,0,2.32f,4.62f,5.18f,4.34f,1.41f,SNOW);
        slab(0,0,4.57f,5.18f,4.6f,3.79f,1.51f,NAVY);
        if (!pickup) {
            cells(0,.11f,5.31f,2,2.34f,3.84f);
            for (int i=-1;i<=1;i+=2) {
                m.box(i*3.54f,0,5.26f,.59f,3.38f,.39f,VIOLET);
                m.box(i*5.59f,.57f,-9.13f,1.44f,3.05f,6.33f,VOID);
                m.glow(.91f);
                m.box(i*6.37f,.64f,-9.35f,.23f,1.46f,4.69f,ICE);
                m.glow(0);
                for(int j=0;j<3;j++) {
                    m.push();
                    m.translate(i*6.34f,.74f,-1.97f+1.42f*j);
                    m.rotateX(-22);
                    m.box(0,0,0,1.75f,4.62f,.74f,j==2?NAVY:STEEL);
                    m.box(.93f,0,0,.22f,3.48f,.51f,j==2?FIRE:VIOLET);
                    m.pop();
                }
            }
            if (kick>.56f) burst(0,-54.48f,1.03f,4,VIOLET);
        }
    }

    private void cells(float x,float y,float z,int count,float width,float height) {
        float left=x-(count-1)*(width+.46f)*.5f;
        for(int i=0;i<count;i++) {
            float px=left+i*(width+.46f);
            m.box(px,y,z,width,height,.23f, i<ammo ? BLUE : MID);
            m.glow(1);
            float h = i<ammo ? height*.77f : height*.14f;
            float cy = i<ammo ? y : y-.32f*height;
            m.box(px,cy,z+.16f,width*.68f,h,.12f,i<ammo ? ICE : PUNCH);
            if(i<ammo) m.box(px,cy+.31f*height,z+.24f,width*.52f,.27f,.08f,SNOW);
            m.glow(0);
        }
    }

    private void burst(float x,float z,float size,int spokes,int color) {
        float f=(kick-.56f)/.44f;
        m.push();
        m.translate(x,0,z);
        m.rotateZ(-14);
        m.scale(.55f*size,size,size);
        m.glow(1);
        m.rotateZ(22*f);
        m.rod(0,0,0, 0,0,-2-17*f, 4.41f,0,7,ICE);
        for(int i=0;i<spokes;i++) {
            m.rotateZ(360f/spokes);
            float length=3.84f+f*(i%2==0?8:11);
            m.tri(-2.78f,1,0, 0,length,-5.61f, 2.41f,1,0, color);
            m.tri(-2.15f,1.38f,.41f, 0,.85f*length,-4, 1.82f,1.38f,.41f, ICE);
            m.tri(-1.3f,2,.67f, 0,.69f*length,-2, 1.24f,2,.67f, SNOW);
        }
        m.glow(0);
        m.pop();
    }

    private void pulse() {
        float radius = .077f + .039f*(1-kick);
        m.push();
        m.translate(.174f,-.037f,-.816f+.16f*kick);
        m.scale(.62f,1,1);
        m.rotateZ(37 + 78*kick);
        m.glow(1);
        m.ring(0,0,0,radius,.015f*kick,12,AZURE);
        m.ring(0,0,.001f,radius-.005f*kick,.01f*kick,12,ICE);
        for(int i=0;i<4;i++) {
            m.rotateZ(90);
            m.tri(-.014f*kick,radius,0, .014f*kick,radius,0, 0,radius+.034f*kick,.02f,SNOW);
            m.tri(-.007f*kick,radius,.002f, .007f*kick,radius,.002f, 0,radius*.59f,.13f*kick,ICE);
        }
        m.glow(0);
        m.pop();
    }

    private void coil(float x,float y,float end,float start,float radius,int count,int color) {
        m.rod(x,y,end,x,y,start,radius,radius,pickup ? 5 : count,color);
    }

    // Clipped corners preserve narrow specular edges, even for far pickups.
    private void slab(float x,float y,float z1,float z2,float w,float h,float cut,int col) {
        float a=x-w,b=x+w,c=y-h,d=y+h;
        if (pickup) {
            m.box(x,y,(z1+z2)*.5f,w*2,h*2,z2-z1,col);
            return;
        }
        m.quad(a+cut,c,z1, b-cut,c,z1, b-cut,c,z2, a+cut,c,z2, col);
        m.quad(b-cut,c,z1, b,c+cut,z1, b,c+cut,z2, b-cut,c,z2, col);
        m.quad(b,c+cut,z1, b,d-cut,z1, b,d-cut,z2, b,c+cut,z2, col);
        m.quad(b,d-cut,z1, b-cut,d,z1, b-cut,d,z2, b,d-cut,z2, col);
        m.quad(b-cut,d,z1, a+cut,d,z1, a+cut,d,z2, b-cut,d,z2, col);
        m.quad(a+cut,d,z1, a,d-cut,z1, a,d-cut,z2, a+cut,d,z2, col);
        m.quad(a,d-cut,z1, a,c+cut,z1, a,c+cut,z2, a,d-cut,z2, col);
        m.quad(a,c+cut,z1, a+cut,c,z1, a+cut,c,z2, a,c+cut,z2, col);
        for(int i=0;i<2;i++) {
            float z=i==0 ? z1 : z2;
            m.quad(a,c+cut,z, b,c+cut,z, b,d-cut,z, a,d-cut,z, col);
            m.quad(a+cut,c,z, b-cut,c,z, b,c+cut,z, a,c+cut,z, col);
            m.quad(a,d-cut,z, b,d-cut,z, b-cut,d,z, a+cut,d,z, col);
        }
    }

    private static float sin(float x) { return (float)Math.sin(x); }
}
