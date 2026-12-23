package bell.ui;

import bell.Session;
import bell.breakline.Breakline;
import bell.breakline.HarborChart;
import bell.game.*;
import bell.whiteout.ValleyChart;
import bell.whiteout.Whiteout;

import static bell.ui.Canvas.*;
import static java.lang.Math.*;

/** Select a chart from the actual course instance. Only the last viewed
 * chart is retained, even if the player retries repeatedly. */
final class RouteMap {
    private final Canvas canvas;
    private Session source;
    private CourseChart chart;

    RouteMap(Canvas canvas){this.canvas=canvas;}

    void draw(Session game,Trace old,float l,float t,float w,float h,boolean live,boolean detail) {
        draw(game,old,l,t,w,h,live,detail,null,0);
    }

    void draw(Session game,Trace old,float l,float t,float w,float h,boolean live,boolean detail,
              Trace selected,int ink) {
        if(source!=game){
            if(game.bell!=null && game.bell.depth!=null && game.bell.maze.terrain!=null)
                chart=new WellChart(canvas,game);
            else if(game.bell!=null)chart=new Streets(canvas,game);
            else if(game.other instanceof Whiteout snow)chart=new ValleyChart(canvas,snow);
            else chart=new HarborChart(canvas,(Breakline)game.other);
            source=game;
        }
        chart.paint(game,old,l,t,w,h,live,detail,selected,ink);
    }

    private static final class Streets extends CourseChart {
        Streets(Canvas canvas,Session game){
            super(canvas);
            include(0,0);include(game.width(),game.depth());
        }

        @Override protected void terrain(Session game) {
            Maze map=game.bell.maze;
            float size=k*Maze.CELL;
            for(int row=0;row<map.depth;row++) {
                for(int col=0;col<map.width;col++){
                    char tile=map.at(col,row);
                    if(tile=='#')continue;
                    int color=switch(tile) {
                        case '=', 'v', '%' -> 0x785943;
                        case '^', 'g', 'c' -> 0x7560ac;
                        default -> 0x484c60;
                    };
                    c.rect(sx(col*Maze.CELL),sy(row*Maze.CELL),size+.28f,size+.28f,color,.90f);
                }
            }
        }

        @Override protected void markers(Session game) {
            Maze map=game.bell.maze;
            float size=k*Maze.CELL;
            for(int i=0;i<map.seals.size();i++){
                Maze.Point p=map.seals.get(i);
                if(!game.bell.taken[i])diamond(p.x(),p.z(),max(3.4f,size*.62f),MINT);
                else if(!live)diamond(p.x(),p.z(),6.4f,ICE);
            }
            if(live)for(Shade enemy:game.bell.shades)if(enemy.alive())
                diamond(enemy.x,enemy.z,max(2.65f,size*.38f),RED);
            if(live||game.state()!=Run.State.CLEARED)
                ring(map.exit.x(),map.exit.z(),max(4.1f,size*.78f),GOLD);
        }
    }
}
