package bell;

import bell.breakline.Breakline;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Runner;
import bell.whiteout.Whiteout;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

import static java.lang.Math.toDegrees;

/**
 * Audit the default WATCH pairing, using the same label source as the HUD.
 * All coordinates are the player's feet immediately after tick n.
 */
public final class WatchReview {
    private final TwinSet set=new TwinSet();
    private final List<String> frames=new ArrayList<>();
    private final List<String> moments=new ArrayList<>();
    private int ticks;

    private static void check(boolean pass,String message) {
        if (!pass) throw new AssertionError(message);
    }

    private static String fixed(double scalar) {
        return String.format(Locale.ROOT,"%.3f",scalar);
    }

    private static String state(Session s) {
        Runner p=s.player;
        StringJoiner tags=new StringJoiner("+");
        if (p.powered()) tags.add("DEMON");
        if (p.pull>0) tags.add("HOOK");
        if (p.low) tags.add("LOW");
        if (s.other instanceof Breakline b) {
            if (b.wallRunning()) tags.add("WALL");
            if (b.grinding()) tags.add("RAIL");
        }
        if (s.other instanceof Whiteout w) tags.add("TOOL"+w.tool());
        tags.add(p.grounded?"GROUND":"AIR");
        return tags.toString();
    }

    private static String snapshot(Session s,TwinActions actions,int tick) {
        int step=s.bell==null?s.other.ticks:s.bell.ticks;
        check(step==tick,"Tick "+step+" != "+tick);
        Runner p=s.player;
        int count=s.trace.splits.size();
        int last=count>0?s.trace.splits.get(count-1).seal()+1:0;
        String keys=actions.label(tick,false).replace(" + ","+");
        return String.join("\t",keys, fixed(p.x),fixed(p.y),fixed(p.z),fixed(toDegrees(p.yaw)),
                fixed(toDegrees(p.pitch)), fixed(p.speed),state(s),Integer.toString(count),
                Integer.toString(last),fixed(p.demon),fixed(p.pull));
    }

    private static String events(Session s) {
        StringJoiner list=new StringJoiner(" ");
        for (Cue event:s.events) if(event.kind()!=Cue.Kind.FOOT) {
            list.add(event.kind().name()+"@"+fixed(event.x())+","+fixed(event.y())+","+fixed(event.z()));
        }
        return list.toString();
    }

    private static int completed(Tape tape,int n) {
        // Built-in tapes carry no initial reaction or skipped ticks.
        return n==0?0:Math.round(tape.splits().get(n-1).time()*Run.HZ);
    }

    private static int[] order(Tape tape,int n) {
        int[] ids=new int[n];
        for (int i=0;i<n;i++) ids[i]=tape.splits().get(i).seal()+1;
        return ids;
    }

    private static String leg(Tape tape,int from,int to) {
        StringJoiner out=new StringJoiner(">");
        int[] ids=order(tape,to);
        out.add(from==0?"START":Integer.toString(ids[from-1]));
        for (int i=from;i<to;i++) out.add(Integer.toString(ids[i]));
        return out.toString();
    }

    private static void sameObjectives(Tape a,Tape b,int n) {
        int[] x=order(a,n),y=order(b,n);
        Arrays.sort(x);
        Arrays.sort(y);
        check(Arrays.equals(x,y),"Compared different sets of objectives at count "+n);
    }

    private void review(String id,String[] scene) {
        check(scene.length==9 && id.equals(scene[0]),"Map "+id);
        int target=Integer.parseInt(scene[1]);
        int from=Integer.parseInt(scene[2]), to=Integer.parseInt(scene[3]);
        int in=Integer.parseInt(scene[4]), out=Integer.parseInt(scene[5]);
        set.select(id.charAt(0)-'1',id.charAt(2)-'1');
        TwinLesson lesson=TwinLesson.of(set.mode(),set.course());
        check(lesson.tick()==target && Math.round(lesson.in()*Run.HZ)==in && Math.round(lesson.out()*Run.HZ)==out,
                "F6 timing "+id);
        check(lesson.hint(true).equals(scene[7]) && lesson.hint(false).equals(scene[8]),"F6 hint "+id);
        TwinSet.Pair pair=set.heat(TwinSet.Event.WATCH);
        check(pair.a().tag().equals("PUSH") && pair.b().tag().equals("ROOKIE"),"Pair "+id);
        Tape a=pair.a().tape(), b=pair.b().tape();
        check(0<=in && in<target && target<out && out<a.ticks() && out<b.ticks(),"Clip "+id);
        TwinRace race=new TwinRace(set.mode(),set.course(),a,b);
        TwinActions[] actions={new TwinActions(a,"PUSH",0),new TwinActions(b,"ROOKIE",1)};
        check(actions[0].literal() && actions[1].literal(),"Missing keyboard labels "+id);
        sameObjectives(a,b,from);
        sameObjectives(a,b,to);
        int left=completed(a,to)-completed(a,from),right=completed(b,to)-completed(b,from);
        check(completed(a,from)<=target && target<=completed(a,to) && right>left,"Segment "+id);
        String[] exact=new String[2], prior={"",""};
        String title=race.game(0).title(true)+"\t"+race.game(0).title(false);
        int t=0;
        while (!race.done()) {
            race.step(null,null);
            t++;
            for (int i=0;i<2;i++) {
                if (t>race.tape(i).ticks()) continue;
                ticks++;
                Session s=race.game(i);
                String keys=actions[i].label(t,false);
                String events=events(s);
                boolean pick=t==target;
                if (pick || t==in || t==out || !events.isEmpty() || !keys.equals(prior[i]) || s.ended()) {
                    String frame=snapshot(s,actions[i],t);
                    frames.add(String.join("\t",id,Integer.toString(t),fixed(t/(double)Run.HZ),
                            i==0?"Push":"Rookie",frame,events,pick?"*":""));
                    if (pick) exact[i]=frame;
                }
                prior[i]=keys;
                s.events.clear();
            }
        }
        check(race.winner()==0 && race.game(1).state()==Run.State.CLEARED,"Finish "+id);
        // A full run, a scrub, and a scrub plus a final step must agree.
        for (int back:new int[]{0,1,60}) {
            race.seek((target-back)/(double)Run.HZ);
            for (int i=0;i<back;i++) race.step(null,null);
            for (int side=0;side<2;side++)
                check(exact[side].equals(snapshot(race.game(side),actions[side],target)),
                        "Seek discrepancy "+id+" side "+side+" back "+back);
        }
        moments.add(String.join("\t",id,scene[1],Catalog.time(target/(double)Run.HZ),title,
                scene[2],scene[3],leg(a,from,to),leg(b,from,to),fixed(left/(double)Run.HZ),
                fixed(right/(double)Run.HZ),fixed((right-left)/(double)Run.HZ),
                exact[0],exact[1],scene[4],scene[5],scene[6],scene[7],scene[8]));
    }

    private void run(Path scenes,Path folder) throws Exception {
        List<String> rows=Files.readAllLines(scenes);
        check(rows.size()==19,"Need a header and 18 maps");
        String[] names={"keys","x","y","z","yaw_deg","pitch_deg","speed","state","goals","last_id","demon_s","hook_s"};
        frames.add("map\ttick\tseconds\tgroup\t"+String.join("\t",names)+"\tevents\tchosen");
        moments.add("map\ttick\tclock\ttitle_zh\ttitle_en\tfrom_count\tto_count\tpush_order\trookie_order\t"+
                "push_leg_s\trookie_leg_s\tgain_s\tpush_"+String.join("\tpush_",names)+
                "\trookie_"+String.join("\trookie_",names)+"\tin_tick\tout_tick\tjog\tzh\ten");
        for (int i=0;i<18;i++) review((i/6+1)+"-"+(i%6+1),rows.get(i+1).split("\t",-1));
        Files.createDirectory(folder);
        Files.write(folder.resolve("Highlights.tsv"),moments);
        Files.write(folder.resolve("Actions.tsv"),frames);
        System.out.printf(Locale.ROOT,"WATCH 18 maps, %d ticks, %d event or input rows, 54 paired seek checks.%n",
                ticks,frames.size()-1);
    }

    public static void main(String[] args) throws Exception {
        new WatchReview().run(Path.of(args[0]),Path.of(args[1]));
    }
}
