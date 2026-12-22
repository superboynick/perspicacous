package bell;

import bell.game.Commands;
import bell.game.Run;
import bell.game.Runner;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Race each real tape leg with two fresh local keyboard players. The two
 * runners receive only physical key labels through Gdx.input. The selected
 * run supplies the built-in practice seed, never post-start player poses. */
public final class DrillKeys {
    private static final int[] RATES={120,165,360};
    private final ReplayKeys keyboard=new ReplayKeys();
    private final List<String> results=new ArrayList<>();
    private final TwinSet set=new TwinSet();
    private int pairs,segments,lessons,carryCount,edgeTests;
    private double maxPitch;

    private static void check(boolean pass,String message) {
        if (!pass) throw new AssertionError(message);
    }
    private static int step(Session s) {return s.bell!=null?s.bell.ticks:s.other.ticks;}

    private static boolean mirror(Session left,Session right) {
        Runner a=left.player,b=right.player;
        return a.x==b.x && a.y==b.y && a.z==b.z && a.yaw==b.yaw && a.pitch==b.pitch &&
                a.hearts==b.hearts && a.charge==b.charge && a.speed==b.speed && a.demon==b.demon &&
                a.grounded==b.grounded && left.trace.splits.equals(right.trace.splits);
    }

    private static void input(Commands c,String chord,boolean resume) {
        boolean continuing=resume && (chord.equals("WH") || chord.equals("WHA") || chord.equals("WHD"));
        check(c.heldJump && c.jump!=continuing &&
                c.dash==chord.contains("V") && c.heldShift==c.dash &&
                c.transform==chord.contains("E") && c.turn==chord.contains("Q") &&
                c.grapple==chord.contains("G") && c.heldRight==c.grapple && c.fire==chord.contains("F") &&
                c.slide==chord.contains("C"),"Wrong opening edge for "+chord);
    }

    /** Same held jump, changed direction, added ability and deliberate new
     * taps. Test both assignments, including a different chord on each lane. */
    private void edges(TwinDrill drill) {
        for (String action:List.of("WH","WHA","WHD","SH","WHZ","WHV","WHE","WHQ","WHG","WHF","WHC")) {
            TwinRace race=new TwinRace(drill.seed);
            Session a=race.game(0),b=race.game(1);
            Commands inherited=drill.continuedJump(a);
            keyboard.clear();
            TwinKeys keys=new TwinKeys(new Options(),false,inherited);
            keys.reset();
            keyboard.press("WH",action,false);
            keys.prepare(a,b,1f/60);
            keyboard.press("WH",action,false);
            keys.poll(a,b,1f/120);
            input(keys.before(0,a),"WH",inherited!=null);
            input(keys.before(1,b),action,inherited!=null);
            keys.after(0,a);keys.after(1,b);
            keyboard.press("W","W",false);
            keys.poll(a,b,1f/120);
            keys.before(0,a);keys.before(1,b);
            keys.after(0,a);keys.after(1,b);
            keyboard.press("WH","WH",false);
            keys.poll(a,b,1f/120);
            input(keys.before(0,a),"WH",false);
            input(keys.before(1,b),"WH",false);
            edgeTests++;
        }
    }

    private Session race(TwinDrill drill, ReplayKeys.Line line,int from,int until,int rate) {
        TwinRace run=new TwinRace(drill.seed);
        Session a=run.game(0),b=run.game(1);
        check(a!=b && step(a)==from && step(b)==from && mirror(a,b),"Practice start "+line.name);
        keyboard.clear();
        TwinKeys keys=new TwinKeys(new Options(),false,drill.continuedJump(a));
        keys.reset();
        boolean alt=rate==165;
        // Pre-hold movement and actions. Add manual camera motion on the
        // first live tick to avoid turning during the countdown.
        String ready=line.holds[from+1].replaceAll("[ADTB]","");
        keyboard.press(ready,ready,alt);
        keys.prepare(a,b,1f/rate);
        int credit=0,n=from;
        while(n<until && !run.done()) {
            String chord=line.holds[n+1];
            keyboard.press(chord,chord,alt);
            keys.poll(a,b,1f/rate);
            credit+=Run.HZ;
            if (credit<rate) continue;
            credit-=rate;
            Commands left=keys.before(0,a),right=keys.before(1,b);
            run.step(left,right);
            keys.after(0,a);
            keys.after(1,b);
            n++;
            check(mirror(a,b),"Input drift "+line.name+" #"+n);
            a.events.clear();
            b.events.clear();
        }
        check(n==until && step(a)==n && step(b)==n && run.done() && run.winner()==-1 &&
                run.cleared(0) && run.cleared(1) && run.time(0)==run.time(1) &&
                Math.abs(run.time(0)-drill.goal)<1e-8,"Timing "+line.name+" #"+from+" @ "+rate);
        pairs++;
        return a;
    }

    private void route(Path root,int mode,int course,int side,TwinRace watch) throws Exception {
        String id=(mode+1)+"-"+(course+1), group=side==0?"Push":"Rookie";
        ReplayKeys.Line line=new ReplayKeys.Line(root,group,id);
        Tape tape=watch.tape(side);
        int cue=TwinLesson.of(mode,course).tick();
        int part=0;
        for(var leg:new RaceSplits(tape,null,RaceSplits.Reference.NONE).rows) {
            double end=TwinDrill.actual(tape,leg.until());
            watch.seek(end);
            TwinDrill drill=new TwinDrill(watch,side);
            check(drill.seed.leg().equals(leg),"Selected leg "+line.name);
            int from=(int)Math.round(drill.seed.from()*Run.HZ),until=(int)Math.round(end*Run.HZ);
            Session reference=watch.game(side);
            check(step(reference)==until,"Trigger "+line.name);
            if (part==1 && course==0 && side==0) edges(drill);
            boolean marked=cue>from && cue<=until;
            if (marked) lessons++;
            boolean carry=drill.continuedJump(drill.seed.restart())!=null;
            if (carry) carryCount++;
            Session first=null;
            for(int rate:RATES) {
                Session s=race(drill,line,from,until,rate);
                if (first==null) first=s;
                else check(mirror(first,s),"Refresh rate "+line.name);
            }
            Runner p=first.player,q=reference.player;
            double gap=Math.hypot(p.x-q.x,p.z-q.z);
            double pitch=Math.toDegrees(p.pitch-q.pitch);
            maxPitch=Math.max(maxPitch,Math.abs(pitch));
            check(gap<.001 && first.trace.splits.equals(reference.trace.splits),"Route "+line.name+" #"+until);
            String chord=line.holds[from+1];
            results.add(String.format(Locale.ROOT,"%s\t%s\t%d\t%s\t%d\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%s\t%s\t%.4f\t%.5f",
                    id,group,++part,leg.event(),leg.number(),from,until,until-from,step(first)-from,
                    RATES.length,marked?"*":"",carry?"Y":"N",ReplayKeys.labels(chord,0),
                    ReplayKeys.labels(chord,1),gap,pitch));
            segments++;
        }
    }

    private void verify(Path root,Path report) throws Exception {
        results.add("map\tgroup\tpart\tevent\tgoal_count\tstart_tick\tend_tick\texpected_ticks\tactual_ticks\t"+
                "rates\tcue\tjump_held\tfirst_p1\tfirst_p2\txz_error_m\tpitch_diff_deg");
        for(int m=0;m<3;m++) for(int c=0;c<6;c++) {
            set.select(m,c);
            var pair=set.heat(TwinSet.Event.WATCH);
            TwinRace watch=new TwinRace(m,c,pair.a().tape(),pair.b().tape());
            for(int side=0;side<2;side++) route(root,m,c,side,watch);
        }
        check(segments==338 && lessons==36 && carryCount==114 && pairs==segments*RATES.length &&
                edgeTests==33,"Practice coverage");
        Files.write(report,results);
        System.out.printf(Locale.ROOT,
                "PRACTICE %d legs, %d paired finishes, %d cues, %d retained jumps, %d chord checks. "+
                "Max pitch difference %.3f deg.%n",segments,pairs,lessons,carryCount,edgeTests,maxPitch);
    }

    public static void main(String[] args) throws Exception {
        DrillKeys test=new DrillKeys();
        Input old=Gdx.input;
        try {
            Gdx.input=test.keyboard.virtualInput();
            test.verify(Path.of(args[0]),Path.of(args[1]));
        } finally {Gdx.input=old;}
    }
}
