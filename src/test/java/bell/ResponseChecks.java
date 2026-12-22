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

    private static void bounds() {
        Runner p=new Runner(0,0);
        CameraOffset offset=new CameraOffset();
        offset.beforeTick(p);
        p.x=.2f; p.z=.2f; p.vx=p.vz=24;
        offset.sample(p,1);
        check(Math.hypot(offset.x,offset.z)<=.080001 && offset.x>.05f,"Dash prediction bound");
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
        offset.sample(p,.95);
        check(offset.y==.04f,"Jump cap");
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
            for(int fps:new int[]{30,60,120,144,165,240,360})running(m,fps);
        }
        bounds();
        System.out.println("Verified dash windows, buffered replays and camera offsets at seven frame rates.");
    }

    public static void main(String[] args){run();}
}
