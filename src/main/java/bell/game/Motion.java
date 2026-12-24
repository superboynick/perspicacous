package bell.game;

import static bell.game.Cue.Kind.*;
import static bell.game.Maze.*;
import static bell.game.Runner.*;
import static java.lang.Math.*;

/** Deterministic locomotion. The input direction rotates immediately with the camera. */
final class Motion {
    private final Run run;
    private final Runner p;
    private final Maze maze;

    Motion(Run run) {
        this.run = run;
        p = run.player;
        maze = run.maze;
    }

    private static float approach(float a, float b, float maxStep) {
        return a + max(-maxStep, min(maxStep, b - a));
    }

    void step(Commands input, float dt) {
        float forward = input.forward, side = input.strafe;
        float norm = (float) hypot(forward, side);
        if (norm > 0) { forward /= norm; side /= norm; }
        float s = (float)sin(p.yaw), c = (float)cos(p.yaw);
        float dx = forward * s + side * c;
        float dz = -forward * c + side * s;
        boolean roof = maze.lowRoof(p.x, p.z, RADIUS);
        Terrain terrain=maze.terrain;
        boolean prison=run.chainMoves!=null;
        if (p.grounded) p.coyote = .1f;
        if (input.jump) p.jumpBuffer = .12f;

        boolean dashNow=input.dash && p.dashCooldown<=0;
        boolean slideTap=input.slide && !p.lastSlide;
        // A held slide request can survive the drop from the starting ledge.
        // Consume it once. Holding it after a slide must not start a second one.
        if(prison && (slideTap || input.slide && !p.grounded && run.chainMoves.slideUntil>=0))
            run.chainMoves.slideUntil=run.ticks+10;
        // A grounded dash replaces the entire slide impulse in this step.
        // Keep the slide ready. An airborne request can still queue a landing.
        if(prison && dashNow && p.grounded && run.chainMoves.dashTakesPriority())
            run.chainMoves.slideUntil=-1;
        if ((prison?run.ticks<=run.chainMoves.slideUntil:slideTap) && p.grounded && p.slideCooldown <= 0 && p.dash <= 0) {
            if(prison)run.chainMoves.slideUntil=-1;
            p.slide = .44f;
            p.slideCooldown = .66f;
            p.vx = (norm > 0 ? dx : s) * 15.8f;
            p.vz = (norm > 0 ? dz : -c) * 15.8f;
            p.pull = 0;
            run.sound(SLIDE);
            run.slides++;
        }
        p.lastSlide = input.slide;
        p.low = roof || p.slide > 0 || input.slide && p.grounded;
        if (p.jumpBuffer > 0 && !roof && p.coyote > 0) {
            p.vy = 10.05f;
            p.grounded = false;
            p.low = false;
            p.slide = p.coyote = p.jumpBuffer = p.pull = 0;
            run.sound(JUMP);
            run.jumps++;
        }

        if (dashNow) {
            p.slide = p.pull = 0;
            p.dash = .176f;
            if(prison)run.chainMoves.dashThrough=run.ticks+29;
            p.dashPeriod = p.powered() ? .35f : run.chainMoves==null ? 1.03f : .78f;
            p.dashCooldown = p.dashPeriod;
            p.vx = (norm > 0 ? dx : s) * 29f;
            p.vz = (norm > 0 ? dz : -c) * 29f;
            p.vy = max(p.vy, 0);
            run.sound(DASH);
            run.dashes++;
        }

        if (input.grapple && p.pullCooldown <= 0) {
            Aim.Target target = run.aim(true);
            if (target != null) {
                if(run.chainMoves!=null)run.chainMoves.hook(target);
                p.pullX = target.x();
                p.pullZ = target.z();
                p.pullY = target.y();
                p.pull = .82f;
                p.pullCooldown = .58f;
                p.slide = p.dash = 0;
                p.vy = 0;
                run.sound(GRAPPLE);
                run.grapples++;
            }
        }

        if(prison && norm>0) {
            if(p.dash>0)run.chainMoves.steer(dx,dz,8.8f*dt);
            else if(p.slide>0)run.chainMoves.steer(dx,dz,6.2f*dt);
            else run.chainMoves.vault(dx,dz);
        }
        if (p.pull > 0) {
            pull();
        } else if (p.dash <= 0) {
            float goal = p.powered() ? 14.7f : p.overdrive > 0 ? 12.8f : SPEED;
            float rate = p.grounded ? (norm == 0 ? 96 : 108) : (norm == 0 ? 14 : 44);
            if (prison) {
                goal = p.powered() ? 16 : p.overdrive>0 ? 14.25f : 11.75f;
                rate = p.grounded ? (norm==0 ? 188 : 184) : (norm==0 ? 25 : 86);
                if (norm>0 && p.grounded && dx*p.vx+dz*p.vz<0) rate=235;
            }
            if (p.low) goal = 6.4f;
            if (p.slide > 0) {
                goal = 12.3f;
                rate = 14;
                if (norm == 0) { dx = s; dz = -c; }
            }
            if (!p.grounded && norm > 0 && p.speed > goal && dx * p.vx + dz * p.vz > goal)
                goal = min(16, max(goal, p.speed - 6 * dt));
            float ax = dx * goal - p.vx, az = dz * goal - p.vz;
            float f = min(1, rate * dt / max(.001f, (float)hypot(ax, az)));
            p.vx += ax * f;
            p.vz += az * f;
        }

        float startX = p.x, startZ = p.z;
        move(p.vx * dt, true);
        move(p.vz * dt, false);
        if(prison && (p.dash>0 || p.slide>0) && p.vx*p.vx+p.vz*p.vz<1f) {
            // A head-on impact releases movement next tick. Glancing impacts
            // retain the tangential impulse, including a curved dash.
            p.dash=p.slide=0;
        }
        float distance = p.dist(startX, startZ);
        if (p.pull > 0 && distance < .002f && abs(p.vy) < .05f) p.pull = 0;
        p.speed = distance / dt;
        p.travel += distance;
        p.stride += distance * 1.36f;
        p.bank = approach(p.bank, side, dt * 8);

        float floor = maze.floorAt(p.x,p.z,RADIUS,p.y);
        float ceiling = terrain==null?Float.POSITIVE_INFINITY:terrain.roof(p.x,p.z,RADIUS,p.y);
        if(terrain!=null && p.grounded && p.vy<=0 && abs(floor-p.y)<=Terrain.STEP_UP)p.y=floor;
        roof = maze.lowRoof(p.x, p.z, RADIUS);
        if (p.pull <= 0 && p.dash <= 0) p.vy -= GRAVITY * dt;
        p.y += p.vy * dt;
        if (roof) {
            p.low = true;
            if (p.y > CEILING - p.height()) {
                p.y = CEILING - p.height();
                p.vy = min(0, p.vy);
            }
        }
        if (prison && p.y>min(ceiling,8.24f)-p.height()) {
            p.y=min(ceiling,8.24f)-p.height();
            p.vy=min(0,p.vy);
        }
        if (p.y <= floor + .001f && p.vy <= 0) {
            if (!p.grounded && p.vy < -5) {
                p.landSpeed=-p.vy;
                p.landing = prison?.145f:.19f;
                run.sound(LAND);
            }
            p.y = floor;
            p.vy = 0;
            p.grounded = true;
        } else p.grounded = false;
        boolean pad = maze.at(p.x, p.z) == '^';
        if (pad && !p.onPad && p.grounded && p.y < .01f) {
            p.vy = 16.6f;
            p.onPad = true;
            p.grounded = false;
            p.slide = p.coyote = 0;
            run.sound(BOOST);
        }
        if (!pad) p.onPad = false;
        if (p.grounded && !p.low && p.pull <= 0 && p.dash <= 0) {
            p.sinceFoot += distance;
            if (p.sinceFoot > 2.30f) {
                p.sinceFoot -= 2.30f;
                run.sound(FOOT);
            }
        }
        p.eye = approach(p.eye, p.low ? CROUCH : EYE, dt * 10f);
        if (roof) p.eye = min(p.eye, CEILING - p.y - .09f);
    }

    private void pull() {
        float dx = p.pullX - p.x, dz = p.pullZ - p.z;
        boolean high = p.pullY > 2.7f;
        float dy = high ? p.pullY - .55f - p.y : -p.y * .65f;
        if(run.chainMoves!=null && run.chainMoves.liftHook) {
            // Climb a low lip under tension. Each tick still passes through
            // the normal floor and ceiling tests, even at point blank range.
            float rise=(1.48f-p.y)*max(1f,p.dist(p.pullX,p.pullZ)/2.8f);
            dy=max(dy,rise);
        }
        float d = (float)sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 1.06f || (!high && p.dist(p.pullX, p.pullZ) < 1.05f)) {
            p.pull = 0;
            p.vx *= .48f;
            p.vz *= .48f;
            p.vy = high ? 4.9f : max(0, p.vy);
            p.overdrive = .38f;
        } else {
            float v = 34 / d;
            p.vx = dx * v;
            p.vz = dz * v;
            p.vy = dy * v;
        }
    }

    private boolean clear(float x, float z) {
        if (x < CELL + RADIUS || z < CELL + RADIUS
                || x > (maze.width - 1) * CELL - RADIUS || z > (maze.depth - 1) * CELL - RADIUS) return false;
        float step=maze.terrain!=null && p.grounded ? Terrain.STEP_UP:.003f;
        if(maze.floorAt(x,z,RADIUS,p.y)>p.y+step)return false;
        if(maze.terrain!=null && p.y+p.height()>maze.terrain.roof(x,z,RADIUS,p.y)+.002f)return false;
        return p.y + p.height() <= CEILING || !maze.lowRoof(x, z, RADIUS);
    }

    // Axis separation keeps tangential momentum when brushing a wall. Resolve the
    // last fraction of a tick to avoid a visible gap at high dash speeds.
    private void move(float amount, boolean xAxis) {
        if (abs(amount) < 1e-7f) return;
        float x = p.x + (xAxis ? amount : 0);
        float z = p.z + (xAxis ? 0 : amount);
        // The final braking steps still splinter boards at high speed. This
        // gives no extra movement, enemy damage or invulnerability.
        boolean carry=run.chainMoves!=null && run.ticks<=run.chainMoves.dashThrough
                && abs(amount)>14.5f*Run.STEP;
        if (p.powered() || p.dash > 0 || carry)
            run.breakGate(tile(x + (xAxis ? copySign(RADIUS, amount) : 0)),
                    tile(z + (xAxis ? 0 : copySign(RADIUS, amount))));
        if (clear(x, z)) {
            p.x = x;
            p.z = z;
            return;
        }
        float good = 0, bad = amount;
        for (int i = 0; i < 8; i++) {
            float mid = (good + bad) * .5f;
            if (clear(p.x + (xAxis ? mid : 0), p.z + (xAxis ? 0 : mid))) good = mid;
            else bad = mid;
        }
        if (xAxis) { p.x += good; p.vx = 0; }
        else { p.z += good; p.vz = 0; }
    }
}
