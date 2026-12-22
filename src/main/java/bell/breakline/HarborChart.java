package bell.breakline;

import bell.Session;
import bell.game.Run;
import bell.ui.Canvas;
import bell.ui.CourseChart;
import java.util.ArrayList;
import java.util.List;

import static bell.breakline.Course.*;
import static bell.ui.Canvas.*;
import static java.lang.Math.*;

/** Horizontal projection of the real inclined decks and alternative routes.
 * Heights determine paint order and occlude the lower runner at overpasses. */
public final class HarborChart extends CourseChart {
    private static final int MAIN=0x5e6982, SIDE=0x357095, RAIL=0x37dcef, WALL=0xffbd36;
    private static final int EDGES=12;
    private static final float[] DX=new float[EDGES+1], DZ=new float[EDGES+1];
    static {
        for(int i=0;i<=EDGES;i++){
            DX[i]=(float)cos(i*2*PI/EDGES);
            DZ[i]=(float)sin(i*2*PI/EDGES);
        }
    }

    private final Breakline game;
    private final Course course;
    private final List<Layer> layers=new ArrayList<>();
    private final String[] numbers;
    private record Layer(float y,Deck deck,Point hub,Leg leg,float radius) {}

    public HarborChart(Canvas c,Breakline game){
        super(c);
        this.game=game;
        course=game.course;
        for(Deck deck:course.decks) {
            add(new Layer((deck.a.y()+deck.b.y())*.5f,deck,null,null,0));
        }
        for(Point hub:course.hubs) hub(hub,HUB);
        numbers=new String[course.legs.size()];
        for(int i=0;i<numbers.length;i++){
            numbers[i]=Integer.toString(i+1);
            Leg leg=course.legs.get(i);
            if(leg.detourA!=null) {
                hub(leg.detourA,4.6f); hub(leg.detourB,4.6f);
            }
            add(new Layer((leg.a.y()+leg.b.y())*.5f,null,null,leg,0));
        }
    }

    /** Only a few dozen platforms. Build the order once per session. */
    private void add(Layer entry){
        int i=layers.size();
        while(i>0&&layers.get(i-1).y>entry.y)i--;
        layers.add(i,entry);
    }

    private void hub(Point p,float r) {
        include(p.x()-r,p.z()-r);include(p.x()+r,p.z()+r);
        add(new Layer(p.y(),null,p,null,r));
    }

    @Override protected boolean covered(float x,float y,float z){
        return course.floor(x,z,Float.POSITIVE_INFINITY,.6f)>y+5.2f;
    }

    private void platform(Layer layer,boolean shadow) {
        float rim=shadow?(detail?2.4f:1):0;
        if(layer.deck!=null){
            Deck d=layer.deck;
            line(d.a.x(),d.a.z(),d.b.x(),d.b.z(),max(2,k*d.width)+2*rim,
                    shadow?BLACK:d.bypass?SIDE:MAIN,1);
        } else {
            float x=sx(layer.hub.x()),z=sy(layer.hub.z()),r=layer.radius*k+rim;
            int color=shadow?BLACK:layer.radius==HUB?MAIN:SIDE;
            for(int i=0;i<EDGES;i++)
                c.tri(x,z,x+r*DX[i],z+r*DZ[i],x+r*DX[i+1],z+r*DZ[i+1],color,1);
        }
    }

    private void cross(Span s,float u,float width,float weight,int rgb){
        line(s.x(u,-width),s.z(u,-width),s.x(u,width),s.z(u,width),weight,rgb,1);
    }

    private void connection(Leg leg) {
        switch(leg.kind) {
            case WALL,RAIL -> {
                boolean rail=leg.kind==Kind.RAIL;
                float a=rail?RAIL_TIP:leg.entry,b=leg.length-a;
                float offset=rail?0:-leg.side*2.36f;
                int rgb=rail?RAIL:WALL;
                float width=detail?max(8,k*2.75f):max(2,k*2.4f);
                line(leg.x(a,offset),leg.z(a,offset),leg.x(b,offset),leg.z(b,offset),width+2,BLACK,1);
                line(leg.x(a,offset),leg.z(a,offset),leg.x(b,offset),leg.z(b,offset),width,rgb,1);
            }
            case LOW -> cross(leg,leg.length*.5f,4.25f,detail?3:1.35f,0xee6944);
            case GAP,LIFT -> {
                float u=leg.entry-.5f;
                cross(leg,u,4.6f,detail?2.3f:1.2f,WALL);
                cross(leg,leg.exit+.4f,4.9f,detail?1.9f:1.1f,0xb6bdcc);
                if(leg.kind==Kind.LIFT) {
                    ring(leg.x(u-2.1f,0),leg.z(u-2.1f,0),max(1.6f,2.83f*k),RAIL);
                }
            }
            default -> { }
        }
    }

    @Override protected void terrain(Session s) {
        int low=0;
        while(low<layers.size()){
            int high=low+1;
            while(high<layers.size()&&layers.get(high).y<layers.get(low).y+4)high++;
            // Layers at a common height share an outline. A second group of
            // outlines breaks the lower bridge where it passes underneath.
            for(int pass=0;pass<3;pass++){
                for(int i=low;i<high;i++){
                    Layer layer=layers.get(i);
                    if(layer.leg==null&&pass<2)platform(layer,pass==0);
                    if(layer.leg!=null&&pass==2)connection(layer.leg);
                }
            }
            low=high;
        }
    }

    @Override protected void markers(Session s) {
        for(int i=0;i<course.legs.size();i++) {
            if(i==numbers.length-1&&!live&&s.state()==Run.State.CLEARED)continue;
            Leg leg=course.legs.get(i);
            Span gate=leg.gate;
            boolean passed=i<game.gates,active=i==game.gates;
            int color=passed?ICE:active?GOLD:0xceab52;
            float weight=detail?3.6f:1.7f;
            cross(gate,0,6.1f,weight+2,BLACK);
            cross(gate,0,5.7f,weight,color);
            if(!detail) {
                if(active)diamond(gate.a.x(),gate.a.z(),4,GOLD);
                continue;
            }
            // Keep the chronological order readable when the track doubles
            // back. The race itself remains timed by the oriented gate plane.
            float x=sx(gate.a.x()),z=sy(gate.a.z());
            float width=i>=9?23:17;
            float height=active?23:18;
            c.slash(x-width*.5f-3,yOffset(z,height)-2,width+4,height+4,3,BLACK,1);
            c.slash(x-width*.5f-1,yOffset(z,height),width,height,3,color,1);
            c.text(Face.LABEL,numbers[i],x+.5f,z-.35f,active?13:11,BLACK,MID,width-4);
        }
    }

    private float yOffset(float z,float height){return z-height*.5f;}
}
