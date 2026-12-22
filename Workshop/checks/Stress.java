package bell.workshop;
import bell.game.*;
import java.util.*;
public final class Stress {
    public static void main(String[] args){
        int limit=Integer.parseInt(args[0]);
        int last=args.length>1?Integer.parseInt(args[1]):5;
        long ticks=0,total=0,peak=0,wall=System.nanoTime();
        int turns=0;
        for(int slot=0;slot<=last;slot++){
            int s=0,damage=0,ok=0,miss=0,fg=0;
            int min=Integer.MAX_VALUE,max=0;
            Stage stage=Stage.values()[slot];
            for(int seed=0;seed<limit;seed++){
                String text=MazeMaker.create(slot,seed);
                long started=System.nanoTime();
                AutoRoute route=AutoRoute.tryPlan(slot,text);
                long elapsed=System.nanoTime()-started;
                peak=Math.max(peak,elapsed);total+=elapsed;
                if(route==null){
                    if(miss++<5)System.out.printf("Missing %d seed %d took %.3f ms%n",slot,seed,elapsed/1e6);
                    continue;
                }
                Commands input=new Commands();
                Run run=new Run(stage,new Maze(text));
                for(int i=0;i<route.ticks();i++){
                    route.apply(run,input);
                    run.step(input);
                    run.events.clear();
                }
                if(run.ticks!=route.ticks()||run.state!=Run.State.CLEARED||!run.trace.points.equals(route.trace().points)||!run.trace.splits.equals(route.trace().splits))throw new AssertionError("replay "+slot+" "+seed);
                if(!stage.grade(run.time()).equals("S"))throw new AssertionError("grade "+slot+" "+seed);
                ok++;s++;turns++;
                if(run.hitsTaken>0)damage++;
                min=Math.min(min,run.ticks);max=Math.max(max,run.ticks);ticks+=run.ticks;
                run=new Run(stage,new Maze(text));
                input.clear();input.grapple=input.fire=input.heldRight=true;
                for(int t=0;t<23;t++)run.step(input);
                if(run.count!=1||run.shots!=2||run.grapples!=1||Math.round(run.trace.splits.get(0).time()*120)!=23)throw new AssertionError("opening "+slot+" "+seed);
                fg++;
            }
            System.out.printf(Locale.ROOT,"slot=%d success=%d/%d S=%d damage=%d missing=%d seconds=%.3f..%.3f FG=%d%n",slot,ok,limit,s,damage,miss,min/120d,max/120d,fg);
            if (ok!=limit || fg!=limit) throw new AssertionError("Missing route for slot "+slot);
        }
        System.out.printf(Locale.ROOT,"ticks=%d total=%d mean=%.3fms max=%.3fms wall=%.3fs%n",ticks,turns,total/1e6/turns,peak/1e6,(System.nanoTime()-wall)/1e9);
        if (limit==512 && last==5 && ticks!=5425887L)
            throw new AssertionError("Different physics or maps in seed sweep");
    }
}
