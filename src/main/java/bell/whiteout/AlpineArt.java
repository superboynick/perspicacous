package bell.whiteout;

import bell.game.Runner;
import bell.render.InkMesh;
import bell.whiteout.Valley.Solid;
import bell.whiteout.Swarm.Drone;

import java.util.function.Consumer;

import static bell.render.InkMesh.*;
import static bell.whiteout.SnowLandscape.*;
import static java.lang.Math.*;

/** The alpine field is batched by district. Only rotors, equipment, weather
 * and the active parts of the rescue station change between frames. */
final class AlpineArt {
    private static final int RED=0xff142f, ORANGE=0xff4922, RIM=0x8f1444, BLACK=0x0a0e22, LENS=0xff007a;
    private final Whiteout game;
    private final Valley v;
    private final Runner p;
    private InkMesh m;
    private RescueWorks works;

    AlpineArt(Whiteout game) {
        this.game=game;
        v=game.valley;
        p=game.player;
    }

    void scenery(InkMesh mesh,Consumer<InkMesh> flush) {
        m=mesh;
        SnowLandscape snow=new SnowLandscape(m,v);
        RescueWorks coast=new RescueWorks(m,v);
        FieldMarks marks=new FieldMarks(m,v);
        marks.tracks();
        flush.accept(m);
        for (int x=0;x<v.width;x+=24) for (int z=0;z<v.depth;z+=24) {
            int x1=min(x+24,(int)v.width), z1=min(z+24,(int)v.depth);
            snow.powder(x,z,x1,z1);
            for (Solid s : v.solids) {
                if (s.x<x || s.x>=x1 || s.z<z || s.z>=z1) continue;
                if (s.kind==Valley.Kind.POST || s.kind==Valley.Kind.ARCH) continue;
                m.push();
                m.translate(s.x,s.floor,s.z);
                m.rotateY(s.yaw);
                switch (s.kind) {
                    case RIDGE, PINE, SPRING, LOG -> snow.forest(s);
                    default -> coast.solid(s);
                }
                m.pop();
                marks.accent(s);
            }
            flush.accept(m);
        }
        snow.horizon(flush);
        TimberRail.bridge(m,v);
        if(m.size()>0)flush.accept(m);
        for (Valley.Cable cable : v.cables) coast.cable(cable);
        coast.gate(true,false,0);
        m=null;
    }

    void actors(InkMesh mesh,float time) {
        if (m!=mesh || works==null) {
            m=mesh;
            works=new RescueWorks(m,v);
        }
        for (Valley.Cable cable : v.cables) works.gondola(cable,time);
        TimberRail.train(m,v,time);
        for (Solid s : v.solids) if (s.kind==Valley.Kind.RADAR) works.dish(s,time);
        for (Solid s : game.aid) works.firstAid(s,time,p.hearts<3);
        works.gate(false,game.open(),time);
        for (Drone d : game.swarm.drones) {
            if (d.alive()) drone(d,time);
            else if (d.crash>0) shatter(d);
        }
        m.glow(1);
        for (Swarm.Pulse b : game.swarm.pulses) {
            m.rod(b.x,b.y,b.z,b.x-b.vx*.087f,b.y-b.vy*.087f,b.z-b.vz*.087f,.19f,.012f,6,LENS);
            m.rod(b.x,b.y,b.z,b.x+b.vx*.015f,b.y+b.vy*.015f,b.z+b.vz*.015f,.21f,.04f,6,0xffda74);
        }
        m.glow(0);
        for (Magnet.Tool item : game.magnet.tools) tool(item);
        m.glow(1);
        for (Magnet.Stripe ray : game.magnet.beams) {
            float age=1-ray.life/.075f;
            float fade=min(1,ray.life*26);
            tracer(ray.x,ray.y,ray.z,ray.tx,ray.ty,ray.tz,
                    fade*.024f,fade*.054f,ray.rgb,.47f*age*age);
        }
        m.glow(0);
        flurry(time);
        m.mat(PLAIN);
    }

    /** Sprinting can overtake the muzzle before a tracer expires. Clip either
     * end against the current view, including a link between two targets. */
    private void tracer(float x,float y,float z,float tx,float ty,float tz,
                        float r0,float r1,int color,float pull) {
        float fx=p.fx(),fy=p.fy(),fz=p.fz();
        float a=(x-p.x)*fx+(y-p.eyeY())*fy+(z-p.z)*fz;
        float b=(tx-p.x)*fx+(ty-p.eyeY())*fy+(tz-p.z)*fz;
        float near=1.12f;
        if (a<=near && b<=near) return;
        float from=a<near ? (near-a)/(b-a) : 0;
        float to=b<near ? (a-near)/(a-b) : 1;
        // Pull the tail into the impact while preserving distant arc links.
        if (a<2.5f) from=max(from,pull*min(1,2.5f-a));
        if (to<=from) return;
        float dx=tx-x, dy=ty-y, dz=tz-z;
        x+=dx*from; y+=dy*from; z+=dz*from;
        dx*=to-from; dy*=to-from; dz*=to-from;
        float d0=a+(b-a)*from, d1=a+(b-a)*to;
        r0=min(r0,.007f*d0);
        r1=min(r1,.006f*d1);
        // Project onto the plane one metre ahead. If the line crosses the
        // crosshair, map the two intersections back to the original segment.
        float ax=(x-p.x)/d0-fx, ay=(y-p.eyeY())/d0-fy, az=(z-p.z)/d0-fz;
        float u=(x+dx-p.x)/d1-fx-ax, v=(y+dy-p.eyeY())/d1-fy-ay, w=(z+dz-p.z)/d1-fz-az;
        float len=u*u+v*v+w*w;
        float along=-(ax*u+ay*v+az*w);
        float gap=ax*ax+ay*ay+az*az-.024f*.024f;
        float overlap=along*along-len*gap;
        if (len<.0000001f && gap<0) return;
        if (overlap>0 && len>=.0000001f) {
            float half=(float)sqrt(overlap);
            float lo=(along-half)/len, hi=(along+half)/len;
            if (hi>0 && lo<1) {
                if (lo>0) {
                    float t=lo*d0/(d1+(d0-d1)*lo);
                    m.rod(x,y,z,x+dx*t,y+dy*t,z+dz*t,r0,0,4,color);
                }
                if (hi<1) {
                    float t=hi*d0/(d1+(d0-d1)*hi);
                    m.rod(x+dx*t,y+dy*t,z+dz*t,x+dx,y+dy,z+dz,0,r1,4,color);
                }
                return;
            }
        }
        m.rod(x,y,z,x+dx,y+dy,z+dz,r0,r1,4,color);
    }

    private void flurry(float t) {
        // Wrap in world space around the runner. Snow passes the camera while
        // preserving parallax, even during whip turns and pine kicks.
        m.glow(.63f);
        int count=v.index==5 ? 265 : 120;
        for (int i=0;i<count;i++) {
            float x=(i*97.42f+t*1.45f-p.x)%34;
            float z=(i*41.27f-t*.81f-p.z)%34;
            float y=(i*57.143f-t*1.6f-p.y)%24;
            if (x<0) x+=34;
            if (z<0) z+=34;
            if (y<0) y+=24;
            x-=17; z-=17; y-=7;
            if (x*x+z*z<7) continue;
            x+=p.x; z+=p.z; y+=p.y;
            float size=.028f+(i%5)*.009f;
            m.tri(x,y,z,x-size,y+size,z+size*.43f,x+size*.35f,y+size*1.5f,z+size,WHITE);
        }
        m.glow(0);
    }

    private void shadow(float x,float z,float radius) {
        float floor=v.ground(x,z)+.032f;
        m.mat(SHADOW);
        for (int i=0;i<9;i++) {
            float a=(float)(i*PI*2/9),b=(float)((i+1)*PI*2/9);
            float ax=x+radius*(float)cos(a),az=z+radius*.64f*(float)sin(a);
            float bx=x+radius*(float)cos(b),bz=z+radius*.64f*(float)sin(b);
            m.tri(x,floor,z,ax,v.ground(ax,az)+.032f,az,bx,v.ground(bx,bz)+.032f,bz,0x5376a4);
        }
        m.mat(PLAIN);
    }

    private void tool(Magnet.Tool item) {
        // The release animation starts beside the camera. Wait for the
        // world-space model to clear it and grow the trail behind the tip.
        float dx=item.x-p.x, dy=item.y-p.eyeY(), dz=item.z-p.z;
        float range=(float)sqrt(dx*dx+dy*dy+dz*dz);
        if (range<.94f) return;
        m.push();
        m.translate(item.x,item.y,item.z);
        if (item.thrown || item.returning) {
            // A point-blank catch should fit inside the open burst.
            float scale=item.returning ? min(1,(range-.94f)*.23f)
                                       : min(1,.35f+(range-.94f)*.55f);
            m.scale(scale,scale,scale);
        }
        m.rotateY(item.age*(item.thrown ? 880 : 116));
        if (item.thrown || item.returning) {
            m.rotateX(item.age*520);
            m.rotateZ(item.age*330);
        } else m.rotateZ(-14);
        game.arsenal.drop(m,item.type);
        m.pop();
        m.glow(.97f);
        if (item.thrown || item.returning) trail(item,range);
        else {
            m.push(); m.translate(item.x,item.y-.39f,item.z); m.rotateX(90);
            m.ring(0,0,0,.63f,.063f,10,0x0ee9ff);
            m.pop();
        }
        m.glow(0);
    }

    /** Two flared ribbons remain visible when looking straight along the throw.
     * A broken cyan tail leads back to the right glove after a successful hit. */
    private void trail(Magnet.Tool t,float range) {
        if (range<1.8f) return;
        float dx=t.thrown ? -t.vx : t.x-p.x-.39f*(float)cos(p.yaw);
        float dy=t.thrown ? -t.vy : t.y-p.eyeY()+.41f;
        float dz=t.thrown ? -t.vz : t.z-p.z-.39f*(float)sin(p.yaw);
        float length=max(.001f,(float)sqrt(dx*dx+dy*dy+dz*dz));
        dx/=length; dy/=length; dz/=length;
        float scale=min(1,(range-1.8f)*.22f);
        float across=max(.001f,(float)hypot(dx,dz));
        float angle=.58f*(float)sin(15*t.age);
        float c=(float)cos(angle)/across, s=(float)sin(angle)/across;
        float ux=scale*(dz*c-dx*dy*s),uy=scale*across*across*s,uz=scale*(-dx*c-dz*dy*s);
        for (int side=-1;side<=1;side+=2) {
            float x=t.x+dx*2*scale+ux*side, y=t.y+dy*2*scale+uy*side, z=t.z+dz*2*scale+uz*side;
            m.rod(t.x+ux*.34f*side,t.y+uy*.34f*side,t.z+uz*.34f*side,x,y,z,
                    .104f*scale,.022f*scale,5,t.thrown ? 0xffdb30 : 0x25ffff);
            if (t.returning) {
                float vx=dx+.54f*ux*side,vy=dy+.54f*uy*side,vz=dz+.54f*uz*side;
                m.rod(x+vx*.31f,y+vy*.31f,z+vz*.31f,x+vx,y+vy,z+vz,.06f*scale,.01f,4,0x9fffff);
            }
        }
    }

    private void drone(Drone d,float time) {
        boolean ram=d.type==2, heavy=d.type==3;
        float range=p.dist(d.x,d.z);
        if (range<56) shadow(d.x,d.z,d.radius()*1.25f);
        float wind=d.warn>0 ? 1-d.warn/d.warnTime() : 0;
        if (d.warn>0) {
            // Targeting ribbon stops where the hostile shot would hit cover.
            float f=v.ray(d.x,d.y,d.z,d.aimX,d.aimY,d.aimZ);
            float dx=(d.aimX-d.x)*f, dy=(d.aimY-d.y)*f, dz=(d.aimZ-d.z)*f;
            m.glow(.98f);
            tracer(d.x,d.y,d.z,d.x+dx,d.y+dy,d.z+dz,.029f+wind*.038f,.019f,
                    wind>.74f ? 0xffbf35 : LENS,0);
            m.glow(0);
        }
        m.push();
        m.translate(d.x,d.y,d.z); m.rotateY((float)toDegrees(d.bearing));
        m.rotateZ(-min(14,max(-14,d.bank*19)));
        if (ram) m.rotateX(d.charge>0 ? 18 : -4);
        float size=heavy ? 1.27f : ram ? 1.08f : 1;
        m.scale(size,size,size);
        int red=d.flash>0 ? WHITE : RED;
        m.mat(METAL);
        m.glow(.48f);
        m.rod(0,0,-.65f,0,0,.29f,.35f,.61f,7,BLACK);
        m.rod(0,.05f,-.73f,0,.05f,.14f,.31f,.67f,7,red);
        m.rod(0,0,.15f,0,0,.49f,.55f,.39f,8,INK);
        m.glow(1);
        m.rod(0,0,.5f,0,0,.58f,.31f,.23f,8,d.warn>0?0xffa517:LENS);
        m.rod(0,0,.58f,0,0,.61f,.175f,.12f,7,0xfff5ad);
        m.glow(.48f);
        if (range>58) {
            m.box(0,.05f,-.15f,3,.39f,.42f,red);
        } else {
            for (int side=-1;side<=1;side+=2) {
                m.push(); m.scale(side,1,1);
                // Hot armour lobes, horned brow and a bared central aperture.
                m.tri(.015f,.68f,.28f, .66f,.59f,.24f, .33f,.21f,.5f,red);
                m.tri(.66f,.59f,.24f, .87f,.13f,.1f, .33f,.21f,.5f,ORANGE);
                m.tri(.71f,.06f,.15f,.39f,-.65f,.31f,.27f,-.21f,.51f,red);
                m.rod(.15f,.24f,.13f,.55f,.84f,-.34f,.15f,.042f,5,INK);
                if (ram) spikeWing(red,wind);
                else rotorWing(red,d,time,wind);
                m.glow(.48f);
                m.pop();
            }
            m.rod(0,-.06f,-.59f,0,-.19f,-1.1f,.29f,.16f,6,INK);
            m.glow(1);
            m.rod(0,-.19f,-1.09f,0,-.22f,-1.4f,.132f,.006f,6,0xff3c8d);
        }
        if (d.warn>0) {
            m.glow(.96f);
            m.ring(0,0,.67f,.75f+wind*.46f,.047f,10,wind>.69f ? WHITE : RED);
        }
        m.glow(0); m.mat(PLAIN);
        m.pop();
    }

    private void spikeWing(int red,float wind) {
        m.rod(.31f,0,0,.87f,-.15f,.02f,.18f,.21f,5,INK);
        m.rod(.87f,-.15f,.02f,.66f+wind*.28f,-.31f,.86f,.22f,.09f,5,red);
        m.rod(.66f+wind*.28f,-.31f,.86f,.56f+wind*.38f,-.33f,1.33f,.115f,.006f,5,WHITE);
        m.tri(.45f,.28f,.08f,1.56f,.64f,-.91f,.41f,-.12f,-.72f,red);
        m.tri(.45f,.28f,.08f,1.15f,.52f,-.69f,.42f,.13f,-.46f,INK);
        m.tri(.51f,.48f,-.2f,1.18f,.25f,-1.43f,.32f,.06f,-.75f,ORANGE);
        m.glow(1);
        m.rod(.78f,-.17f,.29f,.72f,-.23f,.63f,.051f,.03f,5,LENS);
    }

    private void rotorWing(int red,Drone d,float t,float wind) {
        m.rod(.32f,.11f,-.14f,1.16f,.25f,-.19f,.22f,.13f,6,RIM);
        m.box(.89f,.18f,-.12f,.77f,.22f,.31f,red);
        m.push(); m.translate(1.05f,.26f,-.13f);
        m.rotateX(12+10*wind);
        m.rod(0,-.24f,0,0,.13f,0,.41f,.57f,8,INK);
        m.rod(0,.055f,0,0,.20f,0,.58f,.59f,8,red);
        m.rod(0,.17f,0,0,.225f,0,.47f,.47f,8,BLACK);
        m.push(); m.rotateY(1110*t);
        for (int k=0;k<3;k++) {
            m.rotateY(120);
            m.tri(-.061f,.26f,.021f,.11f,.25f,.45f,.12f,.26f,0,STEEL_GRAY);
        }
        m.pop();
        m.glow(1); m.rod(0,-.218f,0,0,-.34f,0,.31f,.23f,8,LENS);
        m.rod(0,-.32f,0,0,-.47f-.085f*(float)sin(t*32),0,.107f,.003f,6,0xff88e4);
        m.rod(.35f,.13f,.28f,.49f,.14f,.10f,.05f,.046f,5,WHITE);
        m.pop();
        m.glow(.48f);
        if (d.type==3) {
            if (d.hp==2 || d.flash>0) shield(d.hp==2 ? 0 : 1-d.flash/.115f,wind);
            m.rod(.34f,-.43f,.12f,.34f,-.49f,.88f,.16f,.13f,6,INK);
            m.glow(.88f); m.rod(.34f,-.49f,.86f,.34f,-.49f,.905f,.11f,.11f,6,LENS);
        }
    }
    private static final int STEEL_GRAY=0x829cb8;

    /** Paired, pointed guards. The first light hit sheds both plates. */
    private void shield(float broken,float wind) {
        m.push();
        m.translate(.91f+broken*.88f,-.24f-broken*broken*.72f,.36f-broken*.3f);
        m.rotateZ(-9+wind*10-broken*81);
        m.rotateY(6+broken*93);
        float size=1-broken*broken;
        m.scale(size,size,size);
        m.box(0,.08f,0,.81f,.69f,.27f,BLACK);
        m.tri(-.405f,-.26f,.135f,0,-.60f,.135f,.405f,-.26f,.135f,BLACK);
        m.quad(-.405f,-.26f,.135f,0,-.60f,.135f,0,-.60f,-.135f,-.405f,-.26f,-.135f,INK);
        m.quad(.405f,-.26f,.135f,0,-.60f,.135f,0,-.60f,-.135f,.405f,-.26f,-.135f,INK);
        m.tri(-.405f,-.26f,-.135f,0,-.60f,-.135f,.405f,-.26f,-.135f,INK);
        m.glow(.78f);
        m.quad(-.35f,.37f,.14f,.35f,.37f,.14f,.35f,-.22f,.18f,-.35f,-.22f,.18f,RED);
        m.tri(-.35f,-.22f,.18f,.35f,-.22f,.18f,0,-.51f,.24f,ORANGE);
        m.quad(-.34f,.25f,.16f,.34f,.25f,.16f,.34f,-.16f,.19f,-.34f,-.16f,.19f,INK);
        m.glow(1);
        for (int i=0;i<2;i++) {
            float x=-.31f+.285f*i;
            m.quad(x,-.15f,.20f,x+.17f,-.15f,.20f,x+.335f,.24f,.17f,x+.165f,.24f,.17f,0xffcf24);
        }
        m.glow(.48f);
        m.pop();
    }

    private void shatter(Drone d) {
        float age=.37f-d.crash;
        if (age<.105f) burst(d,age/.105f);
        float scale=d.crash/.37f;
        for (int i=0;i<9;i++) {
            float a=2.41f*i+d.id;
            float r=age*(3+i*.49f);
            float x=d.x+(float)cos(a)*r, y=d.y+age*(i-2)-age*age*16, z=d.z+(float)sin(a)*r;
            float dist=(float)hypot(p.dist(x,z),p.eyeY()-y);
            if (dist<.74f) continue;
            float size=scale*min(1,min(.080f*dist,1.4f*(dist-.74f)));
            m.push();
            m.translate(x,y,z);
            m.rotateY(age*460); m.rotateZ(age*1120f);
            m.scale(size,size,size);
            m.rod(0,-.16f,0,0,.37f,0,.24f,.032f,4,i%2==0 ? RED : INK);
            m.pop();
        }
    }

    /** A short, open fan of hot fragments. Limit its angular size during
     * a close dash and leave a clear centre for the next shot. */
    private void burst(Drone d,float age) {
        float dx=d.x-p.x, dy=d.y-p.eyeY(), dz=d.z-p.z;
        float depth=dx*p.fx()+dy*p.fy()+dz*p.fz();
        if (depth<=1.1f) return;
        float size=min(1.22f,.090f*depth)*min(1,(depth-1.1f)*1.5f);
        float c=(float)cos(p.yaw), s=(float)sin(p.yaw);
        float x=-(dx*c+dz*s)/size;
        float y=-(dy*(float)cos(p.pitch)+(dz*c-dx*s)*p.fy())/size;
        float clear=(.021f*depth+.06f)/size;
        float spread=min(1,.50f+age*2.1f);
        float start=.43f+.78f*age;
        m.push();
        m.translate(d.x,d.y,d.z);
        m.rotateY((float)toDegrees(-p.yaw));
        m.rotateX((float)toDegrees(p.pitch));
        m.scale(size,size,size);
        float angle=d.id*61+age*8;
        m.rotateZ(angle);
        m.glow(1);
        for (int i=0;i<9;i++) {
            float step=i%2==0 ? 33 : 48;
            m.rotateZ(step);
            angle+=step;
            float length=(i%3==0 ? 1.52f : i%3==1 ? .89f : 1.13f)*spread*(1-age*age);
            float tip=start+length;
            // Thin only the blades passing directly beneath the reticle.
            float u=(float)cos(toRadians(angle)),v=(float)sin(toRadians(angle));
            float along=max(start,min(tip,x*u+y*v));
            float width=min(.19f,(float)hypot(x-along*u,y-along*v)-clear)*(1-age*age);
            if (width<.014f) continue;
            float z=i%2==0 ? -.26f : .32f;
            float bend=width*.64f;
            m.tri(start,0,0, start+.31f*length,-width,z*.25f,tip,bend,z,ORANGE);
            m.tri(start,0,0,tip,bend,z,start+.43f*length,width,z*.38f,0xffbf25);
            if (i%3!=1) m.tri(start,-width*.12f,.014f, start+length*.83f,bend*.83f,z*.83f+.014f,
                    start+.39f*length,width*.68f,z*.39f+.014f,0xfff3cb);
        }
        m.glow(0);
        m.pop();
    }
}
