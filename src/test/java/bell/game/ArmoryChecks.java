package bell.game;

import java.util.HashSet;
import java.util.Set;

import static bell.game.Weapon.Kind.*;
import static bell.game.Weapon.Place.*;
import static java.lang.Math.*;

/** Exercise the real 120 Hz weapon and input paths, including failed throws. */
public final class ArmoryChecks {
    private ArmoryChecks() {}

    private static void require(boolean ok,String why){
        if(!ok)throw new AssertionError(why);
    }

    private static Run lane(String row) {
        String wall="#".repeat(row.length());
        Run run=DepthChecks.room(wall,row,wall);
        run.player.look((float)PI/2,0);
        return run;
    }

    /** Each gun has exactly one magazine, even after several changes of hands. */
    public static void conserved(Run run) {
        Armory a=run.chainMoves.weapons;
        Set<Weapon> owned=new HashSet<>();
        for(Shade s:run.shades)if(s.weapon!=null){
            Weapon w=s.weapon;
            require(s.alive() && w.carriedBy(s) && owned.add(w) && a.items.contains(w),"Guard ownership");
        }
        if(!a.empty()){
            require(a.hand().place()==HAND && owned.add(a.hand()) && a.items.contains(a.hand()),"Hand ownership");
        }
        int spent=0;
        for(int i=0;i<a.items.size();i++){
            Weapon w=a.items.get(i);
            require(w.id==i && owned.contains(w)==(w.place()==GUARD || w.place()==HAND),"Lost weapon");
            require(w.ammo()>=0 && w.ammo()<=(w.pistol()?Weapon.CAPACITY:0),"Invalid magazine");
            require(Float.isFinite(w.x+w.y+w.z+w.vx+w.vy+w.vz+w.spin+w.facing),"Invalid motion");
            if(w.pistol())spent+=Weapon.CAPACITY-w.ammo();
        }
        require(spent==a.enemyShots+run.shots,"A shot was free or spent twice");
    }

    private static void advance(Run r,int ticks,Commands c) {
        for(int i=0;i<ticks;i++) {
            r.step(c);
            conserved(r);
        }
    }

    private static void pistol() {
        for(int shots:new int[]{0,1,4,6}){
            Run r=lane("#SP.@....E#");
            Weapon w=DepthChecks.equip(r,PISTOL);
            Armory a=r.chainMoves.weapons;
            Commands c=new Commands();
            c.fire=true;
            advance(r,shots==6?220:shots*22,c);
            require(r.shots==shots && w.ammo()==6-shots,"Incorrect shot cost");
            if(shots==6)require(r.chainMoves.dryAt>120,"No empty trigger feedback");
            c.grapple=true; // Even both buttons together cannot shoot a thrown gun.
            advance(r,1,c);
            require(a.empty() && w.place()==THROWN && r.grapples==0,"Hand-off command conflict");
            c.clear();
            advance(r,207,c);
            require(w.place()==GROUND && w.ammo()==6-shots && a.gunThrows==1,"Lost thrown gun");
            c.forward=1;
            advance(r,175,c);
            require(a.hand()==w && w.ammo()==6-shots && a.catches==2,"Gun refilled on return");
        }
    }

    /** Let a single guard actually fire 0..6 times. Sidestep at each
     * warning, then kick and catch the very same pistol, including at zero. */
    private static void guardMagazine(){
        for(int spent=0;spent<=Weapon.CAPACITY;spent++){
            Run r=DepthChecks.room("#########", "#.......#", "#S..W.@E#", "#.......#", "#########");
            Shade s=r.shades.get(0);
            Weapon gun=s.weapon;
            Armory a=r.chainMoves.weapons;
            Commands c=new Commands();
            r.player.look((float)PI/2,0);
            for(int t=0;t<12*Run.HZ && a.enemyShots<spent;t++){
                c.strafe=(a.enemyShots%2==0?1:-1)*(s.windup>0?1:0);
                if(t==0)c.strafe=1;
                advance(r,1,c);
            }
            require(a.enemyShots==spent && gun.ammo()==Weapon.CAPACITY-spent,"Guard shot count "+spent);
            c.clear();
            r.player.yaw=(float)atan2(s.x-r.player.x,r.player.z-s.z);
            c.grapple=true;
            for(int t=0;t<Run.HZ && a.empty();t++)advance(r,1,c);
            require(r.hitsTaken==0 && !s.alive() && a.hand()==gun,"Missed guard catch "+spent);
            require(a.enemyShots==spent && gun.ammo()==Weapon.CAPACITY-spent,"Guard gun refilled "+spent);
            c.clear();
            c.fire=true;
            advance(r,1,c);
            require(r.shots==(spent==Weapon.CAPACITY?0:1),"Wrong trigger after catch "+spent);
            if(spent==Weapon.CAPACITY)require(r.chainMoves.dryAt==r.ticks,"Guard's empty pistol fired");
        }
    }

    private static void exchange(){
        Run r=lane("#SPP.@...E#");
        Weapon first=DepthChecks.equip(r,PISTOL);
        Chain chain=r.chainMoves;
        Weapon next=chain.weapons.items.get(1);
        r.player.x=next.x;
        Commands c=new Commands();
        c.fire=true;
        advance(r,1,c);
        require(first.ammo()==5 && chain.firedInHand(),"First recoil missed");
        float x=chain.muzzleX,y=chain.muzzleY,z=chain.muzzleZ;
        c.clear();
        c.grapple=true;
        advance(r,1,c);
        require(chain.weapons.hand()==next && next.ammo()==6 && !chain.firedInHand(),"Old recoil on new gun");
        float azimuth=first.facing;
        r.player.look((float)-PI*.86f,.1f);
        advance(r,2,c);
        require(chain.muzzleX==x && chain.muzzleY==y && chain.muzzleZ==z,"The shot followed a flick");
        c.fire=true;
        advance(r,1,c);
        c.clear();
        require(next.ammo()==5 && chain.firedInHand() && chain.muzzleX!=x,"Second recoil lost");
        int samples=0;
        while(first.place()!=GROUND && samples++<165){
            float angle=first.spin;
            advance(r,1,c);
            float turn=(first.spin-angle+360)%360;
            require(azimuth==first.facing && turn>0 && turn<8,"Midair turn or reset");
        }
        require(first.place()==GROUND && first.landedAt==r.ticks,"No landing time");
    }

    private static void knife() {
        for(boolean blocked:new boolean[]{false,true}) {
            Run r=lane(blocked?"#SK.@.#.W.E#":"#SK.@...W.E#");
            Armory a=r.chainMoves.weapons;
            Weapon k=DepthChecks.equip(r,KNIFE);
            Shade enemy=r.shades.get(0);
            Commands c=new Commands();
            c.grapple=true;
            float yaw=r.player.yaw;
            advance(r,1,c);
            require(a.empty() && k.place()==THROWN && r.grapples==0,"Throw did not release");
            advance(r,25,c);
            require(enemy.alive(),"Knife teleported");
            advance(r,145,c);
            require(blocked==enemy.alive() && a.knifeThrows==1 && a.empty(),"Knife hit through wall or missed");
            require(k.place()==GROUND && k.x<(blocked?24:34) && k.x>18,"Knife did not fall in lane");
            require(r.player.yaw==yaw,"Throw rotated the camera");
            if(!blocked)require(r.chainMoves.last.by()==Chain.Finish.KNIFE,"Knife kill attribution");
            c.forward=1;
            for(int i=0;i<168 && a.empty();i++)advance(r,1,c);
            if(!blocked) {
                // The dislodged pistol reaches this lane first. Throw it while
                // still running and recover the blade a few steps farther on.
                require(a.loaded(),"Missed the nearer gun");
                c.grapple=true;
                for(int i=0;i<55 && a.hand()!=k;i++)advance(r,1,c);
            }
            require(a.hand()==k,"Could not recover the original blade");
        }
    }

    private static void unarmedAndMelee() {
        for(boolean knife:new boolean[]{false,true}){
            Run r=lane("#SK.@W..E#");
            Shade s=r.shades.get(0);
            Weapon gun=s.weapon;
            Weapon blade=knife?DepthChecks.equip(r,KNIFE):null;
            r.player.x=s.x-2;
            Commands c=new Commands();
            c.fire=true;
            advance(r,1,c);
            require(s.alive()!=knife && (knife || s.health==1),"Melee strength");
            if(!knife)advance(r,22,c);
            require(!s.alive() && r.kills==1 && r.shots==0,"Melee kill");
            Chain b=r.chainMoves;
            require(b.last.by()==(knife?Chain.Finish.CUT:Chain.Finish.PUNCH),"Melee credit");
            require(b.weapons.hand()==(knife?blade:gun),"Unwanted swap on kill");
            require(gun.ammo()==6 && s.weapon==null,"Interrupted guard spent a round");
            if(!knife){
                advance(r,34,c);
                require(gun.ammo()==6 && r.shots==0,"Held punch fired the catch");
                c.clear();advance(r,1,c);
                c.fire=true;advance(r,1,c);
                require(gun.ammo()==5 && r.shots==1,"Fresh trigger press delayed after catch");
            }
        }
        Run drive=lane("#S.@.W.E#");
        Commands c=new Commands();
        c.forward=1;
        advance(drive,60,c);
        c.fire=true;
        advance(drive,1,c);
        require(drive.kills==1 && drive.chainMoves.punches==1,"Running punch");
    }

    /** A second click between ticks still counts as releasing the first. */
    private static void freshClickAfterCatch(){
        Run r=lane("#SK.@W..E#");
        Shade s=r.shades.get(0);
        Weapon gun=s.weapon;
        r.player.x=s.x-2;
        Armory a=r.chainMoves.weapons;
        Commands c=new Commands();
        c.fire=true;
        for(int i=0;i<30 && a.empty();i++)advance(r,1,c);
        require(a.hand()==gun && r.shots==0,"Held trigger fired the catch");
        c.firePressed=true;
        advance(r,1,c);
        require(r.shots==1 && gun.ammo()==5 && !c.firePressed,"Fresh click lost after catch");
        c.clear();
        advance(r,28,c);
        require(r.shots==1 && gun.ammo()==5,"Single tap spent a second round");
    }

    /** Near the runner the arc widens, but the back of a fist cannot hit.
     * Test a lone opponent first. A second target would hide the bug. */
    private static void pointBlank(){
        for(boolean knife:new boolean[]{false,true}){
            Run r=lane("#SK.@W..E#");
            if(knife)DepthChecks.equip(r,KNIFE);
            Shade guard=r.shades.get(0);
            guard.stun=1;
            r.player.x=guard.x+.5f;
            Chain b=r.chainMoves;
            require(b.closeTarget(1,0,0)==null,"Selected a guard behind the runner");
            Commands c=new Commands();
            c.fire=true;
            advance(r,1,c);
            c.clear();
            advance(r,8,c);
            require(guard.health==2 && b.swingHitAt<0,"Backwards follow-through");
            guard.x=r.player.x;
            guard.z=r.player.z+.5f;
            require(b.closeTarget(1,0,0)==null,"Sideways auto-hit");
            guard.x+=.12f;
            require(b.closeTarget(1,0,0)==guard,"Lost close forward arc");
            guard.z=r.player.z;
            guard.x=r.player.x+.5f;
            advance(r,22,c);
            c.fire=true;
            advance(r,1,c);
            require(guard.health==(knife?-2:1),"Missed a point-blank forward strike");
        }
    }

    /** A human can press a few ticks before contact. Reach, visibility,
     * direction and what is actually in the hand still matter at impact. */
    private static void activeSwing(){
        for(boolean blade:new boolean[]{false,true}){
            for(int delay:new int[]{1,3,6}){
                Run r=lane("#SK.@W..E#");
                Chain b=r.chainMoves;
                if(blade)DepthChecks.equip(r,KNIFE);
                Shade s=r.shades.get(0);
                s.stun=1;
                r.player.x=s.x-b.reach()-.32f;
                Commands c=new Commands();
                c.fire=true;
                advance(r,1,c);
                require(s.health==2 && b.swingAt==1,"Early attack reached too far");
                c.clear();
                advance(r,delay-1,c);
                require(s.health==2,"Stationary reach grew");
                r.player.x=s.x-b.reach()+.02f;
                advance(r,1,c);
                require(s.health==(blade?-2:1) && b.hitAt==1+delay,"Missed active contact "+blade+" +"+delay);
                advance(r,9,c);
                require(s.health==(blade?-2:1) && b.punches+b.slashes==1,"One swing landed twice");
                require(cues(r,blade?Cue.Kind.SLASH:Cue.Kind.PUNCH)==1,"Swing sound repeated");
            }
        }
        for(int stop=0;stop<4;stop++){
            Run r=lane("#SP.@W..E#");
            Shade s=r.shades.get(0);
            s.stun=1;
            Commands c=new Commands();
            r.player.x=s.x-3.23f;
            c.fire=true;
            advance(r,1,c);
            c.clear();
            switch(stop){
                case 0 -> advance(r,9,c);
                case 1 -> r.player.look((float)PI,0);
                case 2 -> DepthChecks.equip(r,PISTOL);
                case 3 -> c.grapple=true;
            }
            r.player.x=s.x-2.53f;
            advance(r,1,c);
            require(r.chainMoves.hitAt<0 && r.shots==0,"Stale hit after cancellation "+stop);
        }
        Run gate=lane("#S..@%W.E#");
        Commands input=new Commands();
        input.fire=true;
        advance(gate,1,input);
        require(gate.maze.at(5,1)=='.',"Fist missed board");
        gate.player.x=gate.shades.get(0).x-2;
        input.clear();
        advance(gate,1,input);
        require(gate.shades.get(0).health==2,"Board and guard took the same punch");
    }

    /** Empty the pistol into a side wall, bash out of cover and close on the guard. */
    private static void pistolGrip(){
        Run r=lane("#SP.@%W.E#");
        Weapon w=DepthChecks.equip(r,PISTOL);
        r.player.look((float)-PI/2,0);
        Commands c=new Commands();
        c.fire=true;
        advance(r,156,c);
        Chain chain=r.chainMoves;
        require(w.ammo()==0 && chain.dryAt>0 && r.shots==6,"Magazine did not run dry");
        c.clear();advance(r,32,c);
        r.player.look((float)PI/2,0);
        c.fire=true;advance(r,1,c);
        require(chain.bashes==1 && r.maze.at(5,1)=='.',"Pistol grip did not break cover");
        c.forward=1;
        for(int i=0;i<94 && r.kills==0;i++)advance(r,1,c);
        require(r.kills==1 && chain.last.by()==Chain.Finish.BASH,"Dry gun failed in melee");
        float gap=r.shades.get(0).x-r.player.x;
        require(chain.swingHitAt>chain.swingAt && gap>0 && gap<=chain.reach(),
                "Running bash missed the forward contact window");
        require(r.shots==6 && chain.weapons.hand()==w && w.ammo()==0,"Bashing refilled the gun");
        require(cues(r,Cue.Kind.BASH)==2 && cues(r,Cue.Kind.PUNCH)==0,"Wrong grip impact sound");
    }

    private static long cues(Run run,Cue.Kind kind){
        return run.events.stream().filter(c->c.kind()==kind).count();
    }

    private static void flyby(){
        for(int type=0;type<4;type++){
            Run r=lane("#S.@..E#");
            Shade.Bolt b=new Shade.Bolt();
            b.x=r.player.x-.08f;
            b.y=r.player.eyeY()+(type==3?.93f:-.10f);
            b.z=r.player.z+switch(type){case 0->.3f;case 1->-1.2f;case 2->1.2f;default->1.85f;};
            b.dx=15;
            r.bolts.add(b);
            Commands c=new Commands();
            c.fire=true;
            advance(r,1,c);
            require((r.hitsTaken==1)==(type==0),"Near miss caused damage");
            boolean miss=type==1 || type==2;
            if(miss){
                r.player.x+=.13f; // Cross the same projectile again on the next step.
                c.clear();
                advance(r,1,c);
            }
            require(cues(r,Cue.Kind.WHIZ)==(miss?1:0),"Wrong sound for fly-by "+type);
        }
    }

    private static void interruptedAim(){
        Run r=lane("#S.@.W.E#");
        Commands c=new Commands();
        Weapon gun=r.shades.get(0).weapon;
        c.forward=1;
        advance(r,60,c);
        require(cues(r,Cue.Kind.GUARD_AIM)==1 && r.shades.get(0).windup>0,"No warning before firing");
        c.fire=true;
        advance(r,62,c);
        require(r.chainMoves.weapons.hand()==gun && gun.ammo()==6 && r.shots==0,"Interrupted shot spent ammo");
        require(cues(r,Cue.Kind.GUARD_FIRE)==0 && cues(r,Cue.Kind.GUARD_AIM)==1 && r.bolts.isEmpty(),
                "The interrupted guard still fired");
    }

    private static void dive(){
        Run r=new Run(Depth.WELL);
        Armory a=r.chainMoves.weapons;
        Commands c=new Commands();
        c.forward=1;
        for(int i=1;i<=136;i++){
            c.jump=i==62;
            c.fire=i>83;
            advance(r,1,c);
        }
        require(r.chainMoves.dives==1 && r.chainMoves.stomps==1 && r.kills==1,"No dive finish");
        require(r.shots==0 && a.loaded() && a.hand().ammo()==5,"Dive burned the new magazine");
        c.fire=false;advance(r,1,c);
        c.fire=true;advance(r,1,c);
        require(r.shots==1 && a.hand().ammo()==4,"Dive release blocked the next shot");
    }

    private static void simultaneousDrops(){
        // One dash crosses two overlapping guards. Regardless of iteration
        // order, only the closest original gun may reach the free hand.
        for(boolean nearestFirst:new boolean[]{false,true}){
            Run r=lane("#S.@WW.E#");
            Shade near=r.shades.get(nearestFirst?0:1),far=r.shades.get(nearestFirst?1:0);
            near.x=r.player.x+.82f;
            far.x=r.player.x+1.68f;
            Weapon loot=near.weapon,other=far.weapon;
            Commands c=new Commands();
            c.forward=1;c.dash=true;
            advance(r,1,c);
            Armory gear=r.chainMoves.weapons;
            require(r.kills==2 && gear.catches==1 && gear.hand()==loot && other.available(),
                    "Guard list order determined which gun was caught");
        }
    }

    private static void disarm() {
        Run r=lane("#SP.@..W..E#");
        Armory a=r.chainMoves.weapons;
        Shade s=r.shades.get(0);
        Weapon loot=s.weapon,first=DepthChecks.equip(r,PISTOL);
        Commands c=new Commands();
        for(int i=0;i<100 && a.enemyShots==0;i++){
            c.fire=i==0;
            if(c.fire)r.player.look(0,.91f);
            advance(r,1,c);
            if(c.fire)r.player.look(0,-.91f);
        }
        require(a.enemyShots==1 && loot.ammo()==5,"Guard failed to fire");
        c.grapple=true;
        advance(r,58,c);
        require(a.disarms==1 && s.weapon==null && s.alive() && s.stun>0,"Gun did not disarm");
        require(first!=loot && loot.ammo()==5 && first.ammo()==5,"Merged magazines");
        advance(r,190,c);
        require(a.enemyShots==1 && first.available() && loot.available(),"Disarmed guard fired");
    }

    private static void brokenSupport(){
        for(boolean resting:new boolean[]{false,true}){
            Run r=lane("#SK.@.%..E#");
            Weapon k=DepthChecks.equip(r,KNIFE);
            Commands c=new Commands();
            if(resting){
                require(r.chainMoves.weapons.hurl(),"Cannot release blade");
                k.x=Maze.center(6);
                k.y=Maze.top('%')+.24f;
                k.z=Maze.center(1);
                k.move(Weapon.Place.GROUND);
                r.breakGate(6,1);
                c.fire=true;
            }else{
                r.player.y=1.4f;
                r.player.grounded=false;
                c.grapple=true;
            }
            advance(r,148,c);
            require(r.maze.at(6,1)=='.',"Knife failed to break the top of the barricade");
            require(k.place()==GROUND && abs(k.y-.24f)<.003f,"Knife suspended after a broken support "+resting);
        }
    }

    /** A sub-tick endpoint can round up to exactly 40f while the DDA
     * intersection is still a fraction of a micrometre beyond the step. */
    private static void faceRounding(){
        for(boolean xAxis:new boolean[]{true,false}){
            Run r=DepthChecks.room("###########","#SP.@....E#","#.........#","#.........#",
                    "#.........#","#.........#","#.........#","#.........#","#.........#","#.........#","###########");
            Weapon w=DepthChecks.equip(r,PISTOL);
            Armory a=r.chainMoves.weapons;
            require(a.hurl(),"Cannot throw");
            w.x=xAxis?39.75f:18;
            w.z=xAxis?18:39.75f;
            w.vx=xAxis?29.99987f:0;
            w.vz=xAxis?0:29.99987f;
            w.vy=0;
            for(int i=0;i<126;i++)a.step();
            require(w.place()==GROUND && abs(w.y-.24f)<.003f && w.x<40 && w.z<40,
                    "Weapon climbed wall at "+w.x+", "+w.z+" height "+w.y);
        }
    }

    public static void verify() {
        pistol();
        guardMagazine();
        exchange();
        knife();
        unarmedAndMelee();
        pointBlank();
        freshClickAfterCatch();
        activeSwing();
        disarm();
        simultaneousDrops();
        interruptedAim();
        flyby();
        pistolGrip();
        dive();
        brokenSupport();
        faceRounding();
        System.out.println("Gun ownership, remaining rounds, dry throws, returning to a knife, disarm and melee passed.");
    }

    public static void main(String[] args){verify();}
}
