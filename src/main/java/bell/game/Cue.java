package bell.game;

/** The simulation publishes effects without needing a graphics or sound device. */
public record Cue(Kind kind, float x, float y, float z) {
    public enum Kind {
        FOOT, JUMP, LAND, SLIDE, DASH, GRAPPLE, FIRE, HIT, IMPACT, BREAK, SEAL, HURT,
        HUNT, STRIKE, DEATH, DEMON, EXIT, WIN, BOOST, PARRY, CHARGED, LOCKED
    }
}
