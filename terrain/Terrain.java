package bell;

import bell.game.Maze;
import bell.game.Run;
import bell.whiteout.SnowGeometry;
import bell.breakline.PortGeometry;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;

/** Offline geometric survey of the distributed game and its bundled input tapes. */
public final class Terrain {
    private final PrintWriter out;
    private Terrain(PrintWriter output) {out=output;}
    public void row(Object... values) {
        for(int i=0;i<values.length;i++){
            if(i>0)out.print(' ');
            out.print(values[i]);
        }
        out.println();
    }
    private void dump(int world,int level) {
        Session session=Catalog.start(world,level);
        row("map",(world+1)+"-"+(level+1),session.width(),session.depth());
        if(session.bell!=null) {
            Maze m=session.bell.maze;
            row("cell",Maze.CELL);
            for(int z=0;z<m.depth;z++){
                StringBuilder code=new StringBuilder();
                for(int x=0;x<m.width;x++)code.append(m.at(x,z));
                row("row",code);
            }
        }else if(world==Session.SNOW)SnowGeometry.export(this,session);
        else PortGeometry.export(this,session);
        Tape tape=GuideRuns.get(world,level);
        if(tape==null)throw new AssertionError("No guide");
        Tape.Player player=tape.player();
        Session race=player.session();
        int count=0;
        while(player.step()) {
            ++count;
            row("step",race.player.x,race.player.z);
        }
        if(!player.valid() || count!=tape.ticks() || race.state()!=Run.State.CLEARED ||
                !"S".equals(race.grade(race.time())))throw new AssertionError("Guide");
        for(var sample:race.trace.points)row("trace",sample.x(),sample.z());
        for(var split:race.trace.splits)row("split",split.x(),split.z());
        row("stats",count,race.trace.points.size(),race.trace.splits.size());
    }
    public static void main(String[] args)throws IOException {
        try(PrintWriter out=new PrintWriter(Files.newBufferedWriter(Path.of("geometry.txt")))){
            Terrain survey=new Terrain(out);
            for(int w=0;w<Catalog.MODES;w++)for(int c=0;c<Catalog.COUNTS[w];c++) survey.dump(w,c);
            if(out.checkError())throw new IOException("Survey file");
        }
    }
}
