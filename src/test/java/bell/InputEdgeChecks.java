package bell;

import bell.game.Commands;
import bell.game.Run;
import bell.whiteout.Whiteout;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.Set;

import static bell.KeyLayout.Action.*;
import static com.badlogic.gdx.Input.Keys.*;

/** Simulate display polls between physics ticks. No native pointer or
 * graphics calls are permitted, even on a workstation with a display. */
public final class InputEdgeChecks {
    private final Set<Integer> held=new HashSet<>(),pressed=new HashSet<>();
    private boolean left,right,click,secondary;
    private final Options options=new Options();
    private final Controls controls=new Controls(options.keys);
    private final Commands input=controls.input;
    private Session s;

    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);
    }

    private Input virtual(){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (proxy,method,args)->switch(method.getName()){
                    case "isKeyPressed" -> held.contains((Integer)args[0]);
                    case "isKeyJustPressed" -> pressed.contains((Integer)args[0]);
                    case "isButtonPressed" -> (int)args[0]==Input.Buttons.LEFT?left:right;
                    case "isButtonJustPressed" -> (int)args[0]==Input.Buttons.LEFT?click:secondary;
                    default -> throw new AssertionError("Unexpected device call "+method);
                });
    }

    private void start(int mode){
        held.clear();pressed.clear();
        left=right=click=secondary=false;
        options.keys.reset();
        controls.resetActions(false);
        s=Catalog.start(mode,0);
    }

    private void poll(int fps){
        controls.read(s,options,1f/fps);
        pressed.clear();
        click=secondary=false;
    }

    private void step(){controls.beforeTick(s.player,input);s.step(input);controls.consumed();}

    private void sideDash(int mode,int fps,boolean mouse){
        start(mode);
        held.add(D);pressed.add(D);
        if(mouse)right=secondary=true;
        else pressed.add(SHIFT_RIGHT);
        for(int frame=1; ;frame++){
            poll(fps);
            held.clear();right=false;
            int due=frame*Run.HZ/fps;
            if(due==0)continue;
            for(int t=0;t<due;t++)step();
            break;
        }
        check(s.player.vx>25 && Math.abs(s.player.vz)<.01f,
                Catalog.NAMES[mode]+" lost sideways dash at "+fps+" Hz");
        poll(fps);
        check(input.strafe==0 && !input.dash && !input.grapple,"Stale dash direction");
    }

    private void directions(){
        for(int fps:new int[]{30,60,120,144,165,240,360}){
            for(int m=0;m<Catalog.MODES;m++)sideDash(m,fps,false);
            sideDash(Session.PORT,fps,true);
        }
        start(Session.SNOW);
        // Both key releases arrived before the next low-rate poll.
        pressed.add(D);pressed.add(SHIFT_LEFT);
        poll(30);step();
        check(s.player.vx>26 && input.strafe==0,"Tap within one poll");
        start(Session.BELL);
        held.add(A);pressed.add(C);
        poll(240);
        held.clear();held.add(W);poll(240);step();
        check(s.player.vx<-15 && input.forward==1 && input.strafe==0,"Slide overrode later steering");
    }

    private void weapons(){
        for(boolean mouse:new boolean[]{false,true}){
            start(Session.SNOW);
            options.keys.bind(PRIMARY,K);options.keys.bind(SECONDARY,J);
            if(mouse)click=true;else pressed.add(K);
            poll(240);
            if(mouse)secondary=true;else pressed.add(J);
            poll(240);
            check(input.fire && !input.grapple,"Throw erased the earlier shot");
            step();
            Whiteout snow=(Whiteout)s.other;
            check(snow.count()==1 && snow.tool()!=0,"Shot missed first drone");
            poll(240);poll(240);
            check(!input.fire && input.grapple,"Follow-up disappeared");
            step();
            check(snow.tool()==0 && !input.active(),"Did not throw exactly once");
        }
        start(Session.SNOW);
        click=secondary=true;poll(240);step();
        Whiteout snow=(Whiteout)s.other;
        check(snow.count()==0 && snow.tool()==0 && !input.active(),"Simultaneous throw priority");
        start(Session.SNOW);
        secondary=true;poll(360);click=true;poll(360);poll(360);
        check(input.grapple && !input.fire,"Reordered a throw");
        step();
        check(input.fire && !input.grapple,"Lost reverse follow-up during catch-up");
        step();
        check(!input.active(),"Repeated follow-up");
        start(Session.PORT);
        click=true;poll(240);secondary=true;poll(240);step();
        check(s.player.vy>0 && s.player.dash>0,"Separated port jump and dash");
    }

    private void aim(){
        start(Session.SNOW);
        click=true;poll(240); // The next frame already aims somewhere else.
        s.player.look(.4f,-.18f);
        secondary=true;poll(240);step();
        Whiteout snow=(Whiteout)s.other;
        check(snow.count()==1 && s.player.yaw==.4f && s.player.pitch==-.18f,"Late aim changed shot");
        s.player.look(.3f,.29f);
        float yaw=s.player.yaw,pitch=s.player.pitch;
        poll(240);poll(240);
        controls.beforeTick(s.player,input);
        check(s.player.yaw==.4f && s.player.pitch==-.18f && input.grapple,"Lost throw aim");
        s.step(input);controls.consumed();
        check(snow.tool()==0 && s.player.yaw==yaw && s.player.pitch==pitch,"Throw moved the camera");
        start(Session.BELL);
        pressed.add(G);poll(240);
        s.player.look(-.35f,.08f);poll(240);step();
        check(s.bell.grapples==1 && s.player.yaw==-.35f,"Late aim changed grapple");
        start(Session.SNOW);
        click=true;poll(240);
        s.player.look(.25f,0);
        pressed.add(Q);poll(240);step();
        check(Math.abs(s.player.yaw-.25f+Math.PI)<1e-6,"Pending shot swallowed quick turn");
    }

    private void weaponTick(boolean shot,float yaw,float pitch){
        float finalYaw=s.player.yaw,finalPitch=s.player.pitch;
        controls.beforeTick(s.player,input);
        check(input.fire==shot && input.firePressed==shot && input.grapple!=shot,"Action order");
        check(s.player.yaw==yaw && s.player.pitch==pitch,"Wrong click direction");
        s.step(input);
        controls.consumed();
        check(s.player.yaw==finalYaw && s.player.pitch==finalPitch,"Click moved the camera");
    }

    /** Look, click, flick and click again before the next display poll.
     * Include a reversal across the yaw seam and a clamped pitch. */
    private void samePollClicks(){
        for(int fps:new int[]{30,60,120,144,165,240,360}){
            for(boolean shootFirst:new boolean[]{true,false}){
                for(boolean invert:new boolean[]{true,false}){
                    start(Session.DEPTHS);
                    options.invert=invert;
                    controls.pointer(s.player,options,0,0,false);
                    s.player.yaw=3.08f;
                    s.player.pitch=invert?-1.44f:1.44f;
                    float sx=options.radiansPerPixel(),sy=invert?sx:-sx;
                    float yaw1=(float)((3.08f+500*sx)-2*Math.PI),pitch1=invert?-1.46f:1.46f;
                    float yaw2=s.player.yawAfter(-120*sx),pitch2=s.player.pitchAfter(60*sy);
                    float endYaw=s.player.yawAfter(75.25f*sx),endPitch=s.player.pitchAfter(30*sy);
                    controls.buttonDown(shootFirst?Input.Buttons.LEFT:Input.Buttons.RIGHT,500,-400);
                    controls.buttonDown(shootFirst?Input.Buttons.RIGHT:Input.Buttons.LEFT,-120,60);
                    click=secondary=true;
                    controls.pointer(s.player,options,75.25,30,true);
                    poll(fps);
                    check(s.player.yaw==endYaw && s.player.pitch==endPitch,"Lost raw pointer motion");
                    if(fps>120)poll(fps);
                    weaponTick(shootFirst,yaw1,pitch1);
                    if(fps>=120)poll(fps);
                    weaponTick(!shootFirst,yaw2,pitch2);
                    check(!input.active() && !input.firePressed,"Repeated mouse action");
                }
            }
        }
        options.invert=false;
    }

    private void mixedButtons(){
        for(boolean mouseFirst:new boolean[]{false,true}){
            start(Session.DEPTHS);
            options.keys.bind(PRIMARY,CONTROL_LEFT);
            pressed.add(CONTROL_RIGHT);
            secondary=true;
            if(mouseFirst)controls.buttonDown(Input.Buttons.RIGHT,0,0);
            controls.keyDown(CONTROL_RIGHT);
            if(!mouseFirst)controls.buttonDown(Input.Buttons.RIGHT,0,0);
            poll(240);
            weaponTick(!mouseFirst,s.player.yaw,s.player.pitch);
            weaponTick(mouseFirst,s.player.yaw,s.player.pitch);
            check(!input.active(),"Repeated remapped click");
        }
        for(int mode:new int[]{Session.BELL,Session.SNOW,Session.PORT}){
            start(mode);
            controls.buttonDown(Input.Buttons.LEFT,120,240);
            controls.buttonDown(Input.Buttons.RIGHT,360,480);
            click=secondary=true;poll(240);
            check(input.fire && input.grapple,Catalog.NAMES[mode]+" changed chord");
            step();
        }
        // A missing event gives no reliable ordering. Keep the original chord.
        start(Session.DEPTHS);
        controls.buttonDown(Input.Buttons.LEFT,25,0);
        click=secondary=true;poll(240);
        check(input.fire && input.grapple,"Guessed a missing click");
    }

    private void transitions(){
        for(boolean primary:new boolean[]{false,true}){
            start(Session.SNOW);
            controls.lostFocus();
            left=click=primary;right=secondary=!primary;
            poll(240);poll(240);
            check(!input.active() && !input.heldRight,"Focus click took over practice");
            click=primary;secondary=!primary;
            poll(240);
            check(primary?input.fire:input.grapple,"Fresh click after focus");
        }
        for(boolean focus:new boolean[]{false,true}){
            start(Session.SNOW);
            click=true;poll(240);secondary=true;poll(240);
            if(focus)controls.lostFocus();else controls.resetActions(false);
            poll(240);step();step();
            check(s.state()==Run.State.READY,"Queued action crossed a transition");
        }
        start(Session.SNOW);
        controls.lostFocus();controls.resetActions(true);
        click=true;poll(240);
        check(input.fire,"First click after returning from the pause menu");
    }

    public static void run(){
        Input original=Gdx.input;
        InputEdgeChecks checks=new InputEdgeChecks();
        try {
            Gdx.input=checks.virtual();
            checks.directions();
            checks.weapons();
            checks.aim();
            checks.transitions();
            checks.samePollClicks();
            checks.mixedButtons();
        } finally {
            Gdx.input=original;
        }
        System.out.println("Verified sub-tick steering, ordered shots and throws, retries and focus clicks.");
    }

    public static void main(String[] args){run();}
}
