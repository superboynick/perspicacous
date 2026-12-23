package bell.ui;

import bell.Session;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Shade;
import bell.game.Terrain;
import bell.game.Weapon;

import static bell.game.Maze.*;
import static bell.ui.Canvas.*;
import static java.lang.Math.*;

/** One north-up plan for the HUD, split viewer and post-run trace. Heights
 * and obstacles come from the live cells, including opened bars and broken
 * boards. Weapons are drawn from the simulation, never their spawn list. */
final class WellChart extends CourseChart {
    static final int LOW=0x393f58,HIGH=0x476fa5,RAIL=0x9edbff,LOCK=0xffa13c,STEEL=0x8291ad;
    private final Terrain heights;

    WellChart(Canvas canvas,Session session){
        super(canvas);
        heights=session.bell.maze.terrain;
        include(0,0);
        include(session.width(),session.depth());
    }

    @Override protected void terrain(Session game){
        Maze map=game.bell.maze;
        float w=k*CELL;
        boolean large=detail && w>=24;
        for(int row=0;row<map.depth;row++)for(int col=0;col<map.width;col++){
            char cell=map.at(col,row);
            if(cell=='#')continue;
            float x=sx(col*CELL),y=sy(row*CELL);
            char h=heights.at(col,row);
            boolean ramp=Terrain.ramp(h);
            int color=h=='X'?HIGH:ramp?h<'a'?0x43608c:0x3f5072:LOW;
            c.rect(x,y,w+.33f,w+.33f,color,1);
            if(h=='X'){
                if(heights.at(col,row-1)=='.')c.rect(x,y,w,large?2.4f:1,RAIL,.88f);
                if(heights.at(col,row+1)=='.')c.rect(x,y+w-(large?2.4f:1),w,large?2.4f:1,RAIL,.88f);
            }
            if(h=='B')bridge(x,y,w,game.player.y>=Terrain.DECK-.01f);
            if(ramp)ramp(x+w*.5f,y+w*.5f,w,Character.toUpperCase(h));
            if(cell=='%')boards(c,x+w*.5f,y+w*.5f,w*.84f);
            if(cell=='c'){
                c.rect(x,y,w,w,0x716089,.82f);
                if(large)for(int i=0;i<3;i++)
                    c.line(x+w*.16f,y+w*(.28f+.22f*i),x+w*.84f,y+w*(.28f+.22f*i),2.5f,PLUM,.93f);
            }
        }
        for(Maze.Lock door:map.locks){
            Maze.Point p=door.cell();
            if(map.at(p.col(),p.row())!='#')continue;
            float x=sx(p.x()),y=sy(p.z());
            lock(c,x,y,w,door.cost(),large);
        }
    }

    private void bridge(float x,float y,float w,boolean above){
        if(detail)for(int i=0;i<3;i++)
            c.rect(x+w*.44f,y+(i*.32f+.07f)*w,w*.12f,w*.18f,STEEL,.95f);
        c.rect(x,y+.10f*w,w,.80f*w,HIGH,above?.97f:.50f);
        float t=max(1,.068f*w);
        c.rect(x,y+.11f*w,w,t,RAIL,1);
        c.rect(x,y+.89f*w-t,w,t,RAIL,1);
    }

    @Override protected boolean covered(float x,float y,float z){
        return y<Terrain.UNDER && heights.bridge(tile(x),tile(z));
    }

    private void ramp(float x,float y,float w,char h){
        float a=h=='E'?1:h=='W'?-1:0,b=h=='N'?-1:h=='S'?1:0;
        float reach=w*.17f,cross=w*.27f;
        float q=x+reach*a,r=y+reach*b;
        float l=x-reach*a,p=y-reach*b;
        float t=max(1.05f,w*.08f);
        c.line(l-cross*b,p+cross*a,q,r,t,RAIL,1);
        c.line(l+cross*b,p-cross*a,q,r,t,RAIL,1);
    }

    static void boards(Canvas c,float x,float y,float d){
        c.rect(x-.5f*d,y-.5f*d,d,d,0x392537,1);
        c.line(x-.37f*d,y-.37f*d,x+.37f*d,y+.37f*d,max(1,d*.14f),GOLD,1);
        c.line(x-.37f*d,y+.37f*d,x+.37f*d,y-.37f*d,max(1,d*.14f),GOLD,1);
    }

    static void lock(Canvas c,float x,float y,float w,int count,boolean number){
        if(!number){
            c.rect(x-w*.36f,y-w*.36f,w*.72f,w*.72f,LOCK,.82f);
            return;
        }
        c.circle(x,y-.16f*w,.215f*w,.082f*w,LOCK,1);
        c.rect(x-w*.39f,y-w*.19f,.78f*w,.60f*w,LOCK,1);
        c.text(Face.MONO,String.valueOf(count),x,y+.116f*w,w*.39f,BLACK,MID,w*.57f);
    }

    static void weapon(Canvas c,float x,float y,float size,boolean pistol){
        float d=size;
        if(pistol){
            c.rect(x-d*.58f,y-d*.33f,d*1.16f,d*.66f,BLACK,1);
            c.rect(x-d*.54f,y-d*.16f,d*.55f,d*.82f,BLACK,1);
            c.rect(x-d*.48f,y-d*.25f,d*.96f,d*.32f,GOLD,1);
            c.slash(x-d*.49f,y,d*.29f,d*.53f,d*.12f,GOLD,1);
            c.rect(x-d*.4f,y-d*.35f,d*.17f,d*.17f,WHITE,1);
        }else{
            c.line(x-d*.44f,y+d*.44f,x+d*.38f,y-d*.38f,d*.41f,BLACK,1);
            c.tri(x-d*.27f,y+d*.17f,x+d*.45f,y-d*.56f,x+.17f*d,y+.13f*d,ICE,1);
            c.line(x-.22f*d,y+.14f*d,x+d*.45f,y-d*.56f,max(1,d*.081f),WHITE,1);
            c.line(x-.33f*d,y+.04f*d,x-.02f*d,y+d*.35f,d*.12f,GOLD,1);
            c.line(x-.20f*d,y+.21f*d,x-.41f*d,y+.43f*d,d*.15f,WHITE,1);
        }
    }

    @Override protected void markers(Session game){
        Run run=game.bell;
        Maze map=run.maze;
        float w=k*CELL;
        if(live){
            if(detail && w>23)for(Maze.Point hoop:map.rings)
                ring(hoop.x(),hoop.z(),w*.24f,PLUM);
            for(Weapon item:run.chainMoves.weapons.items){
                if(!item.available())continue;
                float x=sx(item.x),y=sy(item.z);
                if(detail && w>23)weapon(c,x,y,w*.55f,item.pistol());
                else if(run.chainMoves.weapons.empty())c.rect(x-2,y-2,4,4,item.pistol()?GOLD:ICE,1);
            }
            for(Shade enemy:run.shades)if(enemy.alive()){
                diamond(enemy.x,enemy.z,max(2.6f,w*.29f),RED);
                if(detail && w>23 && enemy.weapon!=null && enemy.weapon.pistol() && enemy.weapon.ammo()>0)
                    c.rect(sx(enemy.x)-w*.11f,sy(enemy.z)-w*.05f,w*.22f,w*.10f,WHITE,1);
            }
        }
        for(int i=0;i<map.seals.size();i++){
            Maze.Point p=map.seals.get(i);
            if(!run.taken[i]){
                float r=max(3.4f,w*.41f);
                diamond(p.x(),p.z(),r,MINT);
                if(r>8)c.diamond(sx(p.x()),sy(p.z()),r*.49f,0x133647,1);
            }else if(!live)diamond(p.x(),p.z(),6.4f,ICE);
        }
        if(live||game.state()!=Run.State.CLEARED)
            ring(map.exit.x(),map.exit.z(),max(4.1f,w*.61f),GOLD);
    }
}
