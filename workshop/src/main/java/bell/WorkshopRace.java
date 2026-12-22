package bell;

import bell.game.Commands;
import bell.game.Run;
import bell.game.Trace;
import bell.render.CameraOffset;
import bell.workshop.AutoRoute;
import bell.workshop.Challenges;
import bell.workshop.MapReplay;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.concurrent.*;

/** Owns one race and one background simulation of the latest complete edit. */
final class WorkshopRace implements AutoCloseable {
    enum Mode { SOLO, DEMO, CHASE, DRILL }
    enum Source { AUTO, EXPERT, GUEST, LATEST }
    private record Guides(MapReplay automatic,MapReplay expert){}
    private final ExecutorService worker=Executors.newSingleThreadExecutor(job->{
        Thread t=new Thread(job,"CUTLINE workshop route");
        t.setDaemon(true);
        return t;
    });
    private Future<Guides> pending;
    private final EnumMap<Source,MapReplay> routes=new EnumMap<>(Source.class);
    private final DashBuffer buffer=new DashBuffer();
    private final Commands simulated=new Commands();
    private final int[] litUntil=new int[Integer.numberOfTrailingZeros(WorkshopReview.TURN)+1];
    int demoKeys;
    private double accumulator;
    private double lead;
    private MapReplay active;
    private MapReplay.Recorder recorder;
    MapReplay route, completed;
    Source source;
    int drillStart;
    boolean waiting;
    ChallengeProgress.Attempt goal;
    Mode mode=Mode.SOLO;
    final Controls keys;
    final CameraOffset camera=new CameraOffset();
    Session game;
    RecordBook.Best opponent;
    boolean record, persisted;

    WorkshopRace(Options options){keys=new Controls(options.keys);}

    void request(WorkshopMaps.Slot slot){
        request(slot,false);
    }

    void request(WorkshopMaps.Slot slot,boolean preferExpert){
        if(pending!=null)pending.cancel(true);
        String text=slot.source();
        int index=slot.index;
        routes.clear();
        route=null;
        source=null;
        if(slot.latest!=null && text.equals(slot.latest.source()))routes.put(Source.LATEST,slot.latest);
        if(slot.guest!=null && text.equals(slot.guest.source())){
            routes.put(Source.GUEST,slot.guest);
            if(!preferExpert)choose(Source.GUEST);
        }
        pending=slot.open.steps()<0?null:worker.submit(()->{
            int challenge=Challenges.find(text);
            MapReplay expert=challenge<0?null:Challenges.expert(index,challenge);
            AutoRoute guide=AutoRoute.tryPlan(index,text);
            MapReplay simple=guide==null?null:MapReplay.fromGuide(index,text,guide);
            return new Guides(simple,expert);
        });
        if(pending==null && route==null)choose(Source.LATEST);
    }

    boolean planning(){return pending!=null;}

    Future<MapReplay> read(Path path){return worker.submit(()->MapReplay.load(path));}

    void attach(WorkshopMaps.Slot slot,MapReplay other){
        if(slot.index!=other.slot() || !slot.source().equals(other.source()))
            throw new IllegalArgumentException("Mismatched workshop course");
        slot.guest=other;
        routes.put(Source.GUEST,other);
        choose(Source.GUEST);
    }

    MapReplay get(Source kind){return routes.get(kind);}

    boolean choose(Source kind){
        MapReplay replay=get(kind);
        if(replay==null)return false;
        source=kind;
        route=replay;
        return true;
    }

    void poll(){
        if(pending==null || !pending.isDone())return;
        try {
            Guides pair=pending.get();
            if(pair.automatic!=null)routes.put(Source.AUTO,pair.automatic);
            if(pair.expert!=null)routes.put(Source.EXPERT,pair.expert);
        }
        catch(InterruptedException e){Thread.currentThread().interrupt();}
        catch(CancellationException ignored){}
        catch(ExecutionException e){System.err.println("Workshop route: "+e.getCause());}
        finally {pending=null;}
        if(route==null && !choose(Source.EXPERT) && !choose(Source.AUTO) && !choose(Source.GUEST))
            choose(Source.LATEST);
    }

    Session start(WorkshopMaps.Slot slot,Mode kind) {
        return start(slot,kind,false);
    }

    Session start(WorkshopMaps.Slot slot,Mode kind,boolean retry) {
        if(kind!=Mode.SOLO && route==null)throw new IllegalStateException("This map has no guide");
        if(kind!=Mode.SOLO && (slot.index!=route.slot() || !slot.source().equals(route.source())))
            throw new IllegalStateException("The guide belongs to a different layout");
        mode=kind;
        demoKeys=0;
        java.util.Arrays.fill(litUntil,0);
        active=route;
        completed=null;
        waiting=kind==Mode.DRILL;
        recorder=kind==Mode.SOLO || kind==Mode.CHASE ? new MapReplay.Recorder(slot.index,slot.source()):null;
        goal=recorder==null?null:new ChallengeProgress.Attempt(slot.source());
        game=waiting?WorkshopReview.at(active,drillStart):slot.newRace();
        if(mode==Mode.DEMO)active.apply(game.bell,simulated);
        opponent=mode==Mode.CHASE || mode==Mode.DRILL ? new RecordBook.Best(active.ticks()/(double)Run.HZ,active.trace()) :
                mode==Mode.SOLO ? slot.best() : null;
        lead=mode==Mode.DEMO?.7f:0;
        accumulator=0;
        record=false;
        persisted=false;
        reset(retry);
        return game;
    }

    void reset(boolean retry){
        keys.resetActions(!retry,retry && mode!=Mode.DEMO);
        if(!retry)keys.blockHeld();
        buffer.clear();
        camera.reset();
    }

    Trace ghost(){return opponent==null?null:opponent.trace();}

    void drive(double seconds,Options options){
        boolean demo=mode==Mode.DEMO;
        if(demo && lead>0){
            lead-=Math.min(.06,seconds);
            return;
        }
        if(!demo)keys.read(game,options,(float)Math.min(.06,seconds));
        if(waiting){
            if(!keys.input.active()){
                if(keys.input.turn)game.player.look((float)Math.PI,0);
                keys.input.consumeEdges();
                keys.consumed();
                return;
            }
            waiting=false;
            // No frame debt from the time spent aiming at a practice start.
            seconds=Math.min(.06,seconds);
        }
        double used=Math.min(.25,Math.max(0,seconds));
        if(seconds>used && !demo){
            if(game.state()==Run.State.RACING)recorder=null;
            game.skipTime(seconds-used);
            buffer.clear();
        }
        accumulator+=used*Run.HZ;
        while(accumulator>=1 && !game.ended()){
            Commands in=demo?simulated:keys.input;
            if(demo){
                active.apply(game.bell,in);
                demoKeys=WorkshopReview.mask(in);
                // Remember a one-tick tap long enough to see it at an ordinary display rate.
                for(int bits=demoKeys;bits!=0;bits&=bits-1)
                    litUntil[Integer.numberOfTrailingZeros(bits)]=game.bell.ticks+1+Run.HZ/10;
            }
            else {
                buffer.before(game,in);
                keys.beforeTick(game.player,in);
            }
            if(recorder!=null)recorder.capture(game.bell,in);
            if(goal!=null && (game.state()==Run.State.RACING || in.active()))goal.capture(in);
            camera.beforeTick(game.player);
            game.step(in);
            if(!demo){
                buffer.after(game);
                keys.consumed();
            }
            accumulator-=1;
        }
        camera.sample(game.player,Math.min(1,accumulator));
    }

    boolean recent(int bit){return game.bell.ticks<litUntil[Integer.numberOfTrailingZeros(bit)];}

    void complete(WorkshopMaps.Slot slot){
        if((mode==Mode.SOLO || mode==Mode.CHASE) && game.state()==Run.State.CLEARED){
            record=slot.record(game);
            persisted=slot.scoreSaved();
            if(goal!=null)slot.mark(goal,game);
            completed=recorder==null?null:recorder.finish(game.bell);
            if(completed!=null){
                slot.latest=completed;
                routes.put(Source.LATEST,completed);
                if(source==Source.LATEST || route==null)choose(Source.LATEST);
            }
        }
        recorder=null;
    }

    @Override public void close(){
        if(pending!=null)pending.cancel(true);
        worker.shutdownNow();
    }
}
