package bell.game;

import java.util.ArrayList;
import java.util.List;

import static bell.game.Cue.Kind.*;
import static bell.game.Maze.*;
import static bell.game.Run.STEP;
import static bell.game.Weapon.Place.*;
import static java.lang.Math.*;

/** Inventory, pickups and ballistic motion for the prison. No weapons are
 * constructed during play, even when a guard drops one or the runner misses. */
public final class Armory {
    private final Run run;
    private final Runner p;
    private final Maze map;
    public final List<Weapon> items;
    private Weapon hand;
    public int catches,throwsMade,knifeThrows,gunThrows,enemyShots,disarms;
    public int pickedAt=-100,thrownAt=-100;
    public Weapon.Kind lastThrown;

    Armory(Run run){
        this.run=run;
        map=run.maze;
        p=run.player;
        ArrayList<Weapon> all=new ArrayList<>();
        for(Shade enemy:run.shades) {
            enemy.health=2;
            enemy.warden=true;
            enemy.yaw=(float)atan2(p.x-enemy.x,enemy.z-p.z);
            if(!enemy.hunter)enemy.cooldown=.30f;
            Weapon.Kind kind=enemy.hunter?Weapon.Kind.KNIFE:Weapon.Kind.PISTOL;
            enemy.weapon=new Weapon(all.size(),kind,enemy.x,enemy.y+1.25f,enemy.z,enemy);
            all.add(enemy.weapon);
        }
        for(Point cell:map.knives)spawn(all,cell,Weapon.Kind.KNIFE);
        for(Point cell:map.pistols)spawn(all,cell,Weapon.Kind.PISTOL);
        if(run.duel){
            // Every duelist starts with a pistol, like a CS pistol round.
            Weapon sidearm=new Weapon(all.size(),Weapon.Kind.PISTOL,p.x,p.y+.95f,p.z,null);
            sidearm.move(HAND);
            sidearm.refill(999);
            hand=sidearm;
            all.add(sidearm);
            p.gun=0;
        }
        items=List.copyOf(all);
    }

    private void spawn(List<Weapon> all,Point cell,Weapon.Kind kind){
        float x=cell.x(),z=cell.z();
        if(cell.row()==map.start.row()-1 && abs(cell.col()-map.start.col())==1 && map.terrain!=null){
            x+=copySign(1.04f,map.start.x()-x);
            z-=.77f;
        }
        all.add(new Weapon(all.size(),kind,x,map.deck(cell)+.24f,z,null));
    }

    public Weapon hand(){return hand;}
    public boolean empty(){return hand==null;}
    public boolean pistol(){return hand!=null && hand.pistol();}
    public boolean loaded(){return pistol() && hand.ammo()>0;}
    public boolean blade(){return hand!=null && !hand.pistol();}

    /** Toss a dislodged weapon a little ahead of a moving runner. Close
     * strikes can catch it immediately. A wall still interrupts its flight. */
    void drop(Shade enemy) {
        Weapon w=enemy.weapon;
        if(w==null)return;
        enemy.weapon=null;
        if(enemy.alive())disarms++;
        float dx=p.x+.18f*p.vx-enemy.x,dz=p.z+.18f*p.vz-enemy.z;
        float scale=min(2.7f,8.6f/max(.1f,(float)hypot(dx,dz)));
        // Run collects once after movement and pursuit. Resolve all drops
        // together, including simultaneous hits in a single dash.
        w.launch(FALLING,enemy.x,enemy.y+1.26f,enemy.z,dx*scale,3.65f,dz*scale,25,run.ticks);
    }

    /** Only a free hand catches a weapon. Pick a single nearest candidate,
     * including when two enemies fall during the same simulation tick. */
    void collect(){
        if(hand!=null)return;
        Weapon best=null;
        float score=Float.POSITIVE_INFINITY;
        for(Weapon w:items) {
            if(!w.available() || run.ticks<w.pickupAt)continue;
            float dx=p.x-w.x,dz=p.z-w.z,dy=w.y-(p.y+.78f);
            float r=w.place()==FALLING?2.34f:1.70f;
            float d=dx*dx+dz*dz;
            if(d>r*r || dy>1.42f || dy< -1.65f)continue;
            float cost=d+.32f*dy*dy;
            if(cost>=score || !map.visible(p.x,p.eyeY(),p.z,w.x,w.y,w.z))continue;
            score=cost;
            best=w;
        }
        if(best==null)return;
        hand=best;
        hand.move(HAND);
        pickedAt=run.ticks;
        p.gun=0;
        run.chainMoves.caught();
        catches++;
        run.sound(hand.pistol()?PICK_GUN:PICK_KNIFE);
    }

    boolean hurl(){
        if(hand==null)return false;
        Weapon w=hand;
        Aim.Target assist=run.aim(false);
        float speed=w.pistol()?30:43,gravity=w.pistol()?19:10;
        float x=p.x,y=p.eyeY()-.13f,z=p.z;
        float vx=p.fx()*speed,vy=p.fy()*speed+.70f,vz=p.fz()*speed;
        if(assist!=null && assist.distance()<=(w.pistol()?17:28)) {
            float dx=assist.x()-x,dy=assist.y()-y,dz=assist.z()-z;
            float duration=max(.025f,(float)sqrt(dx*dx+dy*dy+dz*dz)/speed);
            vx=dx/duration;vy=dy/duration+gravity*duration*.5f;vz=dz/duration;
        }
        hand=null;
        w.launch(THROWN,x,y,z,vx,vy,vz,gravity,run.ticks+22);
        thrownAt=run.ticks;
        lastThrown=w.kind;
        throwsMade++;
        if(w.pistol())gunThrows++;
        else knifeThrows++;
        p.gun=.065f;
        run.sound(w.pistol()?TOSS_GUN:TOSS_KNIFE);
        return true;
    }

    void step(){
        for(Weapon w:items) {
            if(w.place()!=THROWN && w.place()!=FALLING)continue;
            // A guard disarmed inside fly() may appear later in this list.
            // Start every freshly released gun's arc on the next tick.
            if(w.place()==FALLING && w.age==0 && w.pickupAt==run.ticks)continue;
            w.age+=STEP;
            w.rotate(STEP);
            fly(w);
        }
    }

    /** Test the nearest wall before accepting a character or seal hit. Use
     * the whole segment so a low frame rate cannot skip over a thin surface. */
    private void fly(Weapon w) {
        // Sweep to the exact, rounded end point we will store. A velocity
        // step on its own can stop a few ulps short of a grid line which
        // the addition to world coordinates still rounds up to.
        float x1=w.x+w.vx*STEP,y1=w.y+(w.vy-.5f*w.gravity*STEP)*STEP,z1=w.z+w.vz*STEP;
        float dx=x1-w.x,dy=y1-w.y,dz=z1-w.z;
        w.vy-=w.gravity*STEP;
        float length=(float)sqrt(dx*dx+dy*dy+dz*dz);
        if(length<.000001f)return;
        dx/=length;dy/=length;dz/=length;
        float wall=map.cast(w.x,w.y,w.z,dx,dy,dz,length+.01f);
        float hit=min(wall,length+.00001f);
        Shade guard=null;
        int seal=-1;
        if(w.place()==THROWN) {
            for(Shade s:run.shades) {
                if(!s.alive())continue;
                float d=ThrownHit.guard(w,s,dx,dy,dz);
                if(d<hit && map.visible(w.x,w.y,w.z,s.x,s.eye(),s.z)) {
                    hit=d;guard=s;
                }
            }
            for(int i=0;i<run.taken.length;i++){
                if(run.taken[i])continue;
                Point q=map.seals.get(i);
                float y=map.deck(q)+Aim.SEAL_Y;
                float d=ThrownHit.sphere(w.x-q.x(),w.y-y,w.z-q.z(),dx,dy,dz,.92f);
                if(d<hit && map.visible(w.x,w.y,w.z,q.x(),y,q.z())) {
                    hit=d;seal=i;guard=null;
                }
            }
        }
        if(guard!=null || seal>=0){
            w.x+=dx*hit;w.y+=dy*hit;w.z+=dz*hit;
            if(guard!=null){
                if(w.pistol())drop(guard);
                run.chainMoves.harm(guard,w.pistol()?1:4,w.pistol()?Chain.Finish.THROW:Chain.Finish.KNIFE);
                if(guard.alive())guard.stun=.92f;
            }else run.take(seal);
            fall(w,-dx*2.2f,2,-dz*2.2f);
            return;
        }
        if(wall<=length+.00001f){
            float contact=max(0,wall-.024f);
            w.x+=dx*contact;w.y+=dy*contact;w.z+=dz*contact;
            if(w.place()==THROWN){
                float x=w.x+dx*.055f,z=w.z+dz*.055f;
                if(map.at(x,z)=='%')run.breakGate(tile(x),tile(z));
                run.cue(IMPACT,w.x,w.y,w.z);
            }
            // The impact may have destroyed the surface we just hit.
            float floor=map.floorAt(w.x,w.z,0,w.y);
            if(w.y-floor<=.065f && dy<=0){
                w.y=floor+.24f;
                w.vx=w.vy=w.vz=0;
                w.move(GROUND);
                w.landedAt=run.ticks;
            }else {
                // Back off an obstructed side wall, then fall vertically.
                fall(w,-dx*1.32f,min(-.38f,w.vy*.18f),-dz*1.32f);
            }
        }else {
            w.x=x1;w.y=y1;w.z=z1;
            if(w.y>8.82f)fall(w,.32f*w.vx,-2,.32f*w.vz);
        }
    }

    /** Also release items at rest if a different attack breaks their support. */
    void lostSupport(int col,int row){
        for(Weapon w:items){
            if(w.place()==GROUND && tile(w.x)==col && tile(w.z)==row
                    && w.y>map.floorAt(w.x,w.z,0,w.y)+.25f)fall(w,0,0,0);
        }
    }

    private void fall(Weapon w,float vx,float vy,float vz){
        w.launch(FALLING,w.x,w.y,w.z,vx,vy,vz,25,w.pickupAt);
    }
}
