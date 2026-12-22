package bell;

import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

import static bell.Session.*;

/** A shot keeps the original course, full keyboard intervals and an exact 60 Hz edit. */
final class KeyRun {
    enum Key { W,A,S,D,SPACE,Q,E,F,G,LEFT,RIGHT;
        final int flag=1<<ordinal();
        boolean in(int bits){return (bits&flag)!=0;}
        static int mask(String held){
            if(held.equals("-"))return 0;
            int bits=0;
            for(String token:held.split("\\+"))bits|=valueOf(token).flag;
            return bits;
        }
    }
    static final int INTRO=90;
    static final int[] ORDER={SNOW,PORT,BELL,SNOW};
    static final int[] END={1740,3060,5280,6000}; // 29, 51, 88, 100 seconds
    static final int[] TICKS={3271,1988,1995};
    static final int[] HOLD={164,120,104};
    final int id,mode,offset,length,playFrames;
    final Tape tape;
    final Tape.InputTrack inputs;
    final int[] held,time;
    final String[] names;
    final int[] pressedAt=new int[Key.values().length];
    final Commands input=new Commands();
    final Tape.Player replay;
    int transforms,thrown,reset,grabbed;
    int count,done;
    String grade;

    static void require(boolean pass,String message){
        if(!pass)throw new IllegalStateException(message);
    }
    private boolean half(int f){
        if(id==3)return false;
        return switch(mode){
            case SNOW -> f<80 || f>=90 && f<200 || f>=292 && f<400 || f>=626 && f<739 || f>=789 && f<914;
            case PORT -> f>=112 && f<176 || f>=288 && f<352;
            default -> f<28 || f>=480 && f<554 || f>=759 && f<882 || f>=1465 && f<1570;
        };
    }
    KeyRun(Path folder,int id)throws IOException{
        this.id=id;
        mode=ORDER[id];
        offset=id==0?0:END[id-1];
        length=END[id]-offset;
        String course=(mode+1)+"-1"+(id==3?"-s":"");
        String file=course+(id==3?"":"-easy");
        tape=RaceExchange.read(folder.resolve("Keys/"+file+".ctape")).tape();
        require(tape.mode()==mode && tape.index()==0 && tape.state()==Run.State.CLEARED &&
                tape.ticks()==(id==3?1057:TICKS[mode]),"Wrong recording "+course);
        inputs=tape.inputs();
        replay=tape.player();
        held=new int[tape.ticks()+1];
        names=new String[held.length];
        names[0]="-";
        var table=Files.readAllLines(folder.resolve("Make/inputs/"+course+".csv"));
        int at=1;
        for(int i=1;i<table.size();i++){
            String[] interval=table.get(i).split(",");
            int to=Integer.parseInt(interval[1]);
            require(Integer.parseInt(interval[0])==at && to>=at,"Input gap");
            for(;at<=to;at++){
                held[at]=Key.mask(interval[2]);
                names[at]=interval[2];
            }
        }
        require(at==held.length,"Unknown final key");
        Arrays.fill(pressedAt,-1000);
        time=new int[length];
        int t=0,k=INTRO;
        while(t<tape.ticks()){
            t=Math.min(tape.ticks(),t+(half(t/2)?1:2));
            time[k++]=t;
        }
        require(k==length-(id==3?101:HOLD[mode]),"Edit duration "+course+" "+k);
        playFrames=k-INTRO;
        while(k<length)time[k++]=t;
    }
    private void checkPress(int tick){
        int bits=held[tick],down=bits & ~held[tick-1];
        inputs.read(tick,input);
        int axis=(Key.W.in(bits)?1:0)-(Key.S.in(bits)?1:0);
        int side=(Key.D.in(bits)?1:0)-(Key.A.in(bits)?1:0);
        if(input.forward!=axis || input.strafe!=side || input.fire!=Key.F.in(bits) ||
            input.heldRight!=Key.G.in(bits) || input.grapple!=Key.G.in(down) ||
            input.turn!=Key.Q.in(down) || input.transform!=Key.E.in(down) ||
            input.heldJump!=Key.SPACE.in(bits) || input.jump!=Key.SPACE.in(down) ||
            input.dash || input.slide) {
            throw new IllegalStateException("Input mismatch in "+mode+" tick "+tick+" "+names[tick]);
        }
    }
    int forFrame(int local){return local<INTRO || local>=INTRO+playFrames ? 0:held[time[local]];}
    int advance(int local){return local==0?0:time[local]-time[local-1];}
    void playStep(int local){
        int t=replay.tickNumber()+1;
        checkPress(t);
        var game=replay.session();
        float yaw=game.player.yaw,pitch=game.player.pitch;
        require(replay.step() && replay.valid(),"Playback diverged at "+t);
        int down=held[t]&~held[t-1];
        for(Key key:Key.values())if(key.in(down))pressedAt[key.ordinal()]=local;
        double delta=game.player.yaw-yaw;
        // Steering is applied on the first of two physics ticks per snow frame.
        // In the port only the game's E reset is allowed to change the heading.
        if(mode==SNOW){
            double expected=(Key.RIGHT.in(held[t])?1:Key.LEFT.in(held[t])?-1:0)*((t&1)==1?2.75/60:0)
                    +(Key.Q.in(down)?Math.PI:0);
            require(Math.abs(Math.IEEEremainder(delta-expected,Math.PI*2))<.00002,"Heading at "+t);
        }else if(mode==BELL||!Key.E.in(down)){
            require(Math.abs(delta)<1e-6 && game.player.pitch==pitch,"Unexpected turn at "+t);
        }
        if(mode!=PORT)require(Math.abs(game.player.pitch)<1e-6,"Level aim");
        for(Cue cue:game.events){
            switch(cue.kind()){
                case GRAPPLE -> { if(mode!=PORT)thrown++; }
                case BOOST -> { if(mode==SNOW)grabbed++; }
                case LOCKED -> {if(mode==PORT)reset++;}
                case SEAL,BREAK -> {count++;done=local;}
                case WIN -> {if(mode==PORT){count++;done=local;}}
                case DEMON -> transforms++;
                default -> {}
            }
        }
    }
    void verify(){
        Session game=replay.session();
        require(replay.finished() && replay.valid() && game.state()==Run.State.CLEARED &&
                game.time()==tape.duration() && replay.tickNumber()==tape.ticks(),"Not a valid clear");
        require(count==new int[]{3,5,6}[mode],"Count "+count);
        if(mode==SNOW)require(thrown==5 && grabbed==5,"Unmatched catches");
        if(mode==BELL)require(thrown==2 && transforms==1 && game.bell.hitsTaken==0,"Maze actions");
        if(mode==PORT){
            var port=(bell.breakline.Breakline)game.other;
            require(reset==5 && port.resets==5 && port.falls==0,"Resets");
        }
        grade=game.grade(game.time());
        System.out.printf(Locale.ROOT,"%d-1 = %d ticks / %.3f / %s, %d gameplay frames, %d total%n",
            mode+1,tape.ticks(),game.time(),grade,playFrames,length);
    }
    public static void main(String[] args)throws IOException{
        for(int i=0;i<ORDER.length;i++){
            var shot=new KeyRun(Path.of(args[0]),i);
            for(int f=0;f<shot.length;f++){
                while(shot.replay.tickNumber()<shot.time[f])shot.playStep(f);
            }
            shot.verify();
        }
    }
}
