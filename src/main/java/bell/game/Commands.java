package bell.game;

/** A sampled input frame. One-shot edges survive frames shorter than a physics tick. */
public final class Commands {
    public float forward, strafe;
    public boolean fire, slide, jump, dash, grapple, turn, transform;
    /** A real press can land between two ticks that both see the trigger held. */
    public boolean firePressed;
    public boolean heldJump, heldRight, heldShift;
    public boolean active() {
        return forward != 0 || strafe != 0 || fire || slide || jump || dash || grapple || transform;
    }

    public void consumeEdges() { firePressed = jump = dash = grapple = turn = transform = false; }

    public void clear() {
        consumeEdges();
        forward = strafe = 0;
        fire = slide = false;
        heldJump = heldRight = heldShift = false;
    }
}
