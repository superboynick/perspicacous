package bell.game;

import static bell.game.Cue.Kind.*;
import static bell.game.Maze.*;
import static java.lang.Math.*;

final class Pursuit {
    private final Run run;
    private final Maze maze;
    private final Runner p;

    Pursuit(Run run) {
        this.run = run;
        maze = run.maze;
        p = run.player;
    }

    void step(float dt) {
        for (Shade s : run.shades) {
            s.age += dt;
            if (!s.alive()) {
                s.sleep -= dt;
                if (s.hunter && s.sleep <= 0 && p.dist(s.spawnX, s.spawnZ) > 10) {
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
            float dist = p.dist(s.x, s.z);
            if ((p.powered() || p.dash > 0) && dist < (p.powered() ? 3.1f : 1.64f)
                    && p.y < 2.3f && clearSight(s)) {
                run.strike(s, 4);
                run.cue(PARRY, s.x, s.eye(), s.z);
                continue;
            }
            if (s.stun > 0) continue;
            if (s.hunter) hunt(s, dist, dt);
            else watch(s, dist, dt);
        }
        for (int i = run.bolts.size() - 1; i >= 0; i--) {
            Shade.Bolt b = run.bolts.get(i);
            b.ttl -= dt;
            b.x += b.dx * dt; b.y += b.dy * dt; b.z += b.dz * dt;
            char cell = maze.at(b.x, b.z);
            if (b.ttl <= 0 || b.y <= top(cell) || cell == 'c' && b.y >= CEILING) {
                run.bolts.remove(i);
            } else if (abs(p.y + p.height() * .5f - b.y) < p.height() * .5f + .2f
                    && p.dist(b.x, b.z) < .62f) {
                run.damage(b.x - b.dx, b.z - b.dz);
                run.bolts.remove(i);
            }
        }
    }

    private boolean clearSight(Shade s) {
        return maze.visible(s.x, s.eye(), s.z, p.x, p.eyeY(), p.z);
    }

    private void watch(Shade s, float distance, float dt) {
        s.yaw = (float)atan2(p.x - s.x, s.z - p.z);
        if (s.windup > 0) {
            s.windup -= dt;
            if (s.windup <= 0) {
                Shade.Bolt b = new Shade.Bolt();
                b.x = s.x; b.y = s.eye(); b.z = s.z;
                float dx = s.aimX - b.x, dy = s.aimY - b.y, dz = s.aimZ - b.z;
                float v = (14 + run.stage.ordinal()) / max(.01f, (float)sqrt(dx*dx + dy*dy + dz*dz));
                b.dx = dx * v; b.dy = dy * v; b.dz = dz * v;
                run.bolts.add(b);
                run.cue(STRIKE, s.x, s.eye(), s.z);
                s.cooldown = 1.22f;
            }
        } else if (s.cooldown <= 0 && distance < 32 && clearSight(s)) {
            s.aimX = p.x + p.vx * .24f;
            s.aimY = p.eyeY() - .12f;
            s.aimZ = p.z + p.vz * .24f;
            s.windup = .53f;
        }
    }

    private void hunt(Shade s, float distance, float dt) {
        if (s.windup > 0) {
            s.windup -= dt;
            if (s.windup <= 0) {
                if (distance < 2.75f && p.y < 1.8f && clearSight(s)) run.damage(s.x, s.z);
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
        if (sees && distance < 2.2f && s.cooldown <= 0 && p.y < 1.8f) {
            s.windup = .32f;
            return;
        }
        if (distance < 1.05f && sees) return;
        float tx = p.x, tz = p.z;
        int here = run.nav.index(s.x, s.z);
        // Move to cell centres around blind corners. A thicker line test keeps
        // the shoulders clear when the player is visible through a narrow gap.
        if (!sees || !corridor(s.x, s.z, p.x, p.z)) {
            int next = run.nav.next(here);
            if (next < 0) return;
            tx = center(next % maze.width); tz = center(next / maze.width);
            if (!corridor(s.x, s.z, tx, tz)) {
                tx = center(here % maze.width);
                tz = center(here / maze.width);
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
        if (clear(s.x + dx * v, s.z)) s.x += dx * v;
        if (clear(s.x, s.z + dz * v)) s.z += dz * v;
        if (maze.hunters.size() > 1) separate(s, startX, startZ, distanceLimit);
    }

    /** Keep a little room behind the nearest hunter. Leave the leader in
     * front, freeze wind-ups, and never exceed the normal stride or slide
     * a threat closer to the player. */
    private void separate(Shade s, float startX, float startZ, float stride) {
        final float space = .78f;
        for (Shade lead : run.shades) {
            if (lead == s || !lead.hunter || !lead.alive()) continue;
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
            if (clear(x, z) && p.dist(x, z) >= p.dist(s.x, s.z)) {
                s.x = x; s.z = z;
            }
        }
    }

    private boolean corridor(float x, float z, float tx, float tz) {
        for (float f = .125f; f <= 1; f += .125f)
            if (!clear(x + f * (tx - x), z + f * (tz - z))) return false;
        return true;
    }

    private boolean clear(float x, float z) {
        return maze.floorAt(x, z, .36f) < .1f && !maze.lowRoof(x, z, .36f);
    }
}
