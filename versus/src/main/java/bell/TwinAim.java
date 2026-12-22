package bell;

import bell.game.Aim;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Runner;
import bell.whiteout.Whiteout;

import static java.lang.Math.*;

/** Keyboard-only pitch help. Steering is always manual. This adjusts the
 * camera through Runner.look before the usual weapon and visibility tests. */
final class TwinAim {
    private float manual;

    void reset() { manual=0; }

    void turn(Session game,int yaw,int pitch,float dt,boolean playing) {
        Runner p=game.player;
        p.look(yaw*2.75f*dt,pitch*1.8f*dt);
        if(pitch!=0)manual=1.1f;
        else manual=max(0,manual-dt);
        if(!playing || manual>0 || game.mode==Session.PORT)return;

        // Let go of a steep view slowly. No vertical snap when switching
        // between targets, even after skiing down an icy slope.
        float desired=game.bell!=null?bellPitch(game.bell):snowPitch((Whiteout)game.other);
        float error=max(-.34f,min(.34f,desired))-p.pitch;
        float speed=max(-1.3f,min(1.3f,error*11));
        p.look(0,speed*dt);
    }

    /** A small horizontal cone, measured without wrapping across +/- pi. */
    private static float score(Runner p,float x,float z,float range) {
        float dx=x-p.x,dz=z-p.z;
        double sin=sin(p.yaw), cos=cos(p.yaw);
        double along=dx*sin-dz*cos;
        if(along<2 || along>range)return Float.MAX_VALUE;
        double slope=abs(dx*cos+dz*sin)/along;
        return slope<.21?(float)(slope+along*.002):Float.MAX_VALUE;
    }

    private static float bellPitch(Run run) {
        Runner p=run.player;
        float best=Float.MAX_VALUE, pitch=0;
        for(int i=0;i<run.taken.length;i++) {
            if(run.taken[i])continue;
            Maze.Point at=run.maze.seals.get(i);
            float cost=score(p,at.x(),at.z(),Aim.ROPE_RANGE);
            if(cost>=best || !run.maze.visible(p.x,p.eyeY(),p.z,at.x(),Aim.SEAL_Y,at.z()))continue;
            best=cost;
            pitch=(float)atan2(Aim.SEAL_Y-p.eyeY(),p.dist(at.x(),at.z()));
        }
        return pitch;
    }

    private static float snowPitch(Whiteout run) {
        if(run.open())return 0;
        Runner p=run.player;
        float best=Float.MAX_VALUE, pitch=0;
        // Whiteout draws its labels 1.25 m above a visible drone. A hollow
        // direction diamond represents a hidden drone and must be ignored.
        for(Alternative.Marker target:run.guideMarkers()) {
            if(target.bearingOnly())continue;
            float cost=score(p,target.x(),target.z(),43);
            if(cost>=best)continue;
            best=cost;
            pitch=(float)atan2(target.y()-1.25f-p.eyeY(),p.dist(target.x(),target.z()));
        }
        return pitch;
    }
}
