package bell.whiteout;

import bell.render.InkMesh;
import bell.render.Palette;
import bell.whiteout.Valley.Solid;

import java.util.Random;
import java.util.function.Consumer;

import static bell.render.InkMesh.*;
import static bell.render.Palette.tint;
import static java.lang.Math.*;

/** Faceted snow, blue rock faces and the serrated treeline. Generated once. */
final class SnowLandscape {
    static final int INK=0x0b1931, BLUE=0x234566, SKY=0xa3d5f6, WHITE=0xfffaff;
    static final int HOT=0xff5115, AMBER=0xffac15, BLUE_GLOW=0x17e9ff;
    private final InkMesh m;
    private final Valley v;
    private final Palette colors;
    private final Random random;
    private static final float TAU=(float)(PI*2);

    SnowLandscape(InkMesh mesh,Valley map) {
        m=mesh; v=map; colors=map.palette;
        random=new Random(map.index*133L+873L);
    }

    private float r(float a,float b) { return a+(b-a)*random.nextFloat(); }
    private static float cs(float t) { return (float)cos(t); }
    private static float sn(float t) { return (float)sin(t); }

    // Bend the surface grid at the same two banks that govern the slide.
    // Shared row endpoints are identical even across separate mesh batches.
    private float bend(float x,float z) {
        if (!v.hasIce()) return x;
        float centre=2*(int)(v.width/4);
        float left=centre-6, right=centre+6;
        float river=v.riverX(z), radius=Valley.ICE_HALF_WIDTH;
        if (x<=left) return (river-radius)*x/left;
        if (x>=right) return v.width-(v.width-river-radius)*(v.width-x)/(v.width-right);
        return river+radius*(x-centre)/6;
    }

    void powder(int x0,int z0,int x1,int z1) {
        m.mat(PLAIN);
        for (int x=x0;x<x1;x+=2) for (int z=z0;z<z1;z+=2) {
            float ax=bend(x,z), bx=bend(x+2,z), cx=bend(x+2,z+2), dx=bend(x,z+2);
            float a=v.ground(ax,z), b=v.ground(bx,z), c=v.ground(cx,z+2), d=v.ground(dx,z+2);
            boolean ice=v.ice(bend(x+1,z+1),z+1);
            int base=ice ? 0x4cd9fc : colors.paving();
            float variation=(ice ? .91f : .926f)+r(-.015f,.028f);
            int col=tint(base,variation);
            if ((x+z)%4==0) {
                m.tri(ax,a,z, bx,b,z, cx,c,z+2,col);
                m.tri(ax,a,z, cx,c,z+2, dx,d,z+2,tint(base,variation+r(-.018f,.018f)));
            } else {
                m.tri(ax,a,z, bx,b,z, dx,d,z+2,col);
                m.tri(bx,b,z, cx,c,z+2, dx,d,z+2,tint(base,variation+r(-.018f,.018f)));
            }
            if (random.nextFloat()<.34f || ice) {
                float px=x+r(.25f,1.75f), pz=z+r(.4f,1.65f);
                px=bend(px,pz);
                int flake=ice ? (random.nextBoolean()?0xaeffff:0x259bd3) : 0xafcfed;
                sliver(px,pz,r(.19f,.92f),r(.028f,.108f),flake);
                if (random.nextBoolean()) sliver(px+.15f,pz+.18f,.24f,.045f,flake);
            }
            if (ice && !v.ice(ax-.1f,z)) frost(ax,dx,z,1);
            if (ice && !v.ice(bx+.1f,z)) frost(bx,cx,z,-1);
        }
    }

    private void frost(float start,float end,float z,float side) {
        float edge=start+side*r(.1f,.74f), point=(start+end)*.5f+side*r(.26f,1.34f);
        float y0=v.ground(start,z)+.032f, y1=v.ground(end,z+2)+.032f;
        m.tri(start,y0,z,end,y1,z+2,point,v.ground(point,z+1)+.03f,z+1,0xaaf6ff);
        m.tri(start,y0+.008f,z,edge,v.ground(edge,z)+.041f,z,
                point,v.ground(point,z+1)+.041f,z+1,0x259bd3);
    }

    private void sliver(float x,float z,float size,float w,int ink) {
        float e=.022f;
        m.tri(x-size*.27f,v.ground(x-size*.27f,z-size)+e,z-size,
                x+w,v.ground(x+w,z)+e,z,
                x,v.ground(x,z+.12f)+e,z+.12f,ink);
    }

    void forest(Solid s) {
        random.setSeed(s.seed);
        if (s.kind==Valley.Kind.RIDGE) {
            if(v.hasIce() && abs(v.riverX(s.z)-s.x)<26)IceFace.ridge(m,v,s);
            else cliff(s);
        }
        else if (s.kind==Valley.Kind.PINE || s.kind==Valley.Kind.SPRING)
            pine(s.halfX,s.top-s.floor,s.kind==Valley.Kind.SPRING);
        else if (s.kind==Valley.Kind.LOG) log(s.halfX);
    }

    private void cliff(Solid s) {
        float w=s.halfX, d=s.halfZ, h=s.top-s.floor;
        m.mat(PLAIN);
        int stone=colors.stone(), snow=colors.paving();
        m.box(0,h*.5f-1,0,2*w-.4f,h+1.6f,2*d-.4f,tint(stone,.59f));
        m.box(0,h-.12f,0,2*w,.23f,2*d,snow);
        for (int face=0;face<4;face++) {
            m.push();
            m.rotateY(90*face);
            float width=face%2==0 ? w : d, depth=face%2==0 ? d : w;
            int count=max(4,(int)(width*.91f));
            // Keep the sharp corner exactly on the sight line used by Valley.
            // Leave room behind it for the raised facets on both faces.
            for (int side=-1;side<=1;side+=2) {
                float end=side*width;
                m.quad(end,-1.7f,depth,end,h-.12f,depth,
                        end-side*.56f,h-.12f,depth-.24f,end-side*.38f,-1.7f,depth-.24f,
                        tint(stone,side==1 ? .69f : 1.08f));
            }
            float angle=(float)toRadians(s.yaw+90*face);
            float sin=sn(angle), cos=cs(angle);
            width-=.16f;
            depth-=.18f;
            for (int i=0;i<count;i++) {
                float segment=2*width/count;
                float l=-width+segment*i-.05f, x=l+segment+.12f;
                float level=h*r(.35f,.84f), height=h+r(-.28f,.16f);
                float tipX=r(l+.07f,x-.07f);
                float tipZ=depth+r(.095f,.166f), midZ=depth+r(.017f,.082f);
                float aZ=depth+.01f, bZ=depth+.036f;
                float ax=max(-width,l+r(-.25f,.14f)), bx=min(width,x+r(-.24f,.31f));
                int slate=tint(stone,r(.72f,1.29f));
                int dark=tint(slate,.55f), light=tint(slate,1.46f);
                m.tri(l,-1.7f,aZ,x,-1.7f,bZ,tipX,level,tipZ,slate);
                m.tri(l,-1.7f,aZ,tipX,level,tipZ,ax,height-.16f,midZ,dark);
                m.tri(tipX,level,tipZ,x,-1.7f,bZ,bx,height-.26f,midZ,slate);
                m.tri(ax,height-.16f,midZ,tipX,level,tipZ,bx,height-.26f,midZ,light);
                m.quad(ax,height-.16f,midZ,bx,height-.26f,midZ,
                        bx+.03f,height,midZ+.06f,ax-.035f,height+.1f,midZ+.04f,snow);
                m.quad(ax-.035f,height+.1f,midZ+.04f,bx+.03f,height,midZ+.06f,
                        bx,h+.035f,depth-.88f,ax,h+.017f,depth-.81f,snow);
                // A few diagonal fault lines and sloping snow-filled shelves.
                float lx=r(l,tipX), rx=r(tipX,x);
                m.tri(lx,level-.44f,tipZ+.018f,rx,level+.24f,tipZ+.018f,
                        rx+.19f,level+.18f,tipZ+.02f,dark);
                m.tri(rx-.055f,level+.19f,tipZ+.024f,rx+.19f,level+.19f,tipZ+.03f,
                        rx+.15f,level-.96f,tipZ+.021f,dark);
                if (random.nextFloat()<.62f) {
                    float shelf=r(.35f,.92f);
                    m.tri(ax,height-.095f,midZ+.065f,ax+shelf,height-.17f,midZ+.069f,
                            ax+.23f,height-.79f,midZ+.14f,snow);
                    for(int spike=0;spike<3;spike++) {
                        float u=r(ax,bx);
                        m.rod(u,height-.17f,midZ+.06f,u+.025f,height-r(.43f,1.23f),midZ+.105f,
                                r(.03f,.087f),0,4,0xb0e7ff);
                    }
                }
                // On the downhill side the snow can be 1.5 m below the centre.
                float foot=v.ground(s.x+tipX*cos+depth*sin,s.z-tipX*sin+depth*cos)-s.floor;
                float size=r(.25f,.6f);
                m.rod(tipX-.6f,foot-1.2f,depth,tipX,foot+size,depth+.14f,
                        r(.75f,1.38f),.34f,5,slate);
                m.rod(tipX-.1f,foot+size*.65f,depth+.13f,tipX+.03f,foot+size+.13f,depth+.16f,
                        .43f,.23f,5,snow);
                if (random.nextBoolean()) {
                    float rise=r(.13f,.35f);
                    m.rod(tipX,h-.28f,depth-.81f,tipX+.31f,h+rise,depth-.63f,
                            .91f,.39f,5,light);
                    m.rod(tipX+.24f,h+rise-.085f,depth-.66f,tipX+.42f,h+rise+.08f,depth-.6f,
                            .51f,.24f,5,snow);
                }
            }
            m.pop();
        }
    }

    private void frond(float x,float y,float z,float turn,float len,int ink,boolean frosted) {
        // A broken perimeter and overlapping blades keep a graphic silhouette
        // when sprinting under the lower canopy.
        float dx=cs(turn)*len,dz=sn(turn)*len;
        float rise=r(-.23f,.18f)*len;
        for(int side=-1;side<=1;side+=2) {
            int hue=tint(ink,r(.66f,1.21f));
            for(int j=0;j<4;j++) {
                float f=j*.195f, width=(1-f)*side*r(.23f,.46f);
                float reach=f+.27f;
                float ax=x+dx*f,ay=y+rise*f,az=z+dz*f;
                float bx=x+dx*reach-width*dz,by=y+rise*reach-len*r(.09f,.24f),bz=z+dz*reach+width*dx;
                float cx=x+dx*(f+.36f),cy=y+rise*(f+.36f),cz=z+dz*(f+.36f);
                m.tri(ax,ay,az,bx,by,bz,cx,cy,cz,hue);
                if(frosted && j<3) {
                    m.tri(ax,ay+.043f,az,(bx+cx)*.5f,(by+cy)*.5f+.055f,(bz+cz)*.5f,
                            cx,cy+.035f,cz,tint(colors.paving(),r(.83f,1)));
                }
            }
        }
    }

    private void pine(float trunk,float h,boolean striped) {
        int leaf=tint(colors.foliage(),r(.64f,1.13f));
        int bark=striped ? 0x452838 : 0x30273a;
        m.mat(WOOD);
        m.rod(0,-.7f,0,0,h*.88f,0,trunk,.12f,7,bark);
        for (int i=0;i<5;i++) {
            float a=TAU*i/5;
            float dx=cs(a),dz=sn(a);
            m.tri(dx*trunk*.82f,1,dz*trunk*.82f,
                    .98f*dx-.16f*dz,-.16f,.98f*dz+.16f*dx,
                    .98f*dx+.16f*dz,-.16f,.98f*dz-.16f*dx,bark);
            float y=2.7f+i*.65f;
            m.mat(LEAF);
            m.rod(dx*trunk*.45f,y,dz*trunk*.45f,1.37f*dx,y+.45f,1.37f*dz,.13f,.04f,4,bark);
            if (i>0 || !striped)
                frond(.51f*dx,y+.42f,.51f*dz,a,r(1.46f,2.59f),leaf,random.nextBoolean());
            m.mat(WOOD);
        }
        if (striped) {
            m.mat(CLOTH);
            // Each half of a chevron follows a 30-degree panel of the wrap.
            float span=trunk*sn(TAU/12), edge=trunk*cs(TAU/12);
            float b=trunk-.012f;
            for (int i=0;i<4;i++) {
                float y=.83f+i*.39f;
                m.rod(0,y,0,0,y+.39f,0,b,b,12,i%2==0 ? HOT : AMBER);
            }
            m.glow(.82f);
            for (int i=0;i<4;i++) {
                m.push(); m.rotateY(i*90);
                for (int j=0;j<2;j++) {
                    float y=1.15f+j*.44f;
                    for (int side=-1;side<=1;side+=2)
                        m.quad(0,y+.34f,trunk,side*span,y+.07f,edge,
                                side*span,y-.11f,edge,0,y+.12f,trunk,WHITE);
                }
                m.pop();
            }
            m.glow(0);
        }
        m.mat(LEAF);
        float width=h*r(.17f,.23f);
        for (int tier=0;tier<5;tier++) {
            float t=tier*.19f;
            float y=h*(.276f+t*.65f);
            // Leave air around the playable trunk for a fast launch.
            float length=width*(1-t*.80f)*(tier<2 ? .89f : 1);
            float angle=tier*1.71f;
            float rise=h*(.292f-t*.085f);
            for (int j=0;j<8;j++) {
                float a=angle+j*TAU/8;
                float l=length*r(.76f,1.13f);
                float tipY=y+r(-.58f,.57f);
                float xt=l*cs(a), zt=l*sn(a);
                float rightX=l*.64f*cs(a-.56f), rightZ=l*.64f*sn(a-.56f);
                float leftX=l*.64f*cs(a+.56f), leftZ=l*.64f*sn(a+.56f);
                int hue=tint(leaf,r(.7f,1.28f));
                m.tri(0,y+rise,0,rightX,y+.29f,rightZ,xt,tipY,zt,hue);
                m.tri(0,y+rise,0,xt,tipY,zt,leftX,y+.29f,leftZ,tint(hue,.75f));
                m.tri(0,y+.56f,0,rightX,y+.29f,rightZ,xt,tipY,zt,tint(hue,.57f));
                m.tri(0,y+.56f,0,xt,tipY,zt,leftX,y+.29f,leftZ,tint(hue,.59f));
                if (j%2==0 || tier<2)
                    frond(.75f*xt,tipY+.33f,.75f*zt,a+r(-.11f,.11f),l*.67f,hue,tier%3!=0);
                if (tier>0 && random.nextFloat()<.82f) {
                    float cover=r(.61f,.86f);
                    int snow=tint(colors.paving(),r(.85f,1));
                    float capY=y+rise*.91f;
                    m.tri(0,y+rise+.14f,0,rightX*cover,y+rise*(1-cover)+.38f,rightZ*cover,
                            xt*cover,capY+(tipY-capY)*cover+.2f,zt*cover,snow);
                    m.tri(0,y+rise+.14f,0,xt*cover,capY+(tipY-capY)*cover+.2f,zt*cover,
                            leftX*cover,y+rise*(1-cover)+.38f,leftZ*cover,tint(snow,.92f));
                }
            }
        }
        m.rod(0,h*.79f,0,0,h*1.02f,0,width*.27f,0,6,leaf);
        m.rod(0,h*.88f,0,0,h*1.05f,0,width*.22f,0,5,colors.paving());
        m.mat(PLAIN);
    }

    private void log(float w) {
        m.mat(WOOD);
        m.rod(-w,.38f,0,w,.38f,0,.51f,.50f,9,0x4c3040);
        for (int j=-1;j<=1;j+=2) {
            m.rod(w*j,.38f,0,(w+.03f)*j,.38f,0,.44f,.43f,9,0xffb366);
            m.rod((w+.02f)*j,.38f,0,(w+.043f)*j,.38f,0,.25f,.25f,9,0xac532d);
            m.rod((w*.72f)*j,.38f,0,(w*.72f+.32f)*j,.38f,0,.536f,.535f,9,HOT);
        }
        m.mat(PLAIN);
        for (int i=0;i<8;i++) {
            float x=r(-.83f,.83f)*w;
            m.rod(x-.71f,.77f,0,x+.66f,.77f,0,.22f,r(.17f,.24f),5,colors.paving());
        }
        for (int j=-1;j<=1;j+=2) {
            float x=j*.48f*w;
            m.rod(x,.55f,0,x+j*.33f,1.03f,.16f,.156f,.076f,5,0x55333b);
        }
    }

    /** Large contiguous perimeter banks hide the collision limits. A second
     * and third layer are purely distant alpine silhouettes. */
    void horizon(Consumer<InkMesh> flush) {
        new BasinSkyline(m,v).build(flush);
        m.mat(PLAIN);
        for (int side=0;side<4;side++) {
            float width=side%2==0 ? v.width : v.depth;
            for (int offset=0;offset<width;offset+=24) {
                for (int i=offset;i<min(width,offset+24);i+=4) {
                    float x=side==0 || side==2 ? i+2 : side==1 ? v.width : 0;
                    float z=side==1 || side==3 ? i+2 : side==0 ? 0 : v.depth;
                    float y=v.ground(x,z);
                    m.push(); m.translate(x,y,z); m.rotateY(-side*90);
                    float h=2+r(0,2.1f)+1.3f*sn(i*.15f);
                    m.box(0,h*.5f-1,-1.55f,4.1f,h+2,4.4f,colors.stone());
                    m.box(0,h,-1.52f,4.2f,.42f,4.52f,colors.paving());
                    for (int j=0;j<3;j++) {
                        float a=r(-1.8f,1.8f);
                        m.rod(a,-.75f,-.53f,a+r(-.5f,.5f),h*r(.45f,1.25f),-.6f,
                                r(.8f,1.22f),r(.51f,1.25f),5,tint(colors.stone(),r(.74f,1.13f)));
                    }
                    m.box(0,.64f,.71f,4.1f,.135f,.034f,HOT);
                    m.box(-1.94f,.38f,.72f,.17f,1.62f,.16f,INK);
                    for (int j=0;j<3;j++) {
                        m.push();
                        m.translate(r(-2,2),0,r(-10,-4.2f));
                        tinyPine(r(8,20));
                        m.pop();
                    }
                    m.pop();
                }
                flush.accept(m);
            }
        }
        for (int i=0;i<32;i++) {
            float theta=i*TAU/32;
            float distance=max(v.width,v.depth)*.68f+r(18,38);
            float angle=-theta*57.2958f+r(-8,8), h=r(23,55), w=r(19,46);
            // Project the basin corners onto the viewing direction. The
            // mountain's entire base must lie beyond that supporting line.
            float bound=(v.width*abs(cs(theta))+v.depth*abs(sn(theta)))*.5f;
            float radius=max(distance,bound+w+2);
            m.push();
            m.translate(v.width*.5f+radius*cs(theta),-3,v.depth*.5f+radius*sn(theta));
            m.rotateY(angle);
            peak(h*radius/distance,w);
            m.pop();
            if (i%4==3) flush.accept(m);
        }
    }

    private void tinyPine(float h) {
        float size=h*.165f;
        int green=tint(colors.foliage(),r(.52f,1.24f));
        m.rod(0,-1,0,0,h*.72f,0,.3f,.19f,4,INK);
        for (int i=0;i<3;i++) {
            float y=h*(.25f+i*.225f), w=size*(1-i*.21f);
            m.rod(0,y,0,0,y+h*.4f,0,w,0,6,green);
            m.rod(0,y+h*.17f,0,0,y+h*.415f,0,w*.67f,0,5,colors.paving());
            for(int j=0;j<6;j++) {
                float a=TAU*(j+r(-.18f,.18f))/6;
                float radius=w*r(1.07f,1.47f);
                m.tri(0,y+h*.3f,0,cs(a)*radius,y-r(0,.63f),sn(a)*radius,
                        cs(a+.51f)*w,y+.39f,sn(a+.51f)*w,green);
            }
        }
    }

    private void peak(float h,float w) {
        float px=r(-.33f,.33f)*w, pz=r(-.33f,.33f)*w;
        int stone=tint(colors.stone(),r(.76f,1.17f));
        int snow=colors.paving();
        float lastH=r(.49f,.78f);
        for (int i=0;i<9;i++) {
            float a=TAU*i/9, b=TAU*(i+1)/9;
            float x1=w*cs(a), z1=w*sn(a), x2=w*cs(b), z2=w*sn(b);
            float level=r(.42f,.8f);
            float ax=x1+(px-x1)*lastH, az=z1+(pz-z1)*lastH;
            float bx=x2+(px-x2)*level, bz=z2+(pz-z2)*level;
            m.quad(x1,0,z1,x2,0,z2,bx,h*level,bz,ax,h*lastH,az,tint(stone,r(.71f,1.34f)));
            m.tri(px,h,pz,bx,h*level,bz,ax,h*lastH,az,tint(snow,r(.79f,1.06f)));
            lastH=level;
        }
    }
}
