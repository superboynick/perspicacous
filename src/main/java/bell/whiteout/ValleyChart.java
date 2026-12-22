package bell.whiteout;

import bell.Session;
import bell.game.Run;
import bell.game.Trace;
import bell.ui.Canvas;
import bell.ui.CourseChart;

import static bell.ui.Canvas.*;
import static bell.whiteout.Valley.Kind.*;
import static java.lang.Math.*;

/** An overhead survey of the same rotated obstacles used by the ski physics. */
public final class ValleyChart extends CourseChart {
    private final Whiteout game;
    private final Valley valley;
    private final Footprint[] shapes;
    private final float[] bank;

    public ValleyChart(Canvas canvas,Whiteout game) {
        super(canvas);
        this.game=game;
        valley=game.valley;
        include(0,0);include(valley.width,valley.depth);
        shapes=new Footprint[valley.solids.size()];
        for(int i=0;i<shapes.length;i++)shapes[i]=new Footprint(valley.solids.get(i));
        bank=valley.hasIce()?new float[(int)ceil(valley.depth/2)+1]:new float[0];
        for(int i=0;i<bank.length;i++)bank[i]=valley.riverX(i*2);
    }

    /** The building footprint and roof axis use the inverse of Solid.localX/Z. */
    private final class Footprint {
        final Valley.Solid solid;
        final float ax,az,bx,bz,cx,cz,dx,dz;
        Footprint(Valley.Solid s){
            solid=s;
            float u=s.cos*s.halfX,v=-s.sin*s.halfX,w=s.sin*s.halfZ,h=s.cos*s.halfZ;
            ax=s.x-u-w;az=s.z-v-h; bx=s.x+u-w;bz=s.z+v-h;
            cx=s.x+u+w;cz=s.z+v+h; dx=s.x-u+w;dz=s.z-v+h;
            include(ax,az);include(bx,bz);include(cx,cz);include(dx,dz);
        }
        void block(int body,int edge) {
            float a=sx(ax),b=sy(az),d=sx(bx),e=sy(bz),f=sx(cx),g=sy(cz),h=sx(dx),i=sy(dz);
            c.quad(a,b+2,d,e+2,f,g+2,h,i+2,BLACK,.98f);
            c.quad(a,b,d,e,f,g,h,i,body,1);
            c.line(a,b,d,e,detail?1.7f:1,edge,.97f);
            if(!detail)return;
            if(solid.kind==SHED) {
                // Crisp pitched roof line in the same orange as the rescue huts.
                c.quad(a,b,d,e,(d+f)*.5f,(e+g)*.5f,(a+h)*.5f,(b+i)*.5f,edge,.38f);
                c.line((a+h)*.5f,(b+i)*.5f,(d+f)*.5f,(e+g)*.5f,1.4f,edge,.95f);
            } else if(solid.kind==RIDGE) {
                float x=sx(solid.x),z=sy(solid.z);
                c.tri(a,b,d,e,x,z,edge,.38f);
                c.tri(a,b,x,z,h,i,edge,.13f);
            }
        }
        void draw() {
            float x=sx(solid.x),z=sy(solid.z);
            switch(solid.kind) {
                case RIDGE -> block(0x181f32,0x5d7c9d);
                case SHED -> block(0x854332,0xff9253);
                case DECK -> block(0x434a65,0x99a1b1);
                case RADAR -> {
                    block(0x506889,0xb7cadd);
                    if(detail)c.circle(x,z,2.1f*k,1.6f,0xc4d8e6,.79f);
                }
                case LOG,SLIT -> {
                    float width=solid.kind==SLIT?2.2f:1;
                    line((ax+dx)*.5f,(az+dz)*.5f,(bx+cx)*.5f,(bz+cz)*.5f,
                            max(1.4f,width*k),solid.kind==SLIT?0xe58447:0xac8265,.96f);
                }
                case PINE,SPRING -> {
                    boolean launch=solid.kind==SPRING;
                    if(!detail&&!launch)return;
                    float r=detail?min(8,k*1.68f):2.5f;
                    if(launch)r*=1.22f;
                    c.tri(x-r,z+r*.68f,x,z-r*1.22f,x+r,z+r*.68f,0x121d24,1);
                    c.tri(x-r*.8f,z+r*.45f,x,z-r*.94f,x+r*.8f,z+r*.45f,launch?0xffb13a:0x479385,1);
                }
                case PYLON -> { if(detail)c.rect(x-2,z-2,4,4,0x849fb6); }
                default -> { }
            }
        }
    }

    private void river(){
        float width=Valley.ICE_HALF_WIDTH*k;
        for(int i=1;i<bank.length;i++){
            float ax=sx(bank[i-1]),bx=sx(bank[i]),az=sy(i*2-2),bz=sy(min(i*2,valley.depth));
            c.quad(ax-width,az,ax+width,az,bx+width,bz,bx-width,bz,0x246181,.98f);
            if(detail)for(int side=-1;side<=1;side+=2)
                c.line(ax+width*side,az,bx+width*side,bz,1.35f,0x4eb1c6,.9f);
        }
    }

    @Override protected void terrain(Session session) {
        float x=sx(0),y=sy(0),width=valley.width*k,height=valley.depth*k;
        c.rect(x,y,width,height,0x2b4055,.98f);
        if(detail)for(int i=10;i<max(valley.depth,valley.width);i+=10){
            if(i<valley.width)c.rect(sx(i),y,1,height,0x6a809b,.18f);
            if(i<valley.depth)c.rect(x,sy(i),width,1,0x6a809b,.18f);
        }
        river();
        if(detail)for(Valley.Cable tram:valley.cables)
            line(tram.x1(),tram.z1(),tram.x2(),tram.z2(),1.25f,0xa9b8d6,.55f);
        for(Footprint shape:shapes)shape.draw();
        if(detail)for(Valley.Solid crate:game.aid){
            float a=sx(crate.x),b=sy(crate.z);
            c.rect(a-5,b-5,10,10,0x224345);
            c.rect(a-1,b-4,2,8,0x90e8b4);
            c.rect(a-4,b-1,8,2,0x90e8b4);
        }
    }

    @Override protected void markers(Session s){
        if(!live||detail) for(Trace.Split split:s.trace.splits)
            diamond(split.x(),split.z(),6.2f,ICE);
        for(Swarm.Drone drone:game.swarm.drones) if(drone.alive()) {
            diamond(drone.x,drone.z,detail?7.6f:3.3f,RED);
            if(detail)c.diamond(sx(drone.x),sy(drone.z),2.8f,WHITE,1);
        }
        if(live||s.state()!=Run.State.CLEARED)
            ring(valley.endX,valley.endZ,detail?10.7f:5.1f,MINT);
    }
}
