package bell;

import bell.game.Run;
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
import static bell.TwinDesk.Panel.*;
import static com.badlogic.gdx.Input.Keys.*;
import static java.lang.Math.*;

/** Drive the application through its real menus and race loop, with input
 * local to this window. Never captures the cursor or opens a file browser. */
public final class TwinJourney extends TwinDesk {
    private final Path output;
    private final Set<Integer> held=new HashSet<>(),pressed=new HashSet<>();
    private int x,y,click=-1,button=-1,frames;
    private boolean done,ownsPointer;
    private Path opened;

    private TwinJourney(Path folder){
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
    @Override protected void capture(boolean on){ownsPointer=on && event==TwinSet.Event.CHASE;}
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
    private void mouse(int atX,int atY){
        float scale=min(Gdx.graphics.getWidth()/1600f,Gdx.graphics.getHeight()/900f);
        x=round((atX-canvas.left)*scale);y=round((atY-canvas.top)*scale);
    }
    private void push(int atX,int atY){
        mouse(atX,atY);
        click=button=Input.Buttons.LEFT;
        draw(1d/60);button=-1;
        mouse(0,0);
    }
    private void ready(){
        for(int i=0;i<25&&page==READY;i++)draw(.1);
        expect(page==RUN,"Start");
    }
    private void look(){
        draw(.02);
        shot("port");
        push(291,258);
        expect(set.mode()==1,"Click world");
        shot("snow");
        push(241,526);
        expect(set.event()==TwinSet.Event.CHASE,"Click ghost");
        shot("challenge");
        key(F2);
        shot("challenge-en");
        key(F1);shot("keys-en");
        key(F2);shot("keys");
        down(W);down(SPACE);down(I);down(COMMA);down(ENTER);
        draw(.01);
        expect(panel==KEYS&&TwinMenu.keyLit(0,0)&&TwinMenu.keyLit(1,0)&&TwinMenu.keyLit(0,4)
                &&TwinMenu.keyLit(1,4)&&TwinMenu.keyLit(1,8)&&!TwinMenu.keyLit(0,8),"Key test");
        shot("keyboard");
        held.clear();
        key(ESCAPE);
        key(F5);shot("options");
        key(DOWN);key(RIGHT);key(LEFT);key(ESCAPE);
        key(NUM_1);
        key(DOWN);
        shot("bell");
        key(ENTER);
        expect(page==REVIEW&&race!=null&&inputs,"Replay");
        key(HOME);key(RIGHT_BRACKET);
        expect(Math.abs(race.elapsed()-1d/120)<1e-9,"First action");
        key(RIGHT_BRACKET);expect(race.elapsed()>.1,"Second action");
        key(LEFT_BRACKET);expect(Math.abs(race.elapsed()-1d/120)<1e-9,"Back to first");
        key(HOME);key(SPACE);
        draw(.1);key(SPACE);
        key(RIGHT);key(RIGHT);shot("bell-review");
        double paused=race.elapsed();
        key(D);expect(race.elapsed()>paused,"Next split");
        key(A);expect(race.elapsed()<race.duration(),"Previous split");
        key(F4);shot("bell-alt");
        key(F4);
        key(ESCAPE);expect(page==ROOM,"Leave replay");
        key(UP);key(UP);
        key(NUM_3);
        key(ENTER);
        expect(page==READY&&!ownsPointer,"Paired start");
        shot("start");
        key(ESCAPE);shot("pause");
        key(F1);key(ESCAPE);
        expect(panel==HOLD,"Back to pause");
        key(ENTER);key(R);
        expect(panel==RETRY,"Confirm both");
        key(R);
        expect(page==READY && panel==NONE,"Restart");
    }

    private void raceBoth(){
        down(W);down(SPACE);down(I);down(COMMA);
        ready();
        expect(race.reaction(0)==0&&race.reaction(1)==0,"Held starts");
        int[] last={0,0},count={0,0};
        boolean paused=false;
        for(int f=0;f<1200&&page==RUN;f++){
            for(int i=0;i<2;i++){
                int k=i==0?Input.Keys.E:O;
                held.remove(k);
                int n=race.game(i).trace.splits.size();
                if(n!=last[i]){
                    last[i]=n;count[i]=i==0?7:12;
                }
                if(--count[i]==0)down(k);
            }
            draw(1d/30);
            if(f==48){shot("sprint");key(F4);shot("sprint-alt");key(F4);}
            if(f==140){
                down(TAB);draw(.02);shot("maps");held.remove(TAB);
                double old=race.elapsed();
                super.focus(false);draw(3.0);super.focus(true);draw(1.9);
                expect(panel==HOLD&&old==race.elapsed(),"Focus stops both clocks");
                held.clear();key(ENTER);draw(0);
                down(W);down(SPACE);down(I);down(COMMA);
                paused=true;
            }
        }
        held.clear();
        expect(paused&&page==BOARD&&result.replayable(),"Two clear");
        shot("result");
        int winner=result.winner;
        int winsBefore=wins[0]+wins[1];
        expect(winner>=0&&winsBefore==1,"One win");
        key(LEFT);key(SPACE);
        expect(page==REVIEW&&rate==1,"Review segment");
        key(I);shot("replay");
        key(HOME);key(PERIOD);
        expect(abs(race.elapsed()-1d/120)<1e-8,"Step");
        push(804,round(canvas.bottom-61));
        expect(abs(race.elapsed()/race.duration()-.5)<.015,"Pointer seek");
        key(END);
        expect(race.winner()==winner&&race.done(),"Playback outcome");
        key(ESCAPE);
        expect(page==BOARD && wins[0]+wins[1]==winsBefore,"No duplicate win");
        key(X);
        expect(result.exported[0]!=null&&result.exported[1]!=null,"Two recordings");
        key(O);
        expect(opened.equals(home.resolve("races")),"Race directory");
        String[] pair={result.exported[0].toString(),result.exported[1].toString()};
        key(ESCAPE);
        drop(pair);
        expect(set.event()==TwinSet.Event.WATCH && set.usingDrop(),"Drop pair");
        key(ENTER);
        expect(page==REVIEW,"Watch both imports");
        key(END);key(ESCAPE);
        drop(new String[]{pair[1]});draw(.1);
        expect(set.event()==TwinSet.Event.CHASE,"Single file");
        push(191,743);
        expect(page==READY && ownsPointer,"Single player ownership");
        down(W);down(SPACE);
        ready();
        key(ESCAPE);
        expect(panel==HOLD&&!ownsPointer,"Release pointer");
        held.clear();key(BACKSPACE);
        expect(page==ROOM,"Selection");
    }
    private void raceGhost(){
        key(NUM_2);key(ENTER);
        down(W);down(G);
        ready();
        var snow=(bell.whiteout.Whiteout)race.game(0).other;
        expect(snow.tool()==0,"Tool has left the hand");
        for(int i=0;i<10;i++)draw(.1);
        expect(snow.count()==1&&snow.tool()!=0,"First throw and catch");
        held.clear();key(R);
        expect(page==READY,"Single retry");
        key(ESCAPE);key(BACKSPACE);
        key(V);draw(.15);key(SPACE);key(D);shot("snow-review");
        key(F4);shot("snow-wide");key(F4);
        key(SPACE);
        for(int i=0;i<500 && page==REVIEW;i++)draw(.1);
        expect(page==BOARD&&result.replayable(),"Compare results");
        shot("snow-finish");
        key(ESCAPE);
        key(NUM_3);key(ENTER);ready();
        for(int i=0;i<400&&!canFinish();i++)draw(.1);
        expect(canFinish(),"Other finisher");
        key(ESCAPE);key(END);
        expect(page==BOARD&&!result.clear(0)&&result.winner==1,"Concede");
        shot("dnf");
    }

    @Override public void render(){
        if(done)return;
        Input original=Gdx.input;
        Gdx.input=virtual(original);
        try{
            look();raceBoth();raceGhost();
            expect(!ownsPointer,"No capture");
            done=true;
            System.out.println("TwinJourney "+frames+" frames, two keyboard finishes, camera splits, files and review OK");
            Gdx.app.exit();
        }finally{Gdx.input=original;}
    }
    public static void main(String[] args)throws Exception{
        Path top=Path.of(args.length==0?"build/versus-report":args[0]).toAbsolutePath();
        Files.createDirectories(top);
        Path out=Files.createTempDirectory(top,"view-");
        TwinJourney app=new TwinJourney(out);
        var cfg=Versus.configuration(app,true,true);
        cfg.setWindowedMode(args.length>1?Integer.parseInt(args[1]):1600,args.length>2?Integer.parseInt(args[2]):900);
        System.out.println("Output "+out);
        new Lwjgl3Application(app,cfg);
        if(!app.done)throw new IllegalStateException("Incomplete journey");
    }
}
