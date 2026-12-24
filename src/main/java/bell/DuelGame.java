package bell;

import bell.game.DuelSink;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Trace;
import bell.net.RelayLink;
import java.util.ArrayList;
import java.util.List;

import static java.lang.Math.*;

/**
 * One seat of the Well 1v1. Both machines run the same arena, exchange poses
 * and resolve their own hits, a friendly client-authoritative duel on top of
 * the same relay that carries Breakline races. The server only tallies kills.
 */
public final class DuelGame implements DuelSink {
    public static final int KILLS = 6, MAX_HP = 100;
    public static final float RESPAWN = 2.0f;
    public final Run run;
    public final int seat;
    public int hp = MAX_HP;
    public boolean dead;
    public int kills, rivalKills;

    private float respawn;
    private final float spawnX, spawnY, spawnZ;
    private boolean rivalSeen, rivalAlive;
    private int rivalHp = MAX_HP;
    private float rx, ry, rz, ryaw, sx, sy, sz, syaw;
    private int rpose, spose;
    private float remoteTime;
    private long killGuardUntil;
    private final List<String> events = new ArrayList<>();

    public DuelGame(Run run, int seat) {
        this.run = run;
        this.seat = seat;
        Runner p = run.player;
        spawnX = p.x;
        spawnY = p.y;
        spawnZ = p.z;
        run.duelSink = this;
    }

    /** Start of a round (also the rematch): everyone is back at their spawn. */
    public void resetRound() {
        hp = MAX_HP;
        dead = false;
        respawn = 0;
        kills = rivalKills = 0;
        rivalSeen = rivalAlive = false;
        rivalHp = MAX_HP;
        killGuardUntil = 0;
        spawnPlayer();
        events.clear();
    }

    private void spawnPlayer() {
        Runner p = run.player;
        p.x = spawnX;
        p.y = spawnY;
        p.z = spawnZ;
        p.vx = p.vy = p.vz = 0;
        p.yaw = 0;
        p.pitch = 0;
        p.hurt = 0;
        p.grounded = true;
    }

    /** Server tallies: a higher rival score means the rival just killed us. */
    public void onServerKills(int mine, int theirs) {
        if (theirs > rivalKills && !dead) die();
        kills = mine;
        rivalKills = theirs;
    }

    public void die() {
        dead = true;
        hp = 0;
        respawn = RESPAWN;
        Runner p = run.player;
        p.vx = p.vy = p.vz = 0;
    }

    private void revive() {
        dead = false;
        hp = MAX_HP;
        spawnPlayer();
    }

    /** Wall-clock tick for respawn timers and presentation. */
    public void localTick(float dt) {
        if (dead) {
            respawn -= dt;
            if (respawn <= 0) revive();
        }
        Runner p = run.player;
        p.hearts = dead ? 0 : hp > 67 ? 3 : hp > 34 ? 2 : 1;
        if (rivalSeen) {
            float k = min(1, dt * 14);
            if (hypot(rx - sx, rz - sz) > 3 || abs(ry - sy) > 2) {
                sx = rx; sy = ry; sz = rz; syaw = ryaw; spose = rpose;
            } else {
                sx += (rx - sx) * k;
                sy += (ry - sy) * k;
                sz += (rz - sz) * k;
                syaw += (ryaw - syaw) * k;
                spose = rpose;
            }
            remoteTime += dt;
        }
    }

    public boolean alive() { return !dead; }
    public float respawnLeft() { return respawn; }

    /** Wire frame after "E <round> ": "P x y z yaw pose alive". */
    public String poseLine() {
        Runner p = run.player;
        return "P " + p.x + " " + p.y + " " + p.z + " " + p.yaw + " "
                + Trace.Sample.poseOf(p) + " " + (dead ? 0 : 1);
    }

    /** Other-seat duel frames (the server relays them verbatim). */
    public void hear(String[] f) {
        try {
            switch (f[2]) {
                case "P" -> {
                    if (f.length != 9) return;
                    float x = Float.parseFloat(f[3]), y = Float.parseFloat(f[4]),
                            z = Float.parseFloat(f[5]), yaw = Float.parseFloat(f[6]);
                    int pose = Integer.parseInt(f[7]);
                    boolean alive = "1".equals(f[8]);
                    if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)
                            || Math.abs(x) > 512 || Math.abs(y) > 512 || Math.abs(z) > 512) return;
                    if (alive && RelayLink.now() < killGuardUntil) alive = false;
                    if (alive && !rivalAlive) {
                        rivalHp = MAX_HP;
                        sx = x; sy = y; sz = z; syaw = yaw; spose = pose;
                    } else if (!rivalSeen) {
                        sx = x; sy = y; sz = z; syaw = yaw; spose = pose;
                    }
                    rivalSeen = true;
                    rivalAlive = alive;
                    rx = x; ry = y; rz = z; ryaw = yaw; rpose = pose;
                }
                case "H" -> {
                    int dmg = Integer.parseInt(f[3]);
                    if (dmg > 0 && dmg <= MAX_HP) hurt(dmg);
                }
                default -> { }
            }
        } catch (RuntimeException ignored) {
            // Malformed frames never crash a round; they are dropped.
        }
    }

    private void hurt(int dmg) {
        if (dead) return;
        hp = max(0, hp - dmg);
        Runner p = run.player;
        p.hurt = .35f;
        p.hit = .1f;
        if (hp == 0) die();
    }

    /** Queue "H <dmg> <head>" and, on a kill, "K" for the relay tally. */
    private void applyHit(int dmg, boolean head) {
        rivalHp -= dmg;
        events.add("H " + dmg + " " + (head ? 1 : 0));
        if (rivalHp <= 0) {
            events.add("K");
            rivalHp = MAX_HP;
            rivalAlive = false;
            killGuardUntil = RelayLink.now() + 2000;
        }
    }

    public List<String> takeEvents() {
        List<String> out = new ArrayList<>(events);
        events.clear();
        return out;
    }

    @Override
    public void fired(Run r, float fx, float fy, float fz) {
        if (dead || !rivalSeen || !rivalAlive || RelayLink.now() < killGuardUntil) return;
        Runner p = run.player;
        float ox = p.x, oy = p.eyeY(), oz = p.z;
        float wall = run.maze.cast(ox, oy, oz, fx, fy, fz, 58);
        boolean low = (rpose & 1) != 0;
        float height = low ? 1.04f : 1.82f;
        float radius = .40f;
        float tBody = -1, tHead = -1;
        // Vertical cylinder for the torso. Hit tests use the newest received
        // pose; the smoothed copy is only for drawing the avatar.
        float a = fx * fx + fz * fz;
        if (a > 1e-6f) {
            float dx = ox - rx, dz = oz - rz;
            float b = 2 * (dx * fx + dz * fz);
            float c = dx * dx + dz * dz - radius * radius;
            float disc = b * b - 4 * a * c;
            if (disc >= 0) {
                float t = (-b - (float) sqrt(disc)) / (2 * a);
                float y = oy + t * fy;
                if (t >= 0 && t <= 58 && y >= ry + .10f && y <= ry + height - .30f) tBody = t;
            }
        }
        // Head sphere.
        float hx = ox - rx, hy = oy - (ry + height - .18f), hz = oz - rz;
        float hb = hx * fx + hy * fy + hz * fz;
        float hc = hx * hx + hy * hy + hz * hz - .23f * .23f;
        float hd = hb * hb - hc;
        if (hd >= 0) {
            float t = -hb - (float) sqrt(hd);
            if (t >= 0 && t <= 58) tHead = t;
        }
        float t = -1;
        boolean head = false;
        if (tHead >= 0 && (tBody < 0 || tHead < tBody)) { t = tHead; head = true; }
        else if (tBody >= 0) t = tBody;
        if (t < 0 || t >= wall) return;
        applyHit(head ? 50 : 25, head);
    }

    @Override
    public void melee(Run r, float fx, float fy, float fz) {
        if (dead || !rivalSeen || !rivalAlive || RelayLink.now() < killGuardUntil) return;
        Runner p = run.player;
        float ox = p.x, oy = p.eyeY(), oz = p.z;
        boolean low = (rpose & 1) != 0;
        float ty = ry + (low ? .62f : 1.12f);
        float dx = rx - ox, dy = ty - oy, dz = rz - oz;
        float d = (float) sqrt(dx * dx + dy * dy + dz * dz);
        if (d < .001f) return;
        if (d > run.chainMoves.reach() + .45f) return;
        if ((fx * dx + fy * dy + fz * dz) / d < .45f) return;
        if (!run.maze.visible(ox, oy, oz, rx, ty, rz)) return;
        int dmg = run.chainMoves.weapons.blade() ? 55 : run.chainMoves.weapons.pistol() ? 28 : 18;
        applyHit(dmg, false);
    }

    /** The rival's interpolated pose for the ghost avatar. */
    public Trace.Sample remoteSample() {
        if (!rivalSeen || !rivalAlive) return null;
        return new Trace.Sample(remoteTime, sx, sy, sz, syaw, spose);
    }
}
