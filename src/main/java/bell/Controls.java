package bell;

import bell.game.Commands;
import bell.game.Runner;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;

import static com.badlogic.gdx.Input.Keys.*;
import static bell.KeyLayout.Action.*;
import static org.lwjgl.glfw.GLFW.*;

/** Read the unbounded disabled-cursor position, preserving every mouse delta
 * even when several device reports arrive between two displayed frames. */
final class Controls {
    private final KeyLayout keys;
    private final boolean[] blocked=new boolean[MAX_KEYCODE+1];
    private final double[] x=new double[1], y=new double[1];
    private double lastX,lastY;
    private boolean captured, waitForRelease, pendingFire, pendingSlide;
    private boolean heldFire, heldSlide, waitForRight, refocusing, activeLeft;
    private int heldForward, heldStrafe;
    private boolean directionLocked;
    private enum FollowUp { NONE, FIRE, THROW }
    private FollowUp followUp=FollowUp.NONE;
    private boolean aimPending;
    private float aimYaw,aimPitch,nextYaw,nextPitch;
    private Runner aimed;
    private Press first,second;

    /** Desktop events preserve the order of two different actions even
     * when both buttons were pressed and released between display polls. */
    private static final class Press {
        final boolean fire,mouse;
        final int x,y;
        float yaw=Float.NaN,pitch;
        Press(boolean fire,boolean mouse,int x,int y){
            this.fire=fire;this.mouse=mouse;this.x=x;this.y=y;
        }
    }
    final Commands input=new Commands();

    Controls(KeyLayout keys){this.keys=keys;}

    private long handle() { return ((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle(); }

    private void press(boolean primary,boolean pointer,int x,int y){
        if(first==null)first=new Press(primary,pointer,x,y);
        else if(second==null && primary!=first.fire)second=new Press(primary,pointer,x,y);
    }

    void buttonDown(int button,int x,int y){
        if(button==Input.Buttons.LEFT || button==Input.Buttons.RIGHT)
            press(button==Input.Buttons.LEFT,true,x,y);
    }

    void keyDown(int code){
        if(keys.matches(PRIMARY,code))press(true,false,0,0);
        else if(keys.matches(SECONDARY,code))press(false,false,0,0);
    }

    private void clearPending(){
        first=second=null;
        input.clear();
        pendingFire=pendingSlide=heldFire=heldSlide=false;
        heldForward=heldStrafe=0;
        directionLocked=false;
        followUp=FollowUp.NONE;
        aimPending=false;
    }

    // The mouse button is also used for menus. Only an uninterrupted hold
    // that began as a real shot may continue through a keyboard retry.
    void observeTrigger(){
        if(activeLeft && (!Gdx.input.isButtonPressed(Input.Buttons.LEFT) ||
                Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)))activeLeft=false;
    }

    void resetActions(boolean fromMenu) {resetActions(fromMenu,false);}

    void resetActions(boolean fromMenu,boolean preserveTrigger) {
        clearPending();
        refocusing=false;
        activeLeft&=preserveTrigger;
        waitForRelease=!activeLeft && Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        waitForRight=Gdx.input.isButtonPressed(Input.Buttons.RIGHT);
        // A player can map fire to Enter, Space or a course's number.
        // Require release before the same press can fire in the new scene.
        if(fromMenu)for(int key=0;key<blocked.length;key++)
            if(Gdx.input.isKeyJustPressed(key))blocked[key]=true;
    }

    void capture(boolean on) {
        if(captured!=on) {
            if(!on && glfwRawMouseMotionSupported()) glfwSetInputMode(handle(),GLFW_RAW_MOUSE_MOTION,GLFW_FALSE);
            Gdx.input.setCursorCatched(on);
            if(on && glfwRawMouseMotionSupported()) glfwSetInputMode(handle(),GLFW_RAW_MOUSE_MOTION,GLFW_TRUE);
            captured=on;
        }
        resetPointer();
    }

    void resetPointer() {
        glfwGetCursorPos(handle(),x,y);
        lastX=x[0];lastY=y[0];
    }

    // A window can miss release events while another application has focus.
    // Re-arm each held action separately on release or on a fresh press.
    void lostFocus() {
        clearPending();
        activeLeft=false;
        refocusing=true;
        blockHeld();
    }

    // Ignore keys still held when leaving a menu or starting a new attempt.
    void blockHeld() {
        if(Gdx.input!=null) for(int key=0;key<blocked.length;key++) blocked[key]=Gdx.input.isKeyPressed(key);
    }

    private boolean physicalDown(int key) {
        boolean held=Gdx.input.isKeyPressed(key);
        if(blocked[key] && (!held || Gdx.input.isKeyJustPressed(key))) blocked[key]=false;
        return held&&!blocked[key];
    }

    boolean down(int key){
        return physicalDown(key) || key==SHIFT_LEFT && physicalDown(SHIFT_RIGHT)
                || key==CONTROL_LEFT && physicalDown(CONTROL_RIGHT);
    }
    boolean down(KeyLayout.Action action){return down(keys.code(action));}
    static boolean pressed(int key) {
        return Gdx.input.isKeyJustPressed(key)
                || key==SHIFT_LEFT && Gdx.input.isKeyJustPressed(SHIFT_RIGHT)
                || key==CONTROL_LEFT && Gdx.input.isKeyJustPressed(CONTROL_RIGHT);
    }
    boolean tapped(KeyLayout.Action action){return pressed(keys.code(action));}

    /** Keep the direction that belonged to a tap through display frames
     * without a physics step. On the next step use the current held axes. */
    private void movement(boolean action){
        boolean forward=down(RUN_FORWARD),back=down(RUN_BACK);
        boolean right=down(STRAFE_RIGHT),left=down(STRAFE_LEFT);
        heldForward=(forward?1:0)-(back?1:0);
        heldStrafe=(right?1:0)-(left?1:0);
        if(directionLocked)return;
        input.forward=heldForward;
        input.strafe=heldStrafe;
        if(action){
            input.forward=(forward||tapped(RUN_FORWARD)?1:0)-(back||tapped(RUN_BACK)?1:0);
            input.strafe=(right||tapped(STRAFE_RIGHT)?1:0)-(left||tapped(STRAFE_LEFT)?1:0);
            directionLocked=input.forward!=0 || input.strafe!=0;
        }
    }

    /** Reserve the next tick for a second distinct action, whether the
     * two presses arrived in separate polls or together in one event queue. */
    private void weapons(Session session,boolean fire,boolean secondary,Press press){
        boolean positioned=press!=null && !Float.isNaN(press.yaw);
        float yaw=positioned?press.yaw:session.player.yaw;
        float pitch=positioned?press.pitch:session.player.pitch;
        boolean queued=(session.mode==Session.SNOW || session.mode==Session.DEPTHS) && (secondary && pendingFire && !input.grapple
                || fire && input.grapple && !pendingFire);
        if(queued){
            if(followUp==FollowUp.NONE){
                followUp=pendingFire?FollowUp.THROW:FollowUp.FIRE;
                nextYaw=yaw;
                nextPitch=pitch;
            }
        } else {
            if(session.mode!=Session.PORT && (fire || secondary) && !pendingFire && !input.grapple){
                aimPending=true;
                aimYaw=yaw;
                aimPitch=pitch;
            }
            pendingFire|=fire;
            input.grapple|=secondary;
        }
        input.fire=pendingFire || heldFire && followUp!=FollowUp.FIRE;
        input.firePressed=pendingFire;
    }

    // libGDX supplies integer click positions. Preserve the fractional raw
    // position at either endpoint, including a click before the first flick.
    private static float delta(int click,double from,double to){
        if(click==(int)to)return (float)(to-from);
        return click==(int)from?0:(float)(click-from);
    }

    private void aimAtPress(Press press,Runner p,double endX,double endY,float sx,float sy){
        if(press==null || !press.mouse || press.x==(int)endX && press.y==(int)endY)return;
        press.yaw=p.yawAfter(delta(press.x,lastX,endX)*sx);
        press.pitch=p.pitchAfter(delta(press.y,lastY,endY)*sy);
    }

    void pointer(Runner p,Options settings,double endX,double endY,boolean aligned){
        if(!refocusing){
            float sx=settings.radiansPerPixel(),sy=settings.invert?sx:-sx;
            if(aligned){
                aimAtPress(first,p,endX,endY,sx,sy);
                aimAtPress(second,p,endX,endY,sx,sy);
            }
            p.look((float)(endX-lastX)*sx,(float)(endY-lastY)*sy);
        }
        lastX=endX;lastY=endY;
    }

    /** Keep the mouse current before the launch without queuing any movement. */
    void lookOnly(Runner p,Options settings,float dt) {
        if (captured) {
            glfwGetCursorPos(handle(),x,y);
            // On a scaled desktop event coordinates may use different units.
            boolean aligned=first!=null && Gdx.input.getX()==(int)x[0] && Gdx.input.getY()==(int)y[0];
            pointer(p,settings,x[0],y[0],aligned);
        }
        p.look((down(LOOK_RIGHT)?dt*2.75f:0)-(down(LOOK_LEFT)?dt*2.75f:0),
                (down(LOOK_UP)?dt*1.8f:0)-(down(LOOK_DOWN)?dt*1.8f:0));
    }

    void read(Session session,Options settings,float dt) {
        lookOnly(session.player,settings,dt);
        boolean left=Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        boolean right=Gdx.input.isButtonPressed(Input.Buttons.RIGHT);
        boolean click=Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        boolean secondary=Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT);
        // Practice resumes in the same scene. The click that restored
        // window focus must not shoot, throw, or start the exercise.
        if(refocusing){
            refocusing=false;
            waitForRelease=left;
            waitForRight=right;
            click=secondary=false;
            first=second=null;
        }
        // A new edge also proves the old menu click ended between frames.
        if(!left||click) waitForRelease=false;
        if(!right||secondary) waitForRight=false;
        boolean fire=tapped(PRIMARY)||click;
        secondary|=tapped(SECONDARY);
        boolean slide=tapped(SLIDE)||tapped(SLIDE_ALT);
        boolean jump=tapped(JUMP),dash=tapped(DASH);
        movement(dash || slide || jump || session.mode==Session.PORT && (fire || secondary));
        pendingSlide |= slide;
        activeLeft=left&&!waitForRelease;
        heldFire=activeLeft||down(PRIMARY);
        heldSlide=down(SLIDE)||down(SLIDE_ALT);
        // Require matching polled edges. Missed events, simultaneous
        // synthetic commands and older courses keep their original priority.
        if(session.mode==Session.DEPTHS && first!=null && (first.fire?fire:secondary)
                && (fire && secondary)==(second!=null)){
            weapons(session,first.fire,!first.fire,first);
            if(second!=null)weapons(session,second.fire,!second.fire,second);
        }else weapons(session,fire,secondary,null);
        first=second=null;
        input.slide=pendingSlide||heldSlide;
        input.jump |= jump;
        input.dash |= dash;
        input.transform |= tapped(SPECIAL);
        input.turn |= tapped(TURN_AROUND);
        input.heldJump=down(JUMP);
        input.heldRight=(right&&!waitForRight)||down(SECONDARY);
        input.heldShift=down(DASH);
    }

    /** A weapon tap can wait across several display polls. Use that poll's
     * aim for this recorded tick, then keep the latest mouse movement.
     * A simultaneous quick turn still takes precedence in the simulation. */
    void beforeTick(Runner p,Commands commands){
        if(commands!=input || !aimPending)return;
        if(commands.turn){aimPending=false;return;}
        if(aimYaw==p.yaw && aimPitch==p.pitch)return;
        aimed=p;
        float yaw=p.yaw,pitch=p.pitch;
        p.yaw=aimYaw;
        p.pitch=aimPitch;
        aimYaw=yaw;
        aimPitch=pitch;
    }

    void consumed(){
        if(aimed!=null){
            aimed.yaw=aimYaw;
            aimed.pitch=aimPitch;
            aimed=null;
        }
        aimPending&=followUp!=FollowUp.NONE;
        aimYaw=nextYaw;
        aimPitch=nextPitch;
        directionLocked=pendingSlide=false;
        input.forward=heldForward;
        input.strafe=heldStrafe;
        pendingFire=followUp==FollowUp.FIRE;
        input.grapple=followUp==FollowUp.THROW;
        followUp=FollowUp.NONE;
        input.fire=pendingFire||heldFire;
        input.firePressed=pendingFire;
        input.slide=heldSlide;
    }
}
