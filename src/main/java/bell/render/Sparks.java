package bell.render;

import bell.game.Cue;
import bell.game.Trace;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import java.util.Random;
import static bell.render.Palette.*;
import static java.lang.Math.*;

/** Short, sharp paper fragments. A bounded pool absorbs repeated bursts. */
final class Sparks {
    private static final int COUNT=460;
    private static final class Chip { float x,y,z,vx,vy,vz,r,ttl; int color; }
    private final Chip[] chips=new Chip[COUNT];
    private final Random random=new Random(285L);
    private int index;

    Sparks(){ for(int i=0;i<COUNT;i++) chips[i]=new Chip(); }
    void clear(){
        for(Chip chip:chips) chip.ttl=0;
        index=0;
        random.setSeed(285L);
    }

    void emit(Cue event,int style) {
        int color,amount;
        switch(event.kind()){
            case IMPACT -> { color=GOLD; amount=7; }
            case BREAK -> { color=style==1?0xff6726:0xff391c; amount=32; }
            case SEAL -> { color=style==2?GOLD:MINT; amount=33; }
            case HIT, STRIKE -> { color=0xffb334; amount=12; }
            case PARRY, BOOST, DEMON -> { color=style==0?PURPLE:CYAN; amount=21; }
            case WIN, EXIT -> { color=GOLD; amount=54; }
            default -> { return; }
        }
        for(int j=0;j<amount;j++) {
            Chip c=chips[index++%COUNT];
            c.x=event.x(); c.y=event.y(); c.z=event.z();
            c.vx=(random.nextFloat()-.5f)*13; c.vy=random.nextFloat()*8-2; c.vz=(random.nextFloat()-.5f)*13;
            c.r=.013f+random.nextFloat()*.09f;
            c.ttl=.18f+random.nextFloat()*.32f;
            c.color=j%8==0?INK:j%5==0?IVORY:color;
        }
    }

    void draw(InkMesh m,float dt,PerspectiveCamera eye){
        m.glow(.9f);
        for(Chip c:chips){
            if(c.ttl<=0) continue;
            c.ttl-=dt;
            if(c.ttl<=0) continue;
            c.x+=c.vx*dt; c.y+=c.vy*dt; c.z+=c.vz*dt;
            c.vy-=19*dt;
            // A pickup burst may start directly inside the player's view.
            // Bound the projected size of the tip as it passes the eye so a
            // single fleck cannot cover the sky or the aiming point.
            float depth=(c.x-eye.position.x)*eye.direction.x+(c.y-eye.position.y)*eye.direction.y
                    +(c.z-eye.position.z)*eye.direction.z;
            if(depth<.23f)continue;
            float extent=(float)sqrt(c.vx*c.vx+c.vy*c.vy+c.vz*c.vz)+1.74f;
            float r=min(c.r*min(1,c.ttl*6),(depth-.23f)*.157f/extent);
            m.tri(c.x-r,c.y,c.z,c.x+r,c.y-r,c.z+r,c.x+c.vx*r,c.y+c.vy*r,c.z+c.vz*r,c.color);
        }
        m.glow(0);
    }

    void ghost(InkMesh m, Trace trace,float t,float x,float z) {
        if(trace==null || t<=.05f) return;
        Trace.Sample s=trace.position(t);
        if(s==null || hypot(s.x()-x,s.z()-z)<1.35f) return;
        m.mat(InkMesh.GHOST);
        m.push(); m.translate(s.x(),s.y(),s.z()); m.rotateY((float)-toDegrees(s.yaw()));
        int c=0x9ae7ff;
        m.rod(0,.72f,.09f,0,1.42f,-.04f,.16f,.31f,6,c);
        m.rod(0,1.46f,-.12f,0,1.84f,-.14f,.19f,.16f,7,c);
        float foot=(float)sin(t*15)*.48f;
        for(int side=-1;side<=1;side+=2){
            m.rod(side*.14f,.86f,.083f,side*.21f,.12f,foot*side+.17f,.122f,.067f,6,c);
            m.rod(side*.21f,1.39f,-.08f,side*.34f,.96f,-foot*side,.09f,.063f,5,c);
        }
        m.pop(); m.mat(0);
    }
}
