package bell.render;

import bell.GuideRuns;
import bell.Session;
import bell.Tape;
import bell.WellRoute;
import bell.game.Depth;
import bell.game.Run;
import bell.game.Runner;

import static java.lang.Math.*;

/** No desktop or GPU. Exercise the exact camera samples used in a race. */
public final class WellMotionChecks {
    private WellMotionChecks(){}

    private static void require(boolean ok,String problem){
        if(!ok)throw new AssertionError(problem);
    }

    private static void frame(WellMotion lens,Run run,float dt,float phase,float strength){
        Runner p=run.player;
        float yaw=p.yaw,pitch=p.pitch,x=p.x,y=p.y,z=p.z;
        float speed=min(31,p.speed);
        float rush=max(0,min(1,(speed-10f)*.061f));
        lens.sample(run,dt,phase,strength,speed,rush,p.powered()?1:0,
                p.bank,p.low?1:0,p.grounded?min(1,speed/10):0);
        require(yaw==p.yaw && pitch==p.pitch && p.x==x && p.y==y && p.z==z,"View changed aim or feet");
        require(abs(lens.x)<=.138f && abs(lens.y)<=.118f && abs(lens.roll)<=7 && abs(lens.bounce)<.194f
                && lens.fov>=-4.6f && lens.fov<=18.4f && lens.lines>=0 && lens.lines<=1
                && lens.cut>=0 && lens.cut<=1,"Prison motion out of bounds");
        if(strength==0)require(lens.roll==0 && lens.bounce==0 && lens.x==0 && lens.y==0
                && lens.lines==0 && lens.fov==0 && lens.cut==0,"Motion switch leaked");
    }

    private static void response(int fps){
        Run run=new Run(Depth.WELL);
        WellMotion lens=new WellMotion();
        Runner p=run.player;
        lens.reset(p);
        p.vx=p.speed=29;
        p.dash=.12f;
        for(int i=0;i<fps/2;i++)frame(lens,run,1f/fps,0,1);
        require(abs(lens.x-.137f*(1-exp(-10.5)))<.00001 && lens.y==0 && lens.fov>10,
                "Strafe response changed at "+fps);
        p.look((float)PI/2,0);
        for(int i=0;i<fps/2;i++)frame(lens,run,1f/fps,0,1);
        require(abs(lens.x)<.0001f,"Aim turn left stale sideways streaks");
        p.dash=p.speed=p.vx=0;
        p.vy=-18;
        p.grounded=false;
        for(int i=0;i<fps/2;i++)frame(lens,run,1f/fps,0,1);
        require(abs(lens.y+.117f*cos(p.pitch))<.0001f && lens.lines>.99f && lens.fov>4.5f,
                "Drop lost its weight at pitch "+p.pitch);
        p.vy=0;
        p.grounded=true;
        lens.reset(p);
        frame(lens,run,0,0,1);
        require(lens.x==0 && lens.y==0 && lens.fov==0,"Retry retained the previous impulse");
    }

    public static void verify(){
        int frames=0;
        for(int fps:new int[]{30,60,120,144,165,240,360}){
            response(fps);
            for(WellRoute route:WellRoute.values()){
                Tape.Player player=GuideRuns.get(Session.DEPTHS,0,route).player();
                WellMotion lens=new WellMotion();
                Runner p=player.session().player;
                lens.reset(p);
                while(!player.finished()){
                    player.watch(1./fps,null,null);
                    Run run=player.session().bell;
                    float phase=(float)((player.time()-run.time())*Run.HZ);
                    frame(lens,run,1f/fps,phase,1);
                    frame(lens,run,0,phase,0);
                    frames++;
                }
                require(player.valid(),"Camera test diverged on "+route);
            }
        }
        System.out.println("Verified "+frames+" camera frames on six Well routes with motion on and off.");
    }
}
