package bell;

import bell.breakline.Breakline;
import bell.breakline.TwinSightPort;
import bell.game.Aim;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Shade;
import bell.ui.Canvas;
import bell.ui.TwinSightMap;
import bell.whiteout.TwinSight;
import bell.whiteout.Whiteout;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector3;

import static bell.Session.*;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static java.lang.Math.*;

/** Draw one lane. Canvas and camera must both refer to this lane's framebuffer. */
public final class TwinHud {
    private final Vector3 projected = new Vector3();
    private final TwinSight snow = new TwinSight();
    private final TwinSightMap[] charts = new TwinSightMap[2];
    private final String[] tags = {"P1", "P2"};
    private final Session[] lanes = new Session[2];
    private final double[] previous = new double[2];
    private final float[] reach = new float[2], power = new float[2];
    private Canvas c;
    private Session game;
    private Runner p;
    private PerspectiveCamera eye;
    private boolean zh;
    private int team;
    private float u, aim, reserved, bottom;
    private boolean mini;

    /** Fraction of this pane reserved for the shared playback controls.
     * Does not change the camera projection, aiming point or Tab map. */
    void inset(float fraction) { reserved = max(0, min(.25f, fraction)); }

    /** A seek places the hands directly in their recorded pose. */
    void reset() { lanes[0] = lanes[1] = null; }

    private static int color(int side) { return side == 0 ? ICE : GOLD; }
    private String t(String en, String cn) { return zh ? cn : en; }

    private void layout(Canvas canvas, Session session, int side, boolean chinese) {
        if (c != canvas) {
            c = canvas;
            charts[0] = new TwinSightMap(c);
            charts[1] = new TwinSightMap(c);
        }
        game = session;
        p = game.player;
        team = color(side);
        zh = chinese;
        // Two 4:3 windows side by side can be very tall. A horizontal split
        // can be over four times as wide as it is tall. Scale the type and
        // aiming marks separately, then reserve the centre for the world.
        float size = min(c.span / 804, c.height / 534);
        u = min(c.atLeastPixels(size, .58f), min(c.span / 550, c.height / 320));
        aim = min(c.atLeastPixels(.76f * u, .55f), 1.3f * u);
        bottom = c.bottom - c.height*reserved;
        mini = game.mode == BELL && bottom - 450 > 122*u + min(134*u, .217f*c.height);
    }

    public void draw(Canvas c, Session game, Session other, PerspectiveCamera camera,
                     int side, boolean zh, double time, double delay, double otherDelay, String tag) {
        layout(c, game, side, zh);
        eye = camera;
        tags[side] = tag;
        if (game.bell != null) tether(side, time);
        lanes[side] = game;
        if (game.other instanceof Whiteout w) snow.update(w, eye.fieldOfView, c.span / c.height);
        if (!game.ended()) {
            navigate();
            reticle();
        }
        clock(tag, time, other, delay, otherDelay);
        objectives();
        resources(side);
    }

    // The final target and finish can share a tick. Preserve full precision
    // at the line, and round each racer's adjusted clock before subtracting.
    private static long splitMillis(Session s, int number, double delay) {
        float stamp = s.trace.splits.get(number - 1).time();
        double when = s.state() == Run.State.CLEARED && stamp == (float)s.time() ? s.time() : stamp;
        return round((when + delay) * 1000);
    }

    static double splitGap(Session a, Session b, double delayA, double delayB) {
        if (b == null || a.key() != b.key()) return Double.NaN;
        int count = min(a.trace.splits.size(), b.trace.splits.size());
        if (count == 0) return Double.NaN;
        return (splitMillis(a, count, delayA) - splitMillis(b, count, delayB)) / 1000.0;
    }

    private void clock(String tag, double time, Session rival, double delay, double otherDelay) {
        float x = c.left + 15*u, y = c.top + 14*u;
        float id = (tag.length() > 2 ? 87 : 54) * u;
        c.slash(x, y, id + 218*u, 50*u, 11*u, BLACK, .95f);
        c.slash(x, y, id, 50*u, 11*u, team, 1);
        c.text(LABEL, tag, x + id*.5f + 5*u, y + 25*u, 24*u, BLACK, MID, id - 14*u);
        c.text(MONO, Catalog.time(time), x + id + 110*u, y + 24*u, 26*u, WHITE, MID, 188*u);
        c.slash(x + id + 211*u, y, 7*u, 50*u, 11*u, team, 1);
        double gap = splitGap(game, rival, delay, otherDelay);
        if (!Double.isFinite(gap)) return;
        int count = min(game.trace.splits.size(), rival.trace.splits.size());
        int ink = gap < 0 ? MINT : gap > 0 ? 0xff8064 : WHITE;
        y += 53*u;
        c.slash(x, y, 163*u, 33*u, 7*u, BLACK, .92f);
        c.text(LABEL, "#" + Catalog.number(count), x + 29*u, y + 16*u, 17*u, team, MID, 39*u);
        c.text(MONO, Catalog.diff(gap), x + 153*u, y + 16*u, 19*u, ink, RIGHT, 99*u);
    }

    private void objectives() {
        int total;
        String name;
        int ink = WHITE;
        if (game.bell != null) {
            total = game.bell.taken.length;
            boolean exit = game.bell.open();
            name = exit ? t("BELL", "钟门") : t("SEALS", "封印");
            ink = exit ? GOLD : ICE;
        } else if (game.other instanceof Whiteout w) {
            total = w.total();
            name = w.open() ? t("EXIT", "救援门") : t("DRONES", "无人机");
            if (w.open()) ink = MINT;
        } else {
            total = ((Breakline)game.other).gateCount();
            name = t("GATES", "计时门");
            ink = GOLD;
        }
        int n = game.trace.splits.size();
        float x = c.right - 209*u, y = c.top + 14*u;
        c.slash(x, y, 183*u, 50*u, 11*u, BLACK, .93f);
        c.text(LABEL, name, x + 51*u, y + 21*u, 20*u, ink, MID, 76*u);
        c.text(MONO, n + "/" + total, x + 176*u, y + 20*u, 23*u, WHITE, RIGHT, 82*u);
        float cell = 166*u / total;
        for (int i = 0; i < total; i++)
            c.slash(x + 10*u + cell*i, y + 40*u, cell - 2*u, 5*u, u,
                    i < n ? (p.hit > .1f ? WHITE : team) : 0x625f70, 1);
    }

    private static float clipped(float value) { return max(0, min(1, value)); }

    private void resources(int side) {
        float x = c.left + 14*u, y = bottom - 59*u;
        float charge = game.mode == BELL ? 1 - p.dashCooldown / p.dashPeriod : p.charge;
        boolean spring = game.other instanceof Whiteout w && snow.spring(w);
        String ability = switch (game.mode) {
            case BELL -> t("DASH", "冲刺");
            case SNOW -> spring ? t("PINE KICK", "树跃") : t("JET", "喷射");
            default -> t("BURST", "突进");
        };
        boolean primed = spring || p.dashCooldown <= 0 && (game.mode != PORT || p.charge >= .5f);
        c.slash(x, y, 222*u, 45*u, 10*u, BLACK, .94f);
        c.slash(x, y, 77*u, 45*u, 10*u, team, 1);
        c.text(MONO, Integer.toString(round(p.speed)), x + 44*u, y + 22*u, 28*u, BLACK, MID, 62*u);
        c.text(LABEL, "M/S", x + 92*u, y + 23*u, 16*u, WHITE, LEFT, 37*u);
        c.text(LABEL, ability, x + 179*u, y + 17*u, 17*u, primed ? WHITE : MUTED, MID, 82*u);
        c.slash(x + 136*u, y + 31*u, 78*u, 7*u, 2*u, 0x625f70, 1);
        c.slash(x + 136*u, y + 31*u, 78*u*clipped(spring ? 1 : charge), 7*u, 2*u, primed ? team : MUTED, 1);
        if (game.mode == PORT) c.slash(x + 173*u, y + 30*u, 4*u, 9*u, 2*u, BLACK, 1);
        else {
            for (int i = 0; i < 3; i++) {
                float left = x + (11 + i*36)*u;
                c.slash(left, y - 21*u, 35*u, 18*u, 4*u, BLACK, .95f);
                int hp = i >= p.hearts ? 0x554455 : p.hurt > .27f ? WHITE : RED;
                c.slash(left + 4*u, y - 17*u, 27*u, 10*u, 2*u, hp, 1);
            }
        }

        if (mini) {
            float size = min(134*u, .217f*c.height);
            charts[side].draw(game, null, team, x + 16*u, y - size - 39*u, size, size, false);
        }

        String item;
        int ink = WHITE;
        float meter = -1;
        if (game.other instanceof Whiteout w) {
            item = snow.equipment(w, zh);
            ink = snow.outgoing() ? GOLD : WHITE;
            meter = snow.refill(w);
        } else if (game.other instanceof Breakline b) {
            item = TwinSightPort.next(b, zh);
            ink = GOLD;
        } else {
            item = p.powered() ? t("DEMON", "化魔") + "   " + (int)ceil(p.demon) + "s"
                    : p.charge >= 1 ? t("TRANSFORM", "可以化魔") : t("DEMON", "化魔");
            meter = p.powered() ? p.demon / Run.DEMON_TIME : p.charge;
            if (p.powered() || p.charge >= 1) ink = 0xff8650;
        }
        x = c.right - 207*u;
        c.slash(x, y, 183*u, 45*u, 10*u, BLACK, .94f);
        c.slash(x + 177*u, y, 6*u, 45*u, 10*u, team, 1);
        c.text(LABEL, item, x + 94*u, y + (meter >= 0 ? 17 : 22)*u, 21*u, ink, MID, 148*u);
        if (meter >= 0) {
            c.slash(x + 16*u, y + 33*u, 150*u, 6*u, 2*u, 0x625f70, 1);
            c.slash(x + 16*u, y + 33*u, 150*u*clipped(meter), 6*u, 2*u,
                    game.mode == BELL ? 0xff7540 : ICE, 1);
        }
    }

    private void reticle() {
        boolean fire = game.bell != null ? p.gun <= 0 && game.bell.aim(false) != null
                : game.mode == SNOW && snow.canShoot();
        Aim.Hint hint = game.bell == null ? Aim.Hint.NONE : Aim.hint(game.bell);
        boolean toss = game.mode == SNOW ? snow.canThrow()
                : hint == Aim.Hint.HOOK || hint == Aim.Hint.BREAK_OR_HOOK;
        float width = c.atLeastPixels(2.5f*aim, 1.2f), border = c.atLeastPixels(6*aim, 3.1f);
        float gap = game.mode == PORT ? 4*aim : 7*aim;
        for (int i = 0; i < 4; i++) {
            float dx = i == 0 ? 1 : i == 1 ? -1 : 0;
            float dy = i == 2 ? 1 : i == 3 ? -1 : 0;
            if (fire) {
                wedge(dx, dy, 3, 18, 7, BLACK);
                wedge(dx, dy, 5, 15, 4, ICE);
            } else {
                float x = 800 + dx*gap, y = 450 + dy*gap;
                c.line(x, y, x + dx*gap, y + dy*gap, border, BLACK, .94f);
                c.line(x, y, x + dx*gap, y + dy*gap, width, WHITE, 1);
            }
            if (p.hit > 0 && game.mode != PORT) {
                float a = (i < 2 ? 1 : -1)*aim, b = (i % 2 == 0 ? 1 : -1)*aim;
                float x = 800 + a*12, y = 450 + b*12;
                c.line(x, y, x + a*9, y + b*9, border, BLACK, 1);
                c.line(x, y, x + a*9, y + b*9, width, GOLD, 1);
            }
        }
        c.diamond(800, 450, c.atLeastPixels(4*aim, 2.25f), BLACK, 1);
        c.diamond(800, 450, c.atLeastPixels(2*aim, 1.2f), fire ? ICE : WHITE, 1);
        if (toss) for (int s = -1; s <= 1; s += 2) {
            c.arrow(800 + 29*s*aim, 450, 10*aim, s < 0, BLACK);
            c.arrow(800 + 29*s*aim, 450, 6*aim, s < 0, GOLD);
        }
        if (hint == Aim.Hint.JUMP || game.other instanceof Whiteout w && snow.slide(w)) {
            boolean jump = hint == Aim.Hint.JUMP;
            // Keep the hint above the tool. The countdown and the hidden
            // target compass can both be active during the first slide.
            c.slash(c.right - 165*u, bottom - 95*u, 101*u, 32*u, 7*u, BLACK, .9f);
            c.text(LABEL, jump ? t("JUMP", "跳跃") : t("SLIDE", "滑铲"),
                    c.right - 111*u, bottom - 79*u, 18*u, GOLD, MID, 88*u);
        }
        if (game.mode == SNOW && snow.danger() > 0)
            warn(snow.side(), snow.down(), snow.danger());
        else if (game.bell != null) hunter();
    }

    private void wedge(float dx, float dy, float near, float far, float width, int rgb) {
        float x = 800 + dx*far*aim, y = 450 + dy*far*aim;
        c.tri(800 + dx*near*aim, 450 + dy*near*aim, x + dy*width*aim, y - dx*width*aim,
                x - dy*width*aim, y + dx*width*aim, rgb, 1);
    }

    private void hunter() {
        if (p.powered()) return;
        float distance = 13.5f;
        Shade threat = null;
        for (Shade enemy : game.bell.shades) {
            if (!enemy.hunter || !enemy.alive() || enemy.alert <= 0) continue;
            float d = p.dist(enemy.x, enemy.z);
            if (d < distance && game.bell.maze.visible(enemy.x, enemy.eye(), enemy.z, p.x, p.eyeY(), p.z)) {
                threat = enemy;
                distance = d;
            }
        }
        if (threat != null) {
            double angle = atan2(threat.x - p.x, p.z - threat.z) - p.yaw;
            warn((float)sin(angle), (float)-cos(angle), 1 - distance/14);
        }
    }

    private void warn(float dx, float dy, float urgency) {
        float radius = min(115*aim, c.height*.20f) * (1 - .25f*urgency);
        for (int i = 0; i < 2; i++) {
            float x = 800 + dx*radius, y = 450 + dy*radius;
            chevron(x, y, dx, dy, 14*aim, i == 1 && urgency > .8f ? WHITE : RED);
            radius += (22 - 7*urgency)*aim;
        }
    }

    private void chevron(float x, float y, float dx, float dy, float size, int rgb) {
        for (int pass = 0; pass < 2; pass++) {
            float w = pass == 0 ? c.atLeastPixels(.74f*size, 4) : c.atLeastPixels(.36f*size, 1.8f);
            for (int s = -1; s <= 1; s += 2) {
                float tx = x - dx*size*.66f + dy*size*s, ty = y - dy*size*.66f - dx*size*s;
                c.line(x, y, tx, ty, w, pass == 0 ? BLACK : rgb, 1);
            }
        }
    }

    private boolean project(float x, float y, float z) {
        if (projected.set(x, y, z).sub(eye.position).dot(eye.direction) < .08f) return false;
        projected.set(x, y, z).prj(eye.combined);
        projected.x = 800 + projected.x*c.span*.5f;
        projected.y = 450 - projected.y*c.height*.5f;
        return true;
    }

    /** Match the gauntlet's independent 66-degree camera. The broad view
     * keeps a centred hand while the portrait view compresses it. Use the
     * same reach and transformation easing as SceneRenderer during launch. */
    private void tether(int side, double time) {
        double dt = time - previous[side];
        previous[side] = time;
        float grasp = p.pull > 0 ? 1 : 0, mask = p.powered() ? 1 : 0;
        if (game != lanes[side] || dt < 0 || dt > .25) {
            reach[side] = grasp;
            power[side] = mask;
        } else {
            reach[side] += (grasp - reach[side]) * (1 - exp(-23*dt));
            power[side] += (mask - power[side]) * (1 - exp(-15*dt));
        }
        if (p.pull <= 0 || !project(p.pullX, p.pullY, p.pullZ)) return;
        float rest = (1 - reach[side]) * (1 - reach[side]);
        float guard = rest * power[side];
        float closed = rest * (1 - power[side]) * (1 - power[side]);
        // Palm emblem centres in metres, omitting the tiny stride sway.
        float depth = .4617f - .134f*closed - .025f*guard;
        float lens = .5f / ((float)tan(toRadians(33))*depth);
        float x = 800 - min(c.height, c.span/1.55f)*lens*(.1946f + .115f*closed + .010f*guard);
        float y = 450 + c.height*lens*(.1192f + .309f*closed + .092f*guard);
        c.line(x, y, projected.x, projected.y, c.atLeastPixels(5*aim, 3), BLACK, .9f);
        c.line(x, y, projected.x, projected.y, c.atLeastPixels(2*aim, 1.2f), GOLD, 1);
    }

    private void navigate() {
        Run run = game.bell;
        if (run != null) {
            Maze.Point goal = run.nav.nearest(run);
            if (goal == null) return;
            int next = run.nav.hint(goal, p);
            boolean turn = next >= 0 && next != run.nav.index(goal.x(), goal.z());
            int ink = run.open() ? GOLD : ICE;
            if (turn) marker(Maze.center(next % run.maze.width), run.nav.hintY(next),
                    Maze.center(next / run.maze.width), ink, true, true);
            else marker(goal.x(), 3.15f, goal.z(), ink, true, false);
        } else {
            boolean first = true;
            for (Alternative.Marker m : game.other.guideMarkers()) {
                if (m.bearingOnly()) bearing(m);
                else marker(m.x(), m.y(), m.z(), m.rgb(), first, false);
                first = false;
            }
        }
    }

    /** Occluded targets get only an azimuth on a compass, never an aim point. */
    private void bearing(Alternative.Marker m) {
        double angle = IEEEremainder(atan2(m.x() - p.x, p.z - m.z()) - p.yaw, 2*PI);
        double half = atan(tan(toRadians(eye.fieldOfView*.5))*c.span/c.height);
        float y = bottom - (c.span > 716*u ? 37 : 85)*u;
        c.slash(800 - 103*u, y - 12*u, 200*u, 24*u, 6*u, BLACK, .87f);
        c.rect(800 - 80*u, y - u, 160*u, 2*u, MUTED);
        for (int f = -1; f <= 1; f++) c.rect(800 + (80*f - 1)*u, y - 6*u, 2*u, 12*u, WHITE);
        if (abs(angle) >= half) c.arrow(800 + (angle >= 0 ? 83 : -83)*u, y, 10*u, angle >= 0, m.rgb());
        else {
            float x = 800 + 80*u*(float)(angle/half);
            c.diamond(x, y, 11*u, BLACK, 1);
            c.diamond(x, y, 9*u, m.rgb(), 1);
            c.diamond(x, y, 4*u, BLACK, 1);
        }
    }

    private void marker(float x, float y, float z, int ink, boolean first, boolean turn) {
        boolean front = project(x, y, z);
        float px = projected.x, py = projected.y, dist = p.dist(x, z);
        boolean outside = !front || px < c.left + 36*u || px > c.right - 36*u;
        float lower = max(450 + 54*u, bottom - 95*u);
        if (outside || py < c.top + 104*u || py > lower) {
            if (!first) return;
            double angle = IEEEremainder(atan2(x - p.x, p.z - z) - p.yaw, 2*PI);
            if (game.mode == PORT && front && py < c.top + 104*u && dist < 6 && abs(angle) < PI*.5) return;
            if (front && abs(angle) < .36 && dist < 10 && abs(p.pitch) < .5f) return;
            // A target straight ahead in the maze can fall behind the
            // camera when looking at the floor or sky. Keep the turn
            // indicator vertical in that case.
            if (!front && abs(angle) < .3) {
                boolean up = atan2(y - eye.position.y, dist) > p.pitch;
                chevron(800, up ? c.top + 83*u : lower + 11*u, 0, up ? -1 : 1, 14*u, ink);
            } else if (outside) {
                boolean right = angle >= 0;
                chevron(right ? c.right - 22*u : c.left + 22*u, 450, right ? 1 : -1, 0, 14*u, ink);
            } else {
                boolean up = py < c.top + 104*u;
                float bound = min(.16f*c.span, c.span*.5f - 204*u);
                float sx = max(800 - bound, min(800 + bound, px));
                chevron(sx, up ? c.top + 83*u : lower + 11*u, 0, up ? -1 : 1, 14*u, ink);
            }
            return;
        }
        if (hypot(px - 800, py - 450) < 43*aim) py = 450 - 47*aim;
        if (mini && px < c.left + 186*u)
            py = min(py, bottom - 121*u - min(134*u, .217f*c.height));
        if (turn) {
            c.diamond(px, py, 12*u, BLACK, .92f);
            c.diamond(px, py, 9*u, ink, 1);
            c.diamond(px, py, 4*u, BLACK, 1);
        } else {
            c.tri(px - 11*u, py - 10*u, px + 11*u, py - 10*u, px, py + 4*u, BLACK, .95f);
            c.tri(px - 7*u, py - 8*u, px + 7*u, py - 8*u, px, py + u, ink, 1);
            if (first && dist > 6 && py > c.top + 137*u && abs(py - 450) > 40*aim) {
                c.slash(px - 34*u, py - 38*u, 62*u, 25*u, 6*u, BLACK, .87f);
                c.text(LABEL, round(dist) + " M", px, py - 26*u, 15*u, ink, MID, 49*u);
            }
        }
    }

    /** North-up, true terrain and live traces. The two screens have independent starts. */
    public void map(Canvas c, Session game, Session other, int side, boolean zh) {
        layout(c, game, side, zh);
        int rival = color(1 - side);
        c.background(game.mode);
        c.fill(BLACK, .86f);
        c.grain(WHITE, .045f);
        float pad = 32*u;
        float left = c.left + pad, right = c.right - pad;
        boolean wide = c.span > c.height*2;
        float mapW = wide ? min(c.height*1.35f, c.span - 426*u) : c.span - 2*pad;
        float mapH = wide ? c.height - 2*pad : c.height - 178*u;
        float x = 800 - (mapW + (wide ? 308*u : 0))*.5f;
        float y = 450 - mapH*.5f;
        charts[side].draw(game, other, rival, x, y, mapW, mapH, true);
        for (int end = 0; end < 2; end++) {
            float sx = end == 0 ? x - 9*u : x + mapW + 9*u;
            float sy = end == 0 ? y - 9*u : y + mapH + 9*u;
            float dir = end == 0 ? 1 : -1;
            c.line(sx, sy, sx + dir*42*u, sy, 4*u, team, 1);
            c.line(sx, sy, sx, sy + dir*23*u, 4*u, team, 1);
        }

        if (wide) {
            left = x + mapW + 45*u;
            right = left + 258*u;
        }
        float top = wide ? 450 - 120*u : c.top + 20*u;
        c.slash(left, top, 79*u, 43*u, 10*u, team, 1);
        String tag = lanes[side] == game ? tags[side] : "P" + (side + 1);
        c.text(LABEL, tag, left + 44*u, top + 21*u, 25*u, BLACK, MID, 66*u);
        c.text(LABEL, game.title(zh), left + 105*u, top + 21*u, 23*u, WHITE, LEFT, right-left-106*u);

        float w = wide ? right - left : (right - left)/4;
        for (int i = 0; i < 4; i++) {
            float px = left + (wide ? 16*u : w*i + 10*u);
            float py = wide ? top + (82 + 46*i)*u : c.bottom - 43*u;
            String label;
            if (i == 0) {
                c.tri(px, py - 11*u, px - 8*u, py + 8*u, px + 8*u, py + 8*u, WHITE, 1);
                label = t("HERE", "位置");
            } else if (i == 1) {
                c.line(px - 10*u, py, px + 9*u, py, 5*u, rival, 1);
                c.diamond(px + 7*u, py, 7*u, rival, 1);
                label = t("RIVAL", "对手");
            } else if (i == 2) {
                c.diamond(px, py, 9*u, game.mode == BELL ? MINT : game.mode == SNOW ? RED : GOLD, 1);
                label = switch (game.mode) {
                    case BELL -> t("SEALS", "封印");
                    case SNOW -> t("DRONES", "无人机");
                    default -> t("GATES", "计时门");
                };
            } else if (game.mode == PORT) {
                c.slash(px - 10*u, py - 4*u, 16*u, 8*u, 4*u, ICE, 1);
                label = t("RAIL", "磁轨");
            } else {
                c.circle(px, py, 9*u, 4*u, game.mode == BELL ? GOLD : MINT, 1);
                label = game.mode == BELL ? t("BELL", "钟门") : t("EXIT", "救援门");
            }
            c.text(LABEL, label, px + 24*u, py, 19*u, WHITE, LEFT, w - 38*u);
        }
    }
}
