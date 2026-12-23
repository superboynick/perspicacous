package bell.render;

import bell.game.Chain;
import bell.game.Run;
import bell.game.Runner;

import static java.lang.Math.*;

/** Presentation-only motion on the prison floor. A pan never changes the
 * runner's aim or a shot. The speed streaks follow the velocity projected
 * onto the camera's right and up axes, even while aiming across a jump. */
final class WellMotion {
    private float right,up,fall,pressure,slide;
    float x,y,lines,roll,bounce,fov,cut;

    void reset(Runner p){
        right=up=fall=pressure=slide=0;
        project(p,1);
        x=y=lines=roll=bounce=fov=cut=0;
    }

    private static float cap(float a){return max(0,min(1,a));}

    private void project(Runner p,float response){
        float s=(float)sin(p.yaw),c=(float)cos(p.yaw);
        float cross=p.vx*c+p.vz*s;
        float vertical=p.vy*(float)cos(p.pitch)-(p.vx*s-p.vz*c)*(float)sin(p.pitch);
        float normal=1/max(12,(float)sqrt(p.vx*p.vx+p.vz*p.vz+p.vy*p.vy));
        right+=(cross*normal-right)*response;
        up+=(vertical*normal-up)*response;
        fall+=(cap((-p.vy-3)*.084f)-fall)*response;
        float fast=max(p.pull>0?.96f:0,p.dash>0?1:p.slide>0?.48f:0);
        pressure+=(max(fast,cap((p.speed-7)/19))-pressure)*response;
        slide+=((p.slide>0?1:0)-slide)*response;
    }

    void sample(Run run,float dt,float phase,float motion,float speed,float rush,
                float demon,float lean,float crouch,float running) {
        Runner p=run.player;
        Chain chain=run.chainMoves;
        project(p,1-(float)exp(-21*max(0,dt)));
        if(motion<=0){
            x=y=lines=roll=bounce=fov=cut=0;
            return;
        }
        x=.137f*right*motion;
        y=.117f*up*motion;
        lines=min(1,max(max(rush,pressure),fall+.12f*pressure));
        float since=run.ticks-chain.hitAt+phase;
        float impact=cap(1-since/16);
        float shot=cap(1-(run.ticks-chain.shotAt+phase)/12);
        float land=cap(p.landing/.145f);
        float weight=min(1,max(.2f,(p.landSpeed-4)*.095f));
        float dip=weight*(float)sin(land*PI);
        float heel=cap(chain.spring/.24f);
        float foot=heel*(float)sin((1-heel)*PI*2);
        float turn=0;
        if(chain.swingHitAt==chain.hitAt){
            turn=switch(chain.swing){
                case LEFT,BACKHAND -> -1;
                case RIGHT,SLASH -> 1;
                default -> 0;
            };
        }
        // Brief roll around the sight line. The impact reverses once
        // and decays. Do not rotate the player's yaw or pitch.
        float twist=impact*impact*((turn==0?.87f:1.47f*turn)*(float)cos(since*.43f));
        roll=motion*(lean*1.54f+.49f*right+crouch*1.86f+slide*1.04f+twist+.48f*shot*shot);
        bounce=motion*(.017f*running*(float)sin(p.stride*2)-.073f*dip-.077f*foot
                +.022f*impact*(float)sin(since*.83f));
        fov=motion*(min(3.4f,speed*.29f)+max(8.4f*rush,6.2f*pressure)
                +4.6f*fall+1.85f*demon-2.55f*impact-1.38f*dip-.58f*shot*shot);
        cut=chain.last==null?0:cap(1-(run.ticks-chain.last.tick()+phase)/13);
    }
}
