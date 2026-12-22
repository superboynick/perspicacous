package bell;

import bell.game.Commands;
import bell.game.Run;
import bell.game.Trace;
import bell.render.CameraOffset;
import bell.workshop.AutoRoute;

import java.util.concurrent.*;

/** Owns one race and one background simulation of the latest complete edit. */
final class WorkshopRace implements AutoCloseable {
    enum Mode { SOLO, DEMO, CHASE }
    private final ExecutorService worker=Executors.newSingleThreadExecutor(job->{
        Thread t=new Thread(job,"CUTLINE workshop route");
        t.setDaemon(true);
        return t;
    });
    private Future<AutoRoute> pending;
    private final DashBuffer buffer=new DashBuffer();
    private final Commands simulated=new Commands();
    private double accumulator;
    private double lead;
    private AutoRoute active;
    AutoRoute route;
    Mode mode=Mode.SOLO;
    final Controls keys;
    final CameraOffset camera=new CameraOffset();
    Session game;
    RecordBook.Best opponent;
    boolean record, persisted;

    WorkshopRace(Options options){keys=new Controls(options.keys);}

    void request(WorkshopMaps.Slot slot){
        if(pending!=null)pending.cancel(true);
        String source=slot.source();
        int index=slot.index;
        route=null;
        pending=slot.open.steps()<0?null:worker.submit(()->AutoRoute.tryPlan(index,source));
    }

    boolean planning(){return pending!=null;}

    void poll(){
        if(pending==null || !pending.isDone())return;
        try {route=pending.get();}
        catch(InterruptedException e){Thread.currentThread().interrupt();}
        catch(CancellationException ignored){}
        catch(ExecutionException e){System.err.println("Workshop route: "+e.getCause());}
        finally {pending=null;}
    }

    Session start(WorkshopMaps.Slot slot,Mode kind) {
        return start(slot,kind,false);
    }

    Session start(WorkshopMaps.Slot slot,Mode kind,boolean retry) {
        if(kind!=Mode.SOLO && route==null)throw new IllegalStateException("This map has no guide");
        mode=kind;
        active=route;
        game=slot.newRace();
        opponent=mode==Mode.CHASE ? new RecordBook.Best(active.ticks()/(double)Run.HZ,active.trace()) :
                mode==Mode.SOLO ? slot.best() : null;
        lead=mode==Mode.DEMO?.7f:0;
        accumulator=0;
        record=false;
        persisted=false;
        reset(retry);
        return game;
    }

    void reset(boolean retry){
        keys.resetActions(!retry);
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
        double used=Math.min(.25,Math.max(0,seconds));
        if(seconds>used && !demo){
            game.skipTime(seconds-used);
            buffer.clear();
        }
        accumulator+=used*Run.HZ;
        while(accumulator>=1 && !game.ended()){
            Commands in=demo?simulated:keys.input;
            if(demo)active.apply(game.bell,in);
            else buffer.before(game,in);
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

    void complete(WorkshopMaps.Slot slot){
        if(mode!=Mode.DEMO && game.state()==Run.State.CLEARED){
            record=slot.record(game);
            persisted=slot.scoreSaved();
        }
    }

    @Override public void close(){
        if(pending!=null)pending.cancel(true);
        worker.shutdownNow();
    }
}
