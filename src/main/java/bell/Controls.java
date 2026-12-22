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
    private final double[] x=new double[1], y=new double[1];
    private double lastX,lastY;
    private boolean captured, waitForRelease, pendingFire, pendingSlide;
    final Commands input=new Commands();

    private long handle() { return ((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle(); }

    void capture(boolean on) {
        input.clear();
        pendingFire=pendingSlide=false;
        waitForRelease=Gdx.input.isButtonPressed(Input.Buttons.LEFT);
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

    static boolean down(int key) {return Gdx.input.isKeyPressed(key);}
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
        if(!left) waitForRelease=false;
        input.forward=(down(W)?1:0)-(down(S)?1:0);
        input.strafe=(down(D)?1:0)-(down(A)?1:0);
        pendingFire |= !waitForRelease && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        pendingSlide |= pressed(C)||pressed(CONTROL_LEFT)||pressed(CONTROL_RIGHT);
        input.fire=pendingFire||left&&!waitForRelease||down(F);
        input.slide=pendingSlide||down(C)||down(CONTROL_LEFT)||down(CONTROL_RIGHT);
        input.jump |= pressed(SPACE);
        input.dash |= pressed(SHIFT_LEFT)||pressed(SHIFT_RIGHT);
        input.grapple |= Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)||pressed(G);
        input.transform |= pressed(E);
        input.turn |= pressed(Q);
        input.heldJump=down(SPACE);
        input.heldRight=Gdx.input.isButtonPressed(Input.Buttons.RIGHT)||down(G);
        input.heldShift=down(SHIFT_LEFT)||down(SHIFT_RIGHT);
    }

    void consumed(){pendingFire=pendingSlide=false;}
}
