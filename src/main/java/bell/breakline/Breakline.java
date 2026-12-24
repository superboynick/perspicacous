package bell.breakline;

import bell.Alternative;
import bell.game.Commands;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Trace;
import bell.render.InkMesh;
import bell.render.Palette;

import java.util.function.Consumer;

import static bell.breakline.Course.*;
import static bell.breakline.Course.Kind.*;
import static bell.game.Cue.Kind.*;
import static java.lang.Math.*;

/**
 * An open-air time trial. The road is made of sloped surfaces at independent
 * heights. Rails constrain motion to a line, walls turn a jump into a run,
 * and the pace craft crosses each gate on the course's S schedule.
 */
public final class Breakline extends Alternative {
    public static final int COUNT = 6;
    static final int YELLOW = 0xffd024, CYAN = 0x43edff, DANGER = 0xff472b;
    static final float CRUISE = 12.3f, GRAVITY = 28, COST = .5f;
    private static final float DECK_MARGIN = .23f, STEP_HEIGHT = .68f, JUMP_SPEED = 10.65f;
    final Course course;
    private final Harbor harbor;
    private final SprintGloves gloves = new SprintGloves();

    public int gates, falls, resets, jumps, dashes, rides, walls, slides, launches;
    private Leg attached;
    private float attachmentTime, lockout, boostLock, lastStride;
    private float resetFlash, splitFlash, paceWarning, slidePose, airPose, wallPose;
    private boolean lastSlide, lastMouse, wasBehind;
    private boolean legacyJumps, heldTakeoff;
    private boolean shortcuts;
    private int ridingLeg;

    public Breakline(int index) {
        super(index);
        course = Course.build(index);
        harbor = new Harbor(course);
        spawn();
        player.charge = 1;
        markGate();
    }

    @Override public String title(boolean zh) { return zh ? course.nameZh : course.name; }
    @Override public String story(boolean zh) { return zh ? course.storyZh : course.story; }
    @Override public int target() { return course.target; }
    @Override public Palette palette() { return course.colors; }
    @Override public float width() { return course.width; }
    @Override public float depth() { return course.depth; }
    public int gateCount() { return course.legs.size(); }
    boolean hasPaceCraft() { return !shortcuts; }
    public boolean grinding() { return attached != null && attached.kind == RAIL; }
    public boolean wallRunning() { return attached != null && attached.kind == WALL; }

    /** Keep recordings made before held jumps could carry across a yellow edge. */
    public void useLegacyJumps() { legacyJumps = true; }

    /** Optional online rule. Only a gate actually crossed can become a recovery point. */
    public void allowShortcuts() {
        shortcuts = true;
        selectLeg();
    }

    private int legIndex() { return shortcuts ? ridingLeg : min(gates, gateCount() - 1); }
    private Leg leg() { return course.legs.get(legIndex()); }

    /** Match the rider to a three-dimensional segment, not the last checkpoint.
     * At an overpass both roads can have the same projected centre line. */
    private void selectLeg() {
        if (!shortcuts || attached != null) return;
        Runner p = player;
        int best = min(gates, gateCount() - 1);
        float distance = Float.POSITIVE_INFINITY;
        for (int i = 0; i < gateCount(); i++) {
            Leg candidate = course.legs.get(i);
            float u = max(0, min(candidate.length, candidate.along(p.x, p.z)));
            float height = switch (candidate.kind) {
                case RAIL -> candidate.railHeight(u);
                case LIFT, GAP -> u < candidate.entry ? candidate.a.y()
                        : u > candidate.exit ? candidate.b.y() : candidate.y(u);
                default -> candidate.y(u);
            };
            float dx = p.x - candidate.x(u, 0), dz = p.z - candidate.z(u, 0);
            float dy = p.y - height;
            float score = dx * dx + dz * dz + dy * dy * (dy < -1 ? 4 : 1);
            if (score < distance || score == distance && i == gates) {
                best = i;
                distance = score;
            }
        }
        if (ridingLeg != best) {
            ridingLeg = best;
            heldTakeoff = false;
            markGate();
        }
    }
    private static float decay(float t, float dt) { return max(0, t - dt); }
    private static float approach(float value, float goal, float amount) {
        return value + max(-amount, min(amount, goal - value));
    }

    private void spawn() {
        Runner p = player;
        ridingLeg = min(gates, gateCount() - 1);
        Leg leg = leg();
        p.x = leg.a.x(); p.y = leg.a.y(); p.z = leg.a.z();
        p.yaw = leg.angle;
        p.vx = p.vy = p.vz = p.speed = p.bank = roll = 0;
        p.pitch = (float)atan(leg.slope) * .78f;
        p.pull = p.dash = p.slide = p.coyote = p.jumpBuffer = 0;
        p.dashCooldown = p.slideCooldown = p.overdrive = 0;
        p.hit = p.landing = lastStride = 0;
        p.grounded = true;
        p.low = false;
        p.eye = Runner.EYE;
        p.charge = max(COST, p.charge);
        attached = null;
        heldTakeoff = false;
        lockout = boostLock = attachmentTime = 0;
        slidePose = airPose = wallPose = 0;
    }

    private void recover(boolean manual) {
        if (manual) resets++;
        else falls++;
        spawn();
        if (shortcuts) markGate();
        resetFlash = .72f;
        player.hurt = manual ? 0 : .26f;
        sound(manual ? LOCKED : HURT);
    }

    private void markGate() {
        markers.clear();
        if (gates == gateCount()) return;
        int next = max(gates, legIndex());
        Point b = course.legs.get(next).gate.a;
        markers.add(new Marker(b.x(), b.y() + 8.6f, b.z(), YELLOW,
                next + 1 == gateCount() ? "FINISH" : String.valueOf(next + 1)));
    }

    private void crossGate(int index) {
        Leg leg = course.legs.get(index);
        Point b = leg.gate.a;
        if (abs(leg.gate.side(player.x, player.z)) > 5.23f
                || abs(leg.gate.along(player.x, player.z)) > leg.reach
                || player.y < b.y() - .8f || player.y > b.y() + 5.25f) return;
        trace.splits.add(new Trace.Split(index, (float)time(), b.x(), b.z()));
        gates = index + 1;
        if (shortcuts) ridingLeg = min(gates, gateCount() - 1);
        markGate();
        player.hit = .15f;
        player.overdrive = .65f;
        player.charge = min(1, player.charge + .32f);
        splitFlash = .52f;
        if (gates == gateCount()) {
            state = Run.State.CLEARED;
            sound(WIN);
        } else cue(SEAL, b.x(), b.y() + 2.4f, b.z());
    }

    /** Positive when the rider leads the pace craft. */
    public float lead() {
        Leg leg = leg();
        float u = gates == gateCount() ? leg.length
                : max(0, min(leg.length, leg.along(player.x, player.z)));
        return target() * ((leg.startDistance + u) / course.total) - (float)time();
    }

    private String hint(boolean zh) {
        if (shortcuts && state == Run.State.READY)
            return zh ? "可抄近路   只需穿过终点门   E 回到已过的门" : "Shortcuts allowed    Cross the finish gate    E Return to checkpoint";
        if (state == Run.State.READY) return zh ? "WASD 跑动   长按空格跳跃   Shift 突进   E 复位"
                : "WASD Run   Hold SPACE Jump   SHIFT Burst   E Reset";
        if (state == Run.State.CLEARED) return zh ? "穿过终点" : "Across the line";
        if (resetFlash > 0) return zh ? "已回到上一道门" : "Back at the last gate";
        Leg leg = leg();
        float u = leg.along(player.x, player.z);
        // A rider cutting inside a right-angle corner can travel the entire
        // next bridge without advancing along this one. Use the arch's own
        // tilted trigger plane, as crossGate does.
        if (!shortcuts && leg.gate.along(player.x, player.z) > leg.reach)
            return zh ? "错过计时门   Q 转身   E 复位" : "Missed gate    Q Turn    E Reset";
        boolean bend = abs(leg.turn) > .34f;
        boolean cleared = leg.kind != ROAD && u >= leg.exit + (leg.kind == LOW ? .5f : 0);
        if (legIndex() + 1 < gateCount() && (cleared || bend && u > leg.length - 10)) {
            String turn = !bend ? (zh ? "过门直行" : "Straight through gate")
                    : leg.turn < 0 ? (zh ? "过门左转" : "Turn left at gate")
                    : (zh ? "过门右转" : "Turn right at gate");
            String next = switch (course.legs.get(legIndex() + 1).kind) {
                case RAIL -> zh ? "蓝色磁轨" : "Blue rail";
                case WALL -> zh ? "贴黄墙跑" : "Yellow wall";
                case LIFT -> zh ? "直冲蓝色风口" : "Launch fan";
                case GAP -> zh ? "长按空格" : "Hold SPACE";
                case LOW -> zh ? "按住 C 滑铲" : "Hold C to slide";
                case ROAD -> zh ? "Shift 突进" : "SHIFT Burst";
            };
            return turn + "    " + next;
        }
        if (wallRunning()) return zh ? "沿墙疾跑   空格蹬离" : "WALL RUN    SPACE Kick off";
        if (grinding()) return zh ? "磁轨加速   空格跃出" : "RAIL RIDE    SPACE Dismount";
        if (u > leg.exit + 2 && legIndex() + 1 == gateCount())
            return zh ? "冲过终点门" : "Through the chequered gate";
        return switch (leg.kind) {
            case RAIL -> zh ? "对准蓝轨自动滑行，或走侧桥" : "Run onto the blue rail or take the side path";
            case GAP -> zh ? "长按空格，在黄边自动起跳" : "Hold SPACE to jump at the yellow edge";
            case WALL -> zh ? "沿黄墙直跑，或绕走侧桥" : "Run beside the yellow wall or take the side path";
            case LIFT -> zh ? "直冲蓝色风口，跃上高台" : "Run straight over the blue launch fan";
            case LOW -> zh ? "按住 C 滑过红色扫描线" : "Hold C to slide under the red scanner";
            case ROAD -> zh ? "穿过金门   Shift 突进   E 复位" : "Gold gates    SHIFT Burst    E Reset";
        };
    }

    @Override public Panel panel(boolean zh) {
        int tenths = round(abs(lead()) * 10);
        String delta = (lead() >= 0 ? (zh ? "领先 " : "LEAD ") : (zh ? "落后 " : "GAP "))
                + tenths / 10 + "." + tenths % 10 + "s";
        return new Panel(zh ? "计时门" : "GATES", gates + " / " + gateCount(),
                zh ? "突进" : "BURST", player.charge,
                state == Run.State.READY ? (zh ? "竞速" : "TIME TRIAL") : delta,
                hint(zh), YELLOW);
    }

    @Override protected void simulate(Commands in, float dt) {
        Runner p = player;
        p.jumpBuffer = decay(p.jumpBuffer, dt);
        p.coyote = decay(p.coyote, dt);
        p.slide = decay(p.slide, dt);
        p.slideCooldown = decay(p.slideCooldown, dt);
        p.dash = decay(p.dash, dt);
        p.dashCooldown = decay(p.dashCooldown, dt);
        p.hit = decay(p.hit, dt);
        p.hurt = decay(p.hurt, dt);
        p.overdrive = decay(p.overdrive, dt);
        p.landing = decay(p.landing, dt);
        lockout = decay(lockout, dt);
        boostLock = decay(boostLock, dt);
        resetFlash = decay(resetFlash, dt);
        splitFlash = decay(splitFlash, dt);
        paceWarning = decay(paceWarning, dt);
        boolean jump = in.jump || in.fire && !lastMouse;
        lastMouse = in.fire;
        if (in.transform) {
            recover(true);
            return;
        }
        if (jump) p.jumpBuffer = .14f;
        if (p.grounded) p.coyote = .13f;
        selectLeg();
        Leg leg = leg();
        float px = p.x, pz = p.z;
        if (attached != null && jump && attachmentTime > .11f) detach(true);
        if (attached != null) ride(dt);
        else {
            move(in, leg, dt);
            catchLine(leg);
        }
        course.slideAlongBarriers(p);
        lastSlide = in.slide;

        float distance = p.dist(px, pz);
        p.speed = distance / dt;
        p.travel += distance;
        p.bank = approach(p.bank, in.strafe, dt * 9);
        p.stride += (p.grounded ? distance : dt * 3) * 1.17f;
        if (p.grounded && !p.low && p.dash <= 0) {
            lastStride += distance;
            if (lastStride > 2.68f) {
                lastStride -= 2.68f;
                sound(FOOT);
            }
        }
        if (p.y < min(leg.a.y(), leg.b.y()) - 4.6f || p.x < 1 || p.x > width() - 1
                || p.z < 1 || p.z > depth() - 1) {
            recover(false);
            return;
        }
        slidePose = approach(slidePose, p.low ? 1 : 0, dt * 9);
        airPose = approach(airPose, p.grounded ? 0 : 1, dt * 6);
        wallPose = approach(wallPose, wallRunning() ? -leg.side : 0, dt * 8);
        p.eye = approach(p.eye, p.low ? .86f : Runner.EYE, dt * 8.7f);
        roll = approach(roll, wallPose * 10 - 2.3f * p.bank, dt * 60);
        if (p.speed > 5) p.charge = min(1, p.charge + dt * .086f);
        if (shortcuts) {
            int before = gates;
            for (int i = gateCount() - 1; i >= before && gates == before; i--) crossGate(i);
        } else crossGate(gates);
        boolean behind = hasPaceCraft() && lead() < -.35f;
        if (behind && !wasBehind && paceWarning <= 0) {
            paceWarning = 7;
            sound(HUNT);
        }
        wasBehind = behind;
    }

    private void move(Commands in, Leg leg, float dt) {
        Runner p = player;
        float norm = (float)hypot(in.forward, in.strafe);
        float sin = (float)sin(p.yaw), cos = (float)cos(p.yaw);
        float dx = norm > 0 ? (sin * in.forward + cos * in.strafe) / norm : sin;
        float dz = norm > 0 ? (sin * in.strafe - cos * in.forward) / norm : -cos;
        float u = leg.along(p.x, p.z), v = leg.side(p.x, p.z);
        boolean scanner = leg.kind == LOW && u > leg.entry - 1.45f && u < leg.exit + .5f && abs(v) < 5;
        boolean lift = leg.kind == LIFT && u > leg.entry - 3.6f && u <= leg.entry + .15f && abs(v) < 4.75f;
        if (in.slide && !lastSlide && p.grounded && p.slideCooldown <= 0) {
            p.slide = .48f;
            p.slideCooldown = .68f;
            p.vx = dx * max(17.6f, p.speed);
            p.vz = dz * max(17.6f, p.speed);
            slides++;
            sound(SLIDE);
        }
        p.low = p.grounded && (scanner || p.slide > 0 || in.slide);
        boolean slow = scanner && !in.slide && p.slide <= 0;
        if (lift && p.grounded && boostLock <= 0 && dx * leg.dx + dz * leg.dz > .5f) {
            float speed = max(16.2f, min(19, p.speed));
            p.vx = leg.dx * speed; p.vz = leg.dz * speed;
            p.vy = (float)sqrt(2 * GRAVITY * (leg.b.y() - leg.a.y() + 2.9f));
            p.grounded = p.low = false;
            p.jumpBuffer = p.slide = p.coyote = p.dash = 0;
            p.overdrive = 1.2f;
            boostLock = 1;
            launches++;
            sound(BOOST);
        }
        boolean held = in.heldJump || in.fire;
        if (!held || p.grounded) heldTakeoff = false;
        if (p.grounded && !scanner && held && p.speed > 3 && norm > 0) {
            float ahead = max(.8f, p.speed * .085f);
            float floor = course.floor(p.x + dx * ahead, p.z + dz * ahead, p.y + .9f, .12f);
            if (floor < p.y - 3) p.jumpBuffer = .08f;
        }
        if (!scanner && p.jumpBuffer > 0 && p.coyote > 0) {
            heldTakeoff = !legacyJumps && held && p.grounded && leg.kind == GAP && u < leg.entry;
            p.vy = JUMP_SPEED;
            p.grounded = p.low = false;
            p.jumpBuffer = p.coyote = p.slide = 0;
            jumps++;
            sound(JUMP);
        }
        if ((in.dash || in.grapple) && !slow && p.charge >= COST && p.dashCooldown <= 0) {
            p.charge -= COST;
            p.dash = .19f;
            p.dashCooldown = .43f;
            p.vx = dx * 26; p.vz = dz * 26;
            p.slide = 0;
            dashes++;
            sound(DASH);
        }
        horizontal(p, dx, dz, norm, scanner, slow, dt);
        if (heldTakeoff && leg.along(p.x, p.z) > leg.entry + DECK_MARGIN) {
            heldTakeoff = false;
            if (norm > 0 && dx * leg.dx + dz * leg.dz > .7f) carryAtEdge(leg, dx, dz, dt);
        }
        float floor = course.floor(p.x, p.z, p.y + STEP_HEIGHT, DECK_MARGIN);
        p.vy -= GRAVITY * dt;
        float next = p.y + p.vy * dt;
        if (p.vy <= 0 && (next <= floor || p.grounded && p.y - floor < .34f)) {
            if (!p.grounded && p.vy < -3.5f) {
                p.landing = .17f;
                p.charge = min(1, p.charge + .14f);
                sound(LAND);
            }
            p.y = floor;
            p.vy = 0;
            p.grounded = true;
        } else {
            p.y = next;
            p.grounded = false;
        }
    }

    private static void horizontal(Runner p, float dx, float dz, float norm, boolean scanner, boolean slow, float dt) {
        if (p.dash <= 0 || slow) {
            float speed = (float)hypot(p.vx, p.vz);
            float drag = p.slide > 0 ? 5f : p.grounded ? 22f : 4.5f;
            float desired = p.overdrive > 0 ? 14.6f : CRUISE;
            if (p.low && p.slide <= 0 && !scanner) desired = 8;
            desired = max(desired, min(23, speed - drag * dt));
            if (norm == 0 && p.slide <= 0) desired = 0;
            if (slow) desired = min(desired, 6.4f);
            float acc = p.slide > 0 ? 29 : p.grounded ? 103 : norm == 0 ? 20 : 50;
            float ax = dx * desired - p.vx, az = dz * desired - p.vz;
            float fraction = min(1, acc * dt / max(.0001f, (float)hypot(ax, az)));
            p.vx += ax * fraction;
            p.vz += az * fraction;
        }
        p.x += p.vx * dt; p.z += p.vz * dt;
    }

    /** A slightly early jump can still be airborne when the automatic jump
     * would normally fire. At the lip only, extend a short arc just enough to
     * land. Predict the foot height before the landing tick (the floor test
     * runs before gravity). Taps and jumps that already reach keep their arc. */
    private void carryAtEdge(Leg leg, float dx, float dz, float dt) {
        Runner p = player;
        if (p.vx * leg.dx + p.vz * leg.dz < 8 || !onDeck(leg, leg.entry, p, leg.a.y())) return;
        // A burst or a slide can expire in mid-flight. Use the same drag and
        // steering as the runner, advancing only a private estimate of X/Z.
        Runner flight = new Runner(p.x, p.z);
        flight.grounded = false;
        flight.vx = p.vx; flight.vz = p.vz;
        flight.dash = p.dash; flight.overdrive = p.overdrive;
        int steps = 0;
        while (leg.along(flight.x, flight.z) < leg.exit - DECK_MARGIN) {
            if (++steps > Run.HZ) return;
            flight.dash = decay(flight.dash, dt);
            flight.overdrive = decay(flight.overdrive, dt);
            horizontal(flight, dx, dz, 1, false, false, dt);
        }
        if (steps == 0 || !onDeck(leg, leg.exit, flight, leg.b.y())) return;
        float t = steps * dt;
        float drop = .5f * GRAVITY * (t + dt);
        if (p.y + (p.vy - drop) * t < leg.b.y() - STEP_HEIGHT) {
            p.vy = min(JUMP_SPEED, (leg.b.y() - p.y) / t + drop + .5f);
        }
    }

    private boolean onDeck(Leg leg, float u, Runner pose, float height) {
        float side = leg.side(pose.x, pose.z);
        return course.floor(leg.x(u, side), leg.z(u, side), height + STEP_HEIGHT, DECK_MARGIN) == height;
    }

    private void catchLine(Leg leg) {
        if (lockout > 0 || leg.kind != RAIL && leg.kind != WALL) return;
        Runner p = player;
        float u = leg.along(p.x, p.z), v = leg.side(p.x, p.z);
        if (u < leg.entry || u >= leg.exit - 1 || abs(v) > 2.05f) return;
        float high = p.y - (leg.kind == RAIL ? leg.railHeight(u) - .5f : leg.y(u));
        if (high < -1.35f || high > 2.35f || p.vx * leg.dx + p.vz * leg.dz < 3.5f) return;
        attached = leg;
        attachmentTime = 0;
        p.jumpBuffer = p.slide = p.dash = p.coyote = 0;
        p.grounded = p.low = false;
        if (leg.kind == RAIL) { rides++; sound(GRAPPLE); }
        else { walls++; sound(PARRY); }
    }

    private void ride(float dt) {
        Runner p = player;
        Leg leg = attached;
        attachmentTime += dt;
        float speed = grinding() ? min(26.5f, 21 + 6 * attachmentTime) : 19.5f;
        float u = leg.along(p.x, p.z) + speed * dt;
        float v = approach(leg.side(p.x, p.z), grinding() ? 0 : -leg.side * .83f, 14 * dt);
        p.x = leg.x(u, v);
        p.z = leg.z(u, v);
        float oldY = p.y;
        p.y = approach(p.y, grinding() ? leg.railHeight(u) : leg.y(u) + 1.12f, dt * 8);
        p.vx = leg.dx * speed; p.vz = leg.dz * speed;
        p.vy = (p.y - oldY) / dt;
        p.charge = min(1, p.charge + .32f * dt);
        if (u >= leg.exit) detach(false);
    }

    private void detach(boolean jump) {
        Runner p = player;
        Leg leg = attached;
        if (jump) {
            p.vy = 10;
            if (wallRunning()) {
                p.vx -= leg.dz * leg.side * 5;
                p.vz += leg.dx * leg.side * 5;
            }
            p.jumpBuffer = 0;
            jumps++;
            sound(JUMP);
        } else p.vy = -.8f;
        p.overdrive = .64f;
        attached = null;
        lockout = .38f;
    }

    @Override public void scenery(InkMesh m, Consumer<InkMesh> flush) { harbor.staticWorld(m, flush); }
    @Override public void actors(InkMesh m, float time) { harbor.draw(m, this, time, splitFlash, resetFlash); }
    @Override public void hands(InkMesh m, float time, float sx, float sy) {
        gloves.draw(m, player, time, sx, sy, slidePose, airPose, wallPose, grinding());
    }
}
