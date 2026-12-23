package bell.game;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** The prison below the city has a separate map, clock and record for each floor. */
public enum Depth {
    WELL("The Well", "锁魂井", 15, "That first chime was a key.", "第一声钟响，牢门开了。");

    public final int target;
    private final String title, zhTitle, line, zhLine, source;

    Depth(String title, String zhTitle, int target, String line, String zhLine) {
        this.title=title;
        this.zhTitle=zhTitle;
        this.target=target;
        this.line=line;
        this.zhLine=zhLine;
        String path="/depths/0"+(ordinal()+1)+".txt";
        try(InputStream in=Depth.class.getResourceAsStream(path)) {
            if(in==null)throw new IllegalStateException("Missing floor "+path);
            source=new String(in.readAllBytes(), StandardCharsets.US_ASCII);
        } catch(IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public String title(boolean zh) { return zh?zhTitle:title; }
    public String line(boolean zh) { return zh?zhLine:line; }
    public Maze maze() { return new Maze(source,true); }
}
