package bell;

import bell.breakline.Breakline;
import bell.game.Commands;
import bell.game.Run;
import bell.game.Runner;
import bell.whiteout.Whiteout;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.lang.reflect.Proxy;
import java.util.Arrays;

import static com.badlogic.gdx.Input.Keys.*;

/** Virtual keys only. No display, cursor, user profile or installed recordings needed. */
public final class TwinKeysChecks {
    private static final int[] HZ={30,60,120,144,165,240,360};
    private final boolean[] held=new boolean[MAX_KEYCODE+1], old=new boolean[MAX_KEYCODE+1];
    private int mouse=-1,lastMouse=-1;
    private final Session[] lanes=new Session[2];
    private final Tape.Recorder[] rec=new Tape.Recorder[2];
    private TwinKeys input;
    private int pairedTicks,finishes;

    private Input virtualInput() {
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (proxy,method,args)->switch(method.getName()) {
                    case "isKeyPressed" -> held[(int)args[0]];
                    case "isKeyJustPressed" -> held[(int)args[0]] && !old[(int)args[0]];
                    case "isButtonPressed" -> mouse==(int)args[0];
                    case "isButtonJustPressed" -> mouse==(int)args[0] && mouse!=lastMouse;
                    default -> throw new AssertionError("Unexpected device access "+method.getName());
                });
    }

    private void frame(int... keys) {
        System.arraycopy(held,0,old,0,held.length);
        Arrays.fill(held,false);
        for(int key:keys)held[key]=true;
        lastMouse=mouse;
        mouse=-1;
    }

    private static void check(boolean ok,String label) {
        if(!ok)throw new AssertionError(label);
    }

    private void start(int mode,int course) {
        frame();
        input=new TwinKeys(new Options(),false);
        input.capture(true); // Shared keyboard must never touch the mouse.
        input.reset();
        for(int side=0;side<2;side++) {
            lanes[side]=Catalog.start(mode,course);
            rec[side]=new Tape.Recorder();
        }
    }

    private void poll(int... keys) {
        frame(keys);
        input.poll(lanes[0],lanes[1],1f/360);
    }

    private Commands get(int side) {
        return input.before(side,lanes[side]);
    }

    private void consume(int side,Commands c) {
        Session s=lanes[side];
        rec[side].capture(s,c);
        s.step(c);
        input.after(side,s);
        s.events.clear();
    }

    private void pair() {
        consume(0,get(0));
        consume(1,get(1));
        Runner a=lanes[0].player,b=lanes[1].player;
        check(a.yaw==b.yaw && a.pitch==b.pitch && a.x==b.x && a.y==b.y && a.z==b.z,
                "Identical gestures diverged");
        pairedTicks++;
    }

    private void finish(int mode,int course) {
        byte[] first=null;
        for(int side=0;side<2;side++) {
            Session game=lanes[side];
            check(game.state()==Run.State.CLEARED,"Unfinished "+mode+"/"+course+" "+game.time());
            Tape tape=rec[side].finish(game);
            check(tape!=null,"No recording");
            Tape.Player player=tape.player();
            player.seek(tape.duration());
            check(player.finished() && player.valid() && player.session().state()==Run.State.CLEARED,
                    "Recording failed verification");
            if(first==null)first=tape.encoded();
            else check(Arrays.equals(first,tape.encoded()),"Different recordings for matching keys");
            finishes++;
        }
    }

    private void focusAndGrid() {
        start(Session.SNOW,0);
        frame(ENTER);
        input.reset();
        input.prepare(lanes[0],lanes[1],1f/60);
        poll(ENTER);
        check(!get(1).active(),"Menu enter threw");
        poll(ENTER,APOSTROPHE);
        check(get(1).grapple,"Alternate binding blocked");
        input.lostFocus();
        poll(ENTER,APOSTROPHE);
        check(!get(1).active(),"Refocus threw");
        poll();
        poll(W,I,PERIOD,ENTER,SHIFT_LEFT);
        Commands a=get(0),b=get(1);
        check(a.forward==1 && a.dash && !a.fire && !a.grapple,"P1 leaked");
        check(b.forward==1 && !b.dash && b.fire && b.grapple,"P2 aliases");
        input.lostFocus();
        poll(W,I,PERIOD,ENTER,SHIFT_LEFT);
        check(!get(0).active() && !get(1).active(),"Lost focus actions");

        start(Session.BELL,0);
        frame(F,G,SEMICOLON,APOSTROPHE,A,L);
        input.prepare(lanes[0],lanes[1],.1f);
        check(lanes[0].player.yaw<0 && lanes[1].player.yaw>0,"Countdown look");
        frame(W,I,SPACE,COMMA);
        input.prepare(lanes[0],lanes[1],.1f);
        poll(W,I,SPACE,COMMA);
        for(int i=0;i<2;i++) {
            Commands c=get(i);
            check(c.forward==1 && c.jump && c.heldJump && !c.fire && !c.grapple,"Held grid start");
            check(lanes[i].time()==0,"Grid started clock");
            consume(i,c);
            c=get(i);
            check(!c.jump && c.heldJump,"Key repeat");
        }
        start(Session.PORT,0);
        Commands previous=new Commands();
        previous.heldJump=true;
        previous.forward=1;
        input=new TwinKeys(new Options(),false,previous);
        input.reset();
        frame(W,SPACE,I,COMMA);
        input.prepare(lanes[0],lanes[1],.1f);
        poll(W,SPACE,I,COMMA);
        for(int i=0;i<2;i++){
            Commands c=get(i);
            check(!c.jump&&c.heldJump,"A continued hold injected an extra jump");
            consume(i,c);
        }
        poll();
        for(int i=0;i<2;i++)consume(i,get(i));
        poll(SPACE);
        check(get(0).jump&&!get(1).jump,"A new tap after a hold must work independently");
        frame();
        input.reset();
        frame(W,SPACE,SHIFT_LEFT,K,COMMA);
        input.prepare(lanes[0],lanes[1],.1f);
        poll(W,SPACE,SHIFT_LEFT,K,COMMA);
        check(get(0).jump&&get(0).dash&&get(1).jump,"Changed movement must preserve new taps");
    }

    private void taps() {
        start(Session.SNOW,0);
        poll(W,Z,F,SHIFT_LEFT,I,M,APOSTROPHE,SHIFT_RIGHT);
        poll(S,X,G,K,N,SEMICOLON);
        poll();
        Commands left=get(0),right=get(1);
        check(left.fire && !left.grapple && left.dash && left.forward==1 && left.strafe==-1,
                "First tap direction");
        check(!right.fire && right.grapple && right.dash && right.forward==1 && right.strafe==1,
                "Independent direction");
        consume(0,left);
        consume(1,right);
        left=get(0);
        right=get(1);
        check(left.grapple && !left.fire && !left.dash && left.forward==0,"Second tap");
        check(!right.grapple && right.fire && !right.dash && right.strafe==0,"Opposite order");
        consume(0,left);
        consume(1,right);
        check(!get(0).active() && !get(1).active(),"Stale tap");
        poll(DOWN,T,C,SLASH,U,Q,O,E);
        left=get(0);
        right=get(1);
        check(left.turn && left.slide && left.transform && lanes[0].player.pitch>0,"P1 pitch and ability");
        check(right.turn && right.slide && right.transform && lanes[1].player.pitch<0,"P2 pitch and ability");
    }

    private void solo() {
        start(Session.SNOW,0);
        input=new TwinKeys(new Options(),true);
        lanes[1]=null;
        frame();
        mouse=Input.Buttons.LEFT;
        input.reset();
        input.prepare(lanes[0],null,.1f);
        frame(W);
        mouse=Input.Buttons.LEFT;
        input.poll(lanes[0],null,1f/360);
        Commands c=get(0);
        check(!c.fire && c.forward==1 && get(1)==null,"Solo menu or passive lane");
        consume(0,c);
        poll();
        frame();
        mouse=Input.Buttons.LEFT;
        input.poll(lanes[0],null,1f/360);
        poll(RIGHT);
        float latest=lanes[0].player.yaw;
        c=get(0);
        check(c.fire && latest>0 && lanes[0].player.yaw==0,"Subtick aim changed");
        consume(0,c);
        check(lanes[0].player.yaw==latest,"Pointer delta lost after trigger");
        input.lostFocus();
        frame();
        mouse=Input.Buttons.RIGHT;
        input.poll(lanes[0],null,1f/360);
        check(!get(0).active(),"Refocus click");
        poll();
        frame(W,SPACE,G,SHIFT_LEFT);
        input.prepare(lanes[0],null,.1f);
        poll(W,SPACE,G,SHIFT_LEFT);
        c=get(0);
        check(c.forward==1 && c.jump && c.dash && c.grapple && !c.fire,"Solo held start");
    }

    /** Check a held throw, including the frame that straddles the starting gun.
     * Both the keyboard and the mouse should fire once and catch the next tool. */
    private void launch(int fps,boolean single,boolean button) {
        start(Session.SNOW,0);
        if(single) {
            lanes[1]=null;
            input=new TwinKeys(new Options(),true);
            input.reset();
        }
        int[] chord=single?(button?new int[]{W}:new int[]{W,G}):new int[]{W,G,I,ENTER};
        int credit=0,steps=0;
        for(int f=-fps/2;f<fps;f++) {
            frame(chord);
            if(button)mouse=Input.Buttons.RIGHT;
            if(f<=0)input.prepare(lanes[0],lanes[1],(f<0?1f:.5f)/fps);
            if(f<0)continue;
            input.poll(lanes[0],lanes[1],(f>0?1f:.5f)/fps);
            credit+=f>0?Run.HZ:Run.HZ/2;
            while(credit>=fps) {
                for(int side=0;side<(single?1:2);side++) {
                    Commands c=get(side);
                    check(c.forward==1 && c.grapple==(steps==0) && c.heldRight && !c.fire,
                            "Grid opening changed");
                    consume(side,c);
                }
                credit-=fps;
                steps++;
            }
        }
        for(Session lane:lanes)if(lane!=null) {
            Whiteout snow=(Whiteout)lane.other;
            check(snow.count()==1 && snow.tool()!=0,"Opening catch failed");
        }
    }

    private void gates(int course,int fps) {
        start(Session.PORT,course);
        Breakline run=(Breakline)lanes[0].other;
        int seen=0,pulse=-1,credit=0;
        frame(W,SPACE,I,COMMA);
        input.prepare(lanes[0],lanes[1],1f/fps);
        for(int f=0;f<fps*70 && !run.ended();f++) {
            if(run.gates!=seen) {
                seen=run.gates;
                pulse=f+fps/5;
            }
            if(f==pulse)frame(W,SPACE,E,I,COMMA,O);
            else frame(W,SPACE,I,COMMA);
            input.poll(lanes[0],lanes[1],1f/fps);
            credit+=Run.HZ;
            while(credit>=fps && !run.ended()) {
                pair();
                credit-=fps;
            }
        }
        check(run.falls==0 && run.resets==run.gateCount()-1,"Gate reset timing");
        finish(Session.PORT,course);
    }

    /** Use the same key changes as the classroom routes, including full turns
     * at 2.75 rad/s. Each entry gives the first physics tick of a new hold. */
    private void opening(int mode,String script,int ticks) {
        start(mode,0);
        String[] moves=script.split(" ");
        String codes="WSADZXFGQEH";
        int[] p1={W,S,A,D,Z,X,F,G,Q,E,SPACE};
        int[] p2={I,K,J,L,N,M,SEMICOLON,APOSTROPHE,U,O,COMMA};
        int tick=0;
        for(int i=0;i<moves.length;i+=2) {
            check(tick+1==Integer.parseInt(moves[i]),"Start of key hold");
            int end=i+2<moves.length?Integer.parseInt(moves[i+2])-1:ticks;
            String keys=moves[i+1].replace("-","");
            while(tick<end) {
                frame();
                for(int j=0;j<keys.length();j++) {
                    int k=codes.indexOf(keys.charAt(j));
                    held[p1[k]]=held[p2[k]]=true;
                }
                input.poll(lanes[0],lanes[1],Run.STEP);
                pair();
                tick++;
            }
        }
        Session s=lanes[0];
        if(mode==Session.BELL)
            check(s.bell.grapples==2 && s.bell.changes==1 && s.bell.hitsTaken==0,"Bell sequence");
        else check(((Whiteout)s.other).count()==5 && s.player.hearts==3,"Five throws");
        finish(mode,0);
    }

    private void run() {
        focusAndGrid();
        taps();
        solo();
        for(int fps:HZ) {
            launch(fps,false,false);
            launch(fps,true,false);
            launch(fps,true,true);
            for(int course=0;course<6;course++)gates(course,fps);
        }
        opening(Session.BELL,"1 FG 41 W 285 - 293 Z 481 - 489 S 611 - 619 Z 991 - 999 G 1109 - 1117 X "+
                "1603 XE 1604 X 1629 XH 1669 X 2119 - 2127 W 2207 - 2215 Z 2465 - 2473 W 2605 - "+
                "2613 Z 2793 - 2801 W 2981 - 2989 Z 3029 SZ",3271);
        opening(Session.SNOW,"1 WG 133 - 157 A 193 - 237 G 249 - 297 W 483 D 519 - 555 G 567 - "+
                "611 W 851 D 880 W 1014 - 1032 D 1074 - 1098 G 1110 - 1206 W 1302 - 1322 D "+
                "1358 G 1370 - 1480 A 1608 W",1677);
        System.out.println("TwinKeys OK, "+finishes+" verified finishes, "+pairedTicks+
                " mirrored steps, 30/60/120/144/165/240/360 Hz, countdown, taps and focus");
    }

    public static void main(String[] args) {
        TwinKeysChecks checks=new TwinKeysChecks();
        Input original=Gdx.input;
        try {
            Gdx.input=checks.virtualInput();
            checks.run();
        } finally { Gdx.input=original; }
    }
}
