package bell;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static bell.TwinDesk.Page.*;
import static com.badlogic.gdx.Input.Keys.*;
import static java.lang.Math.*;

/** Drive the application through its real menus and race loop, with input
 * local to this window. Never captures the cursor or opens a file browser. */
public final class OneTick extends TwinDesk {
    private static int expectedWidth,expectedHeight;
    private final Path output;
    private final Set<Integer> held=new HashSet<>(),pressed=new HashSet<>();
    private int x,y,click=-1,button=-1,frames;
    private boolean done,ownsPointer;
    private Path opened;

    private OneTick(Path folder){
        super(folder.resolve("profile"),Versus.defaults(),true);
        options.quality=0;
        options.zh=true;
        output=folder;
    }

    private Input virtual(Input original){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (proxy,method,args)->switch(method.getName()){
                    case "getX"->x;
                    case "getY"->y;
                    case "isKeyPressed"->held.contains((Integer)args[0]);
                    case "isKeyJustPressed"->pressed.contains((Integer)args[0]);
                    case "isButtonPressed"->button==(Integer)args[0];
                    case "isButtonJustPressed"->click==(Integer)args[0];
                    case "setCursorCatched","setCursorPosition"->throw new AssertionError("System pointer");
                    default->method.invoke(original,args);
                });
    }
    @Override protected void capture(boolean on){ownsPointer=on && event==TwinSet.Event.CHASE && drill==null;}
    @Override protected void open(Path path){opened=path;}
    @Override void focus(boolean on){} // Only injected focus changes are relevant to this test.

    private void expect(boolean value,String what){
        if(!value)throw new AssertionError(what+" at frame "+frames+" / "+page+" / "+panel);
    }
    private void draw(double dt){
        frames++;
        frame(dt);
        expect(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"OpenGL");
        pressed.clear();click=-1;
    }
    private void shot(String name){
        int w=Gdx.graphics.getBackBufferWidth(),h=Gdx.graphics.getBackBufferHeight();
        Pixmap p=Pixmap.createFromFrameBuffer(0,0,w,h);
        try{
            PixmapIO.writePNG(Gdx.files.absolute(output.resolve(name+".png").toString()),p,2,true);
        }finally{p.dispose();}
    }
    private void down(int code){if(held.add(code))pressed.add(code);}
    private void key(int code){
        down(code);
        draw(1d/60);
        held.remove(code);
    }
    private void checkBoundary(int tick,int count,int length) {
        draw(1d/60);
        expect(page==REVIEW&&frozen,"Frozen lesson");
        expect(round(120*race.game(0).time())==tick,"Recording at "+tick);
        shot("frame-"+tick);
        key(B);
        expect(page==READY&&drill!=null&&drill.side==0,"Left segment");
        expect(drill.seed.leg().number()==count,"Hit count");
        expect(round(120*drill.goal)==length,"Segment length");
        draw(.18);
        shot("target-"+tick);
        System.out.printf(java.util.Locale.ROOT,"At %d -> hit %d, %d ticks, %.3f s%n",
                tick,count,length,drill.goal);
        key(BACKSPACE);
        expect(page==REVIEW&&frozen,"Back to the paused recording");
    }

    @Override public void render(){
        if(done)return;
        Input original=Gdx.input;
        Gdx.input=virtual(original);
        try{
            draw(.02);
            if("en".equals(System.getProperty("proof.language")))key(F2);
            key(NUM_2);key(F6);
            checkBoundary(855,4,473);
            key(PERIOD);
            checkBoundary(856,5,117);
            key(COMMA);
            expect(round(120*race.game(0).time())==855,"One reverse step");
            expect(!ownsPointer,"No capture");
            done=true;
            Gdx.app.exit();
        }finally{Gdx.input=original;}
    }
    public static void main(String[] args)throws Exception{
        Path top=args.length==0?Files.createTempDirectory("cutline-drill-"):Path.of(args[0]).toAbsolutePath();
        Files.createDirectories(top);
        Path out=Files.createTempDirectory(top,"view-");
        OneTick app=new OneTick(out);
        var cfg=Versus.configuration(app,true,true);
        expectedWidth=args.length>1?Integer.parseInt(args[1]):1280;
        expectedHeight=args.length>2?Integer.parseInt(args[2]):720;
        cfg.setDecorated(false);
        cfg.setWindowedMode(expectedWidth,expectedHeight);
        System.out.println("Output "+out.getFileName());
        new Lwjgl3Application(app,cfg);
        if(!app.done)throw new IllegalStateException("Incomplete journey");
    }
}
