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
    private boolean heldFire, heldSlide, waitForRight;
    final Commands input=new Commands();

    Controls(KeyLayout keys){this.keys=keys;}

    private long handle() { return ((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle(); }

    void resetActions(boolean fromMenu) {
        input.clear();
        pendingFire=pendingSlide=heldFire=heldSlide=false;
        waitForRelease=Gdx.input.isButtonPressed(Input.Buttons.LEFT);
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
        input.clear();
        pendingFire=pendingSlide=heldFire=heldSlide=false;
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

    void read(Runner p,Options settings,float dt) {
        if (captured) {
            glfwGetCursorPos(handle(),x,y);
            float dx=(float)(x[0]-lastX),dy=(float)(y[0]-lastY);
            lastX=x[0];lastY=y[0];
            float sensitivity=settings.radiansPerPixel();
            p.look(dx*sensitivity,(settings.invert?dy:-dy)*sensitivity);
        }
        p.look((down(LOOK_RIGHT)?dt*2.75f:0)-(down(LOOK_LEFT)?dt*2.75f:0),
                (down(LOOK_UP)?dt*1.8f:0)-(down(LOOK_DOWN)?dt*1.8f:0));
        boolean left=Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        boolean right=Gdx.input.isButtonPressed(Input.Buttons.RIGHT);
        boolean click=Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        boolean secondary=Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT);
        // A new edge also proves the old menu click ended between frames.
        if(!left||click) waitForRelease=false;
        if(!right||secondary) waitForRight=false;
        input.forward=(down(RUN_FORWARD)?1:0)-(down(RUN_BACK)?1:0);
        input.strafe=(down(STRAFE_RIGHT)?1:0)-(down(STRAFE_LEFT)?1:0);
        pendingFire |= tapped(PRIMARY)||click;
        pendingSlide |= tapped(SLIDE)||tapped(SLIDE_ALT);
        heldFire=(left&&!waitForRelease)||down(PRIMARY);
        heldSlide=down(SLIDE)||down(SLIDE_ALT);
        input.fire=pendingFire||heldFire;
        input.slide=pendingSlide||heldSlide;
        input.jump |= tapped(JUMP);
        input.dash |= tapped(DASH);
        input.grapple |= secondary||tapped(SECONDARY);
        input.transform |= tapped(SPECIAL);
        input.turn |= tapped(TURN_AROUND);
        input.heldJump=down(JUMP);
        input.heldRight=(right&&!waitForRight)||down(SECONDARY);
        input.heldShift=down(DASH);
    }

    void consumed(){
        pendingFire=pendingSlide=false;
        input.fire=heldFire;
        input.slide=heldSlide;
    }
}
