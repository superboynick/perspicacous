package bell.game;

/** Both enemy types share collision, hit response and the mask weak point. */
public final class Shade {
    public final boolean hunter;
    public Weapon weapon;
    public boolean warden;
    public final float spawnX, spawnZ;
    public float x, y, z, yaw, windup, cooldown, sleep, flash, age, stun, alert;
    public float aimX, aimY, aimZ;
    public float fallSpeed,landing;
    public int health, routeCell = -1;

    public Shade(boolean hunter, Maze.Point p) {
        this.hunter = hunter;
        spawnX = x = p.x();
        spawnZ = z = p.z();
        health = hunter ? 3 : 1;
        cooldown = hunter ? 1.6f : .5f;
    }

    public float eye() { return y+(hunter?1.52f:warden?1.67f:1.86f+.16f*(float)Math.sin(age*2.8)); }
    public boolean alive() { return health > 0; }

    public static final class Bolt {
        Shade source;
        boolean whistled;
        public float x, y, z, dx, dy, dz, ttl = 3f;
    }
}
