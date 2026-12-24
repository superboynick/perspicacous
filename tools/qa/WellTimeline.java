package bell;

import bell.game.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.lang.reflect.Proxy;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.locks.LockSupport;

import static java.lang.Math.*;
import static bell.game.Run.HZ;

/**
 * Exercise every tick of every recording with the actual packaged game.
 * The long pass uses measured wall intervals. The fast pass synthesizes
 * stable, jittery, and dropped frames without opening a graphics device.
 * The CSV contains only game and timing data. No player profile is used.
 */
public final class WellTimeline {
    static final int[] FPS={30,60,75,90,120,144,165,240,360};
    static final double EPS=3e-8;
    static final int ROUTES=WellRoute.COUNT;
    static final int[] LENGTHS=new int[ROUTES];
    static long started,allFrames,allSteps,trials,allActions,allBranches,allClicks;
    static double allSeconds;
    static int sequence,slot;
    static WellRoute route;
    static boolean clock;
    static PrintWriter out;

    static void check(boolean b,String msg) {
        if(!b) throw new AssertionError(route+" pass "+sequence+" slot "+slot+" "+msg);
    }
    static int weaponId(Weapon w){return w==null?-1:w.id;}
    static void same(Session a,Session b,boolean deep){
        check(a!=b && a.bell!=b.bell && a.player!=b.player && a.events!=b.events,"aliased states");
        check(a.key()==b.key() && a.time()==b.time() && a.state()==b.state() && a.tickCost()==b.tickCost(),"clock");
        Runner x=a.player,y=b.player;
        check(x.x==y.x && x.y==y.y && x.z==y.z && x.yaw==y.yaw && x.pitch==y.pitch
             && x.vx==y.vx && x.vy==y.vy && x.vz==y.vz && x.gun==y.gun
             && x.grounded==y.grounded && x.dash==y.dash && x.pull==y.pull && x.hearts==y.hearts
             && x.slide==y.slide && x.charge==y.charge && x.demon==y.demon,"runner");
        Run j=a.bell,k=b.bell;
        check(j.ticks==k.ticks && j.shots==k.shots && j.kills==k.kills && j.hitsTaken==k.hitsTaken
             && j.count==k.count && j.bolts.size()==k.bolts.size() && j.maze.revision==k.maze.revision,"world");
        Chain c=j.chainMoves,d=k.chainMoves;
        check(c.tickCost()==d.tickCost() && c.swingAt==d.swingAt && c.hitAt==d.hitAt &&
              c.swing==d.swing && c.shotAt==d.shotAt && Objects.equals(c.last,d.last)
              && c.muzzleX==d.muzzleX && c.muzzleY==d.muzzleY && c.muzzleZ==d.muzzleZ,"moves");
        Armory h=c.weapons,i=d.weapons;
        check(weaponId(h.hand())==weaponId(i.hand()) && h.items.size()==i.items.size()
              && h.catches==i.catches && h.throwsMade==i.throwsMade && h.enemyShots==i.enemyShots
              && h.disarms==i.disarms && h.pickedAt==i.pickedAt && h.thrownAt==i.thrownAt,"armory");
        if(!deep)return;
        ArmoryChecks.conserved(j);
        ArmoryChecks.conserved(k);
        check(Arrays.equals(c.defeats,d.defeats) && Arrays.equals(c.unlocked,d.unlocked),"recent kills");
        check(a.trace.splits.equals(b.trace.splits) && a.trace.points.equals(b.trace.points),"trace");
        for(int n=0;n<h.items.size();n++){
            Weapon p=h.items.get(n),q=i.items.get(n);
            check(p!=q && p.kind==q.kind && p.place()==q.place() && p.ammo()==q.ammo() && p.id==q.id
                 && p.x==q.x && p.y==q.y && p.z==q.z && p.vx==q.vx && p.vy==q.vy && p.vz==q.vz
                 && p.age==q.age && p.landedAt==q.landedAt && p.spin==q.spin && p.facing==q.facing,"weapon");
        }
        for(int n=0;n<j.shades.size();n++){
            Shade p=j.shades.get(n),q=k.shades.get(n);
            check(p!=q && p.health==q.health && p.x==q.x && p.y==q.y && p.z==q.z && p.yaw==q.yaw
                 && p.windup==q.windup && p.cooldown==q.cooldown && p.stun==q.stun && p.landing==q.landing
                 && p.fallSpeed==q.fallSpeed && weaponId(p.weapon)==weaponId(q.weapon),"enemy");
        }
        for(int n=0;n<j.bolts.size();n++){
            Shade.Bolt p=j.bolts.get(n),q=k.bolts.get(n);
            check(p!=q && p.x==q.x && p.y==q.y && p.z==q.z && p.ttl==q.ttl
                 && p.dx==q.dx && p.dy==q.dy && p.dz==q.dz,"projectile");
        }
    }
    final int n,focus,stallAt,againAt,hz;
    final double rate,gap,extra;
    final double[] due;
    final float[] yaw,pitch;
    final boolean[] presses;
    boolean heldFire;
    final Tape tape;
    final Tape.InputTrack controls;
    int actions,frames,oracleStep,focused,simulated;
    double wallTarget,observed,largest;
    final SplittableRandom noise;
    final Commands command=new Commands();
    WellTimeline() throws IOException {
        n=LENGTHS[route.ordinal()];
        focus=slot;
        noise=new SplittableRandom(2026122300L+sequence*31L+route.ordinal());
        rate=((route.ordinal()+sequence)&1)==0?1.0:.5;
        hz=FPS[(route.ordinal()+sequence/2)%(clock?6:FPS.length)];
        stallAt=max(2,min(n,focus+((focus%4==1)?0:1)));
        gap=switch((slot+route.ordinal())%5){
            case 0 -> 0;
            case 1 -> .03125;
            case 2 -> .17;
            case 3 -> 1./HZ;
            default -> noise.nextDouble(.025,.31);
        };
        extra=focus%3==0?.053:0;
        againAt=focus%2==0?stallAt:max(2,stallAt-1);
        yaw=new float[n+1]; pitch=new float[n+1]; due=new double[n+1];
        presses=new boolean[n+1];
        Tape.Recorder rec=new Tape.Recorder();
        Session run=DepthPilot.play(0,route,(s,input)->{
            int t=s.bell.ticks+1;
            if(t==stallAt && gap>0){rec.skip(s,gap);s.skipTime(gap);}
            if(t==againAt && extra>0){rec.skip(s,extra);s.skipTime(extra);}
            due[t]=due[t-1]+s.tickCost()/HZ+(t==stallAt?gap:0)+(t==againAt?extra:0);
            check(!input.turn,"unexpected instant turn");
            yaw[t]=s.player.yaw;pitch[t]=s.player.pitch;
            presses[t]=input.firePressed=input.fire && !heldFire;
            heldFire=input.fire;
            rec.capture(s,input);
        },s->{
            ArmoryChecks.conserved(s.bell);
            check(s.bell.hitsTaken==0,"pilot took a hit");
            s.events.clear();
        });
        Tape recorded=rec.finish(run);
        check(recorded!=null && recorded.ticks()==n && recorded.state()==Run.State.CLEARED,"bad recording");
        byte[] data=recorded.encoded();
        tape=Tape.read(new ByteArrayInputStream(data),run.key());
        check(tape!=null && Arrays.equals(data,tape.encoded()),"recording roundtrip");
        controls=tape.inputs();
        for(int t=1;t<=n;t++){
            controls.read(t,command);
            check(command.firePressed==presses[t],"recorded press at "+t);
        }
        wallTarget=due[n]/rate;
    }
    void unroll(Session s,int t){
        s.events.clear();
        if(t==stallAt && gap>0)s.skipTime(gap);
        if(t==againAt && extra>0)s.skipTime(extra);
        s.player.yaw=yaw[t];s.player.pitch=pitch[t];
        controls.read(t,command);
        s.step(command);
    }
    void takeover(){
        double requested=controls.timeAt(focus);
        if(stallAt==focus+1 && gap>0 && focus%2!=0) requested+=gap*.5;
        double anchor=requested>=tape.duration()-.25?max(0,tape.duration()-3):requested;
        int start=0;
        while(start<n && controls.timeAt(start+1)<=anchor+1e-9)start++;
        Practice p=new Practice(tape,requested);
        check(p.from()==controls.timeAt(start),"practice origin");
        focused=start;
        Session original=p.restart();
        Tape.Player oracle=tape.player();
        oracle.seek(anchor);
        same(oracle.session(),original,true);
        check(original.events.isEmpty() && oracle.session().events.isEmpty(),"seek burst");
        for(int t=start+1;t<=min(n,start+84);t++){
            check(oracle.step() && oracle.valid(),"replay step");
            unroll(original,t);
            same(oracle.session(),original,true);
            check(original.events.equals(oracle.session().events),"cue drift on takeover");
            simulated++;
        }
        // A throw, a missed cut, and a change of direction on a separate
        // attempt must not contaminate the next retry at that exact tick.
        Session alternate=p.restart();
        for(int j=0;j<72 && !alternate.ended();j++){
            command.clear();
            command.forward=1;
            command.strafe=slot%2==0?1:-1;
            command.grapple=j==0 || j==35;
            command.fire=(j/7)%2!=0;
            command.slide=j>=15 && j<43;
            command.jump=j==49;
            command.heldJump=j>48 && j<63;
            command.dash=j==3;
            alternate.player.look((float)noise.nextDouble(-.064,.064),(float)noise.nextDouble(-.017,.017));
            alternate.step(command);
            ArmoryChecks.conserved(alternate.bell);
            allBranches++;
        }
        oracle.seek(anchor);
        Session again=p.restart();
        same(oracle.session(),again,true);
        check(again.events.isEmpty(),"retry replayed old cues");
        clickPair(again,p.restart(),false);
        clickPair(p.restart(),p.restart(),true);
    }

    /** Two simulated button edges and a final flick in one display poll. A
     * second simulation receives separate commands at the intended angles.
     * Both simulations start with the same previous trigger and inventory. */
    private void clickPair(Session live,Session expected,boolean held){
        boolean shotFirst=(((sequence/2+route.ordinal())&1)==0)!=held;
        int left=Input.Buttons.LEFT,right=Input.Buttons.RIGHT;
        Options options=new Options();
        options.invert=(focus&2)!=0;
        options.sensitivity=(sequence*17+route.ordinal()*19)%101;
        Controls device=new Controls(options.keys);
        Commands input=device.input;
        if(held){
            // A previous trigger sample, immediately followed by a release
            // and a new press that no intervening tick could have observed.
            poll(device,live,options,HELD);
            command.clear();command.fire=true;
            check(input.fire && !input.firePressed && !input.grapple,"long press");
            live.step(input);expected.step(command);
            same(live,expected,true);
            check(live.events.equals(expected.events),"held cues");
            device.consumed();
            if(live.ended())return;
        }
        int x0=330+slot, y0=130+sequence, x1=-500-slot, y1=-240-sequence;
        double endX=73.25,endY=-54.75;
        Runner a=live.player,b=expected.player;
        float yaw0=a.yaw,pitch0=a.pitch,sx=options.radiansPerPixel(),sy=options.invert?sx:-sx;
        device.buttonDown(shotFirst?left:right,x0,y0);
        device.buttonDown(shotFirst?right:left,x1,y1);
        device.pointer(a,options,endX,endY,true);
        float finalYaw=a.yaw,finalPitch=a.pitch;
        poll(device,live,options,held?PRESSED:CLICKS);
        for(int j=0;j<2 && !live.ended();j++){
            boolean fire=(j==0)==shotFirst;
            boolean down=fire || held && j==1;
            check(input.fire==down && input.firePressed==fire && input.grapple!=fire,"click order");
            device.beforeTick(a,input);
            b.yaw=yaw0;b.pitch=pitch0;
            b.look((j==0?x0:x1)*sx,(j==0?y0:y1)*sy);
            check(a.yaw==b.yaw && a.pitch==b.pitch,"aim drift");
            command.clear();
            command.fire=down;
            command.firePressed=fire;
            command.grapple=!fire;
            command.heldRight=held;
            live.events.clear();expected.events.clear();
            live.step(input);expected.step(command);
            same(live,expected,true);
            check(live.events.equals(expected.events),"click cues");
            device.consumed();
            check(a.yaw==finalYaw && a.pitch==finalPitch,"click changed view");
            allClicks++;
        }
        poll(device,live,options,RELEASED);
        check(live.ended() || !input.active() && !input.firePressed,"repeated click");
    }

    void poll(Controls device,Session live,Options options,Input mouse){
        Input previous=Gdx.input;
        try{
            Gdx.input=mouse;
            device.read(live,options,1f/hz);
        }finally{
            Gdx.input=previous;
        }
    }

    // No window, mouse capture, OS events or user settings.
    static final Input RELEASED=buttons(false,false), HELD=buttons(true,false);
    static final Input CLICKS=buttons(false,true), PRESSED=buttons(true,true);
    static Input buttons(boolean down,boolean edges){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (proxy,method,args)->switch(method.getName()){
                    case "isKeyPressed","isKeyJustPressed" -> false;
                    case "isButtonPressed" -> down && ((int)args[0]==Input.Buttons.LEFT || edges && (int)args[0]==Input.Buttons.RIGHT);
                    case "isButtonJustPressed" -> edges && ((int)args[0]==Input.Buttons.LEFT || (int)args[0]==Input.Buttons.RIGHT);
                    default -> throw new AssertionError("Unexpected input method "+method);
                });
    }

    void race() throws Exception {
        Tape.Player viewer=tape.player(),reference=tape.player();
        long start=System.nanoTime(),last=start,until=start;
        while(!viewer.finished()){
            double dt;
            if(clock){
                long pace=1_000_000_000L/hz;
                if((frames+slot)%181==7)pace+=31_250_000L;
                until=max(until+pace,last+40_000);
                long now;
                while((now=System.nanoTime())<until){
                    LockSupport.parkNanos(until-now);
                    if(Thread.interrupted())throw new InterruptedException();
                }
                dt=(now-last)*1e-9; last=now;
            }else{
                dt=frames%116==9?.092:noise.nextDouble(.55,1.45)/hz;
            }
            observed+=dt;
            largest=max(largest,dt);
            frames++;
            viewer.watch(dt*rate,null,s->{
                check(reference.step() && reference.valid(),"watch jumped");
                boolean cues=!s.events.isEmpty();
                if(cues)actions+=s.events.size();
                same(reference.session(),s,cues || s.bell.ticks%32==0);
                check(s.events.equals(reference.session().events),"watch event lost");
            });
            while(oracleStep<n && due[oracleStep+1]<=observed*rate+EPS)oracleStep++;
            int step=viewer.tickNumber();
            if(step!=oracleStep) {
                check(abs(oracleStep-step)==1 && abs(due[max(oracleStep,step)]-observed*rate)<EPS,
                      "wall mismatch "+step+" expected "+oracleStep+" at "+observed);
            }
            check(viewer.valid() && viewer.session().events.isEmpty(),"invalid watch or queued cues");
            check(observed<=wallTarget+max(.25,largest)+.001,"unable to finish");
        }
        check(viewer.valid() && viewer.tickNumber()==n && reference.finished() && actions>=15,"incomplete playback");
        same(reference.session(),viewer.session(),true);
        check(abs(observed-wallTarget)<=largest+EPS,"presentation time");
    }
    static boolean stop(Path signal){return Files.exists(signal);}
    static double elapsed(){return (System.nanoTime()-started)*1e-9;}
    void finish(){
        trials++;allActions+=actions;allFrames+=frames;allSeconds+=wallTarget;allSteps+=n;
        out.printf(Locale.ROOT,"%d,%d,%s,%d,%d,%d,%d,%.1f,%.6f,%.6f,%d,%d,%d,%.6f,%.6f,%.6f,%.3f,%d%n",
                trials,sequence,route,n,focus,focused,hz,rate,gap,extra,frames,actions,simulated,wallTarget,
                observed,largest,elapsed(),Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory());
        if(out.checkError())throw new IllegalStateException("Log unavailable");
    }
    public static void main(String[] args) throws Exception{
        Locale.setDefault(Locale.ROOT);
        if(args.length<1 || args.length>2 || (args.length==2 && !"--wall".equals(args[1])))
            throw new IllegalArgumentException("WellTimeline <new.csv> [--wall]");
        clock=args.length==2;
        Path log=Path.of(args[0]),signal=Path.of(args[0]+".stop");
        if(stop(signal))throw new IllegalArgumentException("Stop file already exists: "+signal);
        int longest=0,slots=0;
        for(WellRoute r:WellRoute.values()){
            int ticks=GuideRuns.get(Session.DEPTHS,0,r).ticks();
            LENGTHS[r.ordinal()]=ticks;
            longest=max(longest,ticks);slots+=ticks;
        }
        System.out.printf("%s %d routes, %d moments, %s%n",clock?"live clock":"variable frames",ROUTES,slots,
                Tape.class.getProtectionDomain().getCodeSource().getLocation());
        started=System.nanoTime();
        try(PrintWriter logFile=new PrintWriter(Files.newBufferedWriter(log,StandardOpenOption.CREATE_NEW))){
            out=logFile;
            out.println("id,sequence,route,ticks,requested,practice,hz,rate,gap_s,extra_s,frames,cues,follow_ticks,target_s,observed_s,longest_frame_s,elapsed_s,heap");
            outer:for(sequence=0;sequence<longest;sequence++){
                for(WellRoute r:WellRoute.values()){
                    if(stop(signal))break outer;
                    route=r;
                    int length=LENGTHS[r.ordinal()];
                    if(sequence>=length) continue;
                    // A coprime stride spreads coverage over late and early fights.
                    int step=59;
                    while(gcd(step,length)!=1)step++;
                    slot=sequence*step%length;
                    var test=new WellTimeline();
                    test.takeover();
                    test.race();
                    test.finish();
                    if(trials%120==0)System.out.printf("Verified %d moments and %d ticks in %.3fs%n",trials,allSteps,elapsed());
                }
            }
        }
        if(trials!=slots)throw new IllegalStateException("Stopped after "+trials+" of "+slots+" moments");
        System.out.printf("Verified %d moments, %d ticks, %d frames, %d cues, %d branch ticks, %d click actions, %.3fs target, %.3fs elapsed%n",
                          trials,allSteps,allFrames,allActions,allBranches,allClicks,allSeconds,elapsed());
    }
    static int gcd(int a,int b){return b==0?a:gcd(b,a%b);}
}
