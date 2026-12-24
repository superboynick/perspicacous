package bell.game;

import static java.lang.Math.*;

/** Prison-only movement and combat checks run on the same fixed step as a tape. */
public final class DepthChecks {
    private DepthChecks() {}

    private static void check(boolean valid,String what) {
        if(!valid)throw new AssertionError(what);
    }

    static Run room(String... rows) {
        return new Run(Stage.THRESHOLD,new Maze(String.join("\n",rows),true),Depth.WELL);
    }

    // Unlock only what a walking player can collect. No movement shortcuts,
    // ranged hits, grappling through glass or help from a previous attempt.
    private static void maps() {
        for(Depth depth:Depth.values()) {
            Run r=new Run(depth);
            Maze m=r.maze;
            Navigation nav=r.nav;
            int total=m.seals.size();
            check(total>=3 && !m.locks.isEmpty(),depth+" has no puzzle");
            check(m.revision==0,depth+" inherited a door");
            for(int count=0;count<=total;count++) {
                if(count>0)r.chainMoves.unlock(count);
                nav.update(r.player.x,r.player.z);
                int available=0;
                for(Maze.Point seal:m.seals)if(nav.steps(seal)<Integer.MAX_VALUE)available++;
                if(count<total)check(available>count,depth+" soft lock at "+count);
                else check(available==total && nav.steps(m.exit)<Integer.MAX_VALUE,depth+" no path out");
                for(Maze.Lock gate:m.locks) {
                    Maze.Point spot=gate.cell();
                    check((m.at(spot.col(),spot.row())=='.')==(count>=gate.cost()),depth+" wrong gate");
                }
            }
            check(m.revision==m.locks.size(),depth+" duplicate opening");
            Maze fresh=depth.maze();
            for(Maze.Lock gate:m.locks)
                check(fresh.at(gate.cell().col(),gate.cell().row())=='#',depth+" shared map state");
        }

        Run r=room("#######","#@S1.E#","#######");
        check(r.nav.steps(r.maze.exit)==Integer.MAX_VALUE,"Walked through a gate");
        r.chainMoves.unlock(1);
        r.nav.update(r.player.x,r.player.z);
        check(r.nav.steps(r.maze.exit)==4,"Stationary player missed the opening");
    }

    private static void slideAndDash() {
        for(boolean slide:new boolean[]{false,true}) {
            Run r=room("#######","#..@.S#","#....E#","#######");
            Commands c=new Commands();
            c.slide=slide;
            c.dash=!slide;
            c.forward=1;
            for(int i=0;i<16;i++)r.step(c);
            check(r.player.z>=4+Runner.RADIUS && r.player.speed<.01f,"Wall collision");
            check(r.player.dash==0 && r.player.slide==0,"Stuck impulse against a wall");
            c.clear();
            c.strafe=1;
            r.step(c);
            check(r.player.vx>1.4f,"First step out of an impact");
        }

        Run r=room("###########","#..@....S.#","#.......E.#","###########");
        Commands c=new Commands();
        c.dash=true; c.strafe=c.forward=1;
        for(int i=0;i<12;i++)r.step(c);
        check(r.player.dash>0 && r.player.vx>8,"Brushing a wall killed the dash");
        check(r.player.yaw==0,"Dash rotated the camera");
    }

    private static void combinedMoves() {
        for(boolean legacy:new boolean[]{false,true}){
            for(boolean ready:new boolean[]{false,true}){
                for(boolean jump:new boolean[]{false,true}){
                    Run r=room("###########","#S......@E#","###########");
                    if(legacy)r.chainMoves.useLegacyCombat(false);
                    r.player.dashCooldown=ready?0:.5f;
                    Commands c=new Commands();
                    c.slide=c.dash=true;
                    c.strafe=1;
                    c.jump=jump;
                    r.step(c);
                    boolean slide=legacy || !ready;
                    check(r.slides==(slide?1:0) && (r.player.slideCooldown>0)==slide,"Wasted slide");
                    check(r.dashes==(ready?1:0) && r.player.vx>(ready?27:14),"Lost impulse");
                    check(r.jumps==(jump?1:0) && (r.player.vy>9)==jump,"Lost launch");
                    check(r.chainMoves.slideUntil<0,"Replayed cancelled slide");
                }
            }
        }
    }

    private static void landingBuffer() {
        for(boolean hold:new boolean[]{false,true}) {
            String wall="#".repeat(18);
            Run r=room(wall,"#@.............SE#",wall);
            r.player.look((float)PI/2,0);
            Commands c=new Commands();
            c.jump=true;
            for(int i=0;i<224;i++){
                c.slide=i==11 || i>11 && hold;
                r.step(c);
                if(!r.player.grounded)check(r.slides==0,"Slide fired in mid-air");
            }
            check(r.slides==(hold?1:0),"Slide repeated or ignored the held landing");
            check(r.player.slide==0 && r.player.low==hold,"Crouch after sliding");
        }
    }

    private static void rebound(){
        for(boolean high:new boolean[]{false,true}){
            Run r=new Run(Depth.WELL);
            Commands c=new Commands();
            c.forward=1;
            for(int i=0;i<120 && r.chainMoves.stomps==0;i++){
                c.heldJump=high && i>79;
                r.step(c);
            }
            check(r.chainMoves.stomps==1 && r.chainMoves.deflections==1 && r.hitsTaken==0,
                    "The opening dive must intercept exactly one guard shot");
            check(r.player.vy==(high?11.8f:3.6f) && !r.player.grounded,"Stomp rebound");
            check(r.jumps==0 && r.player.jumpBuffer==0,"Rebound consumed a second jump");
        }
    }

    private static void vault() {
        for(boolean hook:new boolean[]{false,true})for(int gap:new int[]{0,1,2,3}) {
            String middle="#@"+ ".".repeat(gap)+"vS.E#";
            String wall="#".repeat(middle.length());
            Run r=room(wall,middle,wall);
            r.player.look((float)PI/2,0);
            Commands c=new Commands();
            c.grapple=hook; c.forward=1;
            for(int i=0;i<300 && !r.open();i++) {
                r.step(c);
                Runner p=r.player;
                check(p.y+.004f>=r.maze.floorAt(p.x,p.z,Runner.RADIUS),"Player inside a stone lip");
            }
            check(r.grapples==(hook?1:0),"Hook range");
            check(r.open() && r.chainMoves.vaults==1,"Lip with "+gap+" empty tiles. Hook "+hook);
            check(r.player.yaw==(float)PI/2,"Vault rotated the camera");
        }
    }

    static Weapon equip(Run r,Weapon.Kind kind) {
        Runner p=r.player;
        float x=p.x,z=p.z;
        Armory a=r.chainMoves.weapons;
        for(Weapon w:a.items)if(w.kind==kind && w.available()){
            p.x=w.x;
            p.z=w.z;
            a.collect();
            p.x=x;
            p.z=z;
            check(a.hand()==w,"Collect "+kind);
            return w;
        }
        throw new AssertionError("Missing "+kind);
    }

    private static void weapon() {
        for(boolean hook:new boolean[]{false,true}){
            Run r=new Run(Depth.WELL);
            Chain b=r.chainMoves;
            Armory a=b.weapons;
            check(a.empty(),"Start unarmed");
            Commands c=new Commands();
            c.forward=1;
            c.grapple=hook;
            for(int i=0;i<150 && a.empty();i++){
                r.step(c);
                c.consumeEdges();
            }
            int fired=hook?0:1;
            check(a.loaded() && a.catches==1 && a.enemyShots==fired,"First catch");
            check(a.hand().ammo()==Weapon.CAPACITY-fired,"Caught weapon refilled");
            check((hook?b.kicks:b.stomps)==1 && r.kills==1 && r.hitsTaken==0,"Clean opening");
            check(b.tickCost()==4,"No kill pause");
            Cue.Kind foot=hook?Cue.Kind.FLY_KICK:Cue.Kind.STOMP;
            check(r.events.stream().filter(e->e.kind()==foot).count()==1 &&
                    r.events.stream().noneMatch(e->e.kind()==Cue.Kind.PARRY),"Wrong or doubled foot impact");
            double effect=0;
            for(int i=0;i<10;i++){
                effect+=b.tickCost()-1;
                r.step(c);
            }
            check(effect==12 && b.tickCost()==1,"Kill timing");
        }
    }

    /** These are first-time keyboard inputs with no pilot correction. Test
     * small changes in aim and a second key arriving after the first. */
    private static void openings(){
        for(int yaw:new int[]{-5,0,5})for(int pitch:new int[]{-3,0,3}){
            for(int choice=-1;choice<=2;choice++){
                Run r=new Run(Depth.WELL);
                r.player.look((float)toRadians(yaw),(float)toRadians(pitch));
                Armory a=r.chainMoves.weapons;
                Commands c=new Commands();
                boolean kick=choice==2;
                c.forward=kick?0:1;
                c.grapple=kick;
                for(int t=0;t<Run.HZ && a.empty();t++){
                    if(t==10 && !kick)c.strafe=choice;
                    r.step(c);
                }
                check(a.catches==1 && r.hitsTaken==0 && r.shots==0,"First catch with drift "+yaw+"/"+pitch);
                if(choice==-1)check(a.blade(),"Missed left blade");
                else check(a.pistol() && a.hand().ammo()==(choice==0?5:6),"Wrong opening pistol");
                check(switch(choice){
                    case 0 -> r.chainMoves.stomps==1;
                    case 2 -> r.chainMoves.kicks==1;
                    default -> r.kills==0;
                },"Wrong source for first catch");
            }
        }
        for(int delay=32;delay<=60;delay+=4){
            Run r=new Run(Depth.WELL);
            Commands c=new Commands();
            c.forward=1;
            for(int t=0;t<180 && r.count==0;t++){
                c.grapple=t==delay;
                r.step(c);
            }
            check(r.grapples==1 && r.count==1 && r.kills==0 && r.hitsTaken==0
                    && r.chainMoves.weapons.empty(),"Delayed hook missed the seal");
        }
    }

    private static void tap(boolean hold,int delay) {
        Run r=room("#######","#..S..#","#.....#","#P.@.S#","#....E#","#######");
        equip(r,Weapon.Kind.PISTOL);
        r.player.gun=(delay+.5f)*Run.STEP;
        Commands c=new Commands();
        c.fire=true;
        r.step(c);
        r.player.look((float)PI/2,0);
        c.fire=hold;
        for(int i=0;i<12;i++)r.step(c);
        int expected=hold || delay<=8 ? 1:0;
        check(r.shots==expected && r.count==expected,"Shot count. Hold "+hold+", delay "+delay);
        if(expected>0)check(r.taken[hold?1:0],"A flick used a later aim");
        check(r.player.yaw==(float)PI/2,"Gun pulled the camera");
    }

    public static void verify() {
        maps();
        slideAndDash();
        combinedMoves();
        landingBuffer();
        rebound();
        vault();
        weapon();
        openings();
        ArmoryChecks.verify();
        TerrainChecks.verify();
        for(int delay=1;delay<=10;delay++) {
            tap(false,delay);
            tap(true,delay);
        }
        System.out.println("Prison gates, wall recovery, vaults, blade and 20 trigger timings passed.");
    }

    public static void main(String[] args) {verify();}
}
