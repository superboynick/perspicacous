package bell;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Runner;
import bell.breakline.Breakline;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

import static com.badlogic.gdx.Input.Keys.*;

/**
 * Rebuild both sets of keyboard races through the same TwinKeys and TwinRace
 * as the shipped game. No window, desktop input, mouse capture or profile.
 */
public final class ReplayKeys {
    private static final String CODES="WSADZXTBQEHCVFG";
    private static final String[][] LABELS={
        "W S A D Z X T B Q E Space C LShift F G".split(" "),
        "I K J L N M Up Down U O Comma Slash RShift Period Enter".split(" ")};
    private static final int[][] KEYS={
        {W,S,A,D,Z,X,T,B,Q,E,SPACE,C,SHIFT_LEFT,F,G},
        {I,K,J,L,N,M,UP,DOWN,U,O,COMMA,SLASH,SHIFT_RIGHT,PERIOD,ENTER}};

    private final boolean[] held=new boolean[MAX_KEYCODE+1], previous=new boolean[MAX_KEYCODE+1];
    private int races,lanes,ticks,changes,splits,catches,throwsMade;
    private final List<String> scores=new ArrayList<>();
    private final List<String> objectives=new ArrayList<>();

    private static void require(boolean ok,String message) {
        if(!ok)throw new AssertionError(message);
    }

    Input virtualInput() {
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (proxy,method,args)->switch(method.getName()) {
                    case "isKeyPressed" -> held[(int)args[0]];
                    case "isKeyJustPressed" -> held[(int)args[0]] && !previous[(int)args[0]];
                    case "isButtonPressed","isButtonJustPressed" -> false;
                    default -> throw new AssertionError("Native input request "+method.getName());
                });
    }

    static String labels(String code,int side) {
        StringJoiner keys=new StringJoiner("+");
        for(int i=0;i<code.length();i++)keys.add(LABELS[side][CODES.indexOf(code.charAt(i))]);
        return keys.toString();
    }

    private static String row(int tick,String code,Session s) {
        Runner p=s.player;
        return String.format(Locale.ROOT,"%d\t%.3f\t%s\t%s\t%s\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%d\t%d",
                tick,(tick-1)/120d,labels(code,0),labels(code,1),code,p.x,p.y,p.z,
                Math.toDegrees(p.yaw),Math.toDegrees(p.pitch),s.trace.splits.size(),p.hearts);
    }

    static final class Line {
        final String name;
        final byte[] bytes;
        final String[] holds, waypoints;
        final int count;
        Line(Path root,String group,String course) throws Exception {
            name=group+"/"+course;
            Path input=root.resolve(group).resolve("Input").resolve(course+".tsv");
            Path recording=root.resolve(name+".ctape");
            Tape tape=RaceExchange.read(recording).tape();
            bytes=tape.encoded();
            require(Arrays.equals(bytes,Files.readAllBytes(recording)),"File changed "+name);
            List<String> lines=Files.readAllLines(input);
            count=lines.size()-1;
            holds=new String[tape.ticks()+1];
            waypoints=new String[holds.length];
            int prev=0;
            for(int i=1;i<lines.size();i++) {
                String[] parts=lines.get(i).split("\t",-1);
                int tick=Integer.parseInt(parts[0]);
                require(tick>prev && (i!=1 || tick==1),"Out of order "+name);
                require(parts.length==12 && parts[4].length()<=(group.equals("Rookie")?2:3),
                        "Unexpected chord "+name);
                holds[tick]=parts[4];
                waypoints[tick]=lines.get(i);
                prev=tick;
            }
            for(int i=2;i<holds.length;i++)if(holds[i]==null)holds[i]=holds[i-1];
        }
    }

    private void press(Line[] lines,int tick,boolean alt) {
        String left=tick<lines[0].holds.length?lines[0].holds[tick]:"";
        String right=tick<lines[1].holds.length?lines[1].holds[tick]:"";
        press(left,right,alt);
    }

    void clear() {
        Arrays.fill(previous,false);
        Arrays.fill(held,false);
    }

    void press(String left,String right,boolean alt) {
        System.arraycopy(held,0,previous,0,held.length);
        Arrays.fill(held,false);
        for(int side=0;side<2;side++) {
            String code=side==0?left:right;
            for(int i=0;i<code.length();i++) {
                int key=KEYS[side][CODES.indexOf(code.charAt(i))];
                if(alt && key==PERIOD)key=SEMICOLON;
                if(alt && key==ENTER)key=APOSTROPHE;
                held[key]=true;
            }
        }
    }

    private void run(int mode,int course,Line first,Line second,int hz,boolean summary) {
        Line[] lines={first,second};
        TwinRace race=new TwinRace(mode,course,null,null);
        TwinKeys controls=new TwinKeys(new Options(),false);
        Arrays.fill(held,false);
        controls.reset();
        press(lines,1,hz>120);
        Session a=race.game(0), b=race.game(1);
        controls.prepare(a,b,1f/hz);
        int tick=0,credit=0;
        int[] throwsBy={0,0},catchesBy={0,0};
        while(!race.done()) {
            require(tick<Math.max(first.holds.length,second.holds.length),"Overrun");
            press(lines,tick+1,hz>120);
            controls.poll(a.ended()?null:a,b.ended()?null:b,1f/hz);
            credit+=Run.HZ;
            if(credit<hz)continue;
            credit-=hz;
            tick++;
            for(int side=0;side<2;side++) {
                Line line=lines[side];
                Session s=race.game(side);
                require(s.ended()==(tick>=line.holds.length),"Finish tick "+line.name);
                if(s.ended() || line.waypoints[tick]==null)continue;
                String expected=row(tick,line.holds[tick],s);
                require(expected.equals(line.waypoints[tick]),"Waypoint "+line.name+" "+expected);
            }
            Session left=a.ended()?null:a,right=b.ended()?null:b;
            Commands l=controls.before(0,left),r=controls.before(1,right);
            race.step(l,r);
            controls.after(0,left);
            controls.after(1,right);
            for(int side=0;side<2;side++) {
                Session s=race.game(side);
                for(Cue event:s.events) {
                    if(event.kind()==Cue.Kind.GRAPPLE)throwsBy[side]++;
                    if(event.kind()==Cue.Kind.BOOST)catchesBy[side]++;
                    require(event.kind()!=Cue.Kind.HURT,"Damage "+lines[side].name);
                }
                s.events.clear();
            }
        }
        require(race.winner()==(first==second?-1:first.name.startsWith("Push")?0:1),"Wrong result");
        races++;
        for(int side=0;side<2;side++) {
            Session s=race.game(side);
            Line line=lines[side];
            Tape tape=race.tape(side);
            require(tape!=null && race.reaction(side)==0 && Arrays.equals(line.bytes,tape.encoded()),
                    "Not byte-identical "+line.name);
            String grade=s.grade(s.time());
            require(line.name.startsWith("Rookie")?grade.equals("B"):grade.equals(mode==Session.SNOW?"S":"A"),
                    "Grade "+line.name+" "+grade);
            if(mode==Session.SNOW) {
                require(throwsBy[side]==tape.splits().size() && catchesBy[side]==throwsBy[side],
                        "Catch "+line.name+" "+throwsBy[side]+"/"+catchesBy[side]);
            }
            if(mode==Session.PORT) {
                Breakline ride=(Breakline)s.other;
                require(ride.falls==0,"Fall "+line.name);
                require(ride.resets==(line.name.startsWith("Rookie")?ride.gateCount()-1:0),
                        "Unexpected recovery "+line.name);
            }
            lanes++;
            if(!summary)continue;
            String[] names=line.name.split("/");
            int goals=tape.splits().size();
            ticks+=tape.ticks();
            changes+=line.count;
            splits+=goals;
            if(mode==Session.SNOW) {
                throwsMade+=throwsBy[side];
                catches+=catchesBy[side];
            }
            scores.add(String.format(Locale.ROOT,"%s\t%s\t%d\t%.3f\t%s\t%d\t%d\t%d\t%d\t%d",names[0],names[1],
                    tape.ticks(),s.time(),grade,line.count,goals,throwsBy[side],
                    mode==Session.SNOW?catchesBy[side]:0,mode==Session.PORT?((Breakline)s.other).resets:
                        mode==Session.BELL?s.bell.changes:0));
            for(int i=0;i<goals;i++) {
                var q=tape.splits().get(i);
                int step=Math.round(q.time()*120);
                objectives.add(String.format(Locale.ROOT,"%s\t%s\t%d\t%d\t%d\t%.3f\t%.2f\t%.2f",names[0],
                        names[1],i+1,q.seal()+1,step,step/120d,q.x(),q.z()));
            }
        }
    }

    private void verify(Path root,boolean full,Path report) throws Exception {
        scores.add("group\tmap\tticks\tseconds\tgrade\tchords\tgoals\thooks_throws_or_rails\tcatches\ttransforms_or_resets");
        objectives.add("group\tmap\tnumber\tid\ttick\tseconds\tx\tz");
        for(int m=0;m<3;m++)for(int i=0;i<6;i++) {
            String name=(m+1)+"-"+(i+1);
            Line easy=new Line(root,"Rookie",name),fast=new Line(root,"Push",name);
            run(m,i,easy,fast,120,true);
            run(m,i,fast,easy,165,false);
            if(full) {
                run(m,i,easy,easy,144,false);
                run(m,i,fast,fast,240,false);
                run(m,i,easy,fast,360,false);
            }
        }
        if(report!=null) {
            Files.createDirectory(report);
            Files.write(report.resolve("Times.tsv"),scores);
            Files.write(report.resolve("Splits.tsv"),objectives);
        }
        System.out.printf(Locale.ROOT,"%d races / %d re-recorded lanes, 36 unique tracks, %d ticks, "+
                "%d key changes, %d objectives, %d throws / %d catches. No damage or falls.%n",
                races,lanes,ticks,changes,splits,throwsMade,catches);
    }

    public static void main(String[] args)throws Exception {
        ReplayKeys test=new ReplayKeys();
        Input original=Gdx.input;
        try {
            Gdx.input=test.virtualInput();
            test.verify(Path.of(args[0]),args.length>1 && args[1].equals("--full"),
                    args.length>2?Path.of(args[2]):null);
        } finally { Gdx.input=original; }
    }
}
