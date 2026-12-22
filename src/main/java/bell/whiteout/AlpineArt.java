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
        for (Magnet.Stripe ray : game.magnet.beams) {
            float w=.035f*min(1,ray.life*26);
            m.glow(1);
            m.rod(ray.x,ray.y,ray.z,ray.tx,ray.ty,ray.tz,w*.45f,w,4,ray.rgb);
        }
        m.glow(0);
        flurry(time);
        m.mat(PLAIN);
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
            float scale=min(1,.35f+(range-.94f)*.55f);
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
            // Stop the ribbon just outside the camera, even when sliding
            // through a frozen lock. The shot itself still travels normally.
            float px=p.x-d.x, py=p.eyeY()-d.y, pz=p.z-d.z;
            float length=max(.001f,dx*dx+dy*dy+dz*dz);
            float t=(px*dx+py*dy+pz*dz)/length;
            float r=.87f*.87f-(px*px+py*py+pz*pz-length*t*t);
            float end=r>0 && t>0 ? min(1,max(0,t-(float)sqrt(r/length))) : 1;
            m.glow(.98f);
            m.rod(d.x,d.y,d.z,d.x+dx*end,d.y+dy*end,d.z+dz*end,.029f+wind*.038f,.009f,4,
                    wind>.74f ? 0xffbf35 : LENS);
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
                else rotorWing(red,heavy,d.hp,time,wind);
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

    private void rotorWing(int red,boolean heavy,int hp,float t,float wind) {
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
        if (heavy && hp==2) {
            m.push(); m.translate(.88f,-.26f,.33f); m.rotateZ(-18+wind*19);
            m.box(0,0,0,.64f,.93f,.32f,INK);
            m.box(0,0,.14f,.58f,.83f,.11f,red);
            m.box(0,0,.23f,.43f,.10f,.063f,WHITE);
            m.box(0,0,.24f,.11f,.43f,.061f,WHITE);
            m.pop();
        }
        if (heavy) {
            m.rod(.34f,-.43f,.12f,.34f,-.49f,.88f,.16f,.13f,6,INK);
            m.glow(.88f); m.rod(.34f,-.49f,.86f,.34f,-.49f,.905f,.11f,.11f,6,LENS);
        }
    }
    private static final int STEEL_GRAY=0x829cb8;

    private void shatter(Drone d) {
        float age=.37f-d.crash;
        float scale=d.crash/.37f;
        for (int i=0;i<9;i++) {
            float a=2.41f*i+d.id;
            float r=age*(3+i*.49f);
            float x=d.x+(float)cos(a)*r, y=d.y+age*(i-2)-age*age*16, z=d.z+(float)sin(a)*r;
            float dist=(float)hypot(p.dist(x,z),p.eyeY()-y);
            if (dist<.74f) continue;
            float size=scale*min(1,1.4f*(dist-.74f));
            m.push();
            m.translate(x,y,z);
            m.rotateY(age*460); m.rotateZ(age*1120f);
            m.scale(size,size,size);
            m.rod(0,-.16f,0,0,.37f,0,.24f,.032f,4,i%2==0 ? RED : INK);
            m.pop();
        }
    }
}
