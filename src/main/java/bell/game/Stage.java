package bell.game;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** The same order drives the course list, maps, saved times and art direction. */
public enum Stage {
    THRESHOLD("Red Gate", "朱门落照", 15, "The first bell woke the valley.", "第一声钟响，山谷醒了。"),
    SNOW("White Pines", "雪竹回廊", 24, "Footprints in the snow. Two sets.", "雪地里，脚印多了一行。"),
    MARKET("Night Market", "灯市夜行", 26, "The lanterns are watching.", "灯笼下，谁在窥视？"),
    FOUNDRY("Bell Foundry", "铸钟炉心", 28, "Every bell was cast from a mask.", "每一口钟，都曾是一副面具。"),
    BLOOM("Petal Heights", "花吹高台", 34, "The wind carries a voice like yours.", "风里传来你的声音。"),
    ECLIPSE("Black Sun", "日蚀钟楼", 39, "Bring the last bell home.", "把最后一枚铃，带回家。");

    public final String title, chinese, line, lineZh;
    public final int target;
    public final String id;
    private String map;

    Stage(String title, String chinese, int target, String line, String lineZh) {
        this.title = title;
        this.chinese = chinese;
        this.line = line;
        this.lineZh = lineZh;
        this.target = target;
        id = "0" + (ordinal() + 1);
    }

    public String title(boolean zh) { return zh ? chinese : title; }
    public String line(boolean zh) { return zh ? lineZh : line; }

    public String grade(double seconds) {
        if (seconds <= target) return "S";
        if (seconds <= target * 1.30) return "A";
        if (seconds <= target * 1.75) return "B";
        return "C";
    }

    public Maze maze() {
        if (map == null) {
            String path = "/maps/" + id + ".txt";
            try (InputStream in = Stage.class.getResourceAsStream(path)) {
                if (in == null) throw new IllegalStateException("Missing " + path);
                map = new String(in.readAllBytes(), StandardCharsets.US_ASCII);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return new Maze(map);
    }
}
