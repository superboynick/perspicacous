package bell;

import bell.game.Cue;
import bell.whiteout.Whiteout;
import bell.ui.Canvas;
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
import static java.lang.Math.*;
import static com.badlogic.gdx.Input.Keys.*;
import static bell.KeyLayout.Action.*;

public final class BridgeJourney extends Cutline {
    private final Set<Integer> held=new HashSet<>(), edge=new HashSet<>();
    private final Path root;
    private final Controls pad;
    private boolean done;
    private int frames, cases, views, rate, vault, hit, toss, catches;
    private BridgeJourney(Path folder)throws Exception{
        super(Files.createTempDirectory(folder,"profile-"),new Options(),true);
        root=folder;
        options.quality=2;
        var f=Cutline.class.getDeclaredField("controls");
        f.setAccessible(true);
        pad=(Controls)f.get(this);
    }
    @Override protected void captureMouse(boolean on){}
    private Input input(Input original){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (proxy,m,a)->switch(m.getName()){
                    case "getX","getY" -> 0;
                    case "isKeyPressed" -> held.contains((int)a[0]);
                    case "isKeyJustPressed" -> edge.contains((int)a[0]);
                    case "isButtonPressed","isButtonJustPressed" -> false;
                    case "setCursorCatched","setCursorPosition" -> throw new AssertionError("Native pointer request");
                    default -> m.invoke(original,a);
                });
    }
    @Override protected void drainEvents(){
        for(Cue cue:game.events)switch(cue.kind()){
            case JUMP -> vault=game.other.ticks;
            case BOOST -> catches++;
            case GRAPPLE -> toss++;
            case HURT -> hit++;
            default -> {}
        }
        super.drainEvents();
    }
    private void check(boolean yes,String why){
        if(!yes)throw new AssertionError(why+" frame="+frames+" tick="+game.other.ticks+" rate="+rate);
    }
    private String prompt(){
        KeyLayout k=options.keys;
        return ((Whiteout)game.other).secondThrow(options.zh,k.label(RUN_FORWARD),k.label(SECONDARY));
    }
    private void snap(String name){
        if(name==null)return;
        display(0);
        Pixmap p=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try{
            PixmapIO.writePNG(Gdx.files.absolute(root.resolve(name+".png").toAbsolutePath().toString()),p,2,true);
        } finally {p.dispose();}
        String line=prompt();
        check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"OpenGL");
        float width=line==null?0:canvas.measure(Canvas.Face.LABEL,line,17);
        check(width<520,"Caption too wide: "+line+" / "+width);
        System.out.printf("%-30s %03d [%5.1f] %s%n",name,game.other.ticks,width,line);
        views++;
    }
    private void frames(int n,int... keys){
        for(int k:keys)if(held.add(k))edge.add(k);
        for(int i=0;i<n;i++){
            pad.observeTrigger();
            pad.read(game,options,1f/rate);
            advance(1./rate,pad.input);
            if(rate==60 && cases%3==1)display(1f/rate);
            edge.clear();frames++;
            check(page==Page.PLAY && Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"Frame");
        }
    }
    private void runAt(int hz,int offset,boolean zh,boolean custom){
        rate=hz;held.clear();edge.clear();vault=hit=toss=catches=0;
        options.keys.reset();options.zh=zh;
        if(custom){
            options.keys.bind(RUN_FORWARD,NUMPAD_ENTER);
            options.keys.bind(SECONDARY,NUMPAD_DIVIDE);
            options.keys.bind(LOOK_LEFT,PAGE_DOWN);
        }
        int go=options.keys.code(RUN_FORWARD), throwKey=options.keys.code(SECONDARY), left=options.keys.code(LOOK_LEFT);
        String prefix=(zh?"zh":"en")+(custom?"-custom":"");
        boolean preview=offset==36 && rate==60;
        start(Session.SNOW,0,false);
        frames(1);
        check(game.time()==0,"still ready");
        frames((int)round(rate*.7),go,throwKey);
        check(catches==1 && toss==1 && prompt()!=null && prompt().contains(options.keys.label(RUN_FORWARD)),"first catch");
        if(preview)snap(prefix+"-1-catch");
        while(vault==0){frames(1);check(game.time()<1.1,"Missing vault");}
        frames((int)round(rate*offset/120.));
        held.clear();
        check(prompt()!=null && prompt().contains(options.keys.label(SECONDARY)),"release now");
        if(preview)snap(prefix+"-2-release");
        frames((int)round(rate*.1));
        frames((int)round(rate*.3),left);
        held.clear();
        frames((int)round(rate*.2));
        check(prompt()!=null && prompt().contains(zh?"双箭头":"Gold arrows"),"reticle");
        if(preview){
            snap(prefix+"-3-lock");
            if(!custom){
                options.guide=false;snap(prefix+"-3-off");options.guide=true;
                hud.reset(false);snap(prefix+"-3-regular");hud.reset(true);
            }
        }
        frames(1,throwKey);held.clear();
        while(toss<2){frames(1);check(game.time()<3.1,"Second throw missing");}
        check(prompt()==null,"end prompt");
        while(catches<2){frames(1);check(game.time()<3.65,"Second catch missing");}
        check(((Whiteout)game.other).count()==2 && hit==0,"two hits and no damage");
        if(preview)snap(prefix+"-4-catch");
        cases++;
    }
    @Override public void render(){
        if(done)return;
        Input original=Gdx.input;
        try{
            Gdx.input=input(original);
            for(int hz:new int[]{30,60,120,144,165,240,360})
                for(boolean zh:new boolean[]{true,false})
                    for(boolean rebind:new boolean[]{false,true})
                        for(int offset:new int[]{0,36,48})
                            runAt(hz,offset,zh,rebind);
            done=true;
            System.out.printf("PASSED %d routes, %d input frames, %d views at %dx%d%n",cases,frames,views,Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
        }finally{Gdx.input=original;Gdx.app.exit();}
    }
    public static void main(String[] args)throws Exception{
        BridgeJourney app=new BridgeJourney(Files.createDirectory(Path.of(args[0])));
        var config=Launcher.configuration(app,true,true);
        config.setWindowedMode(Integer.parseInt(args[1]),Integer.parseInt(args[2]));
        new Lwjgl3Application(app,config);
        if(!app.done)throw new AssertionError("interrupted");
    }
}
