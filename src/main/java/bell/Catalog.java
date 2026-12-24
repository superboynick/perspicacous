package bell;

import bell.breakline.Breakline;
import bell.game.Run;
import bell.game.Depth;
import bell.game.Stage;
import bell.whiteout.Whiteout;

/** Stable IDs are also used for stage records. */
public final class Catalog {
    public static final int MODES = 4;
    public static final String[] NAMES = {"LAST BELL", "WHITEOUT", "BREAKLINE", "THE DEPTHS"};
    public static final String[] CHINESE = {"终钟", "雪盲", "断层", "钟狱"};
    public static final int[] ACCENTS = {0xff5131, 0x55ecff, 0xffd42b, 0xff532d};
    public static final int[] COUNTS = {Stage.values().length, Whiteout.COUNT, Breakline.COUNT, Depth.values().length};
    public static final String[] KEYS = {"runner", "snow", "port", "depths"};
    public static final int TOTAL = COUNTS[0] + COUNTS[1] + COUNTS[2] + COUNTS[3];
    private final Session[][] preview = new Session[MODES][];

    /** Records are comparable only on the same course and combat rules.
     * Keep the original flat crypt's race-300 files intact. */
    static String recordName(int key) {
        return (key / 100 == Session.DEPTHS ? "well-v2-" : "race-") + key;
    }

    static String circuitName(int mode) {
        return (mode == Session.DEPTHS ? "well-v2-" : "circuit-") + mode;
    }

    public Catalog() {
        for (int m = 0; m < MODES; m++) preview[m] = new Session[COUNTS[m]];
    }

    /** A shared 1v1 arena; seat 0 spawns at the start, seat 1 at the bell. */
    public static Session duel(int seat) {
        return new Session(new Run(Depth.WELL, seat));
    }

    public static Session start(int mode, int level) {
        return switch (mode) {
            case Session.DEPTHS -> new Session(new Run(Depth.values()[level]));
            case Session.BELL -> new Session(new Run(Stage.values()[level]));
            case Session.SNOW -> new Session(mode, new Whiteout(level));
            case Session.PORT -> new Session(mode, new Breakline(level));
            default -> throw new IllegalArgumentException("Unknown campaign " + mode);
        };
    }

    public Session preview(int mode, int level) {
        if (preview[mode][level] == null) preview[mode][level] = start(mode, level);
        return preview[mode][level];
    }

    public static String objective(int mode, boolean zh) {
        return switch (mode) {
            case Session.DEPTHS -> zh ? "破青印，开铁闸，冲入金色钟门。" : "Break the seals. Open the bars. Ring the bell.";
            case Session.BELL -> zh ? "击破所有青色封印，冲进金色钟门。" : "Break every cyan seal. Race to the gold bell.";
            case Session.SNOW -> zh ? "击落所有红色无人机，冲进绿色救援门。" : "Down every red drone. Reach the green gate.";
            default -> zh ? "按顺序穿过金色计时门，超越红色领航机拿 S。" : "Cross the gates. Beat the red pace drone for S.";
        };
    }

    public static String tagline(int mode, boolean zh) {
        return switch (mode) {
            case Session.DEPTHS -> zh ? "钩向追猎者，冲出地下牢城" : "KICK THROUGH THE CRYPT";
            case Session.BELL -> zh ? "在山城追猎中化魔" : "GRAPPLE THE SHRINES";
            case Session.SNOW -> zh ? "在雪林中夺械突围" : "STEAL THE SKY";
            default -> zh ? "沿海上磁轨冲线" : "RIDE THE RAILS";
        };
    }

    public static String number(int n) { return n < 10 ? "0" + n : Integer.toString(n); }

    public static String time(double seconds) {
        long ms = Math.max(0, Math.round(seconds * 1000));
        return number((int)(ms/60_000)) + ":" + number((int)(ms/1000 % 60)) + "."
                + (ms % 1000 < 100 ? "0" : "") + number((int)(ms % 1000));
    }

    public static String diff(double seconds) {
        if(!Double.isFinite(seconds))return "--";
        long ms=Math.round(Math.abs(seconds)*1000);
        if(ms==0)return "0.000";
        return (seconds<0?"-":"+")+ms/1000+"."+(ms%1000<100?"0":"")+number((int)(ms%1000));
    }
}
