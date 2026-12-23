package bell.game;

import static bell.game.Cue.Kind.*;
import static bell.game.Maze.*;
import static java.lang.Math.*;

final class Pursuit {
    private final Run run;
    private final Maze maze;
    private final Runner p;
    private final Navigation chase;
    private static final float RADIUS=Runner.RADIUS;

    Pursuit(Run run) {
        this.run = run;
        maze = run.maze;
        p = run.player;
        chase=maze.terrain==null?run.nav:new Navigation(maze,true);
    }

    void step(float dt) {
        if(chase!=run.nav)chase.update(p.x,p.y,p.z);
        for (Shade s : run.shades) {
            s.age += dt;
            if (!s.alive()) {
                s.sleep -= dt;
                if (run.chainMoves==null && s.hunter && s.sleep <= 0 && p.dist(s.spawnX, s.spawnZ) > 10) {
                    s.x = s.spawnX;
                    s.z = s.spawnZ;
                    s.health = 3;
                    s.cooldown = .8f;
                    s.routeCell = -1;
                }
                continue;
            }
            s.cooldown = max(0, s.cooldown - dt);
            s.stun = max(0, s.stun - dt);
            s.flash = max(0, s.flash - dt);
            s.alert = max(0, s.alert - dt);
            s.landing=max(0,s.landing-dt);
            float dist = p.dist(s.x, s.z);
            if (run.chainMoves!=null && run.chainMoves.attack(s,dist)) continue;
            if ((p.powered() || p.dash > 0) && dist < (p.powered() ? 3.1f : 1.64f)
                    && abs(p.y-s.y) < 2.3f && clearSight(s)) {
                if(run.chainMoves==null)run.strike(s,4);
                else run.chainMoves.harm(s,4,p.powered()?Chain.Finish.DEMON:Chain.Finish.DASH);
                run.cue(PARRY, s.x, s.eye(), s.z);
                continue;
            }
            if (s.stun<=0) {
                if (s.hunter || run.chainMoves!=null && (s.weapon==null || s.weapon.ammo()==0))
                    hunt(s, dist, dt);
                else watch(s, dist, dt);
            }
            if(falls())settle(s,dt);
        }
        for (int i = run.bolts.size() - 1; i >= 0; i--) {
            Shade.Bolt b = run.bolts.get(i);
            b.ttl -= dt;
            float ox=b.x,oy=b.y,oz=b.z;
            b.x += b.dx * dt; b.y += b.dy * dt; b.z += b.dz * dt;
            char cell = maze.at(b.x, b.z);
            boolean blocked=maze.terrain!=null ? !maze.visible(ox,oy,oz,b.x,b.y,b.z)
                    : b.y<=top(cell) || cell=='c' && b.y>=CEILING;
            if (b.ttl<=0 || blocked) {
                run.bolts.remove(i);
            } else if (abs(p.y + p.height() * .5f - b.y) < p.height() * .5f + .2f
                    && p.dist(b.x, b.z) < .62f) {
                if(run.chainMoves!=null && run.chainMoves.intercept(b.source)) {
                    if(!run.chainMoves.stompedThisTick(b.source))run.cue(PARRY,b.x,b.y,b.z);
                }else run.damage(b.x-b.dx,b.z-b.dz);
                run.bolts.remove(i);
            } else if(run.chainMoves!=null && !b.whistled){
                flyby(b,ox,oy,oz);
            }
        }
    }

    private boolean falls(){
        return maze.terrain!=null && run.chainMoves!=null && run.chainMoves.continuousMotion();
    }

    /** The same radius follows the ramps and the same gravity carries both
     * player and guards off ledges. Stun only stops deliberate movement. */
    private void settle(Shade s,float dt){
        float floor=maze.floorAt(s.x,s.z,RADIUS,s.y);
        float gap=s.y-floor;
        if(gap<=0 || s.fallSpeed==0 && gap<=Terrain.STEP_UP){
            s.y=floor;
            s.fallSpeed=0;
            return;
        }
        float distance=(s.fallSpeed+.5f*Runner.GRAVITY*dt)*dt;
        s.fallSpeed+=Runner.GRAVITY*dt;
        if(distance<gap)s.y-=distance;
        else {
            s.y=floor;
            if(s.fallSpeed>4)s.landing=.16f;
            s.fallSpeed=0;
        }
    }

    /** Sound once when a live projectile passes the ear, after contact
     * and cover have been tested. No extra hit volume or damage. */
    private void flyby(Shade.Bolt b,float ox,float oy,float oz) {
        float dx=b.x-p.x,dy=b.y-p.eyeY(),dz=b.z-p.z;
        if(dx*dx+dy*dy+dz*dz>1.95f*1.95f)return;
        if(dx*b.dx+dy*b.dy+dz*b.dz<0)return;
        if((ox-p.x)*b.dx+(oy-p.eyeY())*b.dy+(oz-p.z)*b.dz>=0)return;
        b.whistled=true;
        if(maze.visible(p.x,p.eyeY(),p.z,b.x,b.y,b.z))run.cue(WHIZ,b.x,b.y,b.z);
    }

    private boolean clearSight(Shade s) {
        return maze.visible(s.x, s.eye(), s.z, p.x, p.eyeY(), p.z);
    }

    private void watch(Shade s, float distance, float dt) {
        s.yaw = (float)atan2(p.x - s.x, s.z - p.z);
        if (s.windup > 0) {
            s.windup -= dt;
            if (s.windup <= 0) {
                if(run.chainMoves!=null){
                    if(s.weapon==null || !s.weapon.fire())return;
                    run.chainMoves.weapons.enemyShots++;
                }
                Shade.Bolt b = new Shade.Bolt();
                b.source=s;
                b.x = s.x; b.y = s.eye(); b.z = s.z;
                float dx = s.aimX - b.x, dy = s.aimY - b.y, dz = s.aimZ - b.z;
                float v = (14 + run.stage.ordinal()) / max(.01f, (float)sqrt(dx*dx + dy*dy + dz*dz));
                b.dx = dx * v; b.dy = dy * v; b.dz = dz * v;
                run.bolts.add(b);
                run.cue(run.chainMoves==null?STRIKE:GUARD_FIRE,s.x,s.eye(),s.z);
                s.cooldown = 1.22f;
            }
        } else if (s.cooldown <= 0 && distance < 32 && clearSight(s)) {
            s.aimX = p.x + p.vx * .24f;
            s.aimY = p.eyeY() - .12f;
            s.aimZ = p.z + p.vz * .24f;
            s.windup = run.chainMoves==null?.53f:.42f;
            if(run.chainMoves!=null)run.cue(GUARD_AIM,s.x,s.eye(),s.z);
        }
    }

    private void hunt(Shade s, float distance, float dt) {
        if (s.windup > 0) {
            s.windup -= dt;
            if (s.windup <= 0) {
                if (distance < 2.75f && abs(p.y-s.y) < 1.8f && clearSight(s)) run.damage(s.x, s.z);
                s.cooldown = 1.18f;
                run.cue(STRIKE, s.x, s.eye(), s.z);
            }
            return;
        }
        if (s.age < 1.5f) return;
        boolean sees = distance < 24 && clearSight(s);
        if (sees && distance < 13 && s.alert <= 0) {
            s.alert = 6;
            run.cue(HUNT, s.x, s.eye(), s.z);
        }
        if (sees && distance < 2.2f && s.cooldown <= 0 && abs(p.y-s.y) < 1.8f) {
            s.windup = .32f;
            return;
        }
        if (distance < 1.05f && sees) return;
        float tx = p.x, tz = p.z;
        int here=chase.index(s.x,s.y,s.z);
        // Move to cell centres around blind corners. A thicker line test keeps
        // the shoulders clear when the player is visible through a narrow gap.
        if (!sees || !corridor(s,p.x,p.z) || maze.terrain!=null && abs(s.y-p.y)>1.6f) {
            int next=chase.next(here);
            if (next < 0) return;
            tx = center(next % maze.width); tz = center(chase.row(next));
            if (!corridor(s,tx,tz)) {
                tx = center(here % maze.width);
                tz = center(chase.row(here));
            }
            s.routeCell = next;
        }
        float dx = tx - s.x, dz = tz - s.z;
        float length = (float)hypot(dx, dz);
        if (length < .05f) return;
        float startX = s.x, startZ = s.z;
        float distanceLimit = dt * (5.95f + .36f * run.stage.ordinal() + (run.open() ? 1.18f : 0));
        float v = min(1, distanceLimit / length);
        s.yaw = (float)atan2(dx, -dz);
        if (clear(s.x+dx*v,s.z,s.y))s.x+=dx*v;
        if (clear(s.x,s.z+dz*v,s.y))s.z+=dz*v;
        if(maze.terrain!=null && !falls())s.y=maze.floorAt(s.x,s.z,RADIUS,s.y);
        if (maze.hunters.size() > 1) separate(s, startX, startZ, distanceLimit);
    }

    /** Keep a little room behind the nearest hunter. Leave the leader in
     * front, freeze wind-ups, and never exceed the normal stride or slide
     * a threat closer to the player. */
    private void separate(Shade s, float startX, float startZ, float stride) {
        final float space = .78f;
        for (Shade lead : run.shades) {
            if (lead == s || !lead.hunter || !lead.alive() || abs(lead.y-s.y)>1.4f) continue;
            float dx = s.x - lead.x, dz = s.z - lead.z;
            float d2 = dx * dx + dz * dz;
            if (d2 >= space * space || p.dist(startX, startZ) < p.dist(lead.x, lead.z)) continue;
            float d = (float)sqrt(d2);
            float push = space - d;
            if (d < .001f) {
                dx = s.x - p.x; dz = s.z - p.z;
                d = max(.001f, (float)hypot(dx, dz));
            }
            float vx = s.x + dx * (push / d) - startX;
            float vz = s.z + dz * (push / d) - startZ;
            float k = stride / max(stride, (float)hypot(vx, vz));
            float x = startX + vx * k, z = startZ + vz * k;
            if (clear(x,z,s.y) && p.dist(x, z) >= p.dist(s.x, s.z)) {
                s.x = x; s.z = z;
                if(maze.terrain!=null && !falls())s.y=maze.floorAt(s.x,s.z,RADIUS,s.y);
            }
        }
    }

    private boolean corridor(Shade s,float tx,float tz) {
        float y=s.y;
        int slices=maze.terrain==null?8:max(8,(int)ceil(hypot(tx-s.x,tz-s.z)/.35));
        for(int i=1;i<=slices;i++) {
            float f=i/(float)slices;
            float x=s.x+f*(tx-s.x),z=s.z+f*(tz-s.z);
            if(!clear(x,z,y))return false;
            if(maze.terrain!=null)y=maze.floorAt(x,z,RADIUS,y);
        }
        return true;
    }

    private boolean clear(float x,float z,float y) {
        if(maze.terrain==null)return maze.floorAt(x,z,RADIUS)<.1f && !maze.lowRoof(x,z,RADIUS);
        return maze.floorAt(x,z,RADIUS,y)<=y+Terrain.STEP_UP && !maze.lowRoof(x,z,RADIUS)
                && maze.terrain.roof(x,z,RADIUS,y)>=y+1.9f;
    }
}
