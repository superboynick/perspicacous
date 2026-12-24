package bell.game;

import static java.lang.Math.*;

/** All positions are measured at the feet. Angles in radians, positive pitch looks up. */
public final class Runner {
    public static final float RADIUS = .36f, EYE = 1.62f, CROUCH = .86f;
    public static final float GRAVITY = 31f, SPEED = 10f;
    public float x, y, z, vx, vy, vz, yaw, pitch;
    public float eye = EYE, stride, travel, speed, bank, landing;
    public float landSpeed;
    public boolean grounded = true, low;
    public float jumpBuffer, coyote, slide, slideCooldown, dash, dashCooldown;
    /** Duration of the current Last Bell cooldown, even across a transformation. */
    public float dashPeriod = 1.03f;
    public float pull, pullX, pullY, pullZ, pullCooldown;
    public float gun, hit, hurt, invulnerable, demon, charge, overdrive, sinceFoot;
    public int hearts = 3;
    boolean lastSlide, onPad;

    public Runner(Maze.Point start) { x = start.x(); z = start.z(); }
    public Runner(float x, float z) { this.x = x; this.z = z; }

    public float yawAfter(float horizontal) { return (float)IEEEremainder(yaw + horizontal, PI * 2); }
    public float pitchAfter(float vertical) { return max(-1.46f, min(1.46f, pitch + vertical)); }

    public void look(float horizontal, float vertical) {
        yaw = yawAfter(horizontal);
        pitch = pitchAfter(vertical);
    }

    public float eyeY() { return y + eye; }
    public float fx() { return (float)(sin(yaw) * cos(pitch)); }
    public float fy() { return (float)sin(pitch); }
    public float fz() { return (float)(-cos(yaw) * cos(pitch)); }
    public float dist(float bx, float bz) { return (float) hypot(bx - x, bz - z); }
    public float height() { return low ? 1.04f : 1.82f; }
    public boolean powered() { return demon > 0; }

    static float decay(float t, float dt) { return max(0, t - dt); }

    void cool(float dt) {
        jumpBuffer = decay(jumpBuffer, dt);
        coyote = decay(coyote, dt);
        dash = decay(dash, dt);
        slide = decay(slide, dt);
        pull = decay(pull, dt);
        dashCooldown = decay(dashCooldown, dt);
        slideCooldown = decay(slideCooldown, dt);
        pullCooldown = decay(pullCooldown, dt);
        gun = decay(gun, dt);
        hit = decay(hit, dt);
        hurt = decay(hurt, dt);
        invulnerable = decay(invulnerable, dt);
        demon = decay(demon, dt);
        overdrive = decay(overdrive, dt);
        landing = decay(landing, dt);
    }
}
