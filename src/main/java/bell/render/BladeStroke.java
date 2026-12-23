package bell.render;

import static java.lang.Math.*;

/** Forehand and backhand follow opposite corners of an arc. The edge trail
 * samples the actual moving tip in camera space. It is deterministic even
 * when a replay seeks into a hit or no video frame was drawn at contact. */
final class BladeStroke {
    static final int REST=24;
    private static final int SAMPLES=10;
    private final float[] edge=new float[(SAMPLES+1)*9];
    private float x,y,z,yaw,pitch,roll,step;
    private boolean reverse;

    void place(InkMesh m,float age,boolean reverse,float x,float y,float z,
               float step,float sway,float vertical,float catchBeat,float motion){
        this.x=x;
        this.y=y;
        this.z=z;
        this.step=step;
        this.reverse=reverse;
        yaw=15+3*sway;
        pitch=19+4*step-5*vertical+10*catchBeat;
        roll=-9+19*catchBeat;
        if(age>=0 && age<16 && motion>.001f)trail(m,age,motion);
        pose(m,age);
    }

    private static float smooth(float v){
        v=max(0,min(1,v));
        return v*v*(3-2*v);
    }

    /** Slice, then return below the line of sight. Never rewind through
     * the original strike. The wrist leads, followed by the shoulder. */
    private void pose(InkMesh m,float age){
        if(age>=REST){
            m.translate(x,y,z);
            m.rotateY(yaw);
            m.rotateX(pitch);
            m.rotateZ(roll);
        }else{
            float swing=smooth((age+3)/12);
            float returnToGrip=smooth((age-9)/15);
            float extend=smooth((age+4)/6)*(1-returnToGrip);
            float across=reverse?1-swing:swing;
            float reach=4*across*(1-across);
            float low=4*returnToGrip*(1-returnToGrip);
            m.translate(x-extend*(.027f+.279f*across),
                    y+extend*(.146f-.094f*across+.046f*reach)-.139f*low,
                    z-extend*(.164f+.077f*reach)-.031f*low);
            m.rotateY(yaw+extend*(6-25*across));
            m.rotateX(pitch+extend*(8-14*across)-17*low);
            m.rotateZ(roll+extend*((reverse?-23:-15)+95*across)+17*low);
        }
        m.scale(.01f,.01f,.01f);
    }

    void grip(InkMesh m){
        m.translate(-.23f,1.57f,-6.61f);
        m.rotateZ(18+6*step);
        m.rotateX(-36+6*step);
        m.rotateY(-29);
    }

    private void trail(InkMesh m,float age,float motion) {
        float start=max(-3,age-6),end=min(10,age);
        if(start>=end)return;
        for(int i=0;i<=SAMPLES;i++){
            float t=i/(float)SAMPLES;
            float width=(float)sin(PI*t)*motion*min(1,(end-start)/4);
            m.push();
            pose(m,start+(end-start)*t);
            grip(m);
            Moonblade.tip(m,edge,i*9,width);
            m.pop();
        }
        m.glow(.98f);
        for(int i=0;i<SAMPLES;i++){
            strip(m,i*9,0xe2ffff);
            strip(m,i*9+3,i<4?0x038a8c:0x06efd0);
        }
        m.glow(0);
    }

    private void strip(InkMesh m,int a,int colour){
        int b=a+9;
        m.quad(edge[a],edge[a+1],edge[a+2],edge[b],edge[b+1],edge[b+2],
                edge[b+3],edge[b+4],edge[b+5],edge[a+3],edge[a+4],edge[a+5],colour);
    }
}
