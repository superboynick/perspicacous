package bell.whiteout;

import bell.game.Runner;
import bell.whiteout.Swarm.Drone;
import bell.whiteout.Swarm.Pulse;

import static bell.whiteout.Swarm.*;
import static java.lang.Math.*;

/** Reads a snapshot for the HUD. It never moves the camera or issues inputs. */
final class CombatSight {
    enum State { LOADED, EMPTY, THROWN, INBOUND, REISSUE }
    State state;
    boolean shot, hurl;
    float danger, side, down;
    private final Pulse preview=new Pulse();
    private float soonest, wide, tall, sy, cy, sp, cp;

    void scan(Whiteout game,float verticalFov,float aspect) {
        Runner p=game.player;
        Magnet m=game.magnet;
        // The throw works even while the barrel is cooling down, or dry.
        shot=m.recovery<=0 && (m.mode==0 || m.ammo>0) && m.sight(false)!=null;
        hurl=m.mode!=0 && m.toss<=0 && m.sight(true)!=null;
        if (m.returning!=null) state=State.INBOUND;
        else if (m.mode==0) state=m.inFlight() ? State.THROWN : State.REISSUE;
        else state=m.ammo>0 ? State.LOADED : State.EMPTY;

        danger=side=down=0;
        if (game.open() || game.ended()) return;
        soonest=Float.POSITIVE_INFINITY;
        tall=(float)tan(toRadians(verticalFov*.5));
        wide=tall*aspect;
        sy=(float)sin(p.yaw); cy=(float)cos(p.yaw);
        sp=(float)sin(p.pitch); cp=(float)cos(p.pitch);
        for (int i=0;i<game.swarm.drones.size();i++) {
            Drone d=game.swarm.drones.get(i);
            if (!d.alive() || d.warn<=0 && d.charge<=0 || inView(p,d.x,d.y,d.z)) continue;
            if (d.type==2) {
                float dx=d.aimX-d.x, dz=d.aimZ-d.z;
                float length=max(.001f,(float)hypot(dx,dz));
                float time=min(length/RAM_SPEED,d.charge>0 ? d.charge : RAM_TIME);
                path(game,d.x,d.y,d.z,dx*RAM_SPEED/length,0,dz*RAM_SPEED/length,time,d.warn,true);
            } else {
                int spread=d.type==3 ? 1 : 0;
                for (int j=-spread;j<=spread;j++) {
                    aim(preview,d,j*SPREAD,game.index);
                    path(game,d.x,d.y,d.z,preview.vx,preview.vy,preview.vz,PULSE_TIME,d.warn,false);
                }
            }
        }
        for (int i=0;i<game.swarm.pulses.size();i++) {
            Pulse b=game.swarm.pulses.get(i);
            if (!inView(p,b.x,b.y,b.z)) path(game,b.x,b.y,b.z,b.vx,b.vy,b.vz,b.life,0,false);
        }
    }

    private boolean inView(Runner p,float x,float y,float z) {
        float dx=x-p.x,dy=y-p.eyeY(),dz=z-p.z;
        float forward=dx*sy-dz*cy;
        float depth=forward*cp+dy*sp;
        return depth>0 && abs(dx*cy+dz*sy)<depth*wide && abs(dy*cp-forward*sp)<depth*tall;
    }

    /** Warn only for lines that would pass through the runner's current spot.
     * A strafe, a slide or cover can cancel the warning before the shot lands. */
    private void path(Whiteout game,float x,float y,float z,float vx,float vy,float vz,
                      float life,float delay,boolean ram) {
        Runner p=game.player;
        float dx=x-p.x, dz=z-p.z;
        float v2=vx*vx+vz*vz;
        float t=v2>.001f ? -(dx*vx+dz*vz)/v2 : vy!=0 ? (p.y+.85f-y)/vy : 0;
        if (t<0) return;
        t=min(t,life);
        float when=delay+t;
        if (when>=soonest || when<max(p.dash,p.invulnerable)) return;
        float tx=x+vx*t, ty=y+vy*t, tz=z+vz*t;
        if (ram) {
            if (p.dist(tx,tz)>=RAM_RANGE || abs(ty-p.y-.85f)>=1.65f) return;
        } else if (p.dist(tx,tz)>=PULSE_RANGE || ty<=p.y-.15f || ty>=p.y+p.height()+.15f) return;
        if (!game.valley.visible(x,y,z,tx,ty,tz)) return;
        float range=(float)hypot(dx,dz);
        side=range>.01f ? (dx*cy+dz*sy)/range : 0;
        down=range>.01f ? (dz*cy-dx*sy)/range : y>p.eyeY() ? -1 : 1;
        soonest=when;
        danger=1-min(.85f,when*.67f);
    }
}
