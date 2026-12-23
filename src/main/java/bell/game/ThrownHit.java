package bell.game;

import static java.lang.Math.*;

/** Continuous flight tests, measured from the near end of a one-tick segment. */
final class ThrownHit {
    private ThrownHit() {}

    static float sphere(float x,float y,float z,float dx,float dy,float dz,float radius){
        float c=x*x+y*y+z*z-radius*radius;
        if(c<=0)return 0;
        float along=-(x*dx+y*dy+z*dz);
        if(along<0 || along*along<c)return Float.POSITIVE_INFINITY;
        return along-(float)sqrt(along*along-c);
    }

    /** The guard is a vertical capsule. A special case for a vertical ray
     * avoids division by zero when plunging onto a target directly below. */
    static float guard(Weapon w,Shade s,float dx,float dy,float dz) {
        float x=w.x-s.x,z=w.z-s.z,r=w.pistol()?.64f:.54f;
        float bottom=w.y-s.y-.44f, top=w.y-s.eye();
        float t=min(sphere(x,bottom,z,dx,dy,dz,r),sphere(x,top,z,dx,dy,dz,r));
        float a=dx*dx+dz*dz,b=dx*x+dz*z,c=x*x+z*z-r*r;
        if(c<=0 && bottom>=0 && top<=0)return 0;
        if(a>1e-10f && b*b>=a*c) {
            float enter=(-b-(float)sqrt(b*b-a*c))/a;
            if(enter>=0 && bottom+enter*dy>=0 && top+enter*dy<=0)t=min(t,enter);
        }
        return t;
    }
}
