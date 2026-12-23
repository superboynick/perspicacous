package bell;

import bell.game.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import static java.lang.Math.*;

/** Routes for the prison. These pilots only steer and press keys. They cannot
 * set positions, speed, collisions, countdowns, enemy state or score. */
public final class DepthPilot {
    private enum Act { RUN, HOOK, FIRE, KICK, SLIDE, LEAP, DASH }
    private record Mark(int col,int row,Act action) {
        float x(){return Maze.center(col);}
        float z(){return Maze.center(row);}
        boolean matches(Aim.Target t){
            return t!=null && abs(x()-t.x())<1 && abs(z()-t.z())<1;
        }
    }
    private static Mark go(int x,int z){return new Mark(x,z,Act.RUN);}
    private static Mark zip(int x,int z){return new Mark(x,z,Act.HOOK);}
    private static Mark dash(int x,int z){return new Mark(x,z,Act.DASH);}
    private static Mark fire(int x,int z){return new Mark(x,z,Act.FIRE);}
    private static Mark kick(int x,int z){return new Mark(x,z,Act.KICK);}
    private static Mark slide(int x,int z){return new Mark(x,z,Act.SLIDE);}
    private static Mark leap(int x,int z){return new Mark(x,z,Act.LEAP);}
    private static Mark[] line(Depth depth) {
        return switch(depth){
            case WELL -> new Mark[]{
                go(8,11),go(8,8),go(4,8),go(4,9),dash(8,9),go(12,9),
                go(12,8),go(8,8),dash(8,5),go(8,2)
            };
        };
    }

    private final Session game;
    private final Runner p;
    private final Run run;
    private final Mark[] marks;
    private final Commands c=new Commands();
    private int index,started;
    private boolean used;
    private float rate;

    private DepthPilot(int n) {
        game=Catalog.start(Session.DEPTHS,n);
        p=game.player;
        run=game.bell;
        marks=line(run.depth);
    }

    public static Session play(int index,BiConsumer<Session,Commands> before,Consumer<Session> frame) {
        DepthPilot pilot=new DepthPilot(index);
        while(!pilot.game.ended()) {
            pilot.next();
            if(before!=null)before.accept(pilot.game,pilot.c);
            pilot.game.step(pilot.c);
            frame.accept(pilot.game);
        }
        return pilot.game;
    }

    private boolean reached(Mark mark) {
        if(mark.action==Act.FIRE) {
            if(run.maze.at(mark.col,mark.row)=='S')
                return run.taken[run.maze.seals.indexOf(new Maze.Point(mark.col,mark.row))];
            return run.maze.at(mark.col,mark.row)!='%';
        }
        if(mark.action==Act.KICK && run.chainMoves.kick>0)return true;
        float reach=mark.action==Act.HOOK?1.8f:1.23f;
        return p.dist(mark.x(),mark.z())<reach;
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
        boolean aim=mark.action==Act.FIRE || mark.action==Act.HOOK || mark.action==Act.KICK;
        if(mark.action==Act.KICK)for(Shade s:run.shades){
            if(s.spawnX==x && s.spawnZ==z && s.alive()){
                x=s.x;z=s.z;y=s.eye();break;
            }
        }
        if(tile=='g')y=Aim.RING_Y;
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
        c.transform=p.charge>=1 && !p.powered();
        if(mark.action==Act.HOOK && !used || mark.action==Act.KICK && !used){
            Aim.Target hook=run.aim(true);
            if(hook!=null && distance>3 && p.pull<=0 && p.pullCooldown<=0 &&
                    (mark.action==Act.KICK?hook.type()==Aim.Type.SHADE:mark.matches(hook))){
                c.grapple=true;
                used=true;
            }
        }
        Aim.Target target=run.aim(false);
        if(mark.action==Act.FIRE)c.fire=mark.matches(target) || tile=='%' && abs(wrap(forward-p.yaw))<.035f;
        if(target!=null && target.type()==Aim.Type.SHADE && mark.action!=Act.KICK && p.pull<=0
                && run.chainMoves.weapons.loaded())c.fire=true;
        if(index==0 && mark.action==Act.HOOK)c.fire=true;
        if(mark.action==Act.DASH && p.pull<=0 && p.dashCooldown<=0 && !used &&
                distance>7 && abs(wrap(forward-p.yaw))<.13f){
            c.dash=true;
            used=true;
        }
        if(mark.action==Act.LEAP && p.grounded && distance<6 && !used){
            c.jump=true;
            used=true;
        }
        c.slide=mark.action==Act.SLIDE && distance<6;
    }

    public static void main(String[] args) {
        for(int n=0;n<Catalog.COUNTS[Session.DEPTHS];n++){
            Session s=play(n,null,f->f.events.clear());
            Run r=s.bell;
            Chain b=r.chainMoves;
            System.out.printf("%s %s %.3f %s | dmg %d KOs %d zip %d dash %d slide %d vault %d kick %d stomp %d blade %d/%d%n",
                    r.depth,r.state,r.time(),s.grade(r.time()),r.hitsTaken,r.kills,r.grapples,r.dashes,r.slides,
                    b.vaults,b.kicks,b.stomps,b.weapons.throwsMade,b.weapons.catches);
            if(!r.open()||r.state!=Run.State.CLEARED)throw new AssertionError(r.depth);
        }
    }
}
