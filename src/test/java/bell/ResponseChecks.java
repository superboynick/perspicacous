package bell;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Runner;
import bell.render.CameraOffset;

/** Exercise the live input window and the rendered eye without an OpenGL context. */
public final class ResponseChecks {
    private ResponseChecks() {}
    private static void check(boolean ok,String note) {
        if(!ok)throw new AssertionError(note);
    }

    private static void dash(int mode,int early,boolean secondary,boolean interrupt) {
        int cooldown=switch(mode) {
            case Session.BELL -> 124;
            case Session.DEPTHS -> 94;
            case Session.SNOW -> 163;
            default -> 52;
        };
        Session s=Catalog.start(mode,0);
        Commands c=new Commands();
        DashBuffer buffer=new DashBuffer();
        Tape.Recorder recorder=new Tape.Recorder();
        int dashes=0,actual=0;
        for(int tick=0;tick<cooldown+20;tick++) {
            s.events.clear();
            if(tick==0 || tick==cooldown-early) {
                if(secondary) c.grapple=true;
                else c.dash=true;
            }
            if(interrupt && tick==cooldown-early+1)buffer.clear();
            buffer.before(s,c);
            recorder.capture(s,c);
            s.step(c);
            buffer.after(s);
            for(Cue event:s.events) if(event.kind()==Cue.Kind.DASH){
                dashes++;
                actual=tick;
            }
        }
        boolean expected=early<=DashBuffer.TICKS && !interrupt;
        String name=Catalog.NAMES[mode]+" early "+early+" actual "+actual;
        check(dashes==(expected?2:1),name+" dashes "+dashes);
        check(!expected || actual==cooldown,name+" broke cooldown");
        // End the attempt in the exact simulation and verify the queued press
        // is sufficient to reconstruct it, without any live control state.
        if(early==3 && mode!=Session.PORT && !interrupt){
            for(int i=0;i<Run.HZ*150 && !s.ended();i++){
                s.events.clear();
                recorder.capture(s,c);
                s.step(c);
            }
            Tape t=recorder.finish(s);
            check(t!=null,name+" no replay");
            Tape.Player player=t.player();
            player.seek(s.time());
            check(player.finished() && player.valid(),name+" playback");
        }
    }

    /** Use a real running speed and fractional display phases. The central
     * difference must remove repeats at high refresh rates without drift. */
    private static void running(int mode,int fps) {
        Commands c=new Commands();
        c.forward=1;
        Session s=Catalog.start(mode,0);
        CameraOffset offset=new CameraOffset();
        Runner p=s.player;
        for(int i=0;i<24;i++) {
            offset.beforeTick(p);
            s.step(c);
        }
        offset.sample(p,0);
        double last=p.z+offset.z;
        double expected=p.vz/fps;
        double worst=0;
        int prior=0;
        for(int f=1;f<=fps/3;f++){
            int due=f*Run.HZ/fps;
            while(prior<due){
                offset.beforeTick(p);
                s.step(c);
                prior++;
            }
            float x=p.x,y=p.y,z=p.z,yaw=p.yaw;
            offset.sample(p,((f*Run.HZ)%fps)/(double)fps);
            double current=p.z+offset.z;
            worst=Math.max(worst,Math.abs(current-last-expected));
            check(x==p.x && y==p.y && z==p.z && yaw==p.yaw,"Display moved player");
            last=current;
        }
        check(worst<.00004,Catalog.NAMES[mode]+" "+fps+" Hz drift "+worst);
    }

    /** At 240 Hz each dash tick spans two frames. A clamp at both ends
     * previously made the 34 m/s hook alternate 80 and 203 mm steps. */
    private static void fast(int mode,int fps,boolean hook) {
        Session s=Catalog.start(mode,0);
        Runner p=s.player;
        Commands c=new Commands();
        c.grapple=hook;
        c.dash=!hook;
        CameraOffset offset=new CameraOffset();
        int prior=0;
        double x=p.x,z=p.z,worst=0;
        for(int frame=1;frame*Run.HZ/fps<18;frame++){
            int due=frame*Run.HZ/fps;
            while(prior<due){
                offset.beforeTick(p);
                s.step(c);
                prior++;
            }
            offset.sample(p,((frame*Run.HZ)%fps)/(double)fps);
            double nx=p.x+offset.x,nz=p.z+offset.z;
            if(due>0)check(p.speed>25 && nz<s.trace.points.get(0).z(),"Dash onset");
            if(frame>1 && due>=4){
                double step=Math.hypot(nx-x,nz-z);
                worst=Math.max(worst,Math.abs(step-p.speed/fps));
            }
            x=nx;z=nz;
        }
        check(worst<.00004,Catalog.NAMES[mode]+" "+fps+" Hz fast drift "+worst);
    }

    private static void stops(){
        Session s=Catalog.start(Session.BELL,0);
        Commands c=new Commands();
        c.forward=-1;
        c.dash=true;
        CameraOffset offset=new CameraOffset();
        Runner p=s.player;
        float wall=(s.bell.maze.depth-1)*bell.game.Maze.CELL;
        for(int tick=0;tick<50;tick++){
            offset.beforeTick(p);
            s.step(c);
            for(int i=0;i<=12;i++){
                offset.sample(p,i/12.);
                check(p.z+offset.z<wall-.27f,"Camera entered rear wall");
                if(p.vz==0)check(offset.z<=0,"Extrapolated a blocked axis");
            }
        }
        check(p.vz==0 && p.z>wall-.37f,"Missed the wall");
        s=Catalog.start(Session.PORT,0);
        p=s.player;
        float spawn=p.z;
        c.forward=1;
        c.dash=true;
        s.step(c);
        check(Math.abs(p.z-spawn)>.1 && Math.abs(p.z-spawn)<.4,"Short reset setup");
        offset.beforeTick(p);
        c.transform=true;
        s.step(c);
        offset.sample(p,0);
        check(p.z==spawn && offset.x==0 && offset.y==0 && offset.z==0,"Interpolated a reset");
    }

    private static void bounds() {
        Runner p=new Runner(0,0);
        CameraOffset offset=new CameraOffset();
        offset.beforeTick(p);
        p.x=.2f; p.z=.2f; p.vx=p.vz=24;
        offset.sample(p,0);
        double rear=Math.hypot(offset.x,offset.z);
        check(rear<=.210001 && offset.x<0 && offset.z<0,"High speed lag bound");
        offset.sample(p,1);
        check(Math.hypot(offset.x,offset.z)<=.080001 && offset.x>.05f,"Dash prediction bound");
        check(Math.abs(rear+Math.hypot(offset.x,offset.z)-Math.hypot(p.x,p.z))<1e-6,"Lost dash travel");
        p.vx=0;
        offset.sample(p,1);
        check(offset.x==0 && offset.z>0,"Wall clipping");
        p.z=50;
        offset.sample(p,.6);
        check(offset.x==0 && offset.z==0,"Teleport");
        offset.reset();
        offset.sample(p,.8);
        check(offset.x==0 && offset.z==0,"Reset");
        p.grounded=false;
        offset.beforeTick(p);
        p.y=.17f;
        p.vy=19;
        offset.sample(p,0);
        check(Math.abs(offset.y+.13f)<1e-6f,"Jump interpolation");
        offset.sample(p,1);
        check(Math.abs(offset.y-.04f)<1e-6f,"Jump cap");
        p.low=true;
        offset.sample(p,.95);
        check(offset.y==0,"Beam clearance");
        p.low=false;
        p.grounded=true;
        offset.sample(p,.95);
        check(offset.y==0,"Landing");
    }

    public static void run(){
        for(int m=0;m<Catalog.MODES;m++){
            for(int early=0;early<=DashBuffer.TICKS+2;early++){
                dash(m,early,false,false);
                if(m==Session.PORT)dash(m,early,true,false);
            }
            dash(m,4,false,true);
            for(int fps:new int[]{30,60,120,144,165,240,360}) {
                running(m,fps);
                fast(m,fps,false);
                if(m==Session.BELL)fast(m,fps,true);
            }
        }
        bounds();
        stops();
        bell.render.WellMotionChecks.verify();
        System.out.println("Verified dash windows, buffered replays and camera offsets at seven frame rates.");
    }

    public static void main(String[] args){run();}
}
