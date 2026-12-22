package bell;

import bell.game.Run;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static bell.TwinSet.Event.*;
import static java.lang.Math.*;

/** Headless acceptance checks for choices, displayed clocks, action seeking,
 * the literal two-key lessons and portable encounter files. */
public final class TwinChecks {
    private static void expect(boolean v,String why){if(!v)throw new AssertionError(why);}
    private static int labels,events,pairs,words;

    private static void inputs(TwinSet.Line line){
        Tape t=line.tape();
        int maxKeys=line.tag().equals("ROOKIE")?2:3;
        for(int side=0;side<2;side++){
            TwinActions a=new TwinActions(t,line.tag(),side);
            expect(a.literal()==(line.tag().equals("ROOKIE")||line.tag().equals("PUSH")),"Source label");
            double now=0,prev=0;
            while(true){
                double next=a.nearest(now,1);
                if(!Double.isFinite(next))break;
                expect(next>now && next<=t.duration(),"Ordered actions");
                if(now>0)expect(a.nearest(next,-1)==now,"Reversible actions");
                prev=now;
                now=next;
                events++;
            }
            expect(now>prev,"No commands");
            if(a.literal()){
                for(int i=1;i<=t.ticks();i++){
                    String name=a.label(i,false);
                    expect(!name.isBlank()&&name.split(" [+] ").length<=maxKeys,"Chord "+name);
                    words++;
                }
            }
        }
    }

    private static void checkResult(TwinSet.Pair pair){
        Tape left=pair.a().tape(),right=pair.b().tape();
        TwinRace r=new TwinRace(left.mode(),left.index(),left,right,.003,.047);
        r.seek(r.duration());
        expect(r.done(),"End");
        TwinResult result=new TwinResult(r,WATCH,new String[]{pair.a().tag(),pair.b().tag()});
        expect(!result.pending()&&result.replayable()&&!result.saved(),"Ratings");
        expect(result.biggestSwing>=0&&!result.splits.isEmpty(),"No splits");
        int order=0;
        double prior=0;
        for(var point:result.splits){
            expect(point.first()>order || point.finish(),"Split grouping");
            expect(point.start()>=prior,"Out of order");
            prior=point.start();order=point.last();
        }
        var end=result.splits.get(result.splits.size()-1);
        expect(end.finish()&&end.a()==r.time(0)&&end.b()==r.time(1),"Finish times");
        expect(end.gap()==round(r.time(0)*1000)-round(r.time(1)*1000),"Finish rounding");
        expect(!result.canSave(0)&&!result.canSave(1),"Never export a supplied recording as a new run");
        if(left.mode()==Session.PORT){
            expect(order==left.splits().size(),"All gates");
            expect(result.splits.size()==order,"Final gate is already the finish");
        }
        if(pair.a().tag().equals("PUSH")&&pair.b().tag().equals("ROOKIE")){
            expect(result.winner==0&&r.game(1).grade(r.game(1).time()).equals("B"),"Lesson order");
            TwinRace follow=result.replay();
            follow.seek(follow.duration());
            expect(follow.time(0)==r.time(0)&&follow.time(1)==r.time(1),"Reaction time");
        }
        pairs++;
    }

    private static void roster(){
        TwinSet set=new TwinSet();
        for(int m=0;m<Catalog.MODES;m++)for(int n=0;n<Catalog.COUNTS[m];n++){
            set.select(m,n);
            expect(set.heat(PAIR).a()==null&&set.heat(PAIR).b()==null,"Two free lanes");
            expect(set.heat(CHASE).a()==null&&set.heat(CHASE).b()==set.selected(),"Player one");
            Set<String> names=new HashSet<>();
            for(var source:set.lines()){
                expect(source.tape().key()==m*100+n && names.add(source.tag()),"Unique tags");
                expect(source.tape().state()==Run.State.CLEARED,"Clear");
                inputs(source);
                labels++;
            }
            // Use the actual control bindings to enumerate each ordered pair.
            Set<TwinSet.Pair> seen=new HashSet<>();
            for(int i=0;i<set.count();i++){
                var right=set.selected();
                for(int j=0;j<set.count()-1;j++){
                    var pair=set.heat(WATCH);
                    expect(pair.a()!=pair.b()&&pair.b()==right,"Choices are independent");
                    if(seen.add(pair))checkResult(pair);
                    set.swap();
                    expect(set.heat(WATCH).a()==right&&set.selected()==pair.a(),"Swapped");
                    set.swap();
                    set.cycleLeft(1);
                }
                set.cycle(1);
            }
            expect(seen.size()==set.count()*(set.count()-1),"Unreachable pairing "+m+"/"+n);
        }
        expect(labels==89&&pairs==376&&words==268268,"Roster changed");
    }

    private static void drop(Path home)throws IOException{
        Path a=RaceExchange.export(GuideRuns.get(0,0),home);
        Path b=RaceExchange.export(GuideRuns.get(1,2),home);
        Path second=RaceExchange.export(GuideRuns.get(0,0),home);
        TwinSet set=new TwinSet();
        set.load(new String[]{a.toString(),second.toString()});
        expect(set.event()==WATCH&&set.usingDrop(),"Two files");
        var before=set.heat(WATCH);
        for(String[] rejected:new String[][]{{a.toString(),b.toString()},{home.toString()},
                {a.toString(),b.toString(),second.toString()},new String[0],{a.resolveSibling("absent.ctape").toString()}}){
            try{set.load(rejected);throw new AssertionError("Invalid import");}
            catch(IOException expected){expect(before.equals(set.heat(WATCH)),"Import rollback");}
        }
        set.load(new String[]{b.toString()});
        expect(set.event()==CHASE&&set.usingDrop()&&set.mode()==1&&set.course()==2,"Single file");
        set.select(0,4);
        expect(!set.usingDrop(),"Selection changed");
        set.select(1,2);
        set.cycle(-1);
        expect(set.usingDrop(),"Import retained for the same course");
        Files.delete(a);Files.delete(b);Files.delete(second);
    }
    private static void releaseFont()throws IOException{
        Path d=Path.of("versus/src/main");
        if(!Files.isDirectory(d))return;
        String glyphs=Files.readString(d.resolve("resources/fonts/glyphs.txt"));
        try(var paths=Files.walk(d.resolve("java"))){
            for(Path p:paths.filter(p->p.toString().endsWith(".java")).toList())
                Files.readString(p).codePoints().filter(c->c>127)
                        .forEach(c->expect(glyphs.indexOf(c)>=0,"Missing character "+c+" in "+p));
        }
    }

    public static void main(String[] args)throws Exception{
        roster();
        releaseFont();
        Path home=Files.createTempDirectory("cutline-compare-");
        try{drop(home);}finally{Files.deleteIfExists(home);}
        System.out.println(labels+" routes / "+pairs+" same-course pairs / "+events+
                " action jumps / "+words+" literal combinations / atomic imports OK");
    }
}
