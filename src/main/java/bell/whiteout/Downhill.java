package bell.whiteout;

import bell.game.Commands;
import bell.game.Runner;
import bell.game.Cue.Kind;

import static java.lang.Math.*;

/**
 * Snow running has separate ground and air steering. A slide conserves velocity
 * on blue ice, and pushing off a striped pine turns that speed into altitude.
 */
final class Downhill {
    static final float JET_TIME = 1.35f;
    static final float SPRING_RANGE = 4.05f;
    private static final float WALK = 11.35f, GRAVITY = 30.8f, R = .38f;
    private final Whiteout game;
    private final Valley v;
    private final Runner p;
    private boolean slideHeld;
    float pineLock, lift, vaultLock;
    int vaults, leaps, jets, slides, tunnels;
    boolean underBeam;

    boolean nearBeam(float reach) {
        for (Valley.Solid s : v.solids)
            if (s.kind==Valley.Kind.SLIT && p.y<s.bottom && s.gap(p.x,p.z)<reach) return true;
        return false;
    }

    Downhill(Whiteout game) {
        this.game = game;
        p = game.player;
        v = game.valley;
        p.x=v.startX; p.z=v.startZ; p.y=v.ground(p.x,p.z);
        p.charge=1;
    }

    static float decay(float value,float dt) { return max(0,value-dt); }

    Valley.Solid spring() {
        if (pineLock>0 || underBeam) return null;
        for (Valley.Solid s : v.springs) {
            float d=p.dist(s.x,s.z);
            if (d>=SPRING_RANGE || p.y-s.floor>3.4f) continue;
            // Test the bark, never the centre. A ray ending inside a trunk
            // would lose the kick precisely when the player touched it.
            float edge=max(0,1-(s.halfX+.04f)/max(d,.001f));
            if (v.visible(p.x,p.eyeY(),p.z,
                    p.x+edge*(s.x-p.x),p.eyeY(),p.z+edge*(s.z-p.z))) return s;
        }
        return null;
    }

    void step(Commands c,float dt) {
        p.gun=decay(p.gun,dt); p.hit=decay(p.hit,dt);
        p.hurt=decay(p.hurt,dt); p.invulnerable=decay(p.invulnerable,dt);
        p.slide=decay(p.slide,dt); p.slideCooldown=decay(p.slideCooldown,dt);
        p.dash=decay(p.dash,dt); p.dashCooldown=decay(p.dashCooldown,dt);
        p.overdrive=decay(p.overdrive,dt); p.landing=decay(p.landing,dt);
        p.jumpBuffer=c.jump ? .125f : decay(p.jumpBuffer,dt);
        p.coyote=p.grounded ? .10f : decay(p.coyote,dt);
        lift=decay(lift,dt); pineLock=decay(pineLock,dt); vaultLock=decay(vaultLock,dt);

        float forward=c.forward, side=c.strafe;
        float length=(float)hypot(forward,side);
        boolean intent=length>.01f;
        if (intent) { forward/=length; side/=length; }
        float sy=(float)sin(p.yaw), cy=(float)cos(p.yaw);
        float aimX=forward*sy+side*cy, aimZ=-forward*cy+side*sy;
        float dx=intent ? aimX : sy, dz=intent ? aimZ : -cy;
        boolean frozen=v.ice(p.x,p.z);
        if (c.slide && !slideHeld && p.grounded && p.slideCooldown<=0 && p.dash<=0) {
            p.slide=frozen ? .86f : .48f; p.slideCooldown=.65f;
            float speed=max(p.speed, frozen ? 21 : 17.8f);
            p.vx=dx*speed; p.vz=dz*speed;
            game.soundAtPlayer(Kind.SLIDE);
            slides++;
        }
        slideHeld=c.slide;
        Valley.Solid trunk=(c.dash || c.jump || c.heldJump && !p.grounded) ? spring() : null;
        if (trunk!=null) {
            // The kick adds a little clearance but never yanks the camera.
            float awayX=p.x-trunk.x, awayZ=p.z-trunk.z;
            float distance=max(.01f,(float)hypot(awayX,awayZ));
            float thrust=max(16.5f,p.speed);
            // For a head-on approach, bias the launch to the nearer side.
            // The steering impulse leaves the camera and reticle untouched.
            float inward=-(dx*awayX+dz*awayZ);
            float sideDistance=dx*awayZ-dz*awayX;
            if (inward>0 && abs(sideDistance)<1.36f) {
                float bias=copySign((1.4f-abs(sideDistance))/max(.55f,inward),sideDistance);
                float lengthScale=(float)sqrt(1+bias*bias);
                float formerX=dx;
                dx=(dx-dz*bias)/lengthScale;
                dz=(dz+formerX*bias)/lengthScale;
            }
            p.vx=dx*thrust+awayX/distance*2;
            p.vz=dz*thrust+awayZ/distance*2;
            p.vy=17.8f; p.slide=p.jumpBuffer=p.coyote=0; p.grounded=false;
            p.dashCooldown=0; pineLock=.85f; lift=.42f;
            game.soundAtPlayer(Kind.CHARGED);
            leaps++;
        } else if (p.jumpBuffer>0 && p.coyote>0 && !underBeam) {
            p.vy=p.slide>0 ? 11.3f : 10.8f;
            p.grounded=false; p.slide=p.coyote=p.jumpBuffer=0;
            game.soundAtPlayer(Kind.JUMP);
        }
        if (c.dash && trunk==null && p.dashCooldown<=0) {
            p.vx=dx*26.5f; p.vz=dz*26.5f;
            p.vy=max(0,p.vy);
            p.slide=0; p.dash=.175f; p.dashCooldown=JET_TIME;
            game.soundAtPlayer(Kind.DASH);
            jets++;
        }
        p.low=p.slide>0 || underBeam || c.slide && p.grounded;
        float speed=(float)hypot(p.vx,p.vz);
        float goal=p.overdrive>0 ? WALK+2.65f : WALK;
        float steer=p.grounded ? 116f : 52f;
        if (p.slide>0) {
            goal=max(11,speed-dt*(frozen ? 2.6f : 11.8f));
            aimX=dx; aimZ=dz;
            steer=35f;
        } else if (p.low) {
            goal=7.5f;
        } else if (p.grounded && intent && speed>goal) {
            goal=max(goal,speed-(frozen ? 8 : 31)*dt);
        } else if (!p.grounded) {
            if (intent) goal=max(goal,min(speed,19.5f)-dt*3.3f);
            else steer=13f;
        }
        if (p.dash<=0) {
            float ax=aimX*goal-p.vx, az=aimZ*goal-p.vz;
            float a=min(1,steer*dt/max(.001f,(float)hypot(ax,az)));
            p.vx+=ax*a; p.vz+=az*a;
        }
        float x0=p.x,z0=p.z;
        p.x+=p.vx*dt; p.z+=p.vz*dt;
        resolve(x0,z0);
        boolean inSlot=nearBeam(R+.015f);
        if (inSlot && !underBeam && p.low) tunnels++;
        underBeam=inSlot && p.low;
        float moved=p.dist(x0,z0);
        p.travel+=moved;
        p.speed=moved/dt;
        p.stride+=moved*1.15f;
        p.bank+=(side-p.bank)*min(1,dt*14);
        game.roll=-p.bank*(p.low ? 4.2f : 1.5f);

        float floor=v.support(p.x,p.y,p.z,R+.003f);
        if (underBeam) p.vy=min(p.vy,0);
        if (p.dash<=0 || p.vy>0) p.vy-=GRAVITY*dt;
        p.y+=p.vy*dt;
        if (p.vy>0 && p.y+p.height()>=v.arch.bottom && p.y<v.arch.top
                && v.arch.gap(p.x,p.z)<R) {
            p.y=v.arch.bottom-p.height()-.001f;
            p.vy=0;
        }
        if (p.y<=floor+(p.grounded ? .1f : .001f) && p.vy<=0) {
            if (!p.grounded && p.vy<-5) {
                game.soundAtPlayer(Kind.LAND);
                p.landing=.15f;
            }
            p.grounded=true;
            p.vy=0; p.y=floor;
        } else p.grounded=false;
        float wanted=p.low ? .78f : Runner.EYE;
        p.eye+=max(-10*dt,min(10*dt,wanted-p.eye));
        if (underBeam) p.eye=min(p.eye,.96f);
        if (p.grounded && !p.low && p.dash<=0) {
            p.sinceFoot+=moved;
            if (p.sinceFoot>2.85f) {
                p.sinceFoot-=2.85f;
                game.soundAtPlayer(Kind.FOOT);
            }
        }
        p.charge=max(0,1-p.dashCooldown/JET_TIME);
    }

    private boolean blocks(Valley.Solid s) {
        if (p.y>=s.top-.05f) return false;
        return p.y+p.height()>=s.bottom;
    }

    private boolean clear(float x,float z) {
        if (x<1 || z<1 || x>v.width-1 || z>v.depth-1) return false;
        for (Valley.Solid s : v.solids)
            if (blocks(s) && s.gap(x,z)<R-.0005f) return false;
        return true;
    }

    private void resolve(float startX,float startZ) {
        float budget=(float)hypot(p.x-startX,p.z-startZ)+.001f;
        boolean corrected=false;
        for (int pass=0;pass<4;pass++) {
            p.x=max(1,min(v.width-1,p.x)); p.z=max(1,min(v.depth-1,p.z));
            boolean hit=false;
            for (Valley.Solid s : v.solids) {
                if (!blocks(s)) continue;
                float lx=s.localX(p.x,p.z), lz=s.localZ(p.x,p.z);
                if (abs(lx)>s.halfX+R || abs(lz)>s.halfZ+R) continue;
                float nx=lx, nz=lz, minDist=R;
                if (s.round) minDist+=s.halfX;
                else {
                    nx-=max(-s.halfX,min(lx,s.halfX));
                    nz-=max(-s.halfZ,min(lz,s.halfZ));
                }
                float dist=(float)hypot(nx,nz);
                if (dist>=minDist) continue;
                if ((s.kind==Valley.Kind.LOG || s.kind==Valley.Kind.CASE)
                        && s.top-p.y<1.55f && vaultLock<=0 && hypot(p.vx,p.vz)>3.4) {
                    // Set the feet onto the obstacle, then let the eye catch up.
                    p.eye=max(.35f,p.eye-(s.top-p.y)*.8f);
                    p.y=s.top; p.vy=3.3f;
                    p.grounded=false; p.slide=0; vaultLock=.28f;
                    game.soundAtPlayer(Kind.JUMP);
                    vaults++;
                    continue;
                }
                if (dist<.0001f) {
                    // Another correction pushed the centre inside an adjoining
                    // solid. Use this tick's previous valid pose as the anchor.
                    p.x=startX; p.z=startZ;
                    return;
                }
                float wx=(nx*s.cos+nz*s.sin)/dist, wz=(nz*s.cos-nx*s.sin)/dist;
                float correction=minDist-dist+.0001f;
                p.x+=wx*correction; p.z+=wz*correction;
                float normalSpeed=min(0,p.vx*wx+p.vz*wz);
                p.vx-=wx*normalSpeed; p.vz-=wz*normalSpeed;
                hit=corrected=true;
            }
            if (!hit) break;
        }
        // Two oblique faces can form a wedge narrower than a shoulder. Don't
        // bounce between them or gain speed from unconverged corrections.
        if (corrected && (p.dist(startX,startZ)>budget || !clear(p.x,p.z))) {
            p.x=startX;
            p.z=startZ;
        }
    }
}
