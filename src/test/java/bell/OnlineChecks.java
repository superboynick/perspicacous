package bell;

import bell.breakline.Breakline;
import bell.breakline.BreaklinePilot;
import bell.game.Commands;
import bell.game.Run;
import bell.net.RelayLink;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.utils.Clipboard;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static com.badlogic.gdx.Input.Keys.*;

/**
 * Full six-track soak with no OS input, desktop window, real clipboard or player profile.
 * Supply a temporary loopback-only owner file and a guest port. See tools/relay/README.md.
 */
public final class OnlineChecks {
    private OnlineChecks() {}
    private record Move(float yaw,float forward,float strafe,boolean jump,boolean held,boolean slide,boolean burst){}
    private static final class Clip implements Clipboard {
        String value="";
        @Override public boolean hasContents(){return !value.isEmpty();}
        @Override public String getContents(){return value;}
        @Override public void setContents(String text){value=text;}
    }
    private static final Clip clip=new Clip();
    private static void require(boolean ok,String error){if(!ok)throw new AssertionError(error);}

    static void checkFinishPrecision(){
        require(OnlineRace.finishMillis(1203,24.36)==1000,"late frame");
        require(OnlineRace.finishMillis(1200,23)==1008,"120 Hz round down");
        require(OnlineRace.finishMillis(1200,22)==1017,"120 Hz round up");
        require(OnlineRace.finishMillis(1200,0)==1200,"exact finish");
        require(OnlineRace.finishMillis(1,.12)==1,"zero split");
    }

    private static final class Seat {
        final List<Move> keys=new ArrayList<>();
        final Commands input=new Commands();
        final Breakline run;
        final OnlineRace net;
        final int delay;
        final int expected;
        int seen,maxPing;
        boolean voted,retried,votedAgain;

        Seat(Cutline app,int course,boolean host){
            net=new OnlineRace(app,host?course:0);
            require(net.hostAllowed==host,"owner file leaked to guest");
            run=new Breakline(course);
            run.allowShortcuts();
            delay=host?0:375;
            Breakline route=BreaklinePilot.play(course,(s,c)->keys.add(new Move(
                    s.player.yaw,c.forward,c.strafe,c.jump,c.heldJump,c.slide,c.dash)),s->{});
            expected=delay+(int)Math.round(1000*route.time());
        }

        void tick(Cutline app){
            net.update(app);
            retried|=net.reconnecting;
            if(net.board==null){
                require(net.busy,"seat not assigned "+net.message);
                return;
            }
            if(net.board.online()==3 && !voted && net.ping>=0){
                net.action(app,ENTER);
                voted=true;
            }
            maxPing=Math.max(maxPing,net.ping);
            if(net.board.round()!=1 || !net.playing())return;
            int elapsed=net.beginFrame();
            if(elapsed<0)return;
            if(net.rival()!=null)seen++;
            double scheduled=(elapsed-delay)*Run.HZ/1000.0;
            int target=(int)scheduled;
            while(!run.ended() && run.ticks<target){
                Move f=keys.get(run.ticks);
                run.player.yaw=f.yaw;
                input.clear();
                input.forward=f.forward;input.strafe=f.strafe;
                input.jump=f.jump;input.heldJump=f.held;input.slide=f.slide;input.dash=f.burst;
                int previous=run.ticks;
                run.advance(input);
                run.events.clear();
                require(run.ticks==previous+1 && run.falls==0,"simulation stopped");
            }
            if(run.ended()){
                require(run.state==Run.State.CLEARED && run.ticks==keys.size(),"route diverged");
                net.crossFinish(scheduled-run.ticks);
            }
            net.sample(run,run.ended());
        }
    }

    private static final class Pair {
        final Cutline app;
        final Seat host,guest;
        final int course;
        final String through;
        boolean joined,rematch;

        Pair(Path owner,Path scratch,String through,int course){
            this.course=course;
            this.through=through;
            app=new Cutline(scratch,new Options(),true);
            System.setProperty("cutline.relay",owner.toString());
            host=new Seat(app,course,true);
            System.setProperty("cutline.relay",scratch.resolve("empty").toString());
            guest=new Seat(app,course,false);
            host.net.action(app,ENTER);
        }

        void tick(){
            if(rematch)return;
            host.tick(app);
            if(!joined && host.net.board!=null){
                host.net.action(app,C);
                require(!clip.value.contains("NEW-") && clip.value.startsWith("CUT1 "),"invite contained owner access");
                String[] fields=clip.value.split(" ");
                clip.value="CUT1 "+through+" "+fields[2]+" "+fields[3];
                guest.net.action(app,V);
                require(guest.net.inviteLoaded && guest.net.typed.equals(host.net.code),"invite not read");
                guest.net.action(app,ENTER);
                joined=true;
            }
            if(!joined)return;
            guest.tick(app);
            if(guest.net.board==null)return;
            require(guest.net.course==course && guest.net.seat==1 && host.net.seat==0,"wrong seat or course");
            var a=host.net.board;
            var b=guest.net.board;
            if(a.complete()&&b.complete()&&!host.votedAgain){
                require(a.a()==host.expected && a.b()==guest.expected && b.a()==a.a() && b.b()==a.b(),"split mismatch");
                require(a.b()-a.a()==375,"moving late did not cost time");
                require(host.seen>20 && guest.seen>20,"missing live tracks");
                require(app.scores.time(200+course)==0,"unexpected offline score");
                System.out.printf("Track %d  %d / %d ms   received %d / %d frames   ping %d / %d ms%n",
                        course+1,a.a(),a.b(),host.seen,guest.seen,host.maxPing,guest.maxPing);
                host.net.action(app,ENTER);
                guest.net.action(app,ENTER);
                host.votedAgain=true;
            }
            if(a.round()==2 && b.round()==2){
                require(a.start()==b.start() && a.start()>0 && host.votedAgain,"rematch mismatch");
                require(host.net.opponentGates==0 && guest.net.opponentGates==0,"old gate count survived");
                host.net.close();
                guest.net.close();
                rematch=true;
            }
        }
    }

    public static void main(String[] args)throws Exception{
        if(args.length!=2)throw new IllegalArgumentException("Expected loopback-only test profile and guest port");
        Path profile=Path.of(args[0]);
        String text=Files.readString(profile).strip();
        int port=Integer.parseInt(args[1]);
        require(text.matches("CUT1 127[.]0[.]0[.]1:[0-9]{1,5} [A-Za-z0-9_-]{43} NEW-[A-Za-z0-9_-]{32}")
                && port>0 && port<=65535,"test requires a loopback-only profile");
        Path temp=Files.createTempDirectory("cutline-race-check");
        Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(p,m,a)->false);
        Gdx.app=(Application)Proxy.newProxyInstance(Application.class.getClassLoader(),new Class<?>[]{Application.class},
                (p,m,a)->m.getName().equals("getClipboard")?clip:null);
        List<Pair> matches=new ArrayList<>();
        try{
            for(int i=0;i<Breakline.COUNT;i++)matches.add(new Pair(profile,temp,"127.0.0.1:"+port,i));
            long stop=RelayLink.now()+75000;
            while(matches.stream().anyMatch(p->!p.rematch)){
                require(RelayLink.now()<stop,"waiting for a rematch");
                for(Pair p:matches)p.tick();
                Thread.sleep(5);
            }
            long rejoins=matches.stream().filter(p->p.guest.retried).count();
            require(rejoins>=Integer.getInteger("cutline.check.rejoins",0),"missing reconnects");
            System.out.println("All six invitations, finishes and rematches passed. Rejoined guests: "+rejoins);
        }finally{
            for(Pair pair:matches){pair.host.net.close();pair.guest.net.close();}
            Gdx.input=null;
            Gdx.app=null;
            Files.deleteIfExists(temp);
        }
    }
}
