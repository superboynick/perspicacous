package bell;

import bell.game.Commands;
import bell.game.Runner;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;

import static com.badlogic.gdx.Input.Keys.*;
import static org.lwjgl.glfw.GLFW.*;

/** Read the unbounded disabled-cursor position, preserving every mouse delta
 * even when several device reports arrive between two displayed frames. */
final class Controls {
    private static final int[] HELD_KEYS={W,A,S,D,LEFT,RIGHT,UP,DOWN,F,G,TAB,SPACE,C,
            CONTROL_LEFT,CONTROL_RIGHT,SHIFT_LEFT,SHIFT_RIGHT};
    private final boolean[] blocked=new boolean[MAX_KEYCODE+1];
    private final double[] x=new double[1], y=new double[1];
    private double lastX,lastY;
    private boolean captured, waitForRelease, pendingFire, pendingSlide;
    private boolean heldFire, heldSlide, waitForRight;
    final Commands input=new Commands();

    private long handle() { return ((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle(); }

    void resetActions() {
        input.clear();
        pendingFire=pendingSlide=heldFire=heldSlide=false;
        waitForRelease=Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        waitForRight=Gdx.input.isButtonPressed(Input.Buttons.RIGHT);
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
        if(Gdx.input!=null) for(int key:HELD_KEYS) blocked[key]=Gdx.input.isKeyPressed(key);
    }

    boolean down(int key) {
        boolean held=Gdx.input.isKeyPressed(key);
        if(blocked[key] && (!held || pressed(key))) blocked[key]=false;
        return held&&!blocked[key];
    }
    static boolean pressed(int key) {return Gdx.input.isKeyJustPressed(key);}

    void read(Runner p,Options settings,float dt) {
        if (captured) {
            glfwGetCursorPos(handle(),x,y);
            float dx=(float)(x[0]-lastX),dy=(float)(y[0]-lastY);
            lastX=x[0];lastY=y[0];
            float sensitivity=settings.radiansPerPixel();
            p.look(dx*sensitivity,(settings.invert?dy:-dy)*sensitivity);
        }
        // Arrow keys offer an alternative to mouse look for a classroom demo.
        p.look((down(RIGHT)?dt*2.75f:0)-(down(LEFT)?dt*2.75f:0),
                (down(UP)?dt*1.8f:0)-(down(DOWN)?dt*1.8f:0));
        boolean left=Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        boolean right=Gdx.input.isButtonPressed(Input.Buttons.RIGHT);
        boolean click=Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        boolean secondary=Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT);
        // A new edge also proves the old menu click ended between frames.
        if(!left||click) waitForRelease=false;
        if(!right||secondary) waitForRight=false;
        input.forward=(down(W)?1:0)-(down(S)?1:0);
        input.strafe=(down(D)?1:0)-(down(A)?1:0);
        pendingFire |= pressed(F)||click;
        pendingSlide |= pressed(C)||pressed(CONTROL_LEFT)||pressed(CONTROL_RIGHT);
        heldFire=(left&&!waitForRelease)||down(F);
        heldSlide=down(C)||down(CONTROL_LEFT)||down(CONTROL_RIGHT);
        input.fire=pendingFire||heldFire;
        input.slide=pendingSlide||heldSlide;
        input.jump |= pressed(SPACE);
        input.dash |= pressed(SHIFT_LEFT)||pressed(SHIFT_RIGHT);
        input.grapple |= secondary||pressed(G);
        input.transform |= pressed(E);
        input.turn |= pressed(Q);
        input.heldJump=down(SPACE);
        input.heldRight=(right&&!waitForRight)||down(G);
        input.heldShift=down(SHIFT_LEFT)||down(SHIFT_RIGHT);
    }

    void consumed(){
        pendingFire=pendingSlide=false;
        input.fire=heldFire;
        input.slide=heldSlide;
    }
}
