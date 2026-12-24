package bell;

import bell.game.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.locks.LockSupport;
import static java.lang.Math.*;
import static com.badlogic.gdx.Input.Keys.*;

/** Run the shipped desktop accumulator and controls without rendering, the OS
 * input stream, sound, a network connection or access to the real profile. */
public final class WellPoll extends Cutline {
    static final int[] RATES={30,60,75,90,120,144,165,240,360};
    // Test-only access to the shipped input object. The production window,
    // renderer and audio driver never have to be initialized.
    static final Field CONTROL;
    // The production client reads this path on construction. Require a new,
    // absent profile and override finish so it never writes any scores.
    static final Path SCRATCH=Path.of("no-profile");
    static {
        try{
            CONTROL=Cutline.class.getDeclaredField("controls");
            if(!CONTROL.trySetAccessible())throw new IllegalStateException("Test controls");
        }catch(ReflectiveOperationException ex){throw new ExceptionInInitializerError(ex);}
    }
    record Press(boolean primary,float yaw,float pitch,int poll,double at){}
    final Deque<Press> edges=new ArrayDeque<>();
    final Session expected;
    final Controls controller;
    final Commands manual=new Commands();
    final int id,hz,routeIndex,slot;
    final WellRoute route;
    int mouseMask,x,y,liveStrafe,firstTick;
    boolean left,right,forward;
    boolean earlyEnd,split,splitLeft;
    double credit,now,longest,maxDelay,realWait;
    int frames,ticks,weighted,gestures,taps,paired,extra,stalls,slowTaps,delayed,queuedFrames,events,clicks;
    double nextGesture;
    int frameEvents;

    WellPoll(int id,WellRoute route,int slot,Tape tape,int hz) throws Exception{
        super(SCRATCH,new Options(),true);
        this.id=id;this.route=route;this.slot=slot;this.hz=hz;routeIndex=route.ordinal();
        var seed=new Practice(tape,tape.inputs().timeAt(slot));
        expected=seed.restart();
        game=seed.restart();
        firstTick=game.bell.ticks;
        mode=Session.DEPTHS;page=Page.PLAY;
        options.invert=(slot&1)==1;
        options.sensitivity=(slot*19+routeIndex*7)%101;
        controller=(Controls)CONTROL.get(this);
        require(!game.ended() && game.key()==300 && game!=expected,"seed");
    }
    @Override protected void drainEvents() { frameEvents=game.events.size(); }
    @Override public void finish() {earlyEnd=true;}

    void require(boolean ok,String msg){
        if(!ok)throw new AssertionError("case="+id+" "+route+" slot="+slot+" hz="+hz+
                " frame="+frames+" step="+ticks+" now="+now+" pending="+edges+" "+msg);
    }
    boolean readKey(int key){
        return key==W && forward || key==A && liveStrafe==-1 || key==D && liveStrafe==1;
    }
    Input simulated(){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (proxy,method,args)->switch(method.getName()){
                case "isKeyPressed" -> readKey((int)args[0]);
                case "isKeyJustPressed" -> false;
                case "isButtonPressed" -> (int)args[0]==Input.Buttons.LEFT?left:right;
                case "isButtonJustPressed" -> (mouseMask & (1<<(int)args[0]))!=0;
                default -> throw new AssertionError("Unexpected input query "+method);
            });
    }

    void press(boolean primary,int dx,int dy) {
        int button=primary?Input.Buttons.LEFT:Input.Buttons.RIGHT;
        mouseMask|=1<<button;
        controller.buttonDown(button,x+dx,y+dy);
        float sx=options.radiansPerPixel(),sy=options.invert?sx:-sx;
        Runner p=expected.player;
        float yaw=(float)IEEEremainder(p.yaw+dx*sx,PI*2);
        float pitch=max(-1.46f,min(1.46f,p.pitch+dy*sy));
        edges.addLast(new Press(primary,yaw,pitch,frames,now));
        require(edges.size()<=2,"overfilled test");
        taps++;
        if(expected.tickCost()>1)slowTaps++;
    }
    // The same trajectory encounters pairs in one poll (both orders),
    // across two polls, a new click mid-hold and a throw while still firing.
    void intent(){
        mouseMask=0;
        if(split){
            press(!splitLeft,118,-220);
            split=false;
        } else if(edges.isEmpty() && now>=nextGesture) {
            int pattern=(gestures+slot+routeIndex)%10;
            gestures++;
            nextGesture=now+.147;
            int flip=(gestures&1)==0?1:-1;
            switch(pattern){
                case 0,1,2,3 -> {
                    left=right=pattern>=2;
                    press((pattern&1)==0,flip*485,102);
                    press((pattern&1)!=0,-flip*671,-354);
                    paired++;
                }
                case 4,5 -> {
                    left=right=false;
                    splitLeft=pattern==4;
                    press(splitLeft,-247,98);
                    split=true;paired++;
                }
                case 6 -> {left=true;right=false;press(true,228,173);}
                case 7 -> {left=true;right=false;press(true,-193,119);}
                case 8 -> {left=true;right=false;press(false,419,-66);}
                case 9 -> {left=right=false;press(true,-120,-32);}
            }
        }
        forward=((frames/13+id)&3)!=0;
        liveStrafe=((frames/11+slot)%3)-1;
    }
    // This queue predicts which action belongs to the next tick without
    // consulting Controls. Match the simulated aim, then resume the live look.
    void stepOne(){
        Runner p=expected.player;
        float yaw=p.yaw,pitch=p.pitch;
        Press press=edges.pollFirst();
        manual.clear();
        manual.forward=forward?1:0;
        manual.strafe=liveStrafe;
        manual.heldRight=right;
        if(press!=null){
            p.yaw=press.yaw();p.pitch=press.pitch();
            manual.firePressed=press.primary();
            manual.grapple=!press.primary();
            maxDelay=max(maxDelay,now-press.at());
            if(frames>press.poll())delayed++;
            queuedFrames=max(queuedFrames,frames-press.poll());clicks++;
        }
        manual.fire=manual.firePressed || left && (edges.isEmpty() || !edges.peekFirst().primary());
        expected.step(manual);
        if(press!=null){p.yaw=yaw;p.pitch=pitch;}
        ticks++;
    }

    void frame(double dt){
        now+=dt;
        longest=max(longest,dt);
        game.events.clear();expected.events.clear();
        intent();
        int dx=(frames*13+id*43)%65-32,dy=(frames*5+slot*3)%23-11;
        x+=dx;y+=dy;
        controller.observeTrigger();
        controller.pointer(game.player,options,x,y,true);
        controller.read(game,options,(float)min(.060,dt));
        float sx=options.radiansPerPixel(),sy=options.invert?sx:-sx;
        expected.player.look(dx*sx,dy*sy);
        expected.player.look(0,0);
        // Anything beyond the quarter-second cap counts against race time.
        // Only the smaller interval can move the player or spend a round.
        if(dt>.25){stalls++;expected.skipTime(dt-.25);}
        credit+=min(.25,dt)*Run.HZ;
        double cost;
        int old=ticks;
        while(!expected.ended() && credit+1e-10>=(cost=expected.tickCost())){
            if(cost>1)weighted++;
            stepOne();
            credit=max(0,credit-cost);
        }
        if(ticks-old>1)extra++;
        advance(dt,controller.input);
        require(game.bell.ticks==expected.bell.ticks,"tick drift "+game.bell.ticks+" expected "+expected.bell.ticks);
        require(game.events.equals(expected.events),"different events "+game.events+" vs "+expected.events);
        require(game.player.yaw==expected.player.yaw && game.player.pitch==expected.player.pitch,"camera drift");
        WellTimeline.same(game,expected,frameEvents!=0 || frames%20==0);
        events+=frameEvents;
        frames++;
    }

    static long waitUntil(long deadlineNs) throws InterruptedException {
        for (;;) {
            if (Thread.interrupted())throw new InterruptedException();
            long observed=System.nanoTime();
            long left=deadlineNs-observed;
            if(left<=0)return observed;
            LockSupport.parkNanos(left);
        }
    }

    void checkExit(){
        require(game.ended()==earlyEnd && taps-clicks==edges.size(),"lost input");
        if(edges.isEmpty())return;
        require(game.ended() && edges.size()==1,"unreached action in a live room");
        Press next=edges.getFirst();
        Commands input=controller.input;
        require(input.firePressed==next.primary() && input.grapple!=next.primary(),"incorrect last action");
        controller.resetActions(false);
        require(!input.active() && !input.firePressed,"orphaned action on retry");
    }

    void trial(boolean realtime,double target,PrintWriter out,long origin) throws Exception{
        Input restore=Gdx.input;
        Gdx.input=simulated();
        try{
            long start=System.nanoTime(),last=start,due=start;
            long period=1_000_000_000L/hz;
            while(!game.ended() && (now<target || !edges.isEmpty() || split)){
                long pace=period;
                if(frames==8 && id%23==0)pace+=310_000_000L;
                else if((frames+id)%67==18)pace+=27_000_000L;
                double delta;
                if(realtime){
                    due=max(due+pace,last+50_000);
                    long observed=waitUntil(due);
                    delta=(observed-last)*1e-9;last=observed;
                }else delta=pace*1e-9;
                frame(delta);
                require(now<target+2 || delta>1 || game.ended(),"never drained");
            }
            realWait=(System.nanoTime()-start)*1e-9;
            WellTimeline.same(game,expected,true);
            checkExit();
            require(clicks>0 && taps>0 && firstTick+ticks==game.bell.ticks,"clock stopped");
            require(maxDelay<=longest+8.1/120,"click waited too long");
        }finally{
            Gdx.input=restore;
        }
        out.printf(Locale.ROOT,"%d,%s,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%.5f,%.5f,%.5f,%.5f,%.5f,%d,%d%n",
                id,route,slot,firstTick,hz,frames,ticks,weighted,taps,clicks,slowTaps,paired,events,extra,stalls,
                delayed,queuedFrames,maxDelay*1000,longest*1000,now,realWait,(System.nanoTime()-origin)*1e-9,earlyEnd?1:0,
                Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory());
        if(out.checkError())throw new IOException("record failed");
    }

    public static void main(String[] args) throws Exception{
        Locale.setDefault(Locale.ROOT);
        if(args.length!=4)throw new IllegalArgumentException("WellPoll <new.csv> fast|wall <cases, 0 for all> <seconds>");
        if(Files.exists(SCRATCH))throw new IllegalArgumentException("Run from a folder without a no-profile entry");
        boolean realtime="wall".equals(args[1]);
        if(!realtime && !"fast".equals(args[1]))throw new IllegalArgumentException();
        int maxCases=Integer.parseInt(args[2]);
        double target=Double.parseDouble(args[3]);
        if(maxCases<0 || !Double.isFinite(target) || target<=0)throw new IllegalArgumentException("Invalid count or duration");
        int id=0,slots=0,longest=0;
        long totalClicks=0,totalTicks=0,totalFrames=0,origin=System.nanoTime();
        int slow=0,stalls=0,pending=0,catchup=0;
        double seconds=0;
        var tapes=new EnumMap<WellRoute,Tape>(WellRoute.class);
        for(var route:WellRoute.values()){
            Tape t=GuideRuns.get(Session.DEPTHS,0,route);
            tapes.put(route,t);
            slots+=t.ticks();longest=max(longest,t.ticks());
        }
        if(maxCases==0)maxCases=slots;
        if(maxCases>slots)throw new IllegalArgumentException("At most "+slots+" cases available");
        System.out.printf("Testing %s with %s cases=%d at %.4fs%n",Cutline.class.getProtectionDomain().getCodeSource().getLocation(),args[1],maxCases,target);
        try(var out=new PrintWriter(Files.newBufferedWriter(Path.of(args[0]),StandardOpenOption.CREATE_NEW))){
            out.println("id,route,slot,start,hz,frames,ticks,weighted,taps,clicks,slow_taps,pairs,events,catchup,stalls,deferred,max_polls,delay_ms,longest_ms,sim_s,real_s,elapsed_s,ended,heap");
            outer:for(int index=0;index<longest;index++)for(var route:WellRoute.values()){
                if(id==maxCases)break outer;
                if(Files.exists(Path.of(args[0]+".stop")))throw new InterruptedException("operator request");
                Tape t=tapes.get(route);
                int n=t.ticks();
                if(index>=n)continue;
                int step=137;
                while(WellTimeline.gcd(step,n)!=1)step++;
                int slot=(step*index+route.ordinal()*23)%n;
                int hz=RATES[(index+route.ordinal()*4)%RATES.length];
                WellTimeline.route=route;WellTimeline.sequence=index;WellTimeline.slot=slot;
                WellPoll check=new WellPoll(++id,route,slot,t,hz);
                check.trial(realtime,target,out,origin);
                totalClicks+=check.clicks;totalFrames+=check.frames;totalTicks+=check.ticks;
                seconds+=check.now;
                slow+=check.slowTaps;stalls+=check.stalls;pending+=check.edges.size();catchup+=check.extra;
                if(id%240==0 || id==maxCases)System.out.printf("verified %d cases, %d steps, %d polls, %d clicks; %.3fs vs %.3fs elapsed%n",
                    id,totalTicks,totalFrames,totalClicks,seconds,(System.nanoTime()-origin)*1e-9);
            }
        }
        if(id!=maxCases || Files.exists(SCRATCH))throw new AssertionError("coverage or profile");
        if(id==slots && (stalls==0 || slow==0 || catchup==0))throw new AssertionError("missing timing case");
        System.out.printf("%d clicks during slow motion, %d stalls, %d frames with multiple steps, %d pending at exit%n",
                slow,stalls,catchup,pending);
    }
}
