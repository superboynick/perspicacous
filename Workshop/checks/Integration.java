package bell;
import bell.game.*;
import bell.workshop.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;

public final class Integration {
    static void require(boolean yes,String message) { if(!yes)throw new AssertionError(message); }
    static void ready(WorkshopRace race)throws Exception{
        long stop=System.nanoTime()+2_000_000_000L;
        while(race.planning() && System.nanoTime()<stop){
            race.poll();
            if(race.planning())Thread.sleep(1);
        }
        if(race.planning())throw new AssertionError("Worker not ready");
    }
    static void check(Path folder)throws Exception {
        var settings=new Options();
        var maps=new WorkshopMaps(folder);
        int count=0,frames=0,ticks=0;
        try(var race=new WorkshopRace(settings)){
            for(int i=0;i<500;i++)race.request(maps.select(i%6));
            for(int world=0;world<6;world++){
                var slot=maps.select(world);
                for(int mode=0;mode<3;mode++){
                    if(mode==1)slot.generate();
                    if(mode==2)slot.useCampaign();
                    slot.refresh();
                    race.request(slot); ready(race);
                    var offer=race.route;
                    require(offer!=null,"Missing offer "+world+" "+mode);
                    for(int hz:new int[]{8,30,60,75,120,144,240,360,-1}) {
                        var game=race.start(slot,WorkshopRace.Mode.DEMO);
                        int f=0;
                        while(!game.ended()&&f<60000){
                            double delta=hz<0?(f%133==0?.45:f%17==0?.074:f%13==0?.004:1d/60):1d/hz;
                            race.drive(delta,settings);
                            require(game.bell.ticks<=offer.ticks(),"extra ticks");
                            game.events.clear(); frames++;f++;
                        }
                        require(game.state()==Run.State.CLEARED&&game.bell.ticks==offer.ticks(),"race result");
                        require(game.trace.points.equals(offer.trace().points)&&game.trace.splits.equals(offer.trace().splits),"trace");
                        race.complete(slot);
                        require(slot.best()==null,"demo wrote personal best");
                        ticks+=game.bell.ticks;
                        count++;
                    }
                    race.start(slot,WorkshopRace.Mode.CHASE);
                    require(race.ghost()==offer.trace(),"wrong ghost");
                }
                slot.draft.replace(slot.starter);slot.refresh();
            }
            var slot=maps.select(0);
            for(int i=0;i<500;i++)race.request(maps.select(i%6));
            slot.draft.replace("#######\n#@....#\n#######\n#S...E#\n#.....#\n#.....#\n#######\n");
            slot.refresh();
            race.request(slot);ready(race);
            require(race.route==null&&!race.planning(),"stale plan");
            slot.draft.replace(slot.starter);slot.refresh();
            race.request(slot);ready(race);
            require(race.route!=null&&race.route.ticks()==368,"restore");
        }
        require(!Files.exists(folder),"Unexpected output "+folder);
        require(count==162 && ticks==367002,"Unexpected number of races or physics steps");
        System.out.printf("Integration verified %d demos, %d frames, %d ticks, 1000 worker supersessions, 18 challenge ghosts. No home writes.%n",count,frames,ticks);
    }
    public static void main(String...args)throws Exception{
        var original=Gdx.input;
        try{
            Gdx.input=(Input) Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(p,m,a)->{
                if(m.getReturnType()==boolean.class)return false;
                throw new AssertionError(m.getName());
            });
            check(Path.of(args[0]));
        }finally{Gdx.input=original;}
    }
}
