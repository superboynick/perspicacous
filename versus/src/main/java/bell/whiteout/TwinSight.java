package bell.whiteout;

/**
 * Reuse Whiteout's actual shot, throw and incoming-attack tests in each
 * viewport. The caller cannot access or mutate the magnet or enemy state.
 */
public final class TwinSight {
    private final CombatSight scan = new CombatSight();

    public void update(Whiteout game, float fov, float aspect) {
        scan.scan(game, fov, aspect);
    }

    public boolean canShoot() { return scan.shot; }
    public boolean canThrow() { return scan.hurl; }
    public float danger() { return scan.danger; }
    public float side() { return scan.side; }
    public float down() { return scan.down; }

    public boolean spring(Whiteout game) { return game.movement.spring() != null; }

    public boolean slide(Whiteout game) {
        return !game.player.low && game.movement.nearBeam(12);
    }

    public boolean outgoing() {
        return scan.state == CombatSight.State.EMPTY || scan.state == CombatSight.State.THROWN;
    }

    public String equipment(Whiteout game, boolean zh) {
        return switch (scan.state) {
            case THROWN -> zh ? "投出" : "IN FLIGHT";
            case INBOUND -> zh ? "接回" : "RETURNING";
            case EMPTY -> zh ? "空仓" : "EMPTY";
            case REISSUE -> zh ? "补发" : "RECHARGE";
            case LOADED -> game.magnet.label(zh);
        };
    }

    public float refill(Whiteout game) {
        if (scan.state == CombatSight.State.REISSUE)
            return Math.min(1, game.magnet.empty / Magnet.REISSUE_TIME);
        return -1;
    }
}
