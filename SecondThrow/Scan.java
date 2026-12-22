package bell.whiteout;
import bell.game.*;
import static java.lang.Math.*;

class Scan{
 static java.util.function.BiConsumer<Whiteout,Boolean> verify;
 record Result(int vault,int stop,int throwAt,int hitAt,int catchAt,int hp,int lo,int hi,int gold,boolean endGold,boolean visible,float z,boolean aligned,int damage){}
 static Result simulate(int offset,int gap,int turnDelay,int turnTicks,int fireDelay,float yaw0,float pitch0,boolean keepRunning){
  Whiteout g=new Whiteout(0);
  Runner p=g.player;
  p.look(yaw0,pitch0);
  Magnet m=g.magnet;
  Swarm.Drone d=g.swarm.drones.get(1);
  Commands c=new Commands();
  int vault=0, stop=900, shot=0, hit=0,caught=0, lo=0,hi=0,gold=0,hp=0;
  boolean endGold=false,visible=false,aligned=false;
  float z=0;
  for(int n=1;n<=570;n++){
   if(vault>0 && n>stop+turnDelay && n<=stop+turnDelay+turnTicks)p.look(-2.75f/120,0);
   c.forward=(n>max(-gap,0) && (n<=stop||keepRunning))?1:0;
   c.grapple=n==1+max(gap,0)||n==shot;
   if(n==shot){
    endGold=m.mode!=0 && m.toss<=0 && m.sight(true)==d; visible=m.visible(d);z=p.z;
   }
   g.advance(c);
   if(g.movement.vaults==1 && vault==0){vault=n; stop=n+offset; shot=stop+turnDelay+turnTicks+fireDelay+1;}
   if(n<shot && n>stop && m.mode!=0 && m.sight(true)==d){gold++;if(lo==0)lo=n;hi=n;}
   if(n==shot-1){
    aligned=m.mode!=0 && m.toss<=0 && m.sight(true)==d;
    if(verify!=null)verify.accept(g,aligned);
   }
   if(!d.alive() && hit==0)hit=n;
   if(m.catches==2||g.ended()||n>=shot+120 && shot>0){
    if(m.catches==2)caught=n;
    hp=p.hearts;break;
   }
   g.events.clear();
  }
  return new Result(vault,stop,shot,hit,caught,hp,lo,hi,gold,endGold,visible,z,aligned,g.swarm.hitsTaken);
 }
 public static void main(String[] args){
  System.out.print(" W   z    Turn frame count\n");
  System.out.print(" lag (m)  ");
  for(int turn=20;turn<=54;turn++)System.out.printf("%d",turn%10);
  System.out.println("    Details at 36");
  boolean keep=args.length>0;
  for(int off=0;off<=92;off+=2){
   String result="";
   Result centre=null;
   for(int turn=20;turn<=54;turn++){
    var r=simulate(off,0,0,turn,24,0,0,keep);
    if(turn==36)centre=r;
    result+=r.catchAt>0&&r.hitAt>0&&r.aligned?(r.hp==3?"*":"!"):r.aligned?"x":r.hitAt!=0?"+":r.visible?".":" ";
   }
   System.out.printf("%03d %5.2f  %s   %3d, %3d, %3d%n",off,centre.z,result,centre.throwAt,centre.hitAt,centre.catchAt);
  }
 }
}
