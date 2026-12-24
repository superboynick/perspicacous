package bell.render;

import bell.Session;
import bell.game.Runner;
import bell.game.Trace;
import bell.game.Trace.Sample;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import static java.lang.Math.*;

/** Derive the pose from the route so seeking and retrying give the same stride.
 * Older recordings contain only foot positions and a look angle. */
final class GhostRunner {
    private static final int INK=0x17367e, BLUE=0x087cc6, AQUA=0x14d4ef, ICE=0xc9faff;
    private static final float THIGH=.434f, SHIN=.424f;
    private static Track track;

    private static float mix(float a,float b,float f){ return a+(b-a)*f; }
    private static float unit(float f){ return max(0,min(1,f)); }

    /** Cache only the current completed recording. A break in the route splits
     * all motion estimates, including the two tangents used to smooth a turn. */
    private static final class Track {
        final Trace trace;
        final int key;
        final float[] phase,air,speed,vx,vz,low;
        Track(Trace trace,Session session) {
            this.trace=trace;
            key=session.key();
            int n=trace.points.size();
            phase=new float[n]; air=new float[n]; speed=new float[n];
            vx=new float[n]; vz=new float[n]; low=new float[n];
            for(int i=1;i<n;i++){
                Sample a=trace.points.get(i-1), b=trace.points.get(i);
                float dt=b.time()-a.time(), dx=b.x()-a.x(), dz=b.z()-a.z();
                float d=(float)hypot(dx,dz);
                // The fastest grapple moves at 34 m/s. Long recordings may
                // have been thinned to 10 Hz or less, so use the actual dt.
                if(dt<=0 || d>37*dt+.04f || abs(b.y()-a.y())>39*dt+.04f){
                    speed[i]=-1;
                    continue;
                }
                speed[i]=d/dt;
                vx[i]=dx/dt; vz[i]=dz/dt;
            }
            for(int i=0;i<n;i++){
                Sample p=trace.points.get(i);
                if(p.hasPose()){
                    low[i]=p.low()?1:0;
                    air[i]=p.grounded()?0:1;
                } else if(session.bell!=null){
                    float floor=session.bell.maze.floorAt(p.x(),p.z(),Runner.RADIUS);
                    air[i]=unit((p.y()-floor)*2.4f);
                    if(session.bell.maze.lowRoof(p.x(),p.z(),Runner.RADIUS+.7f)) low[i]=1;
                } else if(i>0 && i+1<n && speed[i]>=0 && speed[i+1]>=0){
                    Sample a=trace.points.get(i-1), b=trace.points.get(i+1);
                    float up=(p.y()-a.y())/(p.time()-a.time());
                    float next=(b.y()-p.y())/(b.time()-p.time());
                    // Downward acceleration keeps knees tucked at the apex.
                    float gravity=2*(up-next)/(b.time()-a.time());
                    float apex=gravity<50?(gravity-15)/14:0;
                    air[i]=unit(max((abs(up+next)*.5f-3)/3,apex));
                }
            }
            // Ease into a tuck before reaching a low beam. Reject isolated
            // vertical impulses on a slope, keeping real jump arcs intact.
            for(int i=n-1;i>0;i--) if(speed[i]>=0){
                float dt=trace.points.get(i).time()-trace.points.get(i-1).time();
                low[i-1]=max(low[i-1],low[i]-6*dt);
                air[i-1]=min(air[i-1],air[i]+10*dt);
            }
            for(int i=1;i<n;i++) if(speed[i]>=0){
                float dt=trace.points.get(i).time()-trace.points.get(i-1).time();
                low[i]=max(low[i],low[i-1]-6*dt);
                air[i]=min(air[i],air[i-1]+10*dt);
                float ground=trace.points.get(i).sliding()?0:1-.5f*(air[i]+air[i-1]);
                // One step per 2.3 m. Limit cadence on bursts and rails.
                phase[i]=phase[i-1]+dt*min(speed[i]/4.6f,2.65f)*ground;
            }
        }

        int segment(float t){
            int lo=0,hi=phase.length-1;
            while(hi-lo>1){
                int mid=(lo+hi)>>>1;
                if(trace.points.get(mid).time()<=t) lo=mid; else hi=mid;
            }
            return hi;
        }
    }

    static void draw(InkMesh m,Trace trace,Session session,PerspectiveCamera eye) {
        float t=(float)session.time();
        if(trace==null || t<=.05f || trace.points.size()<2) return;
        int n=trace.points.size();
        if(t>trace.points.get(n-1).time() || t<trace.points.get(0).time()) return;
        Track path=track;
        if(path==null || path.trace!=trace || path.phase.length!=n || path.key!=session.key()){
            path=new Track(trace,session);
            track=path;
        }
        int i=path.segment(t);
        if(path.speed[i]<0) return;
        Sample a=trace.points.get(i-1), b=trace.points.get(i);
        float f=unit((t-a.time())/(b.time()-a.time()));
        float x=mix(a.x(),b.x(),f), y=mix(a.y(),b.y(),f), z=mix(a.z(),b.z(),f);
        float coverage=coverage(eye,x,z);
        if(coverage<=0) return;

        float look=a.yaw()+f*(float)IEEEremainder(b.yaw()-a.yaw(),PI*2);
        float vx=path.vx[i], vz=path.vz[i], speed=path.speed[i];
        int j=f<.5f?i-1:i+1;
        if(j>0 && j<n && path.speed[j]>=0){
            float w=abs(f-.5f);
            // A hard reversal must not make the runner jog backwards.
            if(vx*path.vx[j]+vz*path.vz[j]>=0){
                vx=mix(vx,path.vx[j],w);
                vz=mix(vz,path.vz[j],w);
            }
            speed=mix(speed,path.speed[j],w);
        }
        float yaw=speed>.18f?(float)atan2(vx,-vz):look;
        float step=mix(path.phase[i-1],path.phase[i],f);
        float air=mix(path.air[i-1],path.air[i],f);
        float low=mix(path.low[i-1],path.low[i],f);
        body(m,session.mode,x,y,z,look,yaw,step,speed,air,low,coverage);
    }

    private static float coverage(PerspectiveCamera eye,float x,float z) {
        float dx=x-eye.position.x, dz=z-eye.position.z;
        float distance=(float)sqrt(dx*dx+dz*dz);
        if(distance<1.35f) return 0;
        // Leave the sight line clear when overtaking in a narrow corridor.
        float cross=dx*eye.direction.z-dz*eye.direction.x;
        float central=unit((.74f-abs(cross))*2);
        return unit((distance-1.35f-central*.8f)/(.75f+central*.65f));
    }

    private static void body(InkMesh m,int mode,float x,float y,float z,float look,float yaw,
                             float step,float speed,float air,float low,float coverage) {
        // GHOST is full-bright. Its spare glow channel drives the near fade.
        m.mat(InkMesh.GHOST); m.glow(coverage);
        m.push(); m.translate(x,y,z); m.rotateY((float)-toDegrees(yaw));
        model(m,mode,step,speed,air,low,(float)sin(look-yaw));
        m.pop(); m.mat(0); m.glow(0);
    }

    /** Incoming positions are already interpolated. Animate the joints from
     * successive positions without storing or rebuilding a recording. */
    static final class Live {
        private Sample previous;
        private Session run;
        private float phase,vx,vz,air,low;

        void reset(){ previous=null; run=null; }

        void draw(InkMesh m,Sample p,Session session,PerspectiveCamera eye) {
            Sample q=previous;
            float dt=q==null?0:p.time()-q.time();
            float dx=q==null?0:p.x()-q.x(), dz=q==null?0:p.z()-q.z();
            float tuck=p.low() || p.sliding()?1:0, fly=p.hasPose() && !p.grounded()?1:0;
            if(run!=session || q==null || dt<0 || dt>.25f || hypot(dx,dz)>dt*48+.30f
                    || abs(p.y()-q.y())>dt*48+.30f) {
                // Spawn, reconnect or gate recovery. Never carry momentum across a teleport.
                phase=vx=vz=0;
                air=fly;
                low=tuck;
            } else if(dt>0) {
                float ease=1-(float)exp(-26*dt);
                vx=mix(vx,dx/dt,ease);
                vz=mix(vz,dz/dt,ease);
                air=mix(air,fly,unit(dt*12));
                low=mix(low,tuck,unit(dt*10));
                if(!p.sliding()) phase=(phase+dt*min((float)hypot(vx,vz)/4.6f,2.65f)*(1-air))%1;
            }
            previous=p;
            run=session;
            float alpha=coverage(eye,p.x(),p.z());
            if(alpha<=0) return;
            float speed=(float)hypot(vx,vz);
            float yaw=speed>.6f?(float)atan2(vx,-vz):p.yaw();
            body(m,session.mode,p.x(),p.y(),p.z(),p.yaw(),yaw,phase,speed,air,low,alpha);
            // A small cyan chevron above the helmet remains legible across long rail sections.
            float h=p.y()+2.06f-.72f*low;
            float size=min(.49f,.13f+session.player.dist(p.x(),p.z())*.007f);
            float sideX=eye.direction.z*size,sideZ=-eye.direction.x*size;
            m.mat(InkMesh.GHOST); m.glow(alpha);
            for(int side=-1;side<=1;side+=2) {
                float x=p.x()+side*sideX,z=p.z()+side*sideZ;
                m.tri(p.x(),h,p.z(),x,h+size,z,p.x(),h+.27f*size,p.z(),INK);
                m.tri(p.x(),h+.27f*size,p.z(),x,h+size,z,p.x(),h+.78f*size,p.z(),AQUA);
            }
            if(speed>15 && low<.4f) {
                // Taper from the heels along the actual travel direction on a burst.
                float span=unit((speed-15)/10)*1.22f;
                for(int side=-1;side<=1;side+=2) {
                    float x=p.x()+side*.16f*vz/speed,z=p.z()-side*.16f*vx/speed;
                    m.tri(x,p.y()+.26f,z,x,p.y()+.37f,z,
                            x-span*vx/speed,p.y()+.22f,z-span*vz/speed,ICE);
                }
            }
            m.mat(0); m.glow(0);
        }
    }

    // One stride, starting at heel strike. Positive joint angles bring a
    // hanging limb forward. Knees always bend back and elbows always forward.
    private static final int[] HIP={34,8,-29,-19,6,49,74,61};
    private static final int[] KNEE={27,32,17,82,127,122,103,58};
    private static final int[] TOE={0,4,35,67,69,58,27,4};
    private static final int[] ARM={-44,4,31,39,24,-13,-55,-74};
    private static final int[] ELBOW={79,77,88,91,87,84,77,83};
    private static float curve(int[] keys,float step){
        float u=step*8;
        int k=(int)u;
        float f=u-k, a=keys[(k+7)&7], b=keys[k&7], c=keys[(k+1)&7], d=keys[(k+2)&7];
        return b+.5f*f*(c-a+f*(2*a-5*b+4*c-d+f*(3*(b-c)+d-a)));
    }

    private record Pose(float thigh,float knee,float toe,float arm,float elbow) {
        float reach(){
            return (float)(THIGH*cos(toRadians(thigh))+SHIN*cos(toRadians(thigh-knee))+
                    .095*cos(toRadians(toe))+.175*sin(toRadians(toe)));
        }
    }

    private static Pose pose(float step,float run,float air,boolean lead,float low){
        float hip=mix(6,curve(HIP,step),run), knee=mix(12,curve(KNEE,step),run);
        float toe=max(0,curve(TOE,step)*run);
        float upper=mix(-10,curve(ARM,step),run), elbow=mix(20,curve(ELBOW,step),run);
        float shuffle=run*8*(float)sin(step*PI*2);
        return new Pose(mix(mix(hip,lead?77:-18,air),78+shuffle,low),
                mix(mix(knee,lead?102:67,air),145,low),
                mix(mix(toe,lead?15:65,air),0,low),
                mix(mix(upper,lead?-68:48,air),-34-shuffle,low),
                mix(mix(elbow,lead?64:92,air),110,low));
    }

    private static void model(InkMesh m,int mode,float step,float speed,float air,float low,float glance){
        float run=unit(speed/9), rush=unit((speed-10)/14);
        Pose right=pose(step,run,air,true,low), left=pose(step+.5f,run,air,false,low);
        float rise=.9f+.024f*run*(float)cos((step+.125f)*PI*4);
        float hip=max(mix(rise,.31f,low),max(right.reach(),left.reach()));
        float lean=mix(3+14*run+15*rush+5*air,52,low);
        m.translate(0,hip,.055f*run);
        leg(m,1,right); leg(m,-1,left);
        m.rotateX(-lean);
        m.rotateY(7*run*(1-air)*(float)cos(step*PI*2));
        m.push(); m.scale(1.29f,1,.85f);
        m.rod(0,-.073f,0,0,.14f,0,.154f,.116f,8,INK);
        m.rod(0,.076f,0,0,.42f,0,.132f,.191f,8,BLUE);
        m.rod(0,.34f,0,0,.48f,0,.183f,.17f,8,AQUA);
        m.rod(0,.46f,0,0,.555f,0,.17f,.09f,8,INK);
        m.pop();
        for(int side=-1;side<=1;side+=2){
            m.tri(0,.16f,.129f,side*.164f,.405f,.128f,0,.344f,.168f,ICE);
            m.tri(0,.16f,-.129f,side*.164f,.405f,-.128f,0,.344f,-.168f,ICE);
        }
        m.translate(0,.425f,0);
        m.rotateX(lean);
        arm(m,1,right); arm(m,-1,left);
        m.translate(0,.195f,-.044f-lean*.0024f);
        m.rotateY(-16*glance);
        helmet(m,mode);
    }

    private static void leg(InkMesh m,int side,Pose p){
        m.push(); m.translate(side*.111f,0,0);
        m.rotateX(p.thigh);
        m.rod(0,.03f,0,0,-THIGH,0,.107f,.079f,6,BLUE);
        m.translate(0,-THIGH,0);
        m.rotateX(-p.knee);
        m.rod(0,.056f,0,0,-SHIN,0,.084f,.049f,6,INK);
        m.rod(0,-.055f,0,0,-.242f,0,.088f,.07f,6,AQUA);
        m.translate(0,-SHIN,0);
        m.rotateX(p.knee-p.thigh-p.toe);
        m.box(0,-.019f,-.03f,.124f,.102f,.202f,BLUE);
        m.box(0,-.072f,-.045f,.139f,.046f,.26f,ICE);
        m.pop();
    }

    private static void arm(InkMesh m,int side,Pose p){
        m.push(); m.translate(side*.223f,0,0);
        m.rotateX(p.arm);
        m.rod(0,.042f,0,side*.077f,-.303f,0,.092f,.057f,6,INK);
        m.rod(0,.032f,0,side*.036f,-.137f,0,.098f,.091f,6,ICE);
        m.translate(side*.077f,-.303f,0);
        m.rotateX(p.elbow);
        m.rod(0,.041f,0,-side*.035f,-.252f,0,.067f,.05f,6,AQUA);
        m.rod(-side*.03f,-.215f,0,-side*.052f,-.343f,0,.077f,.057f,5,BLUE);
        m.pop();
    }

    private static void helmet(InkMesh m,int mode){
        m.rod(0,-.13f,-.027f,0,.084f,0,.103f,.158f,8,AQUA);
        m.rod(0,.082f,0,0,.155f,.018f,.158f,.087f,8,ICE);
        m.rod(0,-.052f,-.046f,0,.052f,-.03f,.133f,.155f,8,INK);
        m.tri(-.127f,.035f,-.149f,0,-.012f,-.194f,.127f,.035f,-.149f,ICE);
        for(int side=-1;side<=1;side+=2){
            if(Session.bellMode(mode))
                m.rod(side*.104f,.073f,-.025f,side*.183f,.262f,.103f,.062f,0,5,ICE);
            else if(mode==Session.SNOW)
                m.rod(side*.116f,0,.026f,side*.177f,0,.026f,.084f,.069f,6,BLUE);
            else
                m.tri(side*.147f,.033f,.006f,side*.081f,.123f,.01f,side*.129f,.12f,.31f,ICE);
        }
    }
}
