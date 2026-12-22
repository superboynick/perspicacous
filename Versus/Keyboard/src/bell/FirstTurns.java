package bell;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.breakline.Breakline;
import bell.whiteout.Whiteout;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.io.PrintWriter;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import static com.badlogic.gdx.Input.Keys.*;
import static java.lang.Math.round;
import static java.lang.Math.toDegrees;

/** Count windows on a virtual keyboard. The frame interval is quantised
 * before physics. These tests do not simulate the hardware rollover matrix. */
public final class FirstTurns {
    private static final int[] FPS={30,60,120,144,165,240,360};
    private static final int[][] ACTIONS={{W,SPACE,E,A,F,G},{I,COMMA,O,J,PERIOD,ENTER}};
    private final boolean[] down=new boolean[MAX_KEYCODE+1],old=new boolean[MAX_KEYCODE+1];
    private final int[] hits=new int[2],shots=new int[2],catches=new int[2],began=new int[2];
    private int rate,credit;
    private TwinRace race;
    private TwinKeys keys;
    private final Options opts=new Options();

    private Input device() {
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (p,m,a)->switch(m.getName()){
                    case "isKeyPressed" -> down[(int)a[0]];
                    case "isKeyJustPressed" -> down[(int)a[0]] && !old[(int)a[0]];
                    case "isButtonPressed","isButtonJustPressed" -> false;
                    default -> throw new AssertionError("Unexpected input");
                });
    }
    private void start(int m,int course,int fps) {
        Arrays.fill(down,false);
        Arrays.fill(old,false);
        Arrays.fill(hits,0);Arrays.fill(shots,0);Arrays.fill(catches,0);Arrays.fill(began,0);
        rate=fps;
        credit=0;
        keys=new TwinKeys(opts,false);
        keys.reset();
        race=new TwinRace(m,course,null,null);
    }

    private int frames(int ms) {return round(ms*rate*.001f);}
    private Session live(int side) {return race.game(side).ended()?null:race.game(side);}

    private void stage(int side,boolean advance,boolean hop,boolean reset,boolean turn,boolean fire,boolean alt) {
        int[] k=ACTIONS[side];
        down[k[0]]=advance;
        down[k[1]]=hop;
        down[k[2]]=reset;
        down[k[3]]=turn;
        down[k[4]]=fire;
        down[k[5]]=alt;
    }
    private void advance(int frame) {
        if(frame==0){
            keys.prepare(live(0),live(1),1f/rate);
            System.arraycopy(down,0,old,0,down.length);
        }
        keys.poll(live(0),live(1),1f/rate);
        System.arraycopy(down,0,old,0,down.length);
        credit+=Run.HZ;
        while(credit>=rate&&!race.done()){
            Session a=live(0),b=live(1);
            Commands c0=keys.before(0,a),c1=keys.before(1,b);
            race.step(c0,c1);
            keys.after(0,a);
            keys.after(1,b);
            for(int i=0;i<2;i++) {
                Session s=race.game(i);
                for(Cue event:s.events){
                    if(event.kind()==Cue.Kind.HURT)hits[i]++;
                    if(event.kind()==Cue.Kind.GRAPPLE)shots[i]++;
                    if(event.kind()==Cue.Kind.BOOST)catches[i]++;
                }
                if(began[i]==0 && !s.trace.splits.isEmpty())began[i]=round(s.trace.splits.get(0).time()*Run.HZ);
                s.events.clear();
            }
            Session left=race.game(0),right=race.game(1);
            // Bell and Snow have matching input on both sides. Compare the two
            // players before reducing their measurements to a single CSV row.
            if(left.mode!=Session.PORT) {
                var u=left.player;
                var v=right.player;
                if (u.x!=v.x || u.y!=v.y || u.z!=v.z || u.yaw!=v.yaw || u.pitch!=v.pitch
                        || u.hearts!=v.hearts || left.state()!=right.state() || hits[0]!=hits[1]
                        || shots[0]!=shots[1] || catches[0]!=catches[1] || began[0]!=began[1]
                        || !left.trace.splits.equals(right.trace.splits)) {
                    throw new AssertionError("Mirror drift at "+rate+" Hz on frame "+frame);
                }
            }
            credit-=rate;
        }
    }

    private void bridges(PrintWriter out,int id,int delay,int release,int fps) {
        start(Session.PORT,id,fps);
        int[] seen={0,0}, pulse={-1000,-1000};
        for(int f=0;f<rate*80 && !race.done();f++){
            for(int i=0;i<2;i++) {
                Breakline s=(Breakline)race.game(i).other;
                if(s.gates>seen[i]) {
                    seen[i]=s.gates;
                    pulse[i]=f+frames(delay);
                }
                int d=f-pulse[i];
                boolean hold=(i==0 || d<0 || d>=frames(release));
                stage(i,hold,true,d>=0&&d<frames(75),false,false,false);
            }
            advance(f);
        }
        for(int i=0;i<2;i++){
            Breakline s=(Breakline)race.game(i).other;
            out.printf(Locale.ROOT,"%d,%d,%d,%d,%d,%d,%d,%d,%s,%.6f%n",
                    id+1,rate,delay,i==0?0:release,i+1,s.gates,s.falls,s.resets,s.state,s.time());
        }
    }
    private void snow(PrintWriter out,int fps,int hold,int release,int left,int settle) {
        start(Session.SNOW,0,fps);
        int log=frames(hold);
        int turn=log+frames(release);
        int stop=turn+frames(left);
        int shot=stop+frames(settle);
        for(int f=0;f<=shot+frames(1350);f++){
            stage(0,f<log,false,false,f>=turn&&f<stop,false,f<log || f>=shot&&f<shot+frames(75));
            stage(1,f<log,false,false,f>=turn&&f<stop,false,f<log || f>=shot&&f<shot+frames(75));
            advance(f);
        }
        Session s=race.game(0);
        Whiteout snow=(Whiteout)s.other;
        int id=snow.count()>1?s.trace.splits.get(1).seal()+1:0;
        out.printf(Locale.ROOT,"%d,%d,%d,%d,%d,%.2f,%d,%d,%d,%d,%d,%d%n",
                rate,hold,release,left,settle,toDegrees(s.player.yaw),snow.count(),id,shots[0],catches[0],hits[0],began[0]);
    }
    private void bell(PrintWriter out,int id,int fps,int hold) {
        start(Session.BELL,id,fps);
        for(int f=0;f<fps;f++){
            for(int i=0;i<2;i++)stage(i,f>=frames(hold),false,false,false,f<frames(hold),f<frames(hold));
            advance(f);
        }
        out.printf(Locale.ROOT,"%d,%d,%d,%d,%d,%d,%d%n",id+1,rate,hold,race.game(0).bell.count,shots[0],hits[0],began[0]);
    }

    private void verify(Path folder)throws Exception {
        Files.createDirectory(folder);
        try(PrintWriter out=new PrintWriter(Files.newBufferedWriter(folder.resolve("Bell.csv")))){
            out.println("course,fps,hold,seals,hooks,hits,first");
            for(int f:FPS)for(int i=0;i<6;i++)for(int press=100;press<=600;press+=25)bell(out,i,f,press);
        }
        try(PrintWriter out=new PrintWriter(Files.newBufferedWriter(folder.resolve("Snow.csv")))){
            out.println("fps,hold,wait,turn,settle,heading,count,id,throws,catches,hits,first");
            for(int f:FPS)for(int hold=900;hold<=1300;hold+=50)
                for(int wait:new int[]{250,400,550})for(int turn=220;turn<=380;turn+=20)
                    for(int settle:new int[]{0,100,200})snow(out,f,hold,wait,turn,settle);
        }
        try(PrintWriter out=new PrintWriter(Files.newBufferedWriter(folder.resolve("Port.csv")))){
            out.println("course,fps,reaction,release,lane,goals,falls,resets,state,time");
            for(int f:FPS)for(int i=0;i<6;i++)for(int delay=100;delay<=450;delay+=50)
                for(int release=100;release<=400;release+=100)bridges(out,i,delay,release,f);
        }
    }
    public static void main(String[] args)throws Exception {
        Input old=Gdx.input;
        FirstTurns t=new FirstTurns();
        try {
            Gdx.input=t.device();
            t.verify(Path.of(args[0]));
        } finally { Gdx.input=old; }
    }
}
