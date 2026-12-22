package bell.whiteout;
import java.util.*;
public class BridgeGrid {
 public static void main(String[] args){
  System.out.println("offset,gap,turnDelay,turnTicks,fireDelay,yaw,pitch,landmark,fire,hit,catch,hp,visible,locked,align,damage");
  for(int off: new int[]{0,12,24,36,39,42,48,54,60,66})
   for(int gap: new int[]{-18,0,18})
    for(int turnDelay: new int[]{0,30,60})
     for(int turnTicks: new int[]{32,34,36,38,40})
      for(int fireDelay: new int[]{1,18,60,120})
       for(float yaw: new float[]{-.02f,0,.02f})
        for(float pitch: new float[]{-.02f,0,.02f}){
         var r=Scan.simulate(off,gap,turnDelay,turnTicks,fireDelay,yaw,pitch,false);
         System.out.printf("%d,%d,%d,%d,%d,%.2f,%.2f,%d,%d,%d,%d,%d,%b,%b,%b,%d%n",off,gap,turnDelay,turnTicks,fireDelay,yaw,pitch,r.vault(),r.throwAt(),r.hitAt(),r.catchAt(),r.hp(),r.visible(),r.endGold(),r.aligned(),r.damage());
        }
 }
}
