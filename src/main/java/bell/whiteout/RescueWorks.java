package bell.whiteout;

import bell.render.InkMesh;
import bell.whiteout.Valley.Cable;
import bell.whiteout.Valley.Solid;

import static bell.render.InkMesh.*;
import static bell.whiteout.SnowLandscape.*;
import static java.lang.Math.*;

/** Orange high-alpine rescue architecture, overhead lift and radar reflectors. */
final class RescueWorks {
    private final InkMesh m;
    private final Valley v;
    private final int paint;
    static final int DEEP=0x111c32, STEEL=0x557997, WALL=0xff6923, SUN=0xffbf25;

    RescueWorks(InkMesh mesh, Valley valley) {
        m=mesh;
        v=valley;
        paint=switch(v.index){
            case 1 -> 0x1bb2cb;
            case 2 -> 0xf13d31;
            case 3 -> 0xba4827;
            case 4 -> 0xfe521d;
            case 5 -> 0x305779;
            default -> WALL;
        };
    }

    void solid(Solid s) {
        float w=s.halfX, d=s.halfZ, h=s.top-s.floor;
        m.mat(METAL);
        switch (s.kind) {
            case SHED -> hut(w,d,h);
            case CASE -> cases(w,d,h);
            case RADAR -> station(w,d,h,s);
            case PYLON -> tower(h+raise(s));
            case DECK -> deck(w,d,h);
            case SLIT -> timber(w,d,h);
            default -> { }
        }
        m.mat(PLAIN);
        m.glow(0);
    }

    private void hut(float w,float d,float h) {
        m.box(0,h*.5f-.62f,0,2*w,h+1.12f,2*d,DEEP);
        m.box(0,h*.54f,0,2*w+.025f,h*.81f,2*d+.025f,paint);
        m.box(0,h-.28f,0,w*2+.54f,.31f,d*2+.54f,DEEP);
        m.box(0,h-.07f,0,w*2+.59f,.155f,d*2+.59f,v.palette.paving());
        for (int dir=0;dir<4;dir++) {
            float size=dir%2==0 ? w : d, reach=dir%2==0 ? d : w;
            m.push();
            m.rotateY(dir*90);
            m.translate(0,0,reach+.02f);
            m.scale(1,1,.42f);
            cladding(dir,size,h);
            m.box(0,.53f,.045f,2*size,.17f,.095f,WHITE);
            m.box(0,h-.52f,.075f,2*size,.22f,.16f,STEEL);
            m.box(size-.22f,h*.43f,.08f,.33f,h+.35f,.16f,DEEP);
            m.box(-size+.22f,h*.43f,.08f,.33f,h+.35f,.16f,DEEP);
            int bays=max(2,(int)(size*.74f));
            float bayW=(2*size-1)/bays;
            for (int j=0;j<bays;j++) {
                m.push();
                m.translate(-size+.5f+(j+.5f)*bayW,0,0);
                float width=bayW*.87f;
                if (j==0 && dir%2==0) {
                    m.box(0,1.3f,.04f,width,3.22f,.15f,DEEP);
                    m.box(0,1.22f,.145f,width*.83f,2.92f,.09f,STEEL);
                    m.box(0,1.86f,.2f,width*.62f,.6f,.048f,DEEP);
                    m.box(0,1.86f,.231f,width*.55f,.48f,.048f,0x258dc1);
                    m.box(-width*.24f,.96f,.27f,.24f,.1f,.19f,WHITE);
                    m.box(0,2.8f,.24f,width+.1f,.13f,.38f,DEEP);
                    m.glow(.94f);
                    m.box(0,2.74f,.44f,width*.53f,.089f,.06f,0xfff18a);
                    m.glow(0);
                } else if (j==bays-1) {
                    m.push(); m.translate(0,h*.54f,.08f); m.scale(width*.37f,width*.37f,1);
                    insignia();
                    m.pop();
                } else {
                    float y=h*.59f, height=min(1.8f,h*.34f);
                    m.box(0,y,.05f,width,height,.10f,DEEP);
                    m.glow(v.index==4 ? .73f : .12f);
                    m.box(0,y,.11f,width-.18f,height-.18f,.06f,v.index==4 ? 0xffbb49 : 0x125782);
                    m.glow(0);
                    m.tri(-width*.43f,y+height*.405f,.15f,0,y+height*.405f,.15f,
                            -width*.43f,y-height*.28f,.15f,0xa5e1f9);
                    m.box(.15f,y,.165f,.085f,height,.08f,DEEP);
                    if(v.index==5 && (dir+j)%2==0){
                        m.rod(-width*.51f,y-height*.37f,.21f,width*.51f,y+height*.34f,.21f,
                                .103f,.14f,4,0xbc6347);
                        m.rod(width*.51f,y-height*.38f,.26f,-width*.51f,y+height*.14f,.26f,
                                .13f,.14f,4,0x995737);
                    }
                    m.box(0,y-height*.5f,.155f,width+.06f,.11f,.23f,v.palette.paving());
                }
                m.pop();
            }
            m.pop();
        }
        // Wind-sock and microwave aerial on the high left corner.
        m.push();
        m.translate(-w*.7f,h,d*.62f);
        m.rod(0,0,0,0,3.6f,0,.085f,.046f,6,INK);
        m.mat(CLOTH);
        for (int i=0;i<4;i++) {
            m.rod(i*.51f,3.32f-i*.09f,0,(i+1)*.51f,3.23f-i*.09f,0,
                    .32f-i*.048f,.27f-i*.048f,7,i%2==0?HOT:WHITE);
        }
        m.mat(METAL);
        m.pop();
        m.box(w*.48f,h+.25f,-d*.27f,2,.52f,1.21f,STEEL);
        m.box(w*.48f,h+.6f,-d*.27f,2.12f,.19f,1.3f,v.palette.paving());
    }

    /** Each building is still a vaultable box. Keep its cladding shallow. */
    private void cladding(int wall,float size,float h){
        switch(v.index) {
            case 1 -> { // Ribbed pump houses with twin intake pipes.
                for(float x=-size+.42f;x<size-.35f;x+=.34f)
                    m.box(x,h*.49f,.02f,.051f,h-.74f,.032f,0x19658f);
                m.box(0,h-.75f,.065f,size*2,.17f,.082f,AMBER);
                for(int i=0;i<2;i++){
                    float x=size-.32f+i*.2f;
                    m.rod(x,-.42f,.17f,x,h-.43f,.17f,.106f,.106f,6,SKY);
                    for(int j=0;j<4;j++)m.box(x,j*h*.21f+.49f,.18f,.26f,.117f,.24f,INK);
                }
            }
            case 2 -> { // A bright band around the relay enclosures.
                m.box(0,h*.32f,.018f,2*size,.36f,.05f,0xffb63c);
                m.box(0,h*.32f-.24f,.018f,2*size,.06f,.05f,INK);
            }
            case 3 -> { // Each log course is slightly different.
                m.mat(WOOD);
                int count=max(1,(int)((h-.6f)/.28f));
                float plank=(h-.6f)/count;
                for(int i=0;i<count;i++)
                    m.box(0,(i+.5f)*plank,.012f,2*size-.1f,plank*.94f,.05f,
                            (i+wall)%3==0?0x89472a:0xac5835);
                m.mat(METAL);
                m.box(0,h-.79f,.06f,size*2,.25f,.08f,AMBER);
            }
            case 4 -> { // The gallery repeats the upper station's lit eaves.
                m.box(0,h*.59f,.031f,2*size,h*.44f,.042f,INDIGO);
                m.glow(.71f);
                m.box(0,h-.69f,.111f,2*size,.068f,.134f,0x2affdc);
                m.glow(0);
            }
            case 5 -> { // Plating and frost around the silent relay.
                for(float x=-size+.51f;x<size;x+=1.16f)
                    m.box(x,h*.46f,.029f,.062f,h-.54f,.027f,DEEP);
                for(float x=-size+.55f;x<size-.38f;x+=.38f){
                    float length=.42f+.56f*(float)abs(sin(x*3.72f+wall));
                    m.tri(x-.15f,h-.24f,.33f,x+.18f,h-.24f,.33f,x+.06f,h-length,.35f,SKY);
                }
                m.box(0,h-.56f,.06f,2*size,.19f,.132f,HOT);
            }
        }
    }

    private static final int INDIGO=0x192b50;
    private void insignia(){
        if(v.index==1) {
            // Water authority, two angular waves.
            for(int i=0;i<2;i++) {
                float y=i*.55f-.4f;
                for(int j=0;j<4;j++) {
                    float x=-1+j*.5f,up=(j%2==0?.17f:-.17f);
                    m.quad(x,y+up,0,x+.53f,y-up,0,x+.53f,y-up-.23f,0,x,y+up-.23f,0,WHITE);
                }
            }
        } else if(v.index==2 || v.index==5) {
            m.ring(0,0,.02f,.83f,.15f,12,WHITE);
            m.ring(0,0,.02f,.49f,.14f,12,WHITE);
            m.tri(-.13f,-.14f,.05f,.79f,.32f,.05f,.45f,.78f,.05f,AMBER);
        } else crest();
    }

    private void crest() {
        m.tri(-1,-.58f,0,-.02f,.69f,0,.93f,-.58f,0,WHITE);
        m.tri(-.54f,-.6f,.01f,.09f,.12f,.01f,.66f,-.6f,.01f,DEEP);
        m.tri(-.12f,-.58f,.02f,.49f,.33f,.02f,1.1f,-.58f,.02f,WHITE);
    }

    private void cases(float w,float d,float h) {
        m.box(0,h*.5f-.12f,0,w*2,h+.17f,d*2,DEEP);
        m.box(0,h*.54f,0,w*2+.04f,h*.65f,d*2+.05f,SUN);
        for (int j=-1;j<=1;j+=2) {
            m.box(j*w*.68f,h*.4f,0,.16f,h+.17f,2*d+.12f,DEEP);
        }
        m.box(0,h-.06f,0,w*2+.04f,.13f,d*2+.05f,STEEL);
    }

    void firstAid(Solid s,float t,boolean hurt) {
        m.push();
        m.translate(s.x,s.floor,s.z);
        m.rotateY(s.yaw);
        float h=s.top-s.floor;
        m.glow(hurt ? 1 : .54f);
        int light=hurt ? Whiteout.SAFE : WHITE;
        for (int j=-1;j<=1;j+=2) {
            m.box(0,h*.64f,j*(s.halfZ+.035f),.88f,.27f,.074f,light);
            m.box(0,h*.64f,j*(s.halfZ+.045f),.23f,.61f,.074f,light);
        }
        if (hurt) {
            m.translate(0,h+.66f+.1f*(float)sin(t*5),0);
            m.rotateY(t*94);
            m.box(0,0,0,.81f,.23f,.17f,light);
            m.box(0,0,0,.23f,.81f,.17f,light);
        }
        m.glow(0);
        m.pop();
    }

    private void deck(float w,float d,float h) {
        // Leave room for the striped rim at eye height.
        w-=.07f;
        d-=.07f;
        m.box(0,h*.5f-.55f,0,w*2,h+.92f,d*2,DEEP);
        m.box(0,h-.47f,0,w*2+.15f,.52f,d*2+.15f,HOT);
        m.box(0,h-.13f,0,w*2+.23f,.23f,d*2+.23f,SKY);
        for (int i=0;i<4;i++) {
            m.push(); m.rotateY(i*90);
            float width=i%2==0?w:d, z=i%2==0?d:w;
            for (float x=-width+.3f;x<width-.1f;x+=.73f)
                m.box(x,.66f,z+.045f,.13f,1.87f,.1f,STEEL);
            for (float x=-width+.4f;x<width-.4f;x+=1.12f)
                m.quad(x,h-.73f,z+.1f,x+.43f,h-.73f,z+.1f,
                        x+.73f,h-.22f,z+.1f,x+.3f,h-.22f,z+.1f,WHITE);
            m.pop();
        }
    }

    private void timber(float w,float d,float h) {
        m.mat(WOOD);
        for (int j=0;j<3;j++) {
            for (int side=-1;side<=1;side+=2) {
                float z=side*d*.42f;
                float y=1.78f+j*.84f;
                m.rod(-w,y,z,w,y,z,.42f,.42f,10,j==1 ? 0x9b4b27 : 0x502736);
                m.rod(w,y,z,w+.028f,y,z,.34f,.34f,9,0xffb058);
                m.rod(-w,y,z,-w-.028f,y,z,.34f,.34f,9,0xffb058);
            }
        }
        m.mat(METAL);
        m.box(0,h+.02f,0,2*w+.22f,.18f,d*2,WHITE);
        m.box(0,1.47f,0,2*w,.22f,d*2,AMBER);
        m.box(0,1.66f,0,2*w,.18f,d*2,INK);
        for (int j=-1;j<=1;j+=2) {
            m.push(); m.rotateY(j>0?0:180);
            for (int i=-1;i<=1;i++) {
                m.push(); m.translate(i*w*.55f,2.7f,d+.025f);
                m.box(0,0,0,1.85f,1.62f,.125f,DEEP);
                m.glow(.82f);
                for (int s=-1;s<=1;s+=2) for (int row=0;row<=1;row++) {
                    float y=.45f-row*.55f;
                    m.quad(0,y-.34f,.08f,s*.69f,y+.19f,.08f,
                            s*.69f,y-.1f,.08f,0,y-.63f,.08f,0x6dfffa);
                }
                m.glow(0); m.pop();
            }
            m.pop();
        }
    }

    private void tower(float h) {
        if (h<6) {
            m.box(0,h*.5f-.18f,0,.43f,h+.36f,.43f,DEEP);
            for (int i=0;i<4;i++) m.box(0,.48f+i*.9f,0,.47f,.43f,.47f,HOT);
            return;
        }
        m.box(0,.55f,0,1.3f,2.2f,1.3f,STEEL);
        m.box(0,1.14f,0,1.32f,.45f,1.32f,AMBER);
        for (int face=0;face<4;face++) {
            m.push(); m.rotateY(face*90);
            m.box(.48f,h*.5f,.48f,.18f,h,.18f,DEEP);
            for (int j=0;j<6;j++) {
                m.rod(-.48f,h*j/6,.48f,.48f,h*(j+1)/6,.48f,.085f,.085f,4,paint);
                m.box(0,h*(j+1)/6,.48f,1.04f,.11f,.13f,STEEL);
            }
            m.pop();
        }
        m.box(0,h-.22f,0,3.02f,.5f,3.02f,INK);
        m.box(0,h+.08f,0,3.25f,.16f,3.25f,HOT);
        m.box(0,h+.27f,0,.41f,.52f,.41f,WHITE);
    }

    private void station(float w,float d,float h,Solid s) {
        m.box(0,h*.5f-.61f,0,w*2,h+1.2f,d*2,STEEL);
        m.box(0,h-.56f,0,w*2+.34f,.72f,d*2+.34f,paint);
        m.box(0,h-.17f,0,w*2+.4f,.28f,d*2+.4f,WHITE);
        for (int i=0;i<4;i++) {
            m.push(); m.rotateY(i*90);
            m.box(0,h*.51f,d+.03f,w*1.72f,h*.53f,.18f,INK);
            for (int j=0;j<10;j++) m.box(0,h*.29f+j*.203f,d+.13f,w*1.63f,.09f,.08f,BLUE);
            m.pop();
        }
        float lift=radarLift(s);
        if(lift>0) {
            m.rod(0,h,0,0,h+lift,0,2.38f,1.59f,9,STEEL);
            for(int i=0;i<6;i++){
                m.push();m.rotateY(i*60);
                m.rod(0,h,2.38f,0,h+lift,1.67f,.32f,.19f,5,HOT);
                m.rod(0,h,2.38f,1.45f,h+lift,.83f,.13f,.11f,4,DEEP);
                m.pop();
            }
            h+=lift;
            m.rod(0,h-.75f,0,0,h,0,2.16f,2.95f,12,DEEP);
            m.rod(0,h,0,0,h+.44f,0,3.03f,3.03f,12,HOT);
            m.rod(0,h+.44f,0,0,h+.62f,0,3.07f,3.07f,12,WHITE);
        }
        m.rod(0,h,0,0,h+2,0,1.64f,1.03f,10,INK);
        m.rod(0,h+.6f,0,0,h+1,0,1.52f,1.35f,10,paint);
        m.box(0,h+3.82f,0,2.1f,4.02f,1.88f,paint);
        m.box(0,h+4.72f,0,2.21f,.44f,2.02f,WHITE);
    }

    private float radarLift(Solid s){
        return v.index==2 ? (s.z>20?9.2f:5.6f) : 0;
    }

    void dish(Solid s,float t) {
        m.push();
        float lift=radarLift(s);
        m.translate(s.x,s.top+5.5f+lift,s.z);
        m.rotateY(s.yaw+t*(lift>0?4:10));
        if(lift>0) m.scale(1.74f,1.74f,1.74f);
        m.rotateX(-32);
        m.mat(METAL);
        int segments=14;
        for (int i=0;i<segments;i++) {
            float a=(float)(i*2*PI/segments), b=(float)((i+1)*2*PI/segments);
            float x=4.65f*(float)cos(a), y=4.65f*(float)sin(a);
            float u=4.65f*(float)cos(b), w=4.65f*(float)sin(b);
            m.quad(x,y,1.64f,u,w,1.64f,u*.52f,w*.52f,.35f,x*.52f,y*.52f,.35f,i%2==1 ? WHITE : SKY);
            m.tri(x*.52f,y*.52f,.35f,u*.52f,w*.52f,.35f,0,0,.04f,STEEL);
            m.rod(x,y,1.64f,u,w,1.64f,.11f,.11f,4,INK);
            m.rod(0,0,0,x,y,1.53f,.15f,.064f,4,BLUE);
            if (i%4==0) m.rod(x*.7f,y*.7f,.83f,0,0,3.15f,.064f,.052f,4,DEEP);
        }
        m.rod(0,0,2.9f,0,0,3.57f,.61f,.38f,8,HOT);
        m.glow(.94f); m.rod(0,0,3.5f,0,0,3.9f,.3f,.2f,7,0xff375b);
        m.glow(0); m.mat(PLAIN); m.pop();
    }

    // Grade separate the crossing lifts so their cabins can safely pass.
    private boolean high(Cable c) {
        return v.cables.size()>1 && v.cables.get(1)==c;
    }

    private float raise(Solid s){
        if(v.cables.size()<2)return 0;
        Cable c=v.cables.get(1);
        return (s.x==c.x1() && s.z==c.z1() || s.x==c.x2() && s.z==c.z2())?6.25f:0;
    }

    private float cableHeight(Cable c,float f) {
        float y1=v.ground(c.x1(),c.z1()), y2=v.ground(c.x2(),c.z2());
        return y1+(y2-y1)*f+(high(c)?20.5f:14.25f)-1.74f*(float)sin(PI*f);
    }

    void cable(Cable c) {
        m.mat(PLAIN);
        float dx=c.x2()-c.x1(), dz=c.z2()-c.z1();
        for (int side=-1;side<=1;side+=2) {
            float x=c.x1()+side*.53f, z=c.z1();
            for (int i=0;i<14;i++) {
                float f=i/14f, g=(i+1)/14f;
                m.rod(x+dx*f,cableHeight(c,f),z+dz*f,x+dx*g,cableHeight(c,g),z+dz*g,.048f,.048f,4,DEEP);
            }
        }
    }

    void gondola(Cable c,float t) {
        float phase=high(c)?2.46f:v.index==4?-1.1f:.14f;
        float f=.5f+.46f*(float)sin(t*.19f+phase);
        float dx=c.x2()-c.x1(), dz=c.z2()-c.z1();
        m.push();
        m.translate(c.x1()+dx*f,cableHeight(c,f),c.z1()+dz*f);
        m.rotateY((float)toDegrees(atan2(dx,dz)));
        m.rotateZ(2.2f*(float)sin(t*.79f));
        m.scale(1.16f,1.16f,1.16f);
        m.mat(METAL);
        m.box(0,0,0,1.31f,.25f,.93f,DEEP);
        m.box(0,-.59f,0,.19f,1.17f,.2f,INK);
        int cabin=high(c)?0x18e5d9:v.index==4?SUN:HOT;
        m.box(0,-1.22f,0,2.54f,.29f,2.76f,cabin);
        m.box(0,-1.94f,0,2.23f,1.4f,2.51f,INK);
        m.box(0,-2.99f,0,2.43f,.9f,2.67f,cabin);
        m.box(0,-3.49f,0,2.27f,.18f,2.53f,DEEP);
        for (int i=0;i<4;i++) {
            m.push(); m.rotateY(i*90);
            float z=i%2==0 ? 1.26f : 1.12f;
            m.glow(.45f);
            m.box(0,-1.96f,z,1.98f,.95f,.08f,0x1ca8dc);
            m.glow(0);
            m.box(0,-1.96f,z+.06f,.08f,1.18f,.08f,DEEP);
            m.translate(0,-2.96f,z+.09f); m.scale(.55f,.55f,1); crest();
            m.pop();
        }
        m.mat(PLAIN); m.pop();
    }

    void gate(boolean fixed, boolean live, float t) {
        m.push();
        m.translate(v.endX,v.ground(v.endX,v.endZ),v.endZ);
        int color=live ? Whiteout.SAFE : AMBER;
        if (fixed) {
            m.mat(METAL);
            for (int i=-1;i<=1;i+=2) {
                m.box(3.35f*i,2.32f,0,.52f,6.16f,.76f,DEEP);
                m.box(3.35f*i,1.21f,0,.62f,2.85f,.86f,paint);
                m.box(3.35f*i,3.53f,0,.57f,.5f,.79f,WHITE);
            }
            m.box(0,5.05f,0,7.65f,.87f,.96f,DEEP);
            m.box(0,5.58f,0,7.95f,.23f,1.12f,v.palette.paving());
            m.box(0,5.06f,0,6.72f,.59f,.99f,paint);
            m.mat(PLAIN);
            m.pop();
            return;
        }
        m.glow(.92f);
        for (int i=-1;i<=1;i+=2) {
            m.box(3.09f*i,2.15f,0,.11f,4.96f,.63f,color);
            for (int j=0;j<3;j++) {
                float x=i*(2.38f-j*.58f);
                m.push(); m.translate(x,5.05f,0);
                for (int k=-1;k<=1;k+=2) {
                    m.tri(i*.15f,.22f,k*.51f,i*.15f,-.22f,k*.51f,-i*.16f,0,k*.51f,WHITE);
                }
                m.pop();
            }
        }
        // The beacon is visible over ridges and rotates with a steady pulse.
        m.push(); m.translate(0,7.55f+.27f*(float)sin(t*3.5),0);
        m.rotateY(42*t); m.rotateZ(45);
        m.box(0,0,0,1.6f,.45f,.45f,color);
        m.box(0,0,0,.45f,1.6f,.45f,color);
        m.pop();
        if (live) {
            m.box(0,4.57f,0,6.24f,.12f,.62f,Whiteout.SAFE);
            for (int i=0;i<4;i++) {
                float y=(i+t*2.85f)%4;
                m.box(0,y,0,6.19f,.035f,.032f,Whiteout.SAFE);
            }
        }
        m.glow(0); m.pop();
    }
}
