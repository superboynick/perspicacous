package bell;

import bell.game.*;
import bell.whiteout.Whiteout;
import bell.workshop.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import static com.badlogic.gdx.Input.Keys.*;

public final class AimMatrix {
    static final int[] RATES={30,60,120,144,165,240,360};
    final Options options=new Options();
    final Controls device=new Controls(options.keys);
    final Set<Integer> keys=new HashSet<>(),edges=new HashSet<>();
    boolean left,right,click,alt;
    final boolean fixed;
    final Path scratch;
    int frames,late,changed,tests,unchanged,clocks,workshop,ticks,stable,redone,accepted,exported;
    AimMatrix(boolean fixed,Path scratch){this.fixed=fixed;this.scratch=scratch;}
    static void check(boolean condition,String what){
        if(!condition)throw new AssertionError(what);
    }
    Input virtual(){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (proxy,method,a)->switch(method.getName()){
                case "isKeyPressed" -> keys.contains((Integer)a[0]);
                case "isKeyJustPressed" -> edges.contains((Integer)a[0]);
                case "isButtonPressed" -> (int)a[0]==Input.Buttons.LEFT?left:right;
                case "isButtonJustPressed" -> (int)a[0]==Input.Buttons.LEFT?click:alt;
                default -> throw new AssertionError("Unexpected device read "+method);
            });
    }
    static int ticks(Session s){return s.mode==Session.BELL?s.bell.ticks:s.other.ticks;}
    void noEdges(){edges.clear();click=alt=false;}
    void up(){left=right=false;keys.clear();noEdges();}
    void read(Session s,int fps){device.read(s,options,1f/fps);noEdges();frames++;}
    void step(Session s){
        /* BEFORE_STEP */
        s.step(device.input);device.consumed();
    }
    void start(){up();options.keys.reset();device.resetActions(false);}
    void key(int code){keys.add(code);edges.add(code);}
    void aimEdge(boolean mouse,boolean hurl){
        if(mouse){if(hurl)alt=right=true;else click=left=true;}
        else key(hurl?G:F);
    }
    static int gcd(int a,int b){return b==0?a:gcd(b,a%b);}
    int brief(int fps,int phase,int action,int aim,int next,boolean mouse,boolean vertical){
        start();
        int mode=action==2?Session.BELL:Session.SNOW;
        Session s=Catalog.start(mode,0);
        s.player.look(aim*options.radiansPerPixel(),0);
        aimEdge(mouse,action!=0);
        double rot=next*240.0/fps;
        int tick=0,lag=0,display=phase;
        float yaw=s.player.yaw,pitch=s.player.pitch;
        while(tick==0){
            if(lag>0) {
                up();
                float angle=(float)rot*options.radiansPerPixel();
                s.player.look(vertical?0:angle,vertical?angle:0);
                yaw=s.player.yaw;pitch=s.player.pitch;
            }
            read(s,fps);
            int due=((display+1)*120/fps)-(display*120/fps);
            display++;
            for(int i=0;i<due;i++){
                step(s);
                check(ticks(s)==++tick,"dropped or repeated tick");
                check(yaw==s.player.yaw && pitch==s.player.pitch,"view changed after delayed action");
            }
            lag++;
            check(lag<=4,"waiting too long");
        }
        if(lag>1)late++;
        if(action==1)while(tick++<75){up();read(s,120);step(s);}
        int result=mode==Session.SNOW?((Whiteout)s.other).count():s.bell.grapples;
        if(result>0)clocks++;
        return result;
    }
    void matrix(){
        for(int fps:RATES){
            int t=tests,d=late,h=clocks;
            for(int phase=0;phase<fps/gcd(fps,120);phase++)
                for(int action=0;action<3;action++)
                    for(boolean mouse:new boolean[]{false,true})
                        for(boolean vertical:new boolean[]{false,true})
                            for(int dir:new int[]{-1,1})
                                for(int dc:new int[]{0,5,10,25,35,60,90,120}){
                                    int edge=action==0?34:action==1?89:70;
                                    for(int start:new int[]{0,edge}){
                                        int a=start*dir,n=dc*dir;
                                        int hit=brief(fps,phase,action,a,n,mouse,vertical);
                                        if(fixed&&hit==0)throw new AssertionError("miss "+fps+" "+phase+" "+action+" "+a+" "+n);
                                        tests++;
                                    }
                                }
            System.out.printf("flick %3dHz  hits %5d / %5d  delayed polls %4d%n",fps,clocks-h,tests-t,late-d);
        }
        System.out.printf("flick all hits %d / %d (%d delayed) across %d frame polls.%n",clocks,tests,late,frames);
    }
    void heldAndQueued(){
        for(boolean mouse:new boolean[]{false,true}){
            for(int fps:RATES){
                for(int mode:new int[]{Session.BELL,Session.SNOW}){
                    start();
                    Session s=Catalog.start(mode,0);
                    aimEdge(mouse,false);
                    int shots=0;
                    for(int i=1;i<=fps;i++){
                        float delta=0.5f/fps;
                        s.player.look(delta,-delta*.5f);
                        float yaw=s.player.yaw,pitch=s.player.pitch;
                        read(s,fps);
                        int num=i*Run.HZ/fps-(i-1)*Run.HZ/fps;
                        for(int t=0;t<num;t++){
                            step(s);
                            for(Cue evt:s.events)if(evt.kind()==Cue.Kind.FIRE)shots++;
                            s.events.clear();
                            check(s.player.yaw==yaw && s.player.pitch==pitch,"camera lock by hold");
                            if(ticks(s)>1){
                                check(s.trace.points.get(s.trace.points.size()-1).time()<=s.time()+.00001,"trace");
                            }
                        }
                    }
                    check(ticks(s)==120 && shots>=3,"held fire/cadence "+mode+" shots "+shots);
                    unchanged++;
                }
            }
            for(int i=0;i<6;i++){
                start();
                Session s=Catalog.start(Session.SNOW,0);
                aimEdge(mouse,false);read(s,240);
                up();
                s.player.look(.38f,-.2f);
                aimEdge(mouse,true);read(s,240);
                // First action, second action, or both may be cancelled by a transition.
                if(i>=3)step(s);
                if(i%3==0)device.lostFocus();else device.resetActions(i%3==1);
                up();s.player.look(.2f,.1f);float yaw=s.player.yaw;
                read(s,240);read(s,240);
                check(!device.input.active(),"stale input after transition");
                step(s);
                check(yaw==s.player.yaw,"stale aim after transition");
                if(i<3)check(s.state()==Run.State.READY,"unexpected start on resume");
                check(((Whiteout)s.other).tool()!=0,"delayed throw after transition");
                redone++;
            }
        }
        System.out.printf("held channels %d, transitions %d%n",unchanged,redone);
    }
    void apply(Commands c,boolean mouse,boolean prevFire){
        keys.clear();
        if(c.forward>0)keys.add(W);
        if(c.strafe>0)keys.add(D);
        if(c.heldShift)keys.add(SHIFT_LEFT);
        if(c.dash)edges.add(SHIFT_LEFT);
        if(c.turn)edges.add(Q);
        if(c.transform)edges.add(E);
        click=c.fire&&!prevFire;
        left=c.fire;
        alt=c.grapple;
        right=c.heldRight;
        if(!mouse){
            if(c.fire)keys.add(F);
            if(c.heldRight)keys.add(G);
            if(click)edges.add(F);
            if(alt)edges.add(G);
            left=right=click=alt=false;
        }
    }
    void maps() throws Exception {
        WorkshopMaps maps=new WorkshopMaps(scratch.resolve("editor"));
        Commands c=new Commands();
        for(int slotId=0;slotId<6;slotId++){
            WorkshopMaps.Slot slot=maps.select(slotId);
            for(int course=0;course<3;course++){
                MapReplay expert=Challenges.expert(slotId,course);
                check(expert!=null,"expert");
                slot.draft.replace(expert.source());slot.refresh();
                for(boolean mouse:new boolean[]{false,true})
                    for(int fps:new int[]{60,120,240,360}) {
                        up();
                        try(WorkshopRace r=new WorkshopRace(options)){
                            Session s=r.start(slot,WorkshopRace.Mode.SOLO);
                            boolean prevFire=false;
                            for(int t=1;t<=expert.ticks()&&!s.ended();t+=fps==60?2:1) {
                                expert.apply(s.bell,c);
                                boolean flick=(c.grapple||c.fire&&!prevFire)&&!c.turn&&fps>120;
                                apply(c,mouse,prevFire);
                                prevFire=c.fire;
                                r.drive(1.0/fps,options);noEdges();
                                if(flick) {
                                    s.player.look(.48f,-.2f);
                                    changed++;
                                }
                                float curr=s.player.yaw,pitch=s.player.pitch;
                                for(int z=1;z<fps/120;z++)r.drive(1.0/fps,options);
                                if(flick)check(curr==s.player.yaw && pitch==s.player.pitch,"workshop camera");
                                if(s.bell.ticks==0)break;
                            }
                            workshop++;ticks+=s.bell.ticks;
                            if(s.state()==Run.State.CLEARED)accepted++;
                            if(s.state()==Run.State.CLEARED && expert.trace().points.equals(s.trace.points)
                                && expert.trace().splits.equals(s.trace.splits) && s.bell.ticks==expert.ticks()) {
                                stable++;
                                r.complete(slot);
                                check(r.completed!=null && r.completed.ticks()==s.bell.ticks,"workshop replay rejected");
                                Path saved=r.completed.export(scratch.resolve("demos"));
                                MapReplay copy=MapReplay.load(saved);
                                check(copy!=null && copy.trace().points.equals(s.trace.points),"bad imported workshop opponent");
                                exported++;
                            } else if(fixed || fps<=120)throw new AssertionError("workshop "+slotId+"-"+course+" fps"+fps+" mouse"+mouse+" n"+s.bell.ticks);
                        }
                    }
            }
        }
        System.out.printf("workshop %d runs %d complete %d exact %d export+import %d ticks %d injected aim changes%n",workshop,accepted,stable,exported,ticks,changed);
    }
    void run() throws Exception {
        Gdx.input=virtual();
        matrix();
        heldAndQueued();
        maps();
    }
    public static void main(String[] args) throws Exception {
        Path folder=Files.createDirectories(Path.of(args[1]));
        new AimMatrix(args[0].equals("candidate"),folder).run();
    }
}
