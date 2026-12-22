package bell.render;

import bell.game.Maze;
import bell.game.Stage;
import java.util.Random;
import java.util.function.Consumer;

import static bell.render.InkMesh.*;
import static bell.render.Palette.*;
import static java.lang.Math.*;

/** Concentric ranges outside a rectangular, playable valley. Each mountain has
 * three irregular, separately lit ridgelines and a deliberately asymmetric peak. */
final class Foothills {
    private record Point(float x,float y,float z) {}
    private final InkMesh pen;
    private final Palette palette;
    private final float cx,cz;
    private final boolean snow,night;
    private final Random random;

    Foothills(InkMesh pen,Maze maze,Stage stage){
        this.pen=pen;
        cx=maze.width*Maze.CELL*.5f;
        cz=maze.depth*Maze.CELL*.5f;
        palette=Palette.of(stage);
        snow=stage==Stage.SNOW;
        night=stage==Stage.MARKET||stage==Stage.ECLIPSE;
        random=new Random(621721+stage.ordinal()*2197);
    }

    private float between(float a,float b) {return a+(b-a)*random.nextFloat();}
    private int blend(int a,int b,float f) {
        int c=0;
        for(int shift=0;shift<=16;shift+=8)
            c|=round((a>>shift&255)*(1-f)+(b>>shift&255)*f)<<shift;
        return c;
    }

    void draw(Consumer<InkMesh> flush) {
        for(int layer=0;layer<2;layer++){
            int peaks=layer==0?36:52;
            float reach=layer==0?75:36;
            for(int index=0;index<peaks;index++) {
                double angle=(index+layer*.5+between(-.19f,.19f))*2*PI/peaks;
                float dx=(float)sin(angle),dz=-(float)cos(angle);
                // Project the direction onto the padded rectangle. An ellipse
                // would collide with course corners on the longest streets.
                float length=min((cx+reach)/abs(dx),(cz+reach)/abs(dz));
                float x=cx+dx*length,z=cz+dz*length;
                float radius=layer==0?between(26,46):between(15,26);
                float h=layer==0?between(34,73):between(9,36);
                if(dz<-.8f && abs(dx)<.37f) h*=.71f;
                range(x,z,radius,h,layer);
                if(index%6==5)flush.accept(pen);
            }
            flush.accept(pen);
        }
    }

    private void range(float x,float z,float radius,float height,int layer) {
        int count=7+random.nextInt(3);
        Point[][] bands=new Point[3][count];
        float lean=radius*between(-.3f,.3f);
        Point top=new Point(x+lean,height,z+radius*between(-.25f,.25f));
        float phase=between(-1,1);
        for(int i=0;i<count;i++) {
            double a=phase+2*PI*i/count;
            float dx=(float)sin(a),dz=(float)cos(a);
            float r=radius*between(.88f,1.08f);
            bands[0][i]=new Point(x+dx*r,-10,z+dz*r);
            bands[1][i]=new Point(x+dx*r*between(.51f,.83f)+lean*.24f,
                    height*between(.27f,.47f),z+dz*r*between(.51f,.83f));
            bands[2][i]=new Point(x+dx*r*between(.17f,.47f)+lean*.75f,
                    height*between(.58f,.88f),z+dz*r*between(.17f,.47f));
        }
        int rock=blend(palette.roof(),palette.shade(),.65f);
        int sunny=blend(palette.timber(),palette.horizon(),night?.18f:.53f);
        if(snow)sunny=0x95bcd2;
        int frost=night?0xd7779b:snow?0xfaffff:blend(palette.horizon(),PAPER,.54f);
        pen.mat(SKYLINE);
        pen.glow(layer==0?.13f:.68f);
        for(int i=0;i<count;i++) {
            int j=(i+1)%count;
            float angle=phase+(float)(2*PI*(i+.5)/count);
            float sun=.5f+.5f*(float)sin(angle-.44f);
            int color=blend(rock,sunny,sun*.87f);
            for(int band=0;band<2;band++) {
                Point a=bands[band][i],b=bands[band][j],c=bands[band+1][j],d=bands[band+1][i];
                tri(a,b,c,tint(color,between(.67f,.89f)+band*.11f));
                tri(a,c,d,tint(color,between(.82f,1.06f)+band*.12f));
                if(band==1&&layer==1&&i%2==0){
                    int trees=random.nextInt(5);
                    for(int f=0;f<trees;f++){
                        float k=(f+.5f)/trees;
                        float px=d.x+(c.x-d.x)*k,pz=d.z+(c.z-d.z)*k,py=d.y+(c.y-d.y)*k;
                        pine(px,py-2,pz,between(3.1f,8.7f));
                    }
                }
            }
            boolean cap=snow||layer==0&&height>58;
            tri(bands[2][i],bands[2][j],top,
                    cap?blend(color,frost,.32f+.67f*sun):tint(color,between(.91f,1.24f)));
        }
        pen.glow(0);
        pen.mat(PLAIN);
    }

    private void pine(float x,float y,float z,float height) {
        int col=blend(palette.foliage(),palette.roof(),.58f);
        float rx=z-cz,rz=cx-x;
        float norm=(float)hypot(rx,rz);
        for(int b=0;b<3;b++){
            float w=height*(.24f-b*.042f)/norm;
            float ty=y+height*(.18f+b*.21f);
            pen.tri(x-rx*w,ty,z-rz*w,x+rx*w,ty,z+rz*w,x,ty+height*.44f,z,col);
        }
    }

    private void tri(Point a,Point b,Point c,int rgb){
        pen.tri(a.x,a.y,a.z,b.x,b.y,b.z,c.x,c.y,c.z,rgb);
    }
}
