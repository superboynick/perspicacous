package bell.game;

import static bell.game.Cue.Kind.*;
import static bell.game.Run.STEP;
import static java.lang.Math.*;

/** The prison combat loop. Attacks, throws, lifts and catches are fixed-step.
 * Presentation reads the action history without ever steering the camera. */
public final class Chain {
    public enum Finish { PUNCH, KICK, STOMP, CUT, KNIFE, SHOT, HEAD, THROW, BASH, DASH, DEMON }
    public enum Swing { NONE, LEFT, RIGHT, SLASH, BACKHAND, BASH }
    public record Defeat(int tick,double time,Finish by,float x,float y,float z,float yaw,boolean hunter) {}
    public static final float KICK=.235f;
    private static final int STRIKE_TICKS=6, CUT_TICKS=8;
    private static final double[] BEAT={4,3.5,3,2.5,2,1.75,1.5,1.25,1.25,1.25};
    private final Run run;
    private final Runner p;
    private boolean firing,throwing,holdJump,releaseForGun;
    private int triggerUntil=-1,slowTick=-100,handNumber;
    private Weapon tapped;
    private float tapX,tapY,tapZ;
    private boolean originalTiming,legacyActions;
    private int activeUntil=-1;
    private float swingX,swingY,swingZ;
    public int swingHitAt=-100;
    boolean liftHook;
    int slideUntil=-1,dashThrough=-1;
    public boolean kickTarget;
    public final Armory weapons;
    public final int[] unlocked;
    public final Defeat[] defeats=new Defeat[5];
    public Defeat last;
    public int kicks,stomps,vaults,punches,slashes,bashes,headshots,streak,deflections,dives;
    private int diveUntil=-1,stompTick=-100;
    private Shade stomped;
    public float kick,spring,vault,opened;
    public float shotX,shotY,shotZ;
    public float muzzleX,muzzleY,muzzleZ;
    public int shotAt=-100,swingAt=-100,hitAt=-100,dryAt=-100;
    public Swing swing=Swing.NONE;

    Chain(Run run) {
        this.run=run;
        p=run.player;
        weapons=new Armory(run);
        unlocked=new int[run.maze.locks.size()];
    }

    /** Prior recordings allowed point-blank contact from any direction.
     * The first two versions also tested a swing for just one tick. */
    public void useLegacyCombat(boolean singleTick){
        legacyActions=true;
        originalTiming=singleTick;
        activeUntil=-1;
    }

    boolean continuousMotion(){return !originalTiming;}
    boolean dashTakesPriority(){return !legacyActions;}

    public double tickCost() {
        int age=run.ticks-slowTick;
        return age>=0 && age<BEAT.length?BEAT[age]:1;
    }

    void begin(Commands input) {
        kick=Runner.decay(kick,STEP);
        spring=Runner.decay(spring,STEP);
        vault=Runner.decay(vault,STEP);
        opened=Runner.decay(opened,STEP);
        holdJump=input.heldJump;
        if(!input.fire || input.firePressed)releaseForGun=false;
        if(input.fire && (!firing || input.firePressed) && p.gun>0) {
            triggerUntil=run.ticks+8;
            tapped=weapons.hand();
            tapX=p.fx();tapY=p.fy();tapZ=p.fz();
        }
        firing=input.fire;
        // Resolve the edge against the item held at the start of this tick.
        // A new catch during a throw must not also launch the new item.
        if(input.grapple)activeUntil=-1;
        throwing=input.grapple && weapons.hurl();
        if(throwing){
            input.grapple=false;
            triggerUntil=-1;
        }
        weapons.step();
        if(input.fire && weapons.empty() && !p.grounded && p.pull<=0 && p.vy<4 && run.ticks>diveUntil)
            plunge();
    }

    /** Holding a punch or a dive through a catch is not a trigger pull.
     * A fresh press can still fire on the tick after picking up a pistol. */
    void caught() {
        activeUntil=triggerUntil=-1;
        releaseForGun=firing && weapons.loaded();
    }

    void trigger(Commands input) {
        if(run.ticks<=activeUntil)followThrough();
        if(releaseForGun && weapons.loaded())return;
        if(throwing || run.ticks<=diveUntil || p.gun>0 || (!input.fire && (run.ticks>triggerUntil || tapped!=weapons.hand())))return;
        triggerUntil=-1;
        float fx=input.fire?p.fx():tapX,fy=input.fire?p.fy():tapY,fz=input.fire?p.fz():tapZ;
        if(weapons.loaded()) {
            if(weapons.hand().fire())run.shoot(fx,fy,fz);
        } else melee(fx,fy,fz);
    }

    public float reach(){return weapons.blade()?3.45f:weapons.pistol()?2.47f:2.68f;}

    /** A short forward cone gives punches width without snapping the player's aim.
     * A cut or punch still needs an unobstructed line to the target. */
    public Shade closeTarget(float fx,float fy,float fz) {
        return closeTarget(fx,fy,fz,reach());
    }

    private Shade closeTarget(float fx,float fy,float fz,float limit) {
        Shade best=null;
        float score=Float.POSITIVE_INFINITY;
        for(Shade s:run.shades) {
            if(!s.alive())continue;
            float x=s.x-p.x,z=s.z-p.z;
            float y=max(s.y+.56f,min(p.eyeY(),s.eye()))-p.eyeY();
            float d2=x*x+y*y+z*z;
            if(d2>limit*limit)continue;
            float dot=(fx*x+fy*y+fz*z)/max(.001f,(float)sqrt(d2));
            if(d2>.85f) {
                if(dot<(weapons.blade()?.22f:.44f))continue;
            } else if(!legacyActions && d2>.01f && dot<.10f)continue;
            float value=d2*.13f-dot;
            if(value>=score || !run.maze.visible(p.x,p.eyeY(),p.z,s.x,p.eyeY()+y,s.z))continue;
            score=value;best=s;
        }
        return best;
    }

    /** Let an empty pistol start its outward stroke as the runner closes
     * the last few centimetres. Actual contact still uses the normal reach. */
    private boolean approaching(float fx,float fy,float fz) {
        float forward=p.vx*fx+p.vz*fz;
        return !legacyActions && forward>0
                && closeTarget(fx,fy,fz,reach()+forward*STRIKE_TICKS*STEP)!=null;
    }

    private void melee(float fx,float fy,float fz) {
        Shade victim=closeTarget(fx,fy,fz);
        boolean knife=weapons.blade(),bash=weapons.pistol();
        Aim.Target target=Aim.pick(run,false,fx,fy,fz);
        float wall=run.maze.cast(p.x,p.eyeY(),p.z,fx,fy,fz,reach()+.14f);
        int col=Maze.tile(p.x+fx*(wall+.012f)),row=Maze.tile(p.z+fz*(wall+.012f));
        boolean hitGate=wall<reach() && run.maze.at(col,row)=='%';
        boolean hitSeal=target!=null && target.type()==Aim.Type.SEAL && target.distance()<reach()+.17f;
        if(bash && victim==null && !hitGate && !hitSeal && !approaching(fx,fy,fz)) {
            p.gun=.25f;dryAt=run.ticks;run.sound(DRY);return;
        }
        boolean left=(handNumber++&1)==0;
        activeUntil=-1;
        swingAt=run.ticks;
        if(knife){
            swing=left?Swing.SLASH:Swing.BACKHAND;
            slashes++;p.gun=.214f;run.sound(SLASH);
        }else {
            swing=bash?Swing.BASH:left?Swing.LEFT:Swing.RIGHT;
            if(bash)bashes++;else punches++;
            p.gun=bash?.226f:.176f;run.sound(bash?BASH:PUNCH);
        }
        if(victim!=null)contact(victim,fx,fz);
        else if(hitSeal)run.take(target.id());
        else if(hitGate) {
            run.breakGate(col,row);
            p.hit=.11f;swingHitAt=hitAt=run.ticks;
        }else if(wall<reach()-.1f){
            run.cue(IMPACT,p.x+(wall-.04f)*fx,p.eyeY()+(wall-.04f)*fy,p.z+(wall-.04f)*fz);
        }else if(!originalTiming){
            swingX=fx;swingY=fy;swingZ=fz;
            activeUntil=run.ticks+(knife?CUT_TICKS:STRIKE_TICKS);
        }
        if(run.duelSink!=null)run.duelSink.melee(run,fx,fy,fz);
    }

    /** Test the outward part of the animation, at the current position.
     * A reversal, weapon change or first solid contact ends the stroke. */
    private void followThrough(){
        float x=p.fx(),y=p.fy(),z=p.fz();
        if(x*swingX+y*swingY+z*swingZ<.84f){
            activeUntil=-1;
            return;
        }
        Shade target=closeTarget(x,y,z);
        if(target!=null)contact(target,x,z);
    }

    private void contact(Shade target,float fx,float fz){
        activeUntil=-1;
        swingHitAt=run.ticks;
        boolean knife=weapons.blade(),bash=weapons.pistol();
        boolean drive=p.speed>8 && p.vx*fx+p.vz*fz>6;
        harm(target,knife || p.powered()?4:drive || bash?2:1,
                knife?Finish.CUT:bash?Finish.BASH:Finish.PUNCH);
    }

    public boolean firedInHand(){return weapons.pistol() && shotAt>weapons.pickedAt;}

    void muzzle(float fx,float fy,float fz,Aim.Target target) {
        shotAt=run.ticks;
        // Snapshot the original point of discharge, including buffered aim.
        // A later flick or hand-off must not drag an old trace across the room.
        float inv=1/max(.001f,(float)hypot(fx,fz));
        muzzleX=p.x+.88f*fx-.21f*fz*inv;
        muzzleY=p.eyeY()+.88f*fy-.135f;
        muzzleZ=p.z+.88f*fz+.21f*fx*inv;
        if(target==null) {
            float d=run.maze.cast(p.x,p.eyeY(),p.z,fx,fy,fz,57);
            shotX=p.x+d*fx;shotY=p.eyeY()+d*fy;shotZ=p.z+d*fz;
        }else {
            shotX=target.x();shotY=target.y();shotZ=target.z();
        }
    }

    void hook(Aim.Target target) {
        kickTarget=target.type()==Aim.Type.SHADE;
        liftHook=Float.isFinite(run.nav.lowWallDistance(p,target));
        if(liftHook) {vault=.28f;vaults++;}
    }

    void unlock(int count) {
        for(int i=0;i<unlocked.length;i++) {
            Maze.Lock lock=run.maze.locks.get(i);
            if(count!=lock.cost())continue;
            run.maze.open(lock);
            unlocked[i]=run.ticks;
            opened=.82f;
            Maze.Point door=lock.cell();
            run.cue(BARS,door.x(),run.maze.deck(door)+1.8f,door.z());
        }
    }

    public int recentCount(){return min(run.kills,defeats.length);}

    /** The newest five contacts in time order, including simultaneous hits. */
    public Defeat recent(int index){
        if(index<0 || index>=recentCount())throw new IndexOutOfBoundsException(index);
        return defeats[(run.kills-recentCount()+index)%defeats.length];
    }

    void harm(Shade s,int amount,Finish method) {
        if(!s.alive())return;
        run.strike(s,amount);
        hitAt=run.ticks;
        if(method==Finish.HEAD)headshots++;
        if(s.alive())return;
        streak=last!=null && run.ticks-last.tick()<=280 ? streak+1:1;
        last=new Defeat(run.ticks,run.time(),method,s.x,s.eye(),s.z,s.yaw,s.hunter);
        defeats[(run.kills-1)%defeats.length]=last;
        if(run.ticks-slowTick>30)slowTick=run.ticks;
        weapons.drop(s);
        p.pullCooldown=0;
        p.overdrive=max(p.overdrive,.92f);
    }

    /** A jumping player can deliberately shorten the arc over a guard.
     * Preserve steering and camera direction. The fall still collides with floors. */
    private void plunge() {
        Shade best=null;
        float value=3.55f;
        for(Shade s:run.shades){
            float h=p.y-s.y,d=p.dist(s.x,s.z);
            if(!s.alive() || h<2.01f || h>6.5f || d>=value)continue;
            if(d>1 && p.vx*(s.x-p.x)+p.vz*(s.z-p.z)<-1)continue;
            if(!run.maze.visible(p.x,p.eyeY(),p.z,s.x,s.eye(),s.z))continue;
            best=s;value=d;
        }
        if(best==null)return;
        dives++;
        p.dash=0;
        p.vy=-19;
        p.vx*=.58f;p.vz*=.58f;
        diveUntil=run.ticks+15;
        run.sound(DASH);
    }

    boolean stompedThisTick(Shade shooter) {
        return shooter!=null && shooter==stomped && run.ticks==stompTick;
    }

    /** Only a descending foot aimed at the firing guard can intercept that
     * guard's last shot. Side shots and level approaches still deal damage. */
    boolean intercept(Shade shooter) {
        if(shooter!=null && shooter==stomped && run.ticks-stompTick<=4){
            deflections++;
            return true;
        }
        if(shooter==null || p.vy>=-4 || p.y-shooter.y<.54f || p.y-shooter.y>2.66f)return false;
        float dx=shooter.x-p.x,dz=shooter.z-p.z;
        if(dx*dx+dz*dz>2.58f*2.58f || p.vx*dx+p.vz*dz<0)return false;
        if(!run.maze.visible(p.x,p.eyeY(),p.z,shooter.x,shooter.eye(),shooter.z))return false;
        deflections++;
        return true;
    }

    boolean attack(Shade s,float distance) {
        float delta=p.y-s.y;
        boolean drop=p.vy< -2.4f && delta>=.54f && delta<2.18f && distance<1.63f;
        boolean hook=p.pull>0 && kickTarget && abs(delta)<2.28f && distance<1.96f;
        if((!drop && !hook) || !run.maze.visible(p.x,p.eyeY(),p.z,s.x,s.eye(),s.z))return false;
        harm(s,4,drop?Finish.STOMP:Finish.KICK);
        run.cue(drop?STOMP:FLY_KICK,s.x,s.eye(),s.z);
        p.pull=p.pullCooldown=0;
        if(drop) {
            stomps++;
            diveUntil=-1;
            stompTick=run.ticks;stomped=s;
            // Keep a low rebound by default. Hold jump for the high follow-up.
            p.vy=holdJump || p.jumpBuffer>0 ? 11.8f:3.6f;
            p.grounded=false;
            p.dash=p.coyote=p.jumpBuffer=0;
            spring=.24f;
        } else {
            kicks++;
            float scale=15.8f/max(15.8f,(float)hypot(p.vx,p.vz));
            p.vx*=scale;p.vz*=scale;
            p.vy=max(p.vy,0);
            kick=KICK;
        }
        return true;
    }

    /** Bend the current impulse towards the player's input, keeping its length.
     * A full reversal is a brake, so a 180° turn never picks an arbitrary side. */
    void steer(float dx,float dz,float radians) {
        float dot=p.vx*dx+p.vz*dz;
        float cross=p.vx*dz-p.vz*dx;
        if(dot<0 && abs(cross)<-dot*.34f) {
            p.vx*=.76f; p.vz*=.76f;
            p.slide=p.dash=0;
            dashThrough=-1;
            return;
        }
        float angle=max(-radians,min(radians,(float)atan2(cross,dot)));
        float c=(float)cos(angle),s=(float)sin(angle);
        float x=p.vx*c-p.vz*s;
        p.vz=p.vx*s+p.vz*c;
        p.vx=x;
    }

    /** A low stone lip redirects a running approach upwards, with no camera snap.
     * This is a real jump. No position or collision check is skipped. */
    void vault(float dx,float dz) {
        if(!p.grounded || p.low || p.speed<7 || p.pull>0 || p.dash>0 || p.y>.01f)return;
        if(p.vx*dx+p.vz*dz < 6.7f)return;
        float x=p.x+dx*2.65f, z=p.z+dz*2.65f;
        if(run.maze.at(x,z)!='v' || run.maze.lowRoof(x,z,Runner.RADIUS))return;
        if(!run.maze.visible(p.x,p.eyeY(),p.z,x,p.eyeY(),z))return;
        p.grounded=false;
        p.vy=10.25f;
        p.jumpBuffer=p.coyote=0;
        vault=.28f;
        vaults++;
        run.sound(JUMP);
    }
}
