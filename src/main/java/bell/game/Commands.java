package bell.game;

/** A sampled input frame. One-shot edges survive frames shorter than a physics tick. */
public final class Commands {
    public float forward, strafe;
    public boolean fire, slide, jump, dash, grapple, turn, transform;
    public boolean heldJump, heldRight, heldShift;
    public boolean active() {
        return forward != 0 || strafe != 0 || fire || slide || jump || dash || grapple || transform;
    }

    public void consumeEdges() { jump = dash = grapple = turn = transform = false; }

    public void clear() {
        consumeEdges();
        forward = strafe = 0;
        fire = slide = false;
        heldJump = heldRight = heldShift = false;
    }
}
