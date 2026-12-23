package bell;

import bell.game.*;
import java.util.EnumSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import static java.lang.Math.*;

/** Routes for the prison. These pilots only steer and press keys. They cannot
 * set positions, speed, collisions, countdowns, enemy state or score. */
public final class DepthPilot {
    private enum Act { RUN, KICK, SLIDE, TOSS, DASH }
    private record Mark(int col,int row,Act action) {
        float x(){return Maze.center(col);}
        float z(){return Maze.center(row);}
        boolean matches(Aim.Target t){
            return t!=null && abs(x()-t.x())<1 && abs(z()-t.z())<1;
        }
    }
    private static Mark go(int x,int z){return new Mark(x,z,Act.RUN);}
    private static Mark dash(int x,int z){return new Mark(x,z,Act.DASH);}
    private static Mark toss(int x,int z){return new Mark(x,z,Act.TOSS);}
    private static Mark kick(int x,int z){return new Mark(x,z,Act.KICK);}
    private static Mark slide(int x,int z){return new Mark(x,z,Act.SLIDE);}
    private static Mark[] line(WellRoute route) {
        return switch(route){
            case DROP, KICK, DISARM -> new Mark[]{
                route==WellRoute.DROP?go(8,11):kick(8,11),go(8,8),
                route==WellRoute.DISARM?toss(4,8):go(4,8),go(4,9),dash(8,9),go(12,9),
                go(12,8),go(8,8),dash(8,5),go(8,2)
            };
            case STEEL -> new Mark[]{
                go(7,13),toss(8,11),go(8,8),go(12,8),toss(12,9),go(8,9),dash(4,9),
                go(4,8),go(8,8),go(8,5),go(8,2)
            };
            case FLANK -> new Mark[]{
                go(9,13),go(9,12),slide(11,12),go(11,9),go(12,9),go(12,8),go(8,8),
                go(4,8),go(4,9),dash(8,9),go(8,8),go(8,5),go(8,2)
            };
            case FISTS -> new Mark[]{
                go(8,12),slide(11,12),go(11,9),go(12,9),go(12,8),go(8,8),
                toss(4,8),go(4,9),dash(8,9),go(8,8),go(8,5),go(8,2)
            };
        };
    }

    private final WellRoute route;
    private final Runner p;
    private final Run run;
    private final Mark[] marks;
    private final Commands c=new Commands();
    private int index,started;
    private boolean used;
    private float rate;

    private DepthPilot(Session game,WellRoute route) {
        p=game.player;
        run=game.bell;
        this.route=route;
        marks=line(route);
    }

    public static Session play(int index,BiConsumer<Session,Commands> before,Consumer<Session> frame) {
        return play(index,WellRoute.DROP,before,frame);
    }

    public static Session play(int index,WellRoute route,BiConsumer<Session,Commands> before,Consumer<Session> frame) {
        Session game=Catalog.start(Session.DEPTHS,index);
        drive(game,route,commands->{
            if(before!=null)before.accept(game,commands);
            game.step(commands);
            frame.accept(game);
        });
        return game;
    }

    /** Each callback owns exactly one fixed step. Desktop checks feed it
     * through the normal accumulator, input buffer, recorder and finish code. */
    static void drive(Session game,WellRoute route,Consumer<Commands> step){
        DepthPilot pilot=new DepthPilot(game,route);
        while(!game.ended()){
            int before=game.bell.ticks;
            pilot.next();
            step.accept(pilot.c);
            if(game.bell.ticks!=before+1)throw new AssertionError(route+" skipped step "+before);
        }
    }

    /** Record a fresh run and make sure the intended combat line still works. */
    public static Tape record(WellRoute route) {
        Tape.Recorder recorder=new Tape.Recorder();
        var methods=EnumSet.noneOf(Chain.Finish.class);
        Session game=play(0,route,recorder::capture,s->{
            Run run=s.bell;
            ArmoryChecks.conserved(run);
            Chain.Defeat last=run.chainMoves.last;
            if(last!=null)methods.add(last.by());
            s.events.clear();
        });
        Run r=game.bell;
        Armory hand=r.chainMoves.weapons;
        boolean performed=switch(route) {
            case DROP -> methods.contains(Chain.Finish.STOMP);
            case STEEL -> methods.contains(Chain.Finish.CUT) && methods.contains(Chain.Finish.KNIFE);
            case FLANK -> r.slides>0 && methods.contains(Chain.Finish.HEAD);
            case KICK -> methods.contains(Chain.Finish.KICK);
            case FISTS -> r.slides>0 && methods.containsAll(EnumSet.of(Chain.Finish.PUNCH,
                    Chain.Finish.KNIFE,Chain.Finish.SHOT));
            case DISARM -> hand.gunThrows>0 && hand.disarms>0 && hand.catches>=2;
        };
        Tape tape=recorder.finish(game);
        if(!performed || r.state!=Run.State.CLEARED || r.hitsTaken!=0 || tape==null)
            throw new AssertionError(route+" lost its clean finish: "+methods+", damage "+r.hitsTaken);
        return tape;
    }

    static void verify() {
        for(WellRoute route:WellRoute.values()){
            Tape.Player replay=record(route).player();
            while(!replay.finished())replay.watch(1./60,null,null);
            if(!replay.valid() || replay.session().state()!=Run.State.CLEARED)
                throw new AssertionError(route+" failed in real-time playback");
        }
    }

    private boolean reached(Mark mark) {
        if(mark.action==Act.KICK && run.chainMoves.kick>0)return true;
        return p.dist(mark.x(),mark.z())<1.23f;
    }

    private static float wrap(float radians){return (float)IEEEremainder(radians,PI*2);}
    private static float clamp(float x,float cap){return min(cap,max(-cap,x));}
    private static float face(float dx,float dz){return (float)atan2(dx,-dz);}

    private void next() {
        while(index+1<marks.length && reached(marks[index])){
            if(Boolean.getBoolean("show.marks"))System.out.printf("%4d  %5.2f,%5.2f  %s%n",
                    run.ticks,p.x/4-.5f,p.z/4-.5f,marks[index]);
            index++; started=run.ticks; used=false;
        }
        Mark mark=marks[index];
        if(run.ticks-started>Run.HZ*5)
            throw new AssertionError(run.depth+" at "+(p.x/4-.5f)+","+(p.z/4-.5f)+" towards "+mark+" seals "+run.count);
        float x=mark.x(),z=mark.z(),y=run.maze.deck(new Maze.Point(mark.col,mark.row))+1.62f;
        char tile=run.maze.at(mark.col,mark.row);
        boolean aim=mark.action==Act.TOSS || mark.action==Act.KICK;
        if(aim)for(Shade s:run.shades){
            if(s.spawnX==x && s.spawnZ==z && s.alive()){
                x=s.x;z=s.z;y=s.eye();break;
            }
        }
        if(tile=='S')y=Aim.SEAL_Y+run.maze.deck(mark.col,mark.row);
        float forward=face(x-p.x,z-p.z);
        float desired=forward;
        float distance=p.dist(x,z);
        float pitch=p.pull<=0?(float)atan2(y-p.eyeY(),max(.9f,distance)):0;
        if(index+1<marks.length && distance<5.5f && (!aim || p.pull>0)){
            Mark next=marks[index+1];
            float turn=face(next.x()-mark.x(),next.z()-mark.z());
            desired+=wrap(turn-desired)*(1-distance/5.5f);
        }
        // Limit each turn and acceleration. Movement axes are actual WASD pairs.
        rate+=clamp(clamp(wrap(desired-p.yaw)*.18f,.056f)-rate,.008f);
        p.look(rate,clamp((pitch-p.pitch)*.17f,.032f));
        c.clear();
        double relative=forward-p.yaw;
        c.forward=round((float)cos(relative));
        c.strafe=round((float)sin(relative));
        c.transform=p.charge>=1 && !p.powered() && (route==WellRoute.DROP || run.open());
        Armory hand=run.chainMoves.weapons;
        if(mark.action==Act.KICK && !used){
            Aim.Target hook=run.aim(true);
            if(hook!=null && hook.type()==Aim.Type.SHADE && distance>3 && p.pull<=0 && p.pullCooldown<=0){
                c.grapple=true;
                used=true;
            }
        }
        Aim.Target target=run.aim(false);
        if(mark.action==Act.TOSS && !used && !hand.empty() && mark.matches(target)){
            c.grapple=true;
            used=true;
        }else if(target!=null && target.type()==Aim.Type.SHADE && !aim && p.pull<=0 && hand.loaded())c.fire=true;
        if(!hand.loaded() && run.chainMoves.closeTarget(p.fx(),p.fy(),p.fz())!=null
                && p.grounded && route!=WellRoute.DROP)c.fire=true;
        if(mark.action==Act.DASH && p.pull<=0 && p.dashCooldown<=0 && !used &&
                distance>7 && abs(wrap(forward-p.yaw))<.13f){
            c.dash=true;
            used=true;
        }
        c.slide=mark.action==Act.SLIDE && distance<7.65f;
    }

    public static void main(String[] args) {
        for(int n=0;n<Catalog.COUNTS[Session.DEPTHS];n++){
            Session s=play(n,args.length==0?WellRoute.DROP:WellRoute.valueOf(args[0]),null,f->f.events.clear());
            Run r=s.bell;
            Chain b=r.chainMoves;
            System.out.printf("%s %s %.3f %s | dmg %d KOs %d zip %d dash %d slide %d vault %d kick %d stomp %d throws %d catches %d%n",
                    r.depth,r.state,r.time(),s.grade(r.time()),r.hitsTaken,r.kills,r.grapples,r.dashes,r.slides,
                    b.vaults,b.kicks,b.stomps,b.weapons.throwsMade,b.weapons.catches);
            if(!r.open()||r.state!=Run.State.CLEARED)throw new AssertionError(r.depth);
        }
    }
}
