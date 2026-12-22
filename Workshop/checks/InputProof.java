package bell;

import bell.game.Run;
import bell.workshop.MapReplay;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import static com.badlogic.gdx.Input.Keys.*;

public final class InputProof {
    private static final int[] CODES={W,A,S,D,F,G,C,SHIFT_LEFT,E,SPACE};
    private final Set<Integer> keys=new HashSet<>(), taps=new HashSet<>();
    private Input controller(){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (p,m,args)->switch(m.getName()){
                    case "isKeyPressed" -> keys.contains((Integer)args[0]);
                    case "isKeyJustPressed" -> taps.contains((Integer)args[0]);
                    case "isButtonPressed","isButtonJustPressed" -> false;
                    default -> throw new AssertionError(m.getName());
                });
    }
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static int number(String[] row,int i){return Integer.parseInt(row[i]);}
    private void verify(Path report,Path inputs,String label,int factor)throws Exception{
        String name=label+"@"+(60*factor);
        Options defaults=new Options();
        MapReplay imported=MapReplay.load(inputs.resolve(label+".mazerun"));
        var slot=new WorkshopMaps(report.resolve(name)).select(imported.slot());
        slot.draft.replace(Files.readString(inputs.resolve(label+".maze")));
        slot.refresh();
        check(slot.open.steps()==-1 && imported.source().equals(slot.source()),"Input / tape map "+name);
        keys.clear(); taps.clear();
        try(WorkshopRace race=new WorkshopRace(defaults)){
            Session run=race.start(slot,WorkshopRace.Mode.SOLO);
            List<String> lines=Files.readAllLines(inputs.resolve(label+"-keys.csv"));
            check(lines.size()==1+(imported.ticks()+1)/2,"Frame count "+name);
            for(int n=1;n<lines.size();n++){
                String[] row=lines.get(n).split(",");
                check(row.length==13 && number(row,0)==n-1 && !run.ended(),"Ordering "+name);
                for(int i=0;i<CODES.length;i++){
                    int state=number(row,3+i);
                    check(state==0||state==1,"Digital axis "+name);
                    if(state==0)keys.remove(CODES[i]);
                    else if(keys.add(CODES[i]))taps.add(CODES[i]);
                }
                int dx=number(row,1),dy=number(row,2);
                check(Math.max(Math.abs(dx),Math.abs(dy))<=68,"Delta "+name);
                run.player.look(dx*defaults.radiansPerPixel(),-dy*defaults.radiansPerPixel());
                for(int update=0;update<factor && !run.ended();update++){
                    race.drive(1./(60*factor),defaults);
                    taps.clear();
                    run.events.clear();
                }
            }
            check(run.state()==Run.State.CLEARED && run.bell.open() && run.bell.hitsTaken==0 &&
                run.bell.ticks==imported.ticks() && imported.trace().points.equals(run.trace.points) &&
                imported.trace().splits.equals(run.trace.splits),"Fresh run "+name);
            race.complete(slot);
            check(race.record && race.persisted && race.completed!=null && slot.best()!=null,"Completion "+name);
            Path raw=race.completed.export(report,"Verified");
            check(Files.mismatch(raw,inputs.resolve(label+".mazerun"))==-1,"Byte reproduction "+name);
            System.out.printf("%s %s %d input frames, %d ticks, same tape%n",name,slot.code(),lines.size()-1,run.bell.ticks);
        }
    }
    public static void main(String...args)throws Exception{
        Path report=Files.createDirectory(Path.of(args[0]));
        Path inputs=Path.of(args[1]);
        InputProof test=new InputProof();
        Input saved=Gdx.input;
        try{
            Gdx.input=test.controller();
            for(String label:List.of("3-321","3-992","5-373","5-732")){
                if(args.length>2){
                    Path reference=Path.of(args[2]);
                    for(String suffix:List.of(".maze",".mazerun","-keys.csv","-events.csv")) {
                        String file=label+suffix;
                        check(Files.mismatch(inputs.resolve(file),reference.resolve(file))==-1,"Reference mismatch "+file);
                    }
                }
                for(int factor:new int[]{1,2,4,6})test.verify(report,inputs,label,factor);
            }
            if(args.length>3)check(Files.mismatch(Path.of(args[2],"alternatives.csv"),Path.of(args[3],"alternatives.csv"))==-1,"Alternative matrix");
        }finally{Gdx.input=saved;}
    }
}
