package bell.game;

import static bell.game.Maze.*;
import static bell.game.Terrain.*;
import static java.lang.Math.*;

/** Two routes share the same plan view but not their floor, ceiling or inventory. */
public final class TerrainChecks {
    private TerrainChecks() {}

    private static Run cross() {
        return DepthChecks.room("#######","###S###","###.###","#K...E#","###.###","###@###","#######",
                "---","#######","###.###","###.###","#XXBXX#","###.###","###.###","#######");
    }

    private static void check(boolean ok,String message) {
        if(!ok)throw new AssertionError(message);
    }

    private static void near(float value,float expected) {
        check(abs(value-expected)<.002f,"Expected "+expected+" got "+value);
    }

    private static void ledge(){
        for(boolean interrupt:new boolean[]{false,true}){
            Run run=DepthChecks.room("##########","#S..@W..E#","##########",
                    "---","##########","#........#","##########");
            Shade guard=run.shades.get(0);
            Weapon gun=guard.weapon;
            Commands c=new Commands();
            c.slide=true;
            guard.cooldown=0;
            for(int t=0;t<60 && gun.ammo()==6;t++)run.step(c);
            check(gun.ammo()==5,"Guard did not fire once");
            run.bolts.clear();
            guard.y=DECK;
            guard.stun=1;
            c.clear();
            for(int i=0;i<16;i++)run.step(c);
            float seconds=16*Run.STEP;
            near(guard.y,DECK-.5f*Runner.GRAVITY*seconds*seconds);
            near(guard.fallSpeed,Runner.GRAVITY*seconds);
            if(interrupt){
                run.player.x=guard.x-1.5f;
                run.chainMoves.harm(guard,4,Chain.Finish.KICK);
                near(gun.y,guard.y+1.26f);
                check(gun.place()==Weapon.Place.FALLING,"Disarmed in midair but gun floated");
                for(int t=0;t<139 && run.chainMoves.weapons.empty();t++){
                    run.step(c);
                    ArmoryChecks.conserved(run);
                }
                check(run.chainMoves.weapons.hand()==gun && gun.ammo()==5,"Lost falling magazine");
            }else{
                for(int i=0;i<45;i++)run.step(c);
                near(guard.y,0);
                near(guard.fallSpeed,0);
                check(guard.landing>0 && guard.stun>0,"Interrupted guard did not touch down");
                for(int i=0;i<20;i++)run.step(c);
                near(guard.landing,0);
            }
        }
    }

    private static void bridge() {
        Run r=cross();
        Maze m=r.maze;
        Runner p=r.player;
        float x=center(3),z=center(3);
        near(m.cast(x,1,z,0,1,0,12),UNDER-1);
        near(m.cast(x,1,z,0,-1,0,12),1);
        near(m.cast(x,DECK+3,z,0,-1,0,12),3);
        for(float y:new float[]{.8f,1.95f})
            check(m.visible(x,y,center(1),x,y,center(5)),"Blocked underpass");
        check(!m.visible(x,1,z,x,DECK+1,z),"Transparent deck");
        check(!m.visible(x,1,z,center(4),1,z),"Walkway has no foundation");
        check(m.visible(center(1),DECK+1,z,center(5),DECK+1,z),"Bridge is not open above");
        Navigation nav=r.nav;
        nav.update(x,0,z);
        check(nav.steps(m.exit)==Integer.MAX_VALUE && nav.steps(m.seals.get(0))==2,"Floor path leaked up");
        nav.update(x,DECK,z);
        check(nav.steps(m.exit)==2 && nav.steps(m.seals.get(0))==2,"Deck cannot reach both paths");
        Navigation chase=new Navigation(m,true);
        chase.update(x,0,z);
        check(chase.steps(m.exit)==4,"Hunter cannot drop down");
        chase.update(x,DECK,z);
        check(chase.steps(m.seals.get(0))==Integer.MAX_VALUE,"Hunter can climb solid wall");

        Commands c=new Commands();
        c.forward=1;
        for(int i=0;i<185 && r.count==0;i++){
            r.step(c);
            near(p.y,0);
        }
        check(r.open(),"Cannot run under the bridge");

        for(int floor=0;floor<2;floor++){
            r=cross();p=r.player;
            p.x=x;p.z=z;p.y=floor*DECK;
            c.clear();
            c.jump=true;
            float apex=p.y;
            for(int i=0;i<106;i++){
                r.step(c);
                apex=max(apex,p.y);
                check(p.y>=floor*DECK && (floor>0 || p.y+p.height()<=UNDER+.002f),"Jump crossed the deck");
            }
            check(p.grounded,"Jump never landed");
            near(p.y,floor*DECK);
            if(floor==0)near(apex,UNDER-p.height());
            else check(apex>DECK+1.5f,"Jump above bridge clamped");
        }

        r=cross();
        Armory a=r.chainMoves.weapons;
        r.player.y=DECK;
        Weapon k=DepthChecks.equip(r,Weapon.Kind.KNIFE);
        p=r.player;
        p.x=x;p.z=z;p.y=DECK;
        check(a.hurl(),"Cannot throw from bridge");
        k.x=x;k.y=DECK+1;k.z=z;
        k.vx=k.vz=0;k.vy=-19;
        p.y=0;
        c.clear();
        c.fire=true;
        for(int i=0;i<99;i++)r.step(c);
        check(k.place()==Weapon.Place.GROUND && a.empty(),"Cross-floor pickup");
        near(k.y,DECK+.24f);
        p.y=DECK;
        a.collect();
        check(a.hand()==k,"Knife on deck is unreachable");
    }

    private static void ramps() {
        String[] plane={".....",".....",".....",".....","....."};
        for(char d:"nesw".toCharArray()){
            int dx=d=='e'?1:d=='w'?-1:0, dz=d=='s'?1:d=='n'?-1:0;
            int col=2-dx,row=2-dz;
            String[] heights=plane.clone();
            for(int i=0;i<3;i++){
                int z=row+dz*i,x=col+dx*i;
                char h=i==0?d:i==1?Character.toUpperCase(d):'X';
                heights[z]=heights[z].substring(0,x)+h+heights[z].substring(x+1);
            }
            Terrain t=new Terrain(plane,heights);
            float x=center(col)-dx*2,z=center(row)-dz*2;
            for(int i=0;i<=80;i++){
                float s=i*.1f;
                int cell=min(i/40,1);
                near(t.topAt(col+cell*dx,row+cell*dz,x+s*dx,z+s*dz),s*DECK/8);
            }
            near(t.ray(col,row,x,RISE*.5f,z,dx,0,dz,0,4,'.'),2);
            near(t.ray(col,row,x+dx,5,z+dz,0,-1,0,0,8,'.'),5-RISE/4);
        }

        Run r=DepthChecks.room("########","#@...SE#","########","---","########","#.eEXXX#","########");
        Runner p=r.player;
        p.look((float)PI/2,-p.pitch);
        Commands c=new Commands();
        c.forward=1;
        for(int side:new int[]{1,-1}){
            for(int i=0;i<137;i++){
                float before=p.y;
                r.step(c);
                check(p.grounded && (p.y-before)*side>=-.0001f && abs(p.y-before)<.09f,"Stair snag");
            }
            near(p.y,side==1?DECK:0);
            p.look((float)PI,0);
        }
    }

    public static void verify() {
        bridge();
        ledge();
        ramps();
        System.out.println("Both bridge decks, one-way drops, ceilings, projectiles and four ramp axes passed.");
    }

    public static void main(String[] args){verify();}
}
