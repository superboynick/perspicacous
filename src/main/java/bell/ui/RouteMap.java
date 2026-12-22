package bell.ui;

import bell.Session;
import bell.game.*;
import java.util.List;

import static bell.ui.Canvas.*;
import static java.lang.Math.*;

/** The same map transform is used in the live maze and at the timing desk. */
final class RouteMap {
    private final Canvas c;
    private float x,z,k;

    RouteMap(Canvas canvas) { c=canvas; }
    private float sx(float a){return x+k*a;}
    private float sy(float a){return z+k*a;}

    void draw(Session game,Trace old,float l,float t,float w,float h,boolean live,boolean detail) {
        float minX=0,minZ=0,maxX=game.width(),maxZ=game.depth();
        if(game.bell==null && !game.trace.points.isEmpty()) {
            minX=minZ=Float.POSITIVE_INFINITY;
            maxX=maxZ=Float.NEGATIVE_INFINITY;
            for(Trace.Sample point:game.trace.points) {
                minX=min(minX,point.x());maxX=max(maxX,point.x());
                minZ=min(minZ,point.z());maxZ=max(maxZ,point.z());
            }
            if(old!=null) for(Trace.Sample point:old.points) {
                minX=min(minX,point.x());maxX=max(maxX,point.x());
                minZ=min(minZ,point.z());maxZ=max(maxZ,point.z());
            }
            // A drone can be hit across the valley while the player is still
            // beside the start gate. Include every mark that will be drawn.
            for(Trace.Split split:game.trace.splits){
                minX=min(minX,split.x());maxX=max(maxX,split.x());
                minZ=min(minZ,split.z());maxZ=max(maxZ,split.z());
            }
            minX-=5;minZ-=5;maxX+=5;maxZ+=5;
        }
        k=min(w/(maxX-minX),h/(maxZ-minZ));
        x=l+(w-(maxX-minX)*k)*.5f-minX*k;
        z=t+(h-(maxZ-minZ)*k)*.5f-minZ*k;
        c.rect(l-7,t-7,w+14,h+14,BLACK,live&&!detail?.84f:.96f);
        if(game.bell!=null) {
            Maze map=game.bell.maze;
            float s=k*Maze.CELL;
            for(int row=0;row<map.depth;row++) {
                for(int col=0;col<map.width;col++){
                    char tile=map.at(col,row);
                    if(tile=='#')continue;
                    int color=switch(tile){
                        case '=', 'v', '%' -> 0x785943;
                        case '^', 'g', 'c' -> 0x7560ac;
                        default -> 0x484c60;
                    };
                    c.rect(x+col*s,z+row*s,s+.28f,s+.28f,color,.90f);
                }
            }
            for(int i=0;i<map.seals.size();i++){
                Maze.Point p=map.seals.get(i);
                if(!live||!game.bell.taken[i]) c.diamond(sx(p.x()),sy(p.z()),max(3.4f,s*.62f),MINT,1);
            }
            if(live) for(Shade enemy:game.bell.shades) if(enemy.alive())
                c.diamond(sx(enemy.x),sy(enemy.z),max(2.65f,s*.38f),RED,1);
            float ex=sx(map.exit.x()),ez=sy(map.exit.z());
            c.circle(ex,ez,max(4.1f,s*.78f),max(1.7f,s*.19f),GOLD,1);
        } else {
            for(int i=1;i<=9;i++) {
                c.rect(l+i*w/10,t,1,h,0x3d4059,.48f);
                c.rect(l,t+i*h/10,w,1,0x3d4059,.48f);
            }
        }
        if(old!=null&&!live) path(old,0x847c9c,4,.86f);
        if (!live||detail) path(game.trace,WHITE,live?2:3,.93f);
        if(!live) {
            for(Trace.Split s:game.trace.splits)c.diamond(sx(s.x()),sy(s.z()),6.4f,ICE,1);
            if(!game.trace.points.isEmpty()) {
                Trace.Sample first=game.trace.points.get(0);
                c.circle(sx(first.x()),sy(first.z()),8,3,GOLD,1);
            }
        }
        Runner p=game.player;
        float x=sx(p.x),y=sy(p.z);
        if(!live){ c.circle(x,y,10,3.3f,RED,1); c.diamond(x,y,4,RED,1); return; }
        float dx=(float)sin(p.yaw),dy=(float)-cos(p.yaw);
        float arrow=detail?14:7;
        c.tri(x+dx*arrow*1.38f,y+dy*arrow*1.38f,x+dy*arrow*.68f-dx*arrow*.58f,
                y-dx*arrow*.68f-dy*arrow*.58f,x-dy*arrow*.68f-dx*arrow*.58f,
                y+dx*arrow*.68f-dy*arrow*.58f,WHITE,1);
    }

    private void path(Trace trace,int col,float width,float alpha) {
        List<Trace.Sample> pts=trace.points;
        int step=max(1,pts.size()/1150);
        for (int i=0;i<pts.size()-1;i+=step) {
            Trace.Sample a=pts.get(i),b=pts.get(min(i+step,pts.size()-1));
            if(hypot(a.x()-b.x(),a.z()-b.z())<max(8,step*3f))
                c.line(sx(a.x()),sy(a.z()),sx(b.x()),sy(b.z()),width,col,alpha);
        }
    }
}
