package bell.render;

import bell.game.Runner;

import static java.lang.Math.*;

/**
 * Position the camera between 120 Hz ticks. Only the rendered eye moves.
 * Aim, hit tests, race times, ghost traces and input tapes keep the exact
 * position of the latest completed step.
 */
public final class CameraOffset {
    private Runner tracked;
    private float lastX,lastY,lastZ;
    private boolean airborne,low;
    public float x,y,z;
    float fraction;

    public void beforeTick(Runner p){
        tracked=p;
        lastX=p.x;
        lastY=p.y;
        lastZ=p.z;
        airborne=!p.grounded;
        low=p.low;
    }

    public void reset(){
        tracked=null;
        x=y=z=fraction=0;
    }

    /**
     * The eye travels one whole step per tick at steady speed. Normally
     * the interval is centred on the player. At dash speeds slide the
     * whole interval backwards, so the far end stays within the forward
     * limit. Clamping both ends would make alternate frames travel
     * different distances. Never predict a mouse angle or a crouch.
     */
    public void sample(Runner p,double phase){
        x=y=z=fraction=0;
        if(tracked!=p || phase<0 || phase>1)return;
        fraction=(float)phase;
        float dx=p.x-lastX,dz=p.z-lastZ,dy=p.y-lastY;
        float distance=(float)sqrt(dx*dx+dz*dz);
        if(distance>.4f)return;
        // A short manual recovery on the start deck is still a teleport.
        if(distance>0 && p.speed==0 && p.vx==0 && p.vz==0)return;
        float amount=interval((float)phase,distance,.08f,.21f);
        if(amount>0){
            if(p.vx*dx<=0) dx=0;
            if(p.vz*dz<=0) dz=0;
        }
        x=dx*amount;
        z=dz*amount;
        // A vault may move the feet by a metre in one tick while the
        // hands and eye keep moving forward normally.
        if(!low && !p.low && ((airborne && !p.grounded && p.vy*dy>0 && abs(dy)<=.30f)
                || (!airborne && p.grounded && abs(dy)<.08f)))
            y=dy*interval((float)phase,abs(dy),.04f,.18f);
    }

    private static float interval(float phase,float distance,float ahead,float behind){
        if(distance<=2*ahead)return phase-.5f;
        return max(-behind/distance,phase-1+ahead/distance);
    }
}
