package bell;
import bell.game.*;
import bell.whiteout.Whiteout;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.lang.reflect.Proxy;

import static java.lang.Math.*;

/** Use an isolated copy of Controls with the three native GLFW calls routed
 * here. Simulate unbounded cursor counts only. No native window exists. */
public final class PointerProbe {
    static final int GLFW_FALSE=0,GLFW_TRUE=1,GLFW_RAW_MOUSE_MOTION=7;
    static boolean support,raw,hidden,left,right,click,secondary;
    static double x,y;
    static int samples,cases,transitions,flicks;
    static double worst;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static boolean glfwRawMouseMotionSupported(){return support;}
    static void glfwGetCursorPos(long h,double[] xOut,double[] yOut){
        check(h==42,"unexpected native handle");
        xOut[0]=x;yOut[0]=y;samples++;
    }
    static void glfwSetInputMode(long h,int what,int value){
        check(h==42&&hidden&&support&&what==GLFW_RAW_MOUSE_MOTION,"invalid raw mode change");
        raw=value==GLFW_TRUE;
    }
    static Input virtual(){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (proxy,m,a)->switch(m.getName()){
                case "isKeyPressed","isKeyJustPressed" -> false;
                case "isButtonPressed" -> (int)a[0]==Input.Buttons.LEFT?left:right;
                case "isButtonJustPressed" -> (int)a[0]==Input.Buttons.LEFT?click:secondary;
                case "setCursorCatched" -> {
                    hidden=(Boolean)a[0];transitions++;
                    check(!raw,"disable raw mode before releasing");
                    // Non-physical cursor reposition on capture or release.
                    x+=4074.75;y-=2025.75;
                    yield null;
                }
                default -> throw new AssertionError("Unexpected native request "+m);
            });
    }
    static void poll(Controls c,Session s,Options o,int fps){
        c.read(s,o,1f/fps);click=secondary=false;
    }
    static void checkView(Runner r,double yaw,double pitch){
        double delta=max(abs(IEEEremainder(yaw-r.yaw,PI*2)),abs(pitch-r.pitch));
        worst=max(worst,delta);
        check(delta<.00009,"lost virtual pointer displacement "+yaw+" "+r.yaw+" "+pitch+" "+r.pitch);
    }
    static void path(int size,int fps,int sense,boolean invert){
        int width=size>>>16,height=size&0xffff;
        x=width/2.;y=height/2.;
        Options o=new Options();o.invert=invert;o.sensitivity=sense;
        Controls c=new Controls(o.keys);Session s=Catalog.start(Session.SNOW,0);
        c.capture(true);
        check(hidden&&raw==support,"capture");
        poll(c,s,o,fps);checkView(s.player,0,0);
        double startX=x,startY=y;
        double factor=o.radiansPerPixel();
        // Keep the same total displacement across refresh rates.
        for(int i=1;i<=fps;i++){
            x=startX+13499.375*i/fps;
            y=startY+96.25*sin(i*4*PI/fps);
            poll(c,s,o,fps);
            checkView(s.player,(x-startX)*factor,(y-startY)*factor*(invert?1:-1));
        }
        float view=s.player.yaw,tilt=s.player.pitch;
        x=-2.5*width;y=1.8*height;
        c.resetPointer();poll(c,s,o,fps);checkView(s.player,view,tilt);
        c.lostFocus();
        x=width;y=height;
        left=click=true;
        poll(c,s,o,fps);poll(c,s,o,fps);
        checkView(s.player,view,tilt);check(!c.input.active(),"focus click escaped");
        left=false;poll(c,s,o,fps);
        x+=37;y-=8;
        poll(c,s,o,fps);checkView(s.player,view+37*factor,tilt+(invert?-8:8)*factor);
        c.capture(false);check(!hidden&&!raw,"release");
        view=s.player.yaw;tilt=s.player.pitch;
        x=1;y=2;poll(c,s,o,fps);checkView(s.player,view,tilt);
        c.capture(true);poll(c,s,o,fps);checkView(s.player,view,tilt);
        y+=15000;poll(c,s,o,fps);checkView(s.player,view,invert?1.46:-1.46);
        y-=30000;poll(c,s,o,fps);checkView(s.player,view,invert?-1.46:1.46);
        c.capture(false);check(!hidden&&!raw,"release 2");
        cases++;
    }
    static void flick(int size,int fps,int sensitivity,boolean invert){
        x=(size>>>16)*.5;y=(size&0xffff)*.5;
        Options o=new Options();o.invert=invert;o.sensitivity=sensitivity;
        Controls c=new Controls(o.keys);Session s=Catalog.start(Session.SNOW,0);
        c.capture(true);
        left=click=true;poll(c,s,o,fps);
        left=false;
        x+=.32/o.radiansPerPixel();y+=.27/o.radiansPerPixel();
        for(int i=1;i<fps/120;i++)poll(c,s,o,fps);
        c.beforeTick(s.player,c.input);s.step(c.input);c.consumed();
        check(((Whiteout)s.other).count()==1,"mouse count flick lost target");
        checkView(s.player,.32,invert?.27:-.27);
        c.capture(false);flicks++;
    }
    public static void main(String[] args){
        Gdx.input=virtual();
        for(boolean supported:new boolean[]{false,true}){
            support=supported;
            for(int size:new int[]{(720<<16)+405,(1024<<16)+768,(1600<<16)+900,(1920<<16)+810,(3840<<16)+2160})
                for(int fps:new int[]{30,60,120,144,165,240,360})
                    for(int sense:new int[]{15,100,300})
                        for(boolean invert:new boolean[]{false,true}){
                            path(size,fps,sense,invert);
                            if(fps==240||fps==360)flick(size,fps,sense,invert);
                        }
        }
        System.out.printf("%d virtual mouse paths, %d flicks, %d samples, %d capture transitions, worst error %.6f degrees%n",cases,flicks,samples,transitions,toDegrees(worst));
    }
}
