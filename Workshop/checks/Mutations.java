package bell.workshop;

import bell.game.*;
import java.util.*;
import java.nio.file.*;

public class Mutations {
    static void must(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    public static void main(String[] args) throws Exception {
        Path dir=Files.createDirectory(Path.of(args[0]));
        int n=Integer.parseInt(args[1]),total=0,dead=0,stuck=0,success=0,nopath=0,others=0;
        long peak=0;
        String tiles="####.....%cvg+^=SHW";
        for(int slot=0;slot<6;slot++){
            int starts=success;
            for(int seed=0;seed<n;seed++){
                Draft d=new Draft(MazeMaker.create(slot,seed));
                Random rnd=new Random(40142L+seed*1039+slot);
                for(int i=0;i<12;i++){
                    int x=rnd.nextInt(d.width()-2)+1, z=rnd.nextInt(d.height()-2)+1;
                    char tile=tiles.charAt(rnd.nextInt(tiles.length()));
                    if(d.at(x,z)=='#'&&tile!='.')continue;
                    d.paint(x,z,tile);
                }
                String source=d.source();
                long start=System.nanoTime();
                AutoRoute plan=AutoRoute.tryPlan(slot,source);
                peak=Math.max(peak,System.nanoTime()-start);
                total++;
                Stage stage=Stage.values()[slot];
                var run=new Run(stage,new Maze(source));
                var motion=new Commands();
                if(plan==null){
                    if(RoutePlan.solve(source,true).steps()<0){nopath++;continue;}
                    var pilot=new WorkshopPilot(run);
                    String cause="";
                    try {
                        while(!run.ended()) {
                            pilot.drive(motion);
                            run.step(motion);
                            run.events.clear();
                        }
                        if(run.state==Run.State.LOST){dead++;cause="dead";}else {others++;cause="other";}
                    }catch(WorkshopPilot.NoRoute ex){stuck++;cause=ex.getMessage();}
                    if(stuck+dead+others<=10){
                        Files.writeString(dir.resolve(slot+"-"+seed+".txt"),source,StandardOpenOption.CREATE_NEW);
                        System.out.printf("%d seed %d %s%n",slot,seed,cause);
                    }
                    continue;
                }
                success++;
                for(int i=0;i<plan.ticks();i++){
                    plan.apply(run,motion);
                    run.step(motion);
                    run.events.clear();
                }
                must(run.ticks==plan.ticks()&&run.state==Run.State.CLEARED&&run.trace.points.equals(plan.trace().points)&&run.trace.splits.equals(plan.trace().splits),"Replay "+slot+" "+seed);
            }
            System.out.printf("slot %d %d/%d successful edits%n",slot,success-starts,n);
        }
        System.out.printf(Locale.ROOT,"total %d cleared %d closed %d died %d stalled %d other %d peak %.3f ms%n",total,success,nopath,dead,stuck,others,peak/1e6);
        if(n==1024) must(success==6140 && nopath==4 && dead+stuck+others==0,
            "Different maps, physics, or planner coverage in edit sweep");
    }
}
