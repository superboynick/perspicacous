package bell.breakline;

import bell.render.InkMesh;

import static bell.breakline.Breakline.*;
import static bell.breakline.Course.*;
import static java.lang.Math.*;

/** Structural steel, road paint and course equipment. All meshes are drawn
 * with the local racing direction pointing along -Z. */
final class Raceworks {
    static final int INK = 0x101831, NAVY = 0x203259, BLUE = 0x1c4fc3, ROYAL = 0x143690,
            RED = 0xf23c18, RUST = 0xb62223, WHITE = 0xfff7df, SNOW = 0xfffdf3,
            STEEL = 0x8195aa, SEAFOAM = 0x90e8ff, LEMON = 0xffed79, ORANGE = 0xff8f16;
    private static final int[] SEGMENTS = {63,6,91,79,102,109,125,7,127,111};

    private Raceworks() {}

    static void place(InkMesh m, Span span) {
        m.push();
        m.translate(span.a.x(), span.a.y(), span.a.z());
        m.rotateY(span.yawDegrees());
    }

    static void hub(InkMesh m, Point p, boolean small, boolean suspended) {
        m.push();
        m.translate(p.x(), p.y(), p.z());
        m.mat(InkMesh.METAL);
        float r = small ? 4.67f : HUB + .05f;
        if (!suspended) {
            float bottom = -p.y() - 1;
            m.rod(0,bottom,0, 0,-2,0, r * .42f, r * .27f, 10, WHITE);
            m.rod(0,bottom,0, 0,bottom + 2.7f,0, r*.53f,r*.45f,10, RED);
            m.rod(0,-4.25f,0, 0,-2.8f,0, r*.38f, r*.41f,10, BLUE);
            for (int i=0; i<4; i++) {
                m.rotateY(90);
                m.rod(0,-5.2f,0, r*.83f,-1.12f,0, .42f,.21f,5, RED);
                m.rod(r*.32f,bottom+.3f,0, r*.32f,-2.6f,0, .16f,.16f,6, NAVY);
            }
        }
        m.rod(0,-2.55f,0, 0,-1.19f,0, r*.43f,r*.94f,12,NAVY);
        m.rod(0,-1.28f,0, 0,-.76f,0, r*.96f,r,16,RED);
        m.rod(0,-.81f,0, 0,-.55f,0, r,r,16,INK);
        m.mat(InkMesh.PLASTER);
        m.rod(0,-.55f,0, 0,.025f,0, r,r,24, small ? 0xe7e7db : WHITE);
        m.rotateX(-90);
        m.ring(0,0,.04f,r-.1f,.19f,24, small ? BLUE : INK);
        m.ring(0,0,.041f,r-.33f,.14f,24,small ? SEAFOAM : YELLOW);
        m.pop();
    }

    static void deck(InkMesh m, Deck deck) {
        place(m, deck);
        float length = (float)hypot(deck.length, deck.b.y() - deck.a.y());
        float w = deck.width;
        float half = w / 2, middle = -.5f * length;
        m.rotateX((float)toDegrees(atan(deck.slope)));
        m.mat(InkMesh.PLASTER);
        m.box(0,-.32f,middle,w,.54f,length,deck.bypass ? 0xbac8d2 : 0xfff3dc);
        m.box(0,-.048f,middle,w*.62f,.036f,length,deck.bypass ? ROYAL : 0x27324d);
        m.mat(InkMesh.METAL);
        m.box(0,-.64f,middle,w+.08f,.18f,length,INK);
        m.box(0,-.98f,middle,w*.81f,.64f,length,NAVY);
        int paint = deck.bypass ? ROYAL : YELLOW;
        for (int s=-1; s<=1; s+=2) {
            float e = s * half;
            m.box(e-s*.17f,-.15f,middle,.43f,.28f,length,paint);
            m.box(e-s*.48f,-.025f,middle,.12f,.05f,length,INK);
            m.box(e-s*.81f,-.037f,middle,.09f,.04f,length,deck.bypass ? WHITE : RED);
            m.box(e-s*.4f,-.9f,middle,.43f,.72f,length,deck.bypass ? BLUE : RED);
            m.box(e-s*.42f,-1.34f,middle,.71f,.21f,length,INK);
            for (float u=3.2f; u<length-2; u+=4.5f) {
                m.box(e-s*.22f,-.37f,-u,.62f,.48f,1.38f,INK);
                m.glow(.62f);
                m.box(e-s*.22f,-.35f,-u,.65f,.26f,1.16f,LEMON);
                m.glow(0);
                m.box(e-s*.68f,.004f,-u,.18f,.018f,.5f,INK);
                m.box(e-s*.68f,.004f,-u-.46f,.18f,.018f,.13f,INK);
            }
        }
        for (float u=3; u<length-2.4f; u+=4.5f) {
            m.box(0,-1.31f,-u,w*.93f,.34f,.32f,deck.bypass ? STEEL : ORANGE);
            m.box(0,-.042f,-u,w-2,.03f,.031f,0x626e81);
            if (length > 9) {
                m.rod(-half+.8f,-1.18f,-u,half-.8f,-1.18f,-u-3.7f,.12f,.12f,4,STEEL);
            }
        }
        int count = length<5.9f ? 0 : max(1,(int)(length / 9));
        for (int i=0; i<count; i++) {
            float z = -length * (i+.5f) / count;
            chevron(m, 0, -.009f, z, deck.bypass ? 1.15f : 2.15f, WHITE);
            chevron(m, 0, -.009f, z+1.42f, deck.bypass ? 1.15f : 2.15f, deck.bypass ? SEAFOAM : YELLOW);
        }
        m.pop();
    }

    static void chevron(InkMesh m, float x, float y, float z, float r, int rgb) {
        for (int s=-1; s<=1; s+=2) {
            m.quad(x,y,z-r*.92f, x+s*r,y,z-r*.16f,
                    x+s*r,y,z+r*.31f, x,y,z-r*.46f, rgb);
        }
    }

    static void wayfinding(InkMesh m, Leg leg, boolean start) {
        place(m,leg);
        m.mat(InkMesh.PLAIN);
        if (start) {
            for (int s=-1;s<=1;s+=2) {
                m.box(3.32f*s,.041f,-3.14f,.21f,.02f,4.37f,INK);
                m.box(3.03f*s,.042f,-3.14f,.29f,.02f,4.37f,YELLOW);
                for(int n=0;n<4;n++) {
                    float x=(1.76f+n*.28f)*s;
                    m.quad(x,.059f,-3.81f,x+.19f*s,.059f,-3.81f,
                            x+.03f*s,.059f,-3.25f,x-.16f*s,.059f,-3.25f,INK);
                }
            }
            m.box(0,.042f,-2.94f,5.94f,.02f,.12f,INK);
            m.box(0,.042f,-2.76f,5.94f,.02f,.12f,YELLOW);
        }
        for (int i=0;i<2;i++) {
            float z = -(start ? 3.66f : 2.28f) - i*.96f;
            chevron(m,0,.057f,z,1.39f,INK);
            chevron(m,0,.065f,z-.06f,1.13f,YELLOW);
        }
        if(abs(leg.turn)>1.4f) turnBoard(m,leg);
        m.pop();
    }

    /** On right-angle turns the overhead sign leaves the field of view
     * before the gate. Repeat its direction on the outside of the bend.
     * The plate sits beyond the landing, cantilevered from its underside. */
    private static void turnBoard(InkMesh m, Leg leg) {
        float dir=signum(leg.turn);
        m.push();
        m.translate(-dir*3.4f,leg.b.y()-leg.a.y(),-leg.length-7.32f);
        m.rotateY(dir*18);
        m.scale(dir,1,1);
        for(int s=-1;s<=1;s+=2) {
            float x=s*1.44f;
            m.box(x,.74f,0,.29f,2.76f,.3f,NAVY);
            m.box(x,1.51f,0,.33f,.34f,.34f,WHITE);
            m.rod(x,-.51f,0,x*.55f,-1.12f,3.71f,.21f,.16f,4,RED);
        }
        m.translate(0,1.54f,0);
        m.box(0,1.34f,0,4.38f,1.71f,.35f,INK);
        m.box(0,.43f,0,4.47f,.19f,.39f,WHITE);
        for(int s=-1;s<=1;s+=2) {
            m.box(s*2.2f,1.32f,.03f,.18f,1.88f,.43f,RED);
        }
        m.glow(.82f);
        for(int i=-1;i<=1;i++) for(int s=-1;s<=1;s+=2) {
            float x=i*1.25f;
            m.quad(x+.63f,1.34f,.22f,x-.04f,1.34f+.67f*s,.22f,
                    x-.72f,1.34f+.67f*s,.22f,x-.05f,1.34f,.22f,YELLOW);
        }
        m.glow(0);
        m.pop();
    }

    private static void arrow(InkMesh m, float turn, int rgb) {
        m.push();
        m.translate(-.23f,6.38f,.71f);
        if (abs(turn)>.34f) {
            m.scale(signum(turn),1,1);
            if (abs(turn)<1.4f) m.rotateZ(15);
            for (int i=0;i<2;i++) for(int s=-1;s<=1;s+=2) {
                float x=i*.92f;
                m.quad(x+.29f,0,.21f,x-.52f,.65f*s,.21f,
                        x-1.18f,.65f*s,.21f,x-.35f,0,.21f,rgb);
            }
        } else {
            for(int s=-1;s<=1;s+=2) {
                m.quad(0,.65f,.21f,1.14f*s,-.03f,.21f,1.14f*s,-.65f,.21f,0,.03f,.21f,rgb);
            }
        }
        m.pop();
    }

    /** Three-dimensional race arch. Clear central span is 10.7 metres wide. */
    static void gate(InkMesh m, Leg leg, int number, boolean finish) {
        place(m,leg.gate);
        m.mat(InkMesh.METAL);
        for (int s=-1; s<=1; s+=2) {
            float x = s*5.82f;
            m.box(x,.49f,0,1.17f,.97f,1.4f,INK);
            m.box(x,.4f,.05f,1.24f,.43f,1.43f,RED);
            m.box(x,2.76f,0,.72f,4.6f,.88f,NAVY);
            m.box(x+s*.37f,2.78f,0,.17f,4.21f,.93f,INK);
            m.box(x,4.95f,0,.86f,.67f,.97f,INK);
            m.rod(x,4.86f,0,s*4.46f,6.12f,0,.58f,.64f,8,INK);
            for (int i=0; i<3; i++) {
                float y = 1.4f+i*.47f;
                m.quad(x-.29f,y,.60f,x+.29f,y+.21f,.60f,
                        x+.29f,y+.43f,.60f,x-.29f,y+.22f,.60f,INK);
            }
            m.rod(x,5,0,x,7.36f,0,.064f,.04f,5,INK);
            m.box(x,7.32f,0,.19f,.27f,.19f,RED);
        }
        m.box(0,6.17f,0,9.76f,1.09f,1.12f,INK);
        if (finish) {
            // A missed gate can be crossed from either side. Keep the
            // chequered finish visible on the return approach as well.
            m.glow(.8f);
            m.box(0,6.26f,0,9.47f,.85f,1.24f,WHITE);
            m.glow(0);
            for (int i=0;i<24;i++) for (int k=0;k<2;k++)
                if ((i+k)%2 == 0) m.box((i-11.5f)*.39f,6.055f+k*.4f,0,.391f,.4f,1.37f,INK);
        } else {
            for (int i=0;i<3;i++) {
                float x = -4.03f + .56f*i;
                m.quad(x,5.84f,.67f,x+.38f,5.84f,.67f,x+.88f,6.68f,.67f,x+.5f,6.68f,.67f,INK);
            }
            m.box(-.23f,6.38f,.71f,2.95f,1.83f,.35f,INK);
            m.box(3.12f,6.53f,.45f,2.85f,2.29f,.52f,INK);
            m.glow(.85f);
            digit(m,number/10,2.53f,6.52f,.78f,.82f,WHITE);
            digit(m,number%10,3.73f,6.52f,.78f,.82f,WHITE);
            m.glow(0);
        }
        m.box(0,.052f,0,10.6f,.025f,.56f,INK);
        int stripe=finish?INK:YELLOW;
        for (int i=0; i<22; i++)
            m.box((i-10.5f)*.47f,.074f,0,.394f,.027f,.37f,i%2==0 ? stripe : WHITE);
        m.pop();
    }

    static void digit(InkMesh m, int value, float x, float y, float z, float size, int rgb) {
        m.push();
        m.translate(x,y,z);
        m.scale(size,size,size);
        int mask = SEGMENTS[value];
        if (value==1) {
            m.box(.11f,0,0,.39f,2.31f,.04f,rgb);
            m.box(-.17f,.88f,0,.51f,.42f,.04f,rgb);
            m.box(0,-.99f,0,.97f,.32f,.04f,rgb);
        } else {
            if ((mask&1)!=0) m.box(0,1,0,.96f,.32f,.03f,rgb);
            if ((mask&2)!=0) m.box(.46f,.51f,0,.32f,1,.03f,rgb);
            if ((mask&4)!=0) m.box(.46f,-.51f,0,.32f,1,.03f,rgb);
            if ((mask&8)!=0) m.box(0,-1,0,.96f,.32f,.03f,rgb);
            if ((mask&16)!=0) m.box(-.46f,-.51f,0,.32f,1,.03f,rgb);
            if ((mask&32)!=0) m.box(-.46f,.51f,0,.32f,1,.03f,rgb);
            if ((mask&64)!=0) m.box(0,0,0,.96f,.32f,.03f,rgb);
        }
        m.pop();
    }

    /** The steelwork stays in the static shadow map. Facing panels change
     * as the runner advances, keeping the amber arch distinct in a stack
     * of targets. The next arch stays ivory so it can be read in advance. */
    static void lights(InkMesh m, Leg leg, float time, int ahead, boolean finish, float pulse) {
        place(m,leg.gate);
        m.mat(InkMesh.PLAIN);
        boolean active=ahead==0, done=ahead<0;
        int paint=active ? YELLOW : done ? 0x22869e : ahead==1 ? 0xffedbd : 0x94acc3;
        m.glow(active ? .88f : ahead==1 ? .75f : .23f);
        if(!finish) {
            m.box(0,6.26f,.07f,9.47f,.85f,1.1f,paint);
            arrow(m,leg.turn,paint);
        }
        for(int s=-1;s<=1;s+=2) {
            float x=s*5.82f;
            m.quad(x-.31f,.87f,.56f,x+.31f,.87f,.56f,x+.31f,4.75f,.56f,x-.31f,4.75f,.56f,paint);
            m.quad(x-.31f,.87f,-.51f,x+.31f,.87f,-.51f,x+.31f,4.75f,-.51f,x-.31f,4.75f,-.51f,paint);
        }
        if(active) {
            for(int s=-1;s<=1;s+=2) for(int face=-1;face<=1;face+=2) {
                float z=.68f*face;
                m.quad(s*5.61f,4.87f,z,s*5.96f,5.21f,z,s*4.95f,6.15f,z,s*4.6f,5.81f,z,YELLOW);
            }
            if(!finish) m.quad(-4.72f,5.82f,-.59f,4.72f,5.82f,-.59f,4.72f,6.62f,-.59f,-4.72f,6.62f,-.59f,YELLOW);
        }
        int lamp = active ? LEMON : done ? CYAN : STEEL;
        m.glow(active ? 1 : done ? .5f : .05f);
        for (int s=-1; s<=1; s+=2) {
            m.box(5.39f*s,2.82f,.13f,.14f,4.26f,.63f,lamp);
            if (active) {
                // A moving trio of guide strips traces the opening.
                for (int k=0; k<3; k++) {
                    float y = .47f + ((time*2.6f+k*1.41f)%4.23f);
                    m.box(5.25f*s,y,.04f,.26f,.35f,.55f,SNOW);
                }
            }
            if (pulse > 0) {
                for (int k=0;k<9;k++) {
                    float f=1-pulse/.52f;
                    float y=.8f+k*.54f+f*2;
                    float x=s*(5.24f-f*(1.6f+k%3));
                    m.rod(x,y,0,x-s*.16f,y+.17f,-f*1.8f,pulse*.13f,0,3,k%2==0 ? CYAN : WHITE);
                }
            }
        }
        m.box(0,5.54f,0,9.1f,.115f,1,lamp);
        m.glow(0);
        if (active) {
            m.box(0,.049f,-1.12f,9.9f,.025f,.11f,YELLOW);
            m.box(0,.049f,1.12f,9.9f,.025f,.11f,YELLOW);
        }
        m.pop();
    }

    static void equipment(InkMesh m, Leg leg) {
        place(m, leg);
        m.mat(InkMesh.METAL);
        float mid = -.5f * leg.length;
        switch (leg.kind) {
            case GAP, LIFT -> {
                float y = leg.b.y() - leg.a.y();
                m.box(0,-.21f,-leg.entry+.38f,9.12f,.48f,.83f, YELLOW);
                m.box(0,y-.44f,-leg.exit-.31f,9.82f,.88f,.65f, RED);
                m.box(0,y-.2f,-leg.exit-.31f,9.87f,.43f,.77f, WHITE);
                landing(m,leg,y);
                for(int i=-5;i<=5;i++) {
                    float x=i*.8f;
                    m.quad(x-.3f,.046f,-leg.entry+.03f, x+.06f,.046f,-leg.entry+.03f,
                            x+.44f,.046f,-leg.entry+.74f,x+.08f,.046f,-leg.entry+.74f,INK);
                }
                if (leg.kind == Kind.LIFT) {
                    m.translate(0,.046f,-leg.entry+2.3f);
                    m.box(0,0,0,8.75f,.12f,3.33f,INK);
                    m.box(0,.03f,0,8.53f,.13f,3,BLUE);
                    for (int i=-1;i<=1;i++) {
                        m.rod(i*2.78f,0,0,i*2.78f,.17f,0,1.33f,1.33f,16,INK);
                        m.rod(i*2.78f,0,0,i*2.78f,.21f,0,.31f,.31f,8,YELLOW);
                    }
                }
            }
            case LOW -> {
                for (int s=-1; s<=1; s+=2) {
                    float x=4.55f*s;
                    m.box(x,1.96f,mid,.68f,4.2f,3.46f,INK);
                    m.box(x,2.08f,mid,.74f,3.56f,3.03f,RED);
                    m.box(x,2.06f,mid+1.8f,.74f,3.2f,.25f,WHITE);
                    for(int i=0;i<3;i++) m.box(x,1.4f+i*.38f,mid+1.94f,.76f,.18f,.08f,RED);
                }
                m.box(0,4.24f,mid,10.4f,1.23f,3.55f,NAVY);
                m.box(0,4.27f,mid+1.5f,10.5f,1,1,RED);
                for(int i=-3;i<=3;i++) {
                    float x=i*1.29f;
                    for(int s=-1;s<=1;s+=2) {
                        m.quad(x,3.83f,mid+2.01f, x+.54f*s,4.32f,mid+2.01f,
                                x+.54f*s,4.65f,mid+2.01f,x,4.16f,mid+2.01f,WHITE);
                    }
                }
                m.box(0,-.018f,mid,8.36f,.032f,3.8f,RED);
                for(int i=-3;i<=3;i++) m.box(i*1.14f,.012f,mid,.16f,.025f,3.52f,WHITE);
            }
            case RAIL -> {
                railSection(m,leg,RAIL_TIP,HUB);
                railSection(m,leg,HUB,leg.length-HUB);
                railSection(m,leg,leg.length-HUB,leg.length-RAIL_TIP);
                for (float k=4;k<leg.length-4;k+=3.3f) {
                    float h=leg.railHeight(k)-leg.a.y()-.54f;
                    m.box(0,h-.52f,-k,2.4f,.34f,.53f,NAVY);
                    for (int s=-1;s<=1;s+=2) {
                        m.box(s*1.14f,h-.08f,-k,.36f,.82f,.61f, BLUE);
                        m.box(s*1.14f,h+.25f,-k,.45f,.15f,.68f, CYAN);
                    }
                }
            }
            case WALL -> {
                float s = -leg.side, span = leg.length - 9.8f;
                m.box(s*2.36f,1.13f,mid,1.04f,8.28f,span,INK);
                m.box(s*2.21f,1.2f,mid,1.11f,7.5f,span-.21f,YELLOW);
                m.box(s*1.67f,1.3f,mid,.13f,.18f,span,RED);
                m.box(s*1.67f,4.16f,mid,.16f,.55f,span,WHITE);
                for (float u=7; u<leg.exit-.9f; u+=3.3f) {
                    m.box(s*2.95f,1, -u,.53f,8.56f,.53f,RED);
                    for (int sign=-1;sign<=1;sign+=2) {
                        float x=1.62f*s;
                        m.quad(x,2.74f,-u-1.03f,x,2.74f+sign*1.04f,-u+.07f,
                                x,2.74f+sign*1.04f,-u+.87f,x,2.74f,-u-.2f,INK);
                    }
                }
            }
            case ROAD -> { }
        }
        m.pop();
    }

    /** Facing lights stay visible from below. Matching corner stripes on
     * the deck take over as the player rises above the landing. */
    private static void landing(InkMesh m, Leg leg,float rise) {
        boolean lift=leg.kind==Kind.LIFT;
        int paint=lift?CYAN:YELLOW;
        m.push();
        m.translate(0,rise,-leg.exit);
        if(lift) {
            m.box(0,-.68f,.13f,7.77f,1.28f,.28f,INK);
            m.glow(.92f);
            for(int k=-2;k<=2;k++) for(int s=-1;s<=1;s+=2) {
                float x=k*1.43f;
                m.quad(x,-.19f,.32f,x+s*.58f,-.59f,.32f,
                        x+s*.58f,-1.04f,.32f,x,-.64f,.32f,CYAN);
            }
            m.glow(0);
        }
        for(int s=-1;s<=1;s+=2){
            m.push();
            m.scale(s,1,1);
            m.box(4.29f,-.58f,.11f,1.63f,1.22f,.32f,INK);
            m.glow(.88f);
            m.box(4.29f,-.47f,.29f,1.22f,.44f,.13f,paint);
            for(int i=0;i<3;i++) {
                float z=-.35f-i*.78f;
                m.quad(3.04f,.059f,z,4.56f,.059f,z,4.56f,.059f,z-.63f,3.36f,.059f,z-.63f,INK);
                m.quad(3.2f,.08f,z-.12f,4.43f,.08f,z-.12f,4.43f,.08f,z-.5f,3.39f,.08f,z-.5f,paint);
            }
            m.glow(0);
            m.pop();
        }
        m.pop();
    }

    private static void railSection(InkMesh m,Leg leg,float from,float to) {
        float y=leg.railHeight(from), rise=leg.railHeight(to)-y;
        float span=(float)hypot(to-from,rise), z=-.5f*span;
        m.push();
        m.translate(0,y-leg.a.y()-.54f,-from);
        m.rotateX((float)toDegrees(atan2(rise,to-from)));
        m.box(0,-.05f,z,1.01f,.83f,span,INK);
        m.box(0,.32f,z,1.14f,.23f,span,BLUE);
        m.box(0,.46f,z,.87f,.09f,span,CYAN);
        m.box(0,.52f,z,.16f,.04f,span,WHITE);
        for (int s=-1;s<=1;s+=2)
            m.rod(s*1.09f,-.51f,0,s*1.09f,-.51f,-span,.14f,.14f,6,STEEL);
        m.pop();
    }

    static void machinery(InkMesh m, Leg leg, float time) {
        place(m,leg);
        if (leg.kind == Kind.LOW) {
            m.glow(.85f);
            float mid=-leg.length/2;
            m.box(0,1.39f,mid,9,.095f,.09f,DANGER);
            m.box(0,1.49f,mid,9,.026f,.05f,LEMON);
            for(int i=-1;i<=1;i++) {
                float y=1.49f + ((time*1.3f + i*.62f + 2)%2);
                m.box(0,y,mid,9,.035f,.05f,RED);
            }
        } else if (leg.kind == Kind.LIFT) {
            m.translate(0,.238f,-leg.entry+2.3f);
            for (int i=-1;i<=1;i++) {
                m.push();
                m.translate(i*2.78f,0,0);
                m.rotateY(time * 460);
                for(int k=0;k<7;k++) {
                    m.rotateY(360/7f);
                    m.quad(.26f,0,0, 1.22f,0,-.54f, 1.25f,0,-.15f, .26f,0,.15f, CYAN);
                }
                m.pop();
            }
            m.glow(.7f);
            for(int i=0;i<13;i++) {
                float y = (time*4.6f+i*.283f)%2.74f;
                float x = (i-6)*.62f;
                m.rod(x,y,-.4f,x,y+.54f,-.6f,.044f,0,3,CYAN);
            }
            for(int k=0;k<2;k++){
                float phase=(time*1.26f+k*.5f)%1;
                float y=.42f+phase*2.43f;
                float scale=min(1,4*min(phase,1-phase));
                for(int side=-1;side<=1;side+=2) for(int s=-1;s<=1;s+=2){
                    float x=3.53f*side;
                    m.quad(x,y,0,x+.68f*s*scale,y-.42f*scale,0,
                            x+.68f*s*scale,y-.73f*scale,0,x,y-.31f*scale,0,CYAN);
                }
            }
        } else if (leg.kind == Kind.RAIL) {
            m.glow(.85f);
            for (int i=0;i<4;i++) {
                float u = leg.entry + (i*.25f + time*.48f)%1*(leg.exit-leg.entry);
                m.box(0,leg.railHeight(u)-leg.a.y()+.04f,-u,.63f,.04f,.56f,WHITE);
            }
        }
        m.glow(0);
        m.pop();
    }
}
