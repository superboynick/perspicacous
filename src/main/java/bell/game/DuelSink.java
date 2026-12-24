package bell.game;

/** The 1v1 duel listens to the player's attacks. Normal runs leave this null. */
public interface DuelSink {
    void fired(Run run, float fx, float fy, float fz);
    void melee(Run run, float fx, float fy, float fz);
}
