package bell.whiteout;

import bell.game.Cue.Kind;
import bell.game.Runner;

import java.util.ArrayList;
import java.util.List;

import static java.lang.Math.*;

/** Scouts shoot, rams lunge and armoured relays fire a spread of three pulses. */
final class Swarm {
    static final float RAM_SPEED=22f, RAM_RANGE=1.55f, RAM_TIME=.52f;
    static final float PULSE_RANGE=.6f, PULSE_TIME=3f, SPREAD=.145f;

    static final class Drone {
        final int id, type;
        final float baseX, baseZ, hover;
        int hp;
        float x,y,z, bearing, turn, bank, age;
        float warn, wait, aimX, aimY, aimZ;
        float charge, flash, retreat, crash;
        boolean active;

        Drone(int i, Valley.Nest spawn, Valley map) {
            id=i;
            type=spawn.type(); hp=type==3 ? 2 : 1;
            x=baseX=spawn.x(); z=baseZ=spawn.z();
            hover=spawn.hover();
            y=map.ground(x,z)+hover;
            wait=.48f+.12f*(id%4);
            bearing=(float)atan2(map.startX-x,map.startZ-z);
            age=id*3.7f;
        }

        float radius() { return type==3 ? 1.13f : type==2 ? .88f : .76f; }
        float warnTime() { return type==3 ? .87f : type==2 ? .57f : .68f; }
        boolean alive() { return hp>0; }
    }

    static final class Pulse {
        float x,y,z, vx,vy,vz, life=PULSE_TIME;
    }

    private final Whiteout game;
    private final Runner p;
    private final Valley valley;
    final List<Drone> drones = new ArrayList<>();
    final List<Pulse> pulses = new ArrayList<>();
    int hitsTaken;

    Swarm(Whiteout game) {
        this.game=game;
        p=game.player;
        valley=game.valley;
        for (Valley.Nest n : valley.nests) drones.add(new Drone(drones.size(),n,valley));
    }

    private boolean open(Drone d) {
        return valley.visible(d.x,d.y,d.z,p.x,p.eyeY(),p.z);
    }

    void step(float dt) {
        for (Drone d : drones) {
            d.age+=dt;
            d.flash=max(0,d.flash-dt);
            d.crash=max(0,d.crash-dt);
            if (!d.alive()) continue;
            d.wait=max(0,d.wait-dt);
            d.retreat=max(0,d.retreat-dt);
            float distance=p.dist(d.x,d.z);
            boolean sees=distance < 34 && open(d);
            if (distance<2.1f && p.dash>0 && abs(p.y+.85f-d.y)<1.8f && sees) {
                game.disable(d,3,true);
                game.emit(Kind.PARRY,d.x,d.y,d.z);
                continue;
            }
            if (d.charge>0) {
                swoop(d,dt,distance);
                continue;
            }
            if (d.warn>0) {
                d.warn=max(0,d.warn-dt);
                if (d.warn==0) {
                    if (d.type==2) {
                        d.charge=RAM_TIME;
                        d.retreat=1.25f;
                    } else {
                        pulse(d,0);
                        if (d.type==3) { pulse(d,-SPREAD); pulse(d,SPREAD); }
                    }
                    d.wait=1.54f-.095f*game.index;
                    game.emit(Kind.STRIKE,d.x,d.y,d.z);
                }
                continue;
            }

            if (sees) d.active=true;
            float drift=d.type==3 ? .62f : d.active ? 1.85f : 1;
            float tx=d.baseX+drift*(float)sin(d.age*1.65);
            float tz=d.baseZ+drift*.6f*(float)cos(d.age*1.27);
            float yaw=(float)atan2(p.x-d.x,p.z-d.z);
            float turn=(float)IEEEremainder(yaw-d.bearing,2*PI);
            d.turn=max(-dt*5,min(dt*5,turn));
            d.bearing+=d.turn;
            if (d.type==2 && sees && d.retreat<=0 && distance>9) {
                tx=p.x; tz=p.z;
            }
            fly(d,tx,tz,dt*(d.type==2 ? 6.8f : 3.35f));
            float wanted=valley.ground(d.x,d.z)+d.hover+(float)sin(d.age*3)*.18f;
            d.y+=max(-dt*6,min(dt*6,wanted-d.y));
            if (sees && d.wait<=0 && distance<(d.type==2 ? 9.5f : 31)) {
                // The red line freezes before the shot. Running across it or
                // ducking under it remains a reliable dodge even on the last map.
                float lead=d.type==2 ? .15f : .25f;
                d.aimX=p.x+p.vx*lead;
                d.aimY=p.eyeY()-.14f;
                d.aimZ=p.z+p.vz*lead;
                d.warn=d.warnTime();
                d.bearing=(float)atan2(d.aimX-d.x,d.aimZ-d.z);
                if (d.type==2) game.emit(Kind.HUNT,d.x,d.y,d.z);
            }
        }
        for (int i=pulses.size()-1;i>=0;i--) {
            Pulse b=pulses.get(i);
            b.life-=dt;
            float x=b.x+b.vx*dt, y=b.y+b.vy*dt, z=b.z+b.vz*dt;
            if (b.life<=0 || y<valley.ground(x,z) || !valley.visible(b.x,b.y,b.z,x,y,z)) {
                pulses.remove(i);
                continue;
            }
            b.x=x; b.y=y; b.z=z;
            if (p.dist(x,z)<PULSE_RANGE && y>p.y-.15f && y<p.y+p.height()+.15f) {
                damage(x-b.vx,z-b.vz);
                pulses.remove(i);
            }
        }
    }

    private void fly(Drone d,float tx,float tz,float stride) {
        float dx=tx-d.x,dz=tz-d.z;
        float scale=min(1,stride/max(.0001f,(float)hypot(dx,dz)));
        float x=d.x+dx*scale,z=d.z+dz*scale;
        float clearance=d.radius()*.63f;
        if (x<1 || z<1 || x>valley.width-1 || z>valley.depth-1) return;
        for (Valley.Solid s : valley.solids) {
            if (s.top>d.y-clearance && s.gap(x,z)<clearance) return;
        }
        d.bank+=(dx*scale*9-d.bank)*.095f;
        d.x=x; d.z=z;
    }

    private void swoop(Drone d,float dt,float distance) {
        d.charge=max(0,d.charge-dt);
        if (distance<RAM_RANGE && abs(d.y-p.y-.85f)<1.65f && open(d)) {
            damage(d.x,d.z);
            d.charge=0;
            return;
        }
        fly(d,d.aimX,d.aimZ,dt*RAM_SPEED);
        if (hypot(d.x-d.aimX,d.z-d.aimZ)<.15) d.charge=0;
    }

    private void pulse(Drone d,float angle) {
        Pulse b=new Pulse();
        aim(b,d,angle,game.index);
        pulses.add(b);
    }

    /** The warning follows exactly the same frozen aim point and spread. */
    static void aim(Pulse b,Drone d,float angle,int course) {
        b.x=d.x; b.y=d.y; b.z=d.z;
        float dx=d.aimX-d.x, dy=d.aimY-d.y, dz=d.aimZ-d.z;
        float speed=(16.5f+course*.8f)/max(.01f,(float)sqrt(dx*dx+dy*dy+dz*dz));
        b.vx=speed*(float)(dx*cos(angle)-dz*sin(angle));
        b.vz=speed*(float)(dz*cos(angle)+dx*sin(angle));
        b.vy=dy*speed;
    }

    private void damage(float x,float z) {
        if (p.dash>0 || p.invulnerable>0 || game.ended()) return;
        p.invulnerable=1.65f;
        p.hurt=.51f;
        hitsTaken++;
        game.emit(Kind.HURT,x,1,z);
        if (--p.hearts<=0) game.lose();
    }
}
