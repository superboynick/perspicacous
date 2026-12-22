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
public final class TwinDrillJourney extends TwinDesk {
    private static int expectedWidth,expectedHeight;
    private final Path output;
    private final Set<Integer> held=new HashSet<>(),pressed=new HashSet<>();
    private int x,y,click=-1,button=-1,frames;
    private boolean done,ownsPointer;
    private Path opened;

    private TwinDrillJourney(Path folder){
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
        // Save every scene at the three principal sizes, and the key
        // compositions at supplemental sizes to limit disk use.
        if(!(w==1280&&h==720||w==800&&h==1080||w==1920&&h==800)
                &&!name.matches("p2-end.*|concede.*|early-end.*|cue-.*0-0|full-.*|keyboard|saved|drop"))return;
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
            if(f==490)shot("full-lead");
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
        var previous=result;
        key(N);key(ESCAPE);key(BACKSPACE);
        expect(page==REVIEW&&result==previous&&wins[0]+wins[1]==winsBefore,"Return to full result");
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
        shot("saved");
        expect(opened.equals(home.resolve("races")),"Race directory");
        String[] pair={result.exported[0].toString(),result.exported[1].toString()};
        key(ESCAPE);
        drop(pair);draw(.01);shot("drop");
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
        shot("full-concede");
        key(ESCAPE);key(END);
        expect(page==BOARD&&!result.clear(0)&&result.winner==1,"Concede");
        shot("dnf");
    }

    private void lessons(){
        key(ESCAPE);
        for(int m=0;m<3;m++)for(int n=0;n<6;n++){
            choose(m,n);
            if(n==0)push(1370,604);else key(F6);
            expect(page==REVIEW&&lesson!=null&&looping&&frozen,"Lesson cue");
            for(int i=0;i<2;i++){
                Session s=race.game(i);
                expect(!s.ended()&&(s.bell!=null?s.bell.ticks:s.other.ticks)==lesson.tick(),"Aligned views");
            }
            if(m==0&&n==5||m==1&&n==0||m==2&&n==2){
                shot("lesson-"+m);
                key(F4);shot("lesson-alt-"+m);key(F4);
            }
            key(SPACE);
            expect(!frozen&&looping&&Math.abs(race.elapsed()-lesson.in())<1e-8,"Loop from lead");
            int wraps=0;
            for(int f=0;f<44;f++){
                double last=race.elapsed();
                draw(.2);
                if(race.elapsed()<last)wraps++;
            }
            expect(wraps==1&&looping,"Loop boundary");
            key(LEFT_BRACKET);
            expect(frozen&&!looping,"Manual step");
            key(F6);
            expect(lesson!=null&&looping&&frozen,"Recue");
            var before=race;
            double head=before.elapsed();
            for(int side=0;side<2;side++){
                if(m==1&&n==0)push(1180+187*side,round(canvas.bottom-26));
                else key(side==0?B:N);
                expect(page==READY&&drill!=null&&drill.side==side&&!ownsPointer,"Two players take over");
                var seed=drill.seed.restart();
                for(int i=0;i<2;i++){
                    Session run=race.game(i);
                    expect(run.player.x==seed.player.x&&run.player.z==seed.player.z&&run.player.vy==seed.player.vy
                            &&run.time()==seed.time()&&run.trace.splits.equals(seed.trace.splits),"Equal starts");
                }
                if(m==1&&n==0&&side==0){
                    shot("drill-ready");
                    ready();
                    super.focus(false);draw(2);super.focus(true);draw(1);
                    expect(panel==HOLD,"Hold practice");
                    key(ENTER);
                    draw(.1);shot("drill-running");
                }
                key(BACKSPACE);
                expect(page==REVIEW&&race==before&&looping&&frozen&&inputs&&rate==1
                        &&race.elapsed()==head&&drill==null,"Restore exact lesson");
            }
            key(ESCAPE);
            expect(page==ROOM&&lesson==null,"Return to lobby");
        }
    }

    private void legRace(){
        choose(Session.PORT,0);
        int total=wins[0]+wins[1];
        key(V);key(HOME);key(B);
        expect(page==READY&&drill.seed.from()==0,"First gate");
        down(W);down(SPACE);down(I);down(COMMA);
        ready();
        for(int i=0;i<100&&page==RUN;i++)draw(.05);
        held.clear();
        expect(page==DRILL_END&&race.winner()==-1&&result==null,"Practice tie");
        double time=race.time(0);
        expect(time>0&&time==race.time(1),"First gate time");
        shot("drill-tie");
        key(R);
        down(W);down(SPACE);
        ready();
        for(int i=0;i<100&&!canFinish();i++)draw(.05);
        held.clear();
        expect(canFinish()&&race.cleared(0)&&!race.stopped(1),"One player through");
        draw(.5);shot("drill-ahead");
        expect(race.time(0)==time&&race.time(1)>time,"One clock stops");
        key(ESCAPE);key(END);
        expect(page==DRILL_END&&result==null&&still()&&race.cleared(0),"Concede segment");
        shot("drill-walkover");
        key(ESCAPE);
        expect(page==REVIEW&&race.elapsed()==0&&frozen&&total==wins[0]+wins[1],"No points for practice");
        key(ESCAPE);
        expect(page==ROOM,"Back to course");
    }


    /** The two leg buttons sit just below the seek strip. Exercise both
     * targets with a synthetic pointer after each change of aspect ratio. */
    private void clickLegs() {
        choose(Session.PORT,0);
        key(F6);
        for(int layout=0;layout<2;layout++){
            push(1180,round(canvas.bottom-47));
            expect(page==REVIEW&&frozen&&!looping,"Scrub, do not start leg");
            draw(.01);
            push(380,stack()?450:round(canvas.top+190));
            expect(page==REVIEW&&looping&&frozen,"Re-cue by click");
            for(int side=0;side<2;side++){
                push(1180+187*side,round(canvas.bottom-26));
                expect(page==READY&&drill!=null&&drill.side==side,"Leg click "+side);
                key(ESCAPE);
                expect(panel==HOLD,"Pause a leg");
                push(765,663);
                expect(page==REVIEW&&frozen&&looping&&drill==null,"Back to cue");
            }
            key(F4);
        }
        key(ESCAPE);
        expect(page==ROOM,"Return to lobby");
    }

    private void checkLessonsAndLegs() {
        draw(.02); shot("room");
        for(int m=0;m<3;m++)for(int n=0;n<6;n++){
            choose(m,n);draw(.02);
            String id=m+"-"+n;
            boolean check=(m==0&&n==0)||(m==1&&n==0)||(m==2&&n==2);
            key(F6);
            expect(page==REVIEW&&lesson!=null&&looping&&frozen,"Lesson "+id);
            if(check){
                shot("cue-"+id);
                key(F4);shot("cue-alt-"+id);key(F4);
                key(F2);shot("en-cue-"+id);key(F2);
                if(m==0){
                    key(F1);shot("help");key(ESCAPE);
                    key(H);shot("clean");key(H);
                    down(TAB);draw(.02);shot("maps");held.clear();draw(.02);
                }
            }
            for(int side=0;side<2;side++){
                double at=race.elapsed();
                key(side==0?B:N);
                expect(page==READY&&drill!=null&&drill.side==side,"Take over "+id);
                expect(race.game(0).time()==race.game(1).time(),"Aligned "+id);
                if(check&&side==1){
                    shot("nrdy-"+id);key(F4);shot("nrdy-alt-"+id);key(F4);
                    key(ESCAPE);shot("pause-"+id);key(ESCAPE);
                    key(R);shot("retry-"+id);key(R);
                    down(W);down(I);ready();draw(.1);held.clear();
                    shot("nrun-"+id);
                }
                key(BACKSPACE);
                expect(page==REVIEW&&frozen&&looping&&Math.abs(race.elapsed()-at)<1e-7,"Return "+id);
            }
            key(SPACE);
            expect(looping&&!frozen&&Math.abs(race.elapsed()-lesson.in())<1e-7,"Loop start "+id);
            int wraps=0;
            for(int f=0;f<43;f++){
                double before=race.elapsed();draw(.2);
                if(race.elapsed()<before){wraps++; if(check)shot("wrap-"+id);}
                if(check&&f==9)shot("loop-"+id);
            }
            expect(wraps==1&&looping,"Loop wrap "+id);
            key(LEFT_BRACKET);expect(frozen&&!looping,"Step "+id);
            if(check)shot("free-"+id);
            key(F6);expect(frozen&&looping,"Re-cue "+id);
            key(ESCAPE);expect(page==ROOM,"Exit "+id);
        }
        choose(2,0);key(V);key(HOME);key(B);shot("bstart");
        down(W);down(SPACE);ready();
        for(int i=0;i<80&&!canFinish()&&page==RUN;i++)draw(.1);
        expect(canFinish(),"First lane done");
        held.clear();shot("concede");key(F4);shot("concede-alt");key(F4);
        key(ESCAPE);shot("early-pause");key(END);
        expect(page==DRILL_END&&race.cleared(0)&&!race.cleared(1),"Early finish");
        shot("early-end");key(F4);shot("early-end-alt");key(F4);
        key(F2);shot("en-end");key(F2);push(1025,stack()?450:round(canvas.top+166));
        expect(page==READY,"Restart");
        down(W);down(SPACE);down(I);down(COMMA);ready();
        for(int i=0;i<80&&page==RUN;i++)draw(.1);
        expect(page==DRILL_END&&race.winner()==-1,"Tie");
        held.clear();shot("tie-end");key(F4);shot("tie-end-alt");key(F4);
        key(ESCAPE);expect(page==REVIEW,"Return comparison");key(N);
        down(I);down(COMMA);ready();draw(.2);down(W);down(SPACE);
        boolean seenLead=false;
        for(int i=0;i<80&&page==RUN;i++){draw(.1);if(canFinish()&&!seenLead){shot("p2-lead");seenLead=true;}}
        held.clear();expect(page==DRILL_END&&race.winner()==1,"P2 wins");shot("p2-end");
        key(F4);shot("p2-end-alt");key(F4);push(1350,stack()?450:round(canvas.top+166));
        expect(page==REVIEW,"Return to replay");
        key(ESCAPE);expect(page==ROOM,"Finish");
    }

    @Override public void render(){
        if(done)return;
        expect(Gdx.graphics.getBackBufferWidth()==expectedWidth
                &&Gdx.graphics.getBackBufferHeight()==expectedHeight,"Window size");
        Input original=Gdx.input;
        Gdx.input=virtual(original);
        try{
            checkLessonsAndLegs();clickLegs();
            look();raceBoth();raceGhost();lessons();legRace();
            expect(!ownsPointer,"No capture");
            done=true;
            System.out.println("TwinDrillJourney "+frames+" frames, 18 lessons, B/N practice, pointer controls, early finish, tie, staggered finish and full journey OK");
            Gdx.app.exit();
        }finally{Gdx.input=original;}
    }
    public static void main(String[] args)throws Exception{
        Path top=args.length==0?Files.createTempDirectory("cutline-drill-"):Path.of(args[0]).toAbsolutePath();
        Files.createDirectories(top);
        Path out=Files.createTempDirectory(top,"view-");
        TwinDrillJourney app=new TwinDrillJourney(out);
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
