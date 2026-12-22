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
    private boolean airborne;
    public float x,y,z;

    public void beforeTick(Runner p){
        tracked=p;
        lastX=p.x;
        lastY=p.y;
        lastZ=p.z;
        airborne=!p.grounded;
    }

    public void reset(){
        tracked=null;
        x=y=z=0;
    }

    /** Half a tick of visual delay at steady speed. Never project the
     * mouse, a checkpoint teleport or the eye-height change under a beam. */
    public void sample(Runner p,double phase){
        x=y=z=0;
        if(tracked!=p || phase<0 || phase>1)return;
        float dx=p.x-lastX,dz=p.z-lastZ,dy=p.y-lastY;
        if(dx*dx+dz*dz>.4f*.4f || abs(dy)>.30f)return;
        float fraction=(float)phase-.5f;
        if(fraction>0){
            if(p.vx*dx<=0) dx=0;
            if(p.vz*dz<=0) dz=0;
        }
        float length=(float)sqrt(dx*dx+dz*dz);
        float amount=length>.16f?copySign(min(abs(fraction),.08f/length),fraction):fraction;
        x=dx*amount;
        z=dz*amount;
        if(airborne && !p.grounded && !p.low && p.vy*dy>0)
            y=max(-.04f,min(.04f,dy*fraction));
    }
}
