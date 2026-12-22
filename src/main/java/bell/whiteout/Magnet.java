package bell.whiteout;

import bell.game.Commands;
import bell.game.Cue.Kind;
import bell.game.Runner;
import bell.whiteout.Swarm.Drone;

import java.util.ArrayList;
import java.util.List;

import static java.lang.Math.*;

/** Weapons are single-use salvage. They can be fired, or thrown intact to
 * shut down a relay immediately and pull its replacement into the moving hand. */
final class Magnet {
    static final float FIRE_TIME=.17f, THROW_TIME=.30f, CATCH_TIME=.24f;
    static final float REISSUE_TIME=.86f;
    static final int SPARK=1, FAN=2, ARC=3;

    static final class Tool {
        int type;
        float x,y,z, vx,vy,vz, age;
        boolean thrown, returning;
        Drone target;
    }
    static final class Stripe {
        float x,y,z, tx,ty,tz, life;
        int rgb;
    }

    final List<Tool> tools = new ArrayList<>();
    final List<Stripe> beams = new ArrayList<>();
    final Whiteout game;
    final Valley valley;
    final Runner p;
    int mode=SPARK, ammo=3;
    int shots, throwsMade, takedowns, catches, manualCatches, arcChains;
    float toss, catchIn, recovery, empty, request, manualCooldown, swapMessage;
    Tool returning;
    boolean triggerHeld;

    Magnet(Whiteout game) {
        this.game=game;
        p=game.player;
        valley=game.valley;
    }

    static int capacity(int mode) { return mode==SPARK ? 3 : 2; }

    boolean inFlight() {
        for (int i=0;i<tools.size();i++) if (tools.get(i).thrown) return true;
        return false;
    }

    String label(boolean zh) {
        String name=switch(mode) {
            case SPARK -> zh ? "闪锥" : "SPARK";
            case FAN -> zh ? "横切" : "FAN";
            case ARC -> zh ? "电弧" : "ARC";
            default -> zh ? "磁力手套" : "GLOVE";
        };
        return mode==0 ? name : name+"  "+ammo+"/"+capacity(mode);
    }

    private void line(float x,float y,float z,float tx,float ty,float tz,int color) {
        Stripe s=new Stripe();
        s.x=x; s.y=y; s.z=z; s.tx=tx; s.ty=ty; s.tz=tz; s.rgb=color;
        s.life=.075f;
        beams.add(s);
    }

    private void beam(float x,float y,float z,int color) {
        float c=(float)cos(p.yaw), s=(float)sin(p.yaw);
        line(p.x+p.fx()*.8f+c*.22f,p.eyeY()+p.fy()*.8f-.12f,p.z+p.fz()*.8f+s*.22f,x,y,z,color);
    }

    boolean visible(Drone d) {
        return valley.visible(p.x,p.eyeY(),p.z,d.x,d.y,d.z);
    }

    /** Gentle magnetism that favours the reticle. It never sees through cover. */
    Drone sight(boolean throwAim) {
        float fx=p.fx(), fy=p.fy(), fz=p.fz();
        float reach=throwAim ? 32 : mode==FAN ? 26 : mode==ARC ? 57 : mode==0 ? 6 : 43;
        float cone=throwAim ? .18f : mode==FAN ? .19f : mode==0 ? .38f : .074f;
        Drone best=null;
        float score=Float.MAX_VALUE;
        for (Drone d : game.swarm.drones) {
            if (!d.alive()) continue;
            float dx=d.x-p.x, dy=d.y-p.eyeY(), dz=d.z-p.z;
            float along=dx*fx+dy*fy+dz*fz;
            if (along<=0 || along>reach) continue;
            float error=max(0,dx*dx+dy*dy+dz*dz-along*along);
            float tolerance=d.radius()+along*cone;
            if (error>tolerance*tolerance) continue;
            float rank=error/(tolerance*tolerance)+along*.012f;
            if (rank<score && visible(d)) {
                score=rank;
                best=d;
            }
        }
        return best;
    }

    private void shoot() {
        Drone primary=sight(false);
        int weapon=mode;
        p.gun=FIRE_TIME;
        recovery=weapon==FAN ? .30f : weapon==ARC ? .24f : .19f;
        if (weapon!=0) ammo--;
        shots++;
        game.soundAtPlayer(Kind.FIRE);
        int color=weapon==ARC ? 0xcd9aff : weapon==FAN ? 0xffbf40 : 0x5fffff;
        if (primary==null) {
            float range=weapon==0 ? 5.3f : weapon==FAN ? 26 : 52;
            float x=p.x+p.fx()*range,y=p.eyeY()+p.fy()*range,z=p.z+p.fz()*range;
            float t=valley.ray(p.x,p.eyeY(),p.z,x,y,z);
            x=p.x+(x-p.x)*t; y=p.eyeY()+(y-p.eyeY())*t; z=p.z+(z-p.z)*t;
            beam(x,y,z,color);
            if (t<1) game.emit(Kind.IMPACT,x,y,z);
            return;
        }
        beam(primary.x,primary.y,primary.z,color);
        int power=weapon==SPARK ? 1 : 2;
        game.disable(primary,power,false);
        if (weapon==FAN) {
            for (Drone other : game.swarm.drones) {
                if (other==primary || !other.alive()) continue;
                float x=other.x-p.x, y=other.y-p.eyeY(), z=other.z-p.z;
                float dd=x*x+y*y+z*z;
                float dot=x*p.fx()+y*p.fy()+z*p.fz();
                if (dd<400 && dot>0 && dot*dot>dd*.86f && visible(other)) {
                    beam(other.x,other.y,other.z,color);
                    game.disable(other,1,false);
                }
            }
        }
        if (weapon==ARC) {
            Drone nearest=null;
            float best=19;
            for (Drone other : game.swarm.drones) {
                if (other==primary || !other.alive()) continue;
                float distance=(float)hypot(other.x-primary.x,other.z-primary.z);
                if (distance<best && valley.visible(primary.x,primary.y,primary.z,other.x,other.y,other.z)) {
                    nearest=other; best=distance;
                }
            }
            if (nearest!=null) {
                line(primary.x,primary.y,primary.z,nearest.x,nearest.y,nearest.z,0xe6abff);
                game.disable(nearest,2,false);
                arcChains++;
            }
        }
    }

    private void hurl() {
        Tool gun=new Tool();
        gun.thrown=true; gun.type=mode;
        gun.x=p.x; gun.y=p.eyeY(); gun.z=p.z;
        gun.target=sight(true);
        gun.vx=p.fx()*54; gun.vy=p.fy()*54; gun.vz=p.fz()*54;
        tools.add(gun);
        mode=ammo=0;
        empty=0; toss=THROW_TIME;
        recovery=.16f; p.gun=0;
        throwsMade++;
        game.soundAtPlayer(Kind.GRAPPLE);
    }

    private void catchTool(int weapon) {
        mode=weapon; ammo=capacity(weapon); empty=0;
        catchIn=CATCH_TIME; toss=0; recovery=.072f;
        catches++; swapMessage=.8f;
        game.soundAtPlayer(Kind.BOOST);
    }

    void release(Drone d,boolean thrownKill) {
        Tool drop=new Tool();
        drop.x=d.x; drop.y=d.y; drop.z=d.z;
        drop.type=d.type; drop.vy=3.15f;
        tools.add(drop);
        if (thrownKill || ammo==0 || p.dist(d.x,d.z)<6 || request>0) summon(drop);
        if (thrownKill) {
            takedowns++;
            p.dashCooldown=0;
        }
    }

    private void summon(Tool t) {
        if (returning!=null) returning.returning=false;
        returning=t;
        t.returning=true;
        request=0;
    }

    private Tool nearest() {
        Tool best=null;
        float limit=32;
        for (Tool t : tools) {
            if (t.thrown || t.returning) continue;
            float d=p.dist(t.x,t.z);
            if (d<limit && valley.visible(p.x,p.eyeY(),p.z,t.x,t.y,t.z)) {
                best=t; limit=d;
            }
        }
        return best;
    }

    private boolean missile(Tool t,float dt) {
        Drone target=t.target;
        if (target!=null && target.alive()) {
            float dx=target.x-t.x,dy=target.y-t.y,dz=target.z-t.z;
            float speed=54/max(.05f,(float)sqrt(dx*dx+dy*dy+dz*dz));
            t.vx=dx*speed; t.vy=dy*speed; t.vz=dz*speed;
        } else t.vy-=12*dt;
        float x=t.x+t.vx*dt, y=t.y+t.vy*dt,z=t.z+t.vz*dt;
        if (t.age>.78f || y<valley.ground(x,z) || !valley.visible(t.x,t.y,t.z,x,y,z)) {
            game.emit(Kind.IMPACT,t.x,t.y,t.z);
            return true;
        }
        t.x=x; t.y=y; t.z=z;
        for (Drone d : game.swarm.drones) {
            if (!d.alive()) continue;
            float dx=d.x-x,dy=d.y-y,dz=d.z-z,hit=d.radius()+.32f;
            if (dx*dx+dy*dy+dz*dz<hit*hit && valley.visible(x,y,z,d.x,d.y,d.z)) {
                game.disable(d,3,true);
                return true;
            }
        }
        return false;
    }

    private boolean salvage(Tool t,float dt) {
        float distance=p.dist(t.x,t.z);
        if (!t.returning) {
            float floor=valley.ground(t.x,t.z)+.93f;
            t.vy-=17*dt;
            t.y=max(floor,t.y+t.vy*dt);
            if (t.y<=floor) t.vy=0;
            if (returning==null && distance<2.8f && abs(t.y-p.eyeY())<3
                    && valley.visible(t.x,t.y,t.z,p.x,p.eyeY(),p.z)) summon(t);
            else return t.age>16;
        }
        // Pull into the right glove so a fast catch leaves the reticle clear.
        float dx=p.x+.39f*(float)cos(p.yaw)-t.x,dy=p.eyeY()-.41f-t.y;
        float dz=p.z+.39f*(float)sin(p.yaw)-t.z;
        float d=(float)sqrt(dx*dx+dy*dy+dz*dz);
        if (d<1.4f) {
            catchTool(t.type);
            returning=null;
            return true;
        }
        float a=min(1,58*dt/d);
        t.x+=dx*a; t.y+=dy*a; t.z+=dz*a;
        return false;
    }

    void step(Commands input,float dt) {
        toss=max(0,toss-dt); catchIn=max(0,catchIn-dt);
        recovery=max(0,recovery-dt); request=max(0,request-dt);
        manualCooldown=max(0,manualCooldown-dt); swapMessage=max(0,swapMessage-dt);
        for (int i=beams.size()-1;i>=0;i--) if ((beams.get(i).life-=dt)<=0) beams.remove(i);

        if (input.transform && manualCooldown<=0) {
            Tool t=nearest();
            if (t!=null) {
                summon(t); manualCatches++;
                game.soundAtPlayer(Kind.GRAPPLE);
            } else request=1.2f;
            manualCooldown=.22f;
        }
        if (input.grapple && mode!=0 && toss<=0) hurl();
        else if (input.fire && recovery<=0) {
            if (mode!=0 && ammo<=0) {
                if (!triggerHeld || sight(true)!=null && returning==null) hurl();
            } else if (mode!=0 || sight(false)!=null) shoot();
        }
        triggerHeld=input.fire;
        for (int i=tools.size()-1;i>=0;i--) {
            Tool t=tools.get(i); t.age+=dt;
            if (t.thrown ? missile(t,dt) : salvage(t,dt)) tools.remove(i);
        }
        if (mode==0) {
            empty+=dt;
            if (returning==null && empty>.28f) {
                Tool t=nearest();
                if (t!=null) summon(t);
            }
            if (returning==null && empty>REISSUE_TIME) catchTool(SPARK);
        }
    }
}
