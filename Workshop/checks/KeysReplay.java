package bell;

import bell.game.*;
import bell.workshop.*;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Gdx;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import static com.badlogic.gdx.Input.Keys.*;

/** Cross-check a full recording using release Controls and DashBuffer. */
public final class KeysReplay {
    private int held,pressed;
    private final Options defaults=new Options();
    private final float sensitivity=defaults.radiansPerPixel();
    private static final int[] CODE={W,A,S,D,SHIFT_LEFT,F,G,E};
    private static int bit(int code) {
        for(int i=0;i<CODE.length;i++)if(CODE[i]==code)return 1<<i;
        return 0;
    }
    private Input keyboard() {
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (proxy,m,a)->switch(m.getName()){
                case "isKeyPressed" -> (held&bit((int)a[0]))!=0;
                case "isKeyJustPressed" -> (pressed&bit((int)a[0]))!=0;
                case "isButtonPressed","isButtonJustPressed" -> false;
                default -> throw new AssertionError(m.getName());
            });
    }
    private static int mask(Commands c){
        return (c.forward>0?1:c.forward<0?4:0)|(c.strafe>0?8:c.strafe<0?2:0)
                |(c.heldShift?16:0)|(c.fire?32:0)|(c.heldRight?64:0)|(c.transform?128:0);
    }
    private static void save(Path out,String file,String text)throws Exception {
        Files.writeString(out.resolve(file),text,StandardOpenOption.CREATE_NEW);
    }
    private String verify(int slot,long seed,Path out)throws Exception{
        String source=MazeMaker.create(slot,seed);
        var auto=AutoRoute.tryPlan(slot,source);
        if(auto==null)throw new AssertionError(slot+" / "+seed);
        Stage stage=Stage.values()[slot];
        Run driver=new Run(stage,new Maze(source));
        Run viewer=new Run(stage,new Maze(source));
        Commands instruction=new Commands(),recorded=new Commands();
        WorkshopPilot pilot=new WorkshopPilot(driver);
        var physical=new Session(new Run(stage,new Maze(source)));
        held=pressed=0;
        var control=new Controls(defaults.keys);
        control.resetActions(true);
        var buffer=new DashBuffer();
        int frames=0,downs=0;
        float turn=0;
        StringBuilder data=new StringBuilder("frame,dx,dy,W,A,S,D,shift,F,G,E\n");
        StringBuilder events=new StringBuilder("tick,seconds,kind,x,y,z\n");
        StringBuilder path=new StringBuilder("tick,x,y,z,yaw,pitch,speed,hearts\n");
        for(int i=0;i<auto.ticks();i++){
            pilot.drive(instruction);
            auto.apply(viewer,recorded);
            if((i&1)==0) {
                int dx=pilot.mouseX(),dy=pilot.mouseY(), keys=mask(instruction);
                pressed=keys&~held;held=keys;
                if(out!=null){
                    data.append(frames).append(',').append(dx).append(',').append(dy);
                    for(int b=0;b<CODE.length;b++)data.append(',').append((keys>>b)&1);
                    data.append('\n');
                }
                frames++;
                downs+=Integer.bitCount(pressed);
                turn=Math.max(turn,(float)Math.toDegrees(Math.hypot(dx,dy)*sensitivity*60));
                physical.player.look(dx*sensitivity,-dy*sensitivity);
                control.read(physical,defaults,1/60f);
            }
            int t=i+1;
            driver.step(instruction);
            viewer.step(recorded);
            buffer.before(physical,control.input);
            physical.step(control.input);
            buffer.after(physical);
            control.consumed();
            for(var r:List.of(driver,viewer)){
                Runner p=r.player,q=physical.player;
                if(p.x!=q.x||p.y!=q.y||p.z!=q.z||p.yaw!=q.yaw||p.pitch!=q.pitch||p.speed!=q.speed
                    ||p.hearts!=q.hearts||p.charge!=q.charge||p.demon!=q.demon||p.vx!=q.vx||p.vy!=q.vy||p.vz!=q.vz
                    ||r.ticks!=t||physical.bell.ticks!=t||r.state!=physical.state()||!r.events.equals(physical.events))
                    throw new AssertionError(slot+" seed "+seed+" tick "+t);
            }
            if(out!=null){
                Runner p=physical.player;
                path.append(t).append(',').append(p.x).append(',').append(p.y).append(',').append(p.z)
                    .append(',').append(p.yaw).append(',').append(p.pitch).append(',').append(p.speed)
                    .append(',').append(p.hearts).append('\n');
                for(var e:driver.events)events.append(t).append(',').append(driver.time()).append(',').append(e.kind())
                        .append(',').append(e.x()).append(',').append(e.y()).append(',').append(e.z()).append('\n');
            }
            driver.events.clear();
            viewer.events.clear();
            physical.events.clear();
        }
        if(!physical.trace.points.equals(auto.trace().points)||!physical.trace.splits.equals(auto.trace().splits)
                ||physical.state()!=Run.State.CLEARED)throw new AssertionError("trace "+slot+" / "+seed);
        if(out!=null) {
            String key="0"+(slot+1);
            save(out,key+".txt",source);
            save(out,key+"-keys.csv",data.toString());
            save(out,key+"-events.csv",events.toString());
            save(out,key+"-positions.csv",path.toString());
        }
        return String.format(Locale.ROOT,"%d,%d,%d,%d,%.3f,%d,%d,%d,%d,%d,%d,%d,%d,%d,%.3f\n",slot,seed,frames,driver.ticks,driver.time(),driver.count,driver.maze.revision,driver.grapples,driver.shots,driver.dashes,driver.changes,driver.kills,driver.hitsTaken,downs,turn);
    }
    public static void main(String...args)throws Exception{
        KeysReplay test=new KeysReplay();
        Input original=Gdx.input;
        Gdx.input=test.keyboard();
        Path out=Files.createDirectory(Path.of(args[0]));
        StringBuilder summary=new StringBuilder("slot,seed,frames,ticks,seconds,seals,doors,hooks,shots,dashes,changes,kills,hits,downs,peak_degrees_per_second\n");
        try{
            for(int i=0;i<6;i++) summary.append(test.verify(i,WorkshopPilot.seed(i),out));
            System.out.print(summary);
            save(out,"summary.csv",summary.toString());
            if(args.length==2) {
                int n=Integer.parseInt(args[1]);
                for(int i=0;i<6;i++){
                    for(int seed=0;seed<n;seed++)test.verify(i,seed,null);
                    System.out.println("Checked slot "+i+" across "+n+" seeds");
                }
            }
        }finally{Gdx.input=original;}
    }
}
