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
            case SLAY -> { color=0xffdc82; amount=13; }
            case GUARD_FIRE -> { color=0xff511e; amount=6; }
            case BREAK -> { color=style==1?0xff6726:0xff391c; amount=32; }
            case SEAL -> { color=style==2?GOLD:MINT; amount=33; }
            case HIT, STRIKE -> { color=0xffb334; amount=12; }
            case STOMP -> { color=0xffad36; amount=20; }
            case FLY_KICK -> { color=0x64ebff; amount=16; }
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

    void ghost(InkMesh m, Trace trace, bell.Session session, PerspectiveCamera eye) {
        GhostRunner.draw(m,trace,session,eye);
    }
}
