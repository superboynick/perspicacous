package bell;

import bell.game.*;
import bell.workshop.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import static com.badlogic.gdx.Input.Keys.*;
import static java.lang.Math.*;

/** Four independent examples, through the distributed controls and race simulation. */
public class Runners {
    static final int[] codes={W,A,S,D,F,G,C,SHIFT_LEFT,Input.Keys.E,SPACE};
    static final int shoot=16, hook=32, crouch=64, dash=128, change=256;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private final Options options=new Options();
    private final Controls controls=new Controls(options.keys);
    private final DashBuffer buffer=new DashBuffer();
    private final float sensitivity=options.radiansPerPixel();
    private final String source;
    private final int slot;
    private final Session session;
    private final Run run;
    private final Runner p;
    private final MapReplay.Recorder recorder;
    private final StringBuilder keys=new StringBuilder("frame,dx,dy,W,A,S,D,F,G,C,Shift,E,Space\n");
    private final StringBuilder events=new StringBuilder("tick,event,x,y,z,feetX,feetY,feetZ\n");
    private int was,now,lookX,lookY;
    private boolean saveCharge;
    private float maxY;
    private static int bit(int key) {
        for(int i=0;i<codes.length;i++) if (codes[i]==key) return 1<<i;
        return 0;
    }
    private Input fake() {
        return (Input) Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (proxy,m,a)->switch(m.getName()){
                case "isKeyPressed" -> (now&bit((int)a[0]))!=0;
                case "isKeyJustPressed" -> (now&~was&bit((int)a[0]))!=0;
                case "isButtonPressed","isButtonJustPressed" -> false;
                default -> throw new AssertionError(m.getName());
            });
    }
    Runners(int slot, int seed) {
        this.slot=slot;
        source=Closed.edit(slot,seed);
        run=new Run(Stage.values()[slot],new Maze(source));
        session=new Session(run); p=run.player;
        recorder=new MapReplay.Recorder(slot,source);
        Gdx.input=fake();
        controls.resetActions(true);
    }
    String state() {
        return String.format(Locale.ROOT,"%d  %.2f / %.2f / %.2f  speed %.2f %.2f %.2f  facing %.1f %.1f  seals %d / %d  %s",
            run.ticks,p.x,p.y,p.z,p.vx,p.vy,p.vz,toDegrees(p.yaw),toDegrees(p.pitch),
            run.count,run.taken.length,run.state);
    }
    void mark(String note){if(Boolean.getBoolean("verbose")) System.out.println(note+" "+state());}
    private int turn(double delta) {return (int)max(-68,min(68,round(delta*.55/sensitivity)));}
    void turnTo(double yaw,double pitch){
        lookX=turn(IEEEremainder(yaw-p.yaw,2*PI)); lookY=turn(p.pitch-pitch);
        p.look(lookX*sensitivity,-lookY*sensitivity);
    }
    void face(double x,double y,double z) {
        turnTo(atan2(x-p.x,p.z-z),atan2(y-p.eyeY(),hypot(x-p.x,z-p.z)));
    }
    int steering(double x,double z){
        double relative=round(IEEEremainder(atan2(x-p.x,p.z-z)-p.yaw,2*PI)/(PI/4))*(PI/4);
        int f=(int)round(cos(relative)), side=(int)round(sin(relative));
        return (f>0?1:f<0?4:0)|(side>0?8:side<0?2:0);
    }
    void frame(int next) {
        check(!run.ended(),"Already ended "+state());
        was=now; now=next;
        keys.append(run.ticks/2).append(',').append(lookX).append(',').append(lookY);
        for(int b=0;b<codes.length;b++) keys.append(',').append((now>>b)&1);
        keys.append('\n');
        controls.read(session,options,1/60f);
        for(int i=0;i<2 && !run.ended();i++) {
            int prior=run.ticks;
            buffer.before(session,controls.input);
            controls.beforeTick(p,controls.input);
            recorder.capture(run,controls.input);
            session.step(controls.input);
            buffer.after(session);
            controls.consumed();
            maxY=max(maxY,p.y);
            for(Cue cue:run.events) {
                events.append(run.ticks).append(',').append(cue.kind()).append(',').append(cue.x()).append(',').append(cue.y()).append(',').append(cue.z()).append(',').append(p.x).append(',').append(p.y).append(',').append(p.z).append('\n');
                if(cue.kind()==Cue.Kind.SEAL || cue.kind()==Cue.Kind.HURT || cue.kind()==Cue.Kind.GRAPPLE || cue.kind()==Cue.Kind.DASH || cue.kind()==Cue.Kind.SLIDE || cue.kind()==Cue.Kind.BOOST)mark(cue.kind().toString());
            }
            run.events.clear();
            check(prior+1==run.ticks,"Timer frozen");
        }
        lookX=lookY=0;
        check(run.state!=Run.State.LOST,"Fell "+state());
    }
    static double center(double cell){return 4*cell+2;}
    int actions() {
        int value=(run.aim(false)!=null?shoot:0);
        if(p.charge>=1 && !p.powered() && !saveCharge) value|=change;
        return value;
    }
    void move(double col,double row,double radius,int extra) {
        double x=center(col),z=center(row);
        int n=0;
        while(!run.ended() && hypot(x-p.x,z-p.z)>radius){
            if(++n>1100)throw new AssertionError("Cannot reach "+col+" "+row+" with "+state());
            face(x,Aim.SEAL_Y,z);
            int buttons=steering(x,z)|extra|actions();
            if(extra==0 && !saveCharge && p.grounded && hypot(x-p.x,z-p.z)>10.5 &&
               p.dashCooldown<=0 && p.pull<=0 && (buttons&15)==1 && abs(lookX)<3) buttons|=dash;
            if(run.maze.at((int)col,(int)row)=='%')buttons|=shoot;
            frame(buttons);
        }
        mark("Arrived "+col+" "+row);
    }
    void go(double col,double row){move(col,row,1.10,0);}
    void stop(){
        for(int i=0;i<15&&!run.ended();i++) frame(0);
    }
    void snap(double col,double row,double height) {
        for(int i=0;i<34;i++) {
            face(center(col),height,center(row));
            boolean aligned=abs(lookX)+abs(lookY)<=2;
            frame(0);
            if(aligned)return;
        }
    }
    void take(double col,double row) {
        int index=run.maze.seals.indexOf(new Maze.Point((int)col,(int)row));
        for(int i=0;i<55 && !run.taken[index];i++){
            face(center(col),Aim.SEAL_Y,center(row));
            frame(actions());
        }
        check(run.taken[index],"Could not take "+col+" "+row+" "+state());
    }
    void gates() {
        go(13,16);go(17,16);go(22,16);go(22,3);go(4,3);go(4,9);go(9,9);
        stop();snap(9,7,Aim.SEAL_Y);
        move(9,7,1.25,crouch);
        move(9,9,1.15,crouch);
        go(13,9);
    }
    void terraces1() {
        go(14,24); stop();take(15,22);
        go(14,25);go(23,25);go(23,24);go(23,20);go(23,17);go(4,17);go(4,13);go(4,10);
        go(5,10);go(5,3);go(23,3);go(14,3);
    }
    void terraces2() {
        go(14,24);go(9,24);stop();take(9,22);
        go(4,24);go(3,26);go(4,24);go(4,20);go(4,17);go(24,17);go(24,13);go(24,10);
        go(22,10);go(22,3);go(4,3);go(14,3);
    }
    void vault(){
        go(13,16); go(18,16); go(19,15); go(22,16); go(22,3);
        saveCharge=true;
        go(14,3); go(14,6); go(14,3); go(4,3);
        // Cross the west ring at an upward diagonal and keep the rise with a dash.
        go(4,8.50); stop(); snap(4,9,Aim.RING_Y); mark("Ready");
        check(run.aim(true)!=null && run.aim(true).type()==Aim.Type.RING,"No ring "+state());
        frame(hook);
        // Track the opening from above. Fire only while looking into the courtyard,
        // then spend the refreshed dash to leave to the north-east.
        int after=-1;
        for(int i=0;i<210;i++){
            face(center(9),Aim.SEAL_Y,center(14));
            int moves=steering(center(9),center(13));
            int hitting=0;
            if(!run.open() && p.y<10.8 && p.vy<0 && p.x>36 && p.x<40 && p.z>48 && p.z<58 && run.aim(false)!=null) hitting=shoot;
            if(run.open()) {
                if(after<0)after=i;
                moves=steering(center(13),center(11));
                if(i==after+1)moves|=dash;
            }
            frame(moves|(i==3?dash:0)|hitting);
            if((i%10)==0) mark("Fly "+i);
            if(p.grounded)break;
        }
        mark("Landed");
        check(run.open(),"No high shot");
        saveCharge=false;
        go(13,11);go(13,9);
    }
    void report(Path dir,String label) throws Exception {
        check(run.state==Run.State.CLEARED && run.open() && run.hitsTaken==0,"Not a clean run "+state());
        MapReplay tape=recorder.finish(run);
        check(tape!=null,"Recorder mismatch");
        Path target=dir.resolve(label+".mazerun");
        Files.move(tape.export(dir,"Path"),target);
        MapReplay restored=MapReplay.load(target);
        Run finish=restored.seek(restored.ticks());
        check(restored.slot()==slot && source.equals(restored.source()) && finish.ticks==run.ticks &&
            finish.state==run.state && finish.trace.points.equals(run.trace.points) && finish.trace.splits.equals(run.trace.splits),"Roundtrip mismatch");
        Files.writeString(dir.resolve(label+"-keys.csv"),keys,StandardOpenOption.CREATE_NEW);
        Files.writeString(dir.resolve(label+"-events.csv"),events,StandardOpenOption.CREATE_NEW);
        Files.writeString(dir.resolve(label+".maze"),source,StandardOpenOption.CREATE_NEW);
        System.out.printf(Locale.ROOT,"%s %d ticks / %.3f seconds  %d seals / %d hits / %d hooks / %d slides / %.2fm top%n",label,run.ticks,run.time(),run.count,run.hitsTaken,run.grapples,run.slides,maxY);
    }
    public static void main(String...args)throws Exception {
        Path out=Files.createDirectory(Path.of(args[0]));
        Input original=Gdx.input;
        try{
            for(int seed:new int[]{992,373,732,321}){

                int slot=seed==992||seed==321?2:4;
                Runners runner=new Runners(slot,seed);
                switch(seed){
                    case 992->runner.gates();
                    case 373->runner.terraces1();
                    case 732->runner.terraces2();
                    case 321->runner.vault();
                }
                runner.report(out,(slot+1)+"-"+seed);
            }
        }finally{Gdx.input=original;}
    }
}
