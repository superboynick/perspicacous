package bell;

import bell.game.Run;
import bell.game.Commands;
import java.nio.ByteBuffer;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.GL20;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static com.badlogic.gdx.Input.Keys.*;

/** Compare local duels, circuits, and 24 challenge files using live physics and isolated files. */
public final class RaceNight extends Cutline {
    private final Set<Integer> held=new HashSet<>(), pressed=new HashSet<>();
    private final Path folder, ghosts;
    private boolean done;
    private int frames,imported,plays,stalls,fails,countLegs,paired,different,duels,rematches,restored,practiced,checkedTicks;
    private final List<String> log=new ArrayList<>(List.of("file,seconds,costed_seconds,stall_after_step,wall_frame_s,charged_extra_s,objective_count,guide_minus_friend_s,challenge_retries_before_first_clear,duel_winner"));
    private String title;
    private int activeGap;

    private RaceNight(Path root, Path ghosts)throws IOException {
        super(Files.createTempDirectory(root,"profile-"),new Options(),true);
        options.zh=true;
        options.quality=0;
        folder=root;
        this.ghosts=ghosts;
    }
    private Input virtualInput(Input original) {
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (proxy,method,args)->switch(method.getName()) {
                    case "getX","getY" -> 1;
                    case "isKeyPressed" -> held.contains((Integer)args[0]);
                    case "isKeyJustPressed" -> pressed.contains((Integer)args[0]);
                    case "isButtonPressed","isButtonJustPressed" -> false;
                    case "setCursorCatched","setCursorPosition" -> throw new AssertionError("Native pointer request");
                    default -> method.invoke(original,args);
                });
    }
    @Override protected void captureMouse(boolean on){}
    @Override protected void openRaceFolder(Path folder){throw new AssertionError("Unexpected folder");}
    @Override public void advance(double seconds, Commands input){super.advance(0,input);}
    @Override protected void menuInput(float dt){super.menuInput(1.f/60);}

    private void check(boolean ok,String what){if(!ok)throw new AssertionError(title+" frame "+frames+": "+what);}
    private void frame() {
        frames++;
        super.render();
        check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"GL");
        check(page!=Page.REPLAY || viewer.valid(),"recording");
        pressed.clear();
    }
    private void key(int code) {held.add(code); pressed.add(code);frame();held.remove(code);}

    private void page(Page p){check(page==p,"wanted "+p+" got "+page);}
    private void close(double got,double expected,String why){
        check(Math.abs(got-expected)<1.e-8,why+" "+got+" != "+expected);
    }
    private int tick(Session run){return run.bell==null?run.other.ticks:run.bell.ticks;}
    private Map<String,Integer> scoresOnDisk() throws IOException {
        var map=new TreeMap<String,Integer>();
        try(var paths=Files.walk(home)){
            for(Path p:paths.filter(Files::isRegularFile).toList()){
                var name=home.relativize(p).toString();
                if(!name.equals("settings.properties"))map.put(name,Arrays.hashCode(Files.readAllBytes(p)));
            }
        }
        return map;
    }
    private static ByteBuffer inputs(Tape tape){
        byte[] encoded=tape.encoded();
        int offset=36+16*tape.splits().size();
        if(encoded.length-offset-4!=18*tape.ticks())throw new IllegalArgumentException("Choose a clean pilot");
        return ByteBuffer.wrap(encoded,offset,18*tape.ticks()).slice();
    }
    private int freeze(ByteBuffer in,int n) {
        // Consecutive clean steps with held axes and unchanging look. Trigger
        // a 0.25s catch-up frame here without changing any input. If no such
        // stretch exists, freeze on the way into the terminal tick.
        ArrayList<Integer> choices=new ArrayList<>();
        outer:for(int i=1;i+30<n;i++){
            int a=18*i;
            for(int j=1;j<30;j++){
                int b=a+18*j;
                if((in.getShort(a)&~124)!=in.getShort(b)||in.getLong(a+2)!=in.getLong(b+2)
                        ||in.getLong(a+10)!=in.getLong(b+10))continue outer;
            }
            choices.add(i);
        }
        return choices.isEmpty()?n-1:choices.get(choices.size()/2);
    }
    private void feed(Tape tape,double charge){
        page(Page.PLAY);
        check(game.key()==tape.key()&&game.time()==0,"bad pilot start");
        ByteBuffer in=inputs(tape);
        var track=tape.inputs();
        Commands c=new Commands();
        activeGap=charge>0?freeze(in,tape.ticks()):-1;
        int step=0;
        while(step<tape.ticks()){
            game.player.yaw=in.getFloat(step*18+2);
            game.player.pitch=in.getFloat(step*18+6);
            track.read(step+1,c);
            if(step==activeGap){
                stalls++;
                super.advance(.25+charge,c);
                step=Math.min(step+30,tape.ticks());
            }else{
                super.advance(1./120,c);step++;
            }
            double expected=step/120.0+(step>activeGap?charge:0);
            check(tick(game)==step,"executed ticks");
            close(game.time(),expected,"live time");
            checkedTicks++;
        }
        plays++;
        check(game.state()==Run.State.CLEARED,"pilot failed on "+game.key()+" after "+step);
        close(game.time(),tape.duration()+charge,"finish");
        check(game.trace.splits.size()==tape.splits().size(),"objectives");
        for(int i=0;i<tape.splits().size();i++){
            var a=tape.splits().get(i);
            var b=game.trace.splits.get(i);
            int ticks=Math.round(a.time()*120);
            float time=(float)(ticks/120.+(ticks>activeGap?charge:0));
            check(a.seal()==b.seal()&&a.x()==b.x()&&a.z()==b.z()&&b.time()==time,"split "+i);
        }
    }
    private void lose(){
        page(Page.PLAY);
        Commands c=new Commands();
        c.forward=1;
        super.advance(1./120,c);
        c.clear();
        for(int i=0;i<150*120&&!game.ended();i++)super.advance(1./120,c);
        check(game.state()==Run.State.LOST,"expected deliberate loss: "+game.key());
        fails++;
    }
    private void halfRun(){
        page(Page.PLAY);
        Commands c=new Commands();
        super.advance(155.25,c);
        check(game.time()==0,"charged intro");
        c.forward=1;
        super.advance(1./120,c);
        super.advance(.8275,c);
        close(game.time(),1./120+.8275,"preview retry");
        check(tick(game)==31,"catchup not capped");
        double stopped=game.time();
        key(P);page(Page.PAUSE);
        key(F1);page(Page.HELP);key(LEFT);key(ESCAPE);page(Page.PAUSE);
        check(mode==game.mode,"changed world on pausing");
        key(DOWN);key(DOWN);key(DOWN);key(ENTER);page(Page.SETTINGS);
        key(K);page(Page.KEYS);key(ESCAPE);page(Page.SETTINGS);key(ESCAPE);page(Page.PAUSE);
        super.advance(55,c);
        close(game.time(),stopped,"charged pause");
        if(circuit!=null || duel!=null){
            key(DOWN);key(ENTER);page(circuit!=null?Page.END_CIRCUIT:Page.END_DUEL);
            key(ESCAPE);page(Page.PAUSE);close(game.time(),stopped,"charged cancellation");
        }
        key(R);page(Page.PLAY);
        check(game.time()==0,"retry clock");
    }
    private void practiceEnd(){
        page(Page.REPLAY);
        key(END);Tape tape=viewer.recording();
        double elapsed=tape.duration();
        int pos=viewer.tickNumber();
        close(viewer.time(),elapsed,"replay finish");
        var player=tape.player();
        player.seek(Math.max(0,elapsed-3));
        key(B);page(Page.PRACTICE);
        check(waitingForPractice() && practiceLeg()==null,"entry while moving");
        close(activeRun().time(),player.session().time(),"practice target");
        check(tick(activeRun())==player.tickNumber(),"wrong exact practice tick");
        super.advance(36,new Commands());close(activeRun().time(),player.session().time(),"idle drill");
        key(R);key(ESCAPE);page(Page.REPLAY);
        check(viewer.tickNumber()==pos&&viewer.paused(),"changed replay");
        close(viewer.time(),elapsed,"replay changed");
        key(ESCAPE);restored++;
    }
    private void practiceLoss(){
        page(Page.REPLAY);
        key(END);check(viewer.recording().state()==Run.State.LOST,"wrong loss");
        var last=viewer.splits().rows.get(viewer.splits().rows.size()-1);
        check(last.event()==RaceSplits.Event.LOSS && Double.isNaN(last.totalDelta()),"compared lost run");
        practiceEnd();
    }
    private void practiceSuggested(Tape tape)throws IOException{
        page(Page.RESULTS);
        var original=game;
        var files=scoresOnDisk();
        var best=scores.best(game.key());
        double stopped=game.time();
        double circuitBefore=circuit==null?Double.NaN:circuit.elapsed(game);
        var leg=suggestedLeg();
        if(leg==null)return;
        key(B);page(Page.PRACTICE);
        check(waitingForPractice() && practiceLeg()==leg,"bad leg");
        close(opponent().time(),stopped,"practice reference time");
        int step=tick(activeRun());
        ByteBuffer in=inputs(tape);
        var track=tape.inputs();
        Commands c=new Commands();
        track.read(step+1,c);
        if(c.active()){
            while(!practiceDone()&&step<tape.ticks()){
                activeRun().player.yaw=in.getFloat(step*18+2);
                activeRun().player.pitch=in.getFloat(step*18+6);
                track.read(step+1,c);
                super.advance(1./120,c);step++;
            }
            check(practiceDone()&&activeRun().state()!=Run.State.LOST,"drill not done");
            if(leg.event()==RaceSplits.Event.EXIT)check(step==tape.ticks(),"drill missed exit");
            else check(step==Math.round(tape.splits().get(leg.number()-1).time()*120),"wrong finish trigger");
            practiced++;
        }
        key(R);key(ESCAPE);page(Page.RESULTS);
        check(game==original && scores.best(game.key())==best && files.equals(scoresOnDisk()),"practice polluted PB");
        close(game.time(),stopped,"practice changed clock");
        if(circuit!=null)close(circuit.elapsed(game),circuitBefore,"practice charged circuit");
    }

    private void vsRival(Tape pilot,Tape rival) {
        page(Page.RESULTS);
        check(racingRival()&&opponent().time()==rival.duration(),"stale rival");
        key(T);page(Page.REPLAY);
        var rows=viewer.splits();
        check(rows.comparison==RaceSplits.Reference.RIVAL,"wrong comparison");
        double sum=0;
        boolean order=false;
        for(int i=0;i<pilot.splits().size();i++)order|=pilot.splits().get(i).seal()!=rival.splits().get(i).seal();
        if(order)different++;
        for(var row:rows.rows){
            sum+=row.segmentDelta();
            close(sum,row.totalDelta(),"non-additive split");
            if(row.event()==RaceSplits.Event.OBJECTIVE&&row.first()!=row.number())paired++;
            if(row.event()==RaceSplits.Event.OBJECTIVE&&row.number()<pilot.splits().size()){
                close(row.totalDelta(),row.until()-rival.splits().get(row.number()-1).time(),"wrong opponent ordinal");
            }
            countLegs++;
        }
        close(sum,game.time()-rival.duration(),"end delta");
        practiceEnd();page(Page.RESULTS);
    }
    private void duel(Tape a,Tape b,double delay) throws IOException {
        page(Page.COURSES);check(a.key()==mode*100+level,"duel course");
        var before=scoresOnDisk();
        key(J);page(Page.DUEL);key(ENTER);
        halfRun();
        check(duel.player()==0&&opponent()==null,"no clean duel start");
        feed(a,delay);page(Page.DUEL);
        check(duel.phase()==Duel.Phase.HANDOFF,"no handoff");
        var first=duel.opponent();
        key(ENTER);page(Page.PLAY);halfRun();
        if(a.key()==2||a.key()==100){
            lose();page(Page.DUEL);
            check(duel.phase()==Duel.Phase.LOST&&duel.player()==1,"failed hand");
            key(ESCAPE);page(Page.END_DUEL);key(ESCAPE);page(Page.DUEL);key(R);
        }
        check(duel.player()==1&&duel.opponent()==first,"changed hand");
        feed(b,0);page(Page.DUEL);
        long delta=Math.round((a.duration()+delay)*1000)-Math.round(b.duration()*1000);
        int who=delta>0?1:delta<0?0:-1;
        check(duel.winner()==who,"wrong winner");
        close(duel.gap(),Math.abs(delta)/1000.,"duel gap");
        duels++;
        key(ENTER);check(duel.first()==1&&duel.player()==1&&duel.opponent()==null,"rematch order");
        feed(b,0);key(ENTER);feed(b,0);
        page(Page.DUEL);
        check(duel.winner()==-1 && (who<0||duel.wins(who)==1),"tie changed wins");
        rematches++;
        key(ESCAPE);page(Page.COURSES);
        check(duel==null&&before.equals(scoresOnDisk()),"duel polluted scores");
    }
    private void rival(Path path) throws IOException {
        var t=RaceExchange.read(path).tape();
        var guide=GuideRuns.get(t.mode(),t.index());
        title=path.getFileName().toString();
        filesDropped(new String[]{path.toString()});frame();page(Page.REPLAY);
        check(viewer.shared&&viewer.recording().key()==t.key(),"rival mismatch");
        key(V);page(Page.PLAY);
        check(racingRival()&&opponent().time()==t.duration(),"no challenge");
        imported++;
        halfRun();
        if(t.key()==2||t.key()==100){
            lose();page(Page.RESULTS);key(T);practiceLoss();page(Page.RESULTS);key(R);
        }
        double fee=.5375;
        feed(t,fee);
        int gap=activeGap;
        check(racingRival()&&suggestedLeg()!=null,"missing recommendation");
        check(Math.abs(suggestedLeg().segmentDelta()-fee)<.0001,"wrong charge");
        vsRival(t,t);practiceSuggested(t);
        key(R);feed(t,0);vsRival(t,t);
        check(suggestedLeg()==null,"suggestion on tie");
        key(R);feed(guide,0);vsRival(guide,t);
        practiceSuggested(guide);
        key(ESCAPE);
        duel(t,guide,fee);
        long gapMs=Math.round((t.duration()+fee)*1000)-Math.round(guide.duration()*1000);
        log.add(title+","+t.duration()+","+(t.duration()+fee)+","+gap+","+(.25+fee)+","+fee+","+t.splits().size()+","+(guide.duration()-t.duration())+
                ","+(t.key()==2||t.key()==100?2:1)+","+(gapMs>0?"P2":gapMs<0?"P1":"tie"));
        System.out.println("Race "+title+" passed at "+t.duration()+"; charge after #"+gap);
    }
    private void tour(int m)throws IOException {
        title="Circuit-"+(m+1);
        selectCampaign(m);
        key(M);key(ENTER);page(Page.PLAY);
        double total=0;
        int tries=0;
        for(int i=0;i<6;i++){
            double leg=0;
            page(Page.PLAY);check(mode==m && level==i && circuit.index()==i,"circuit order");
            close(circuit.elapsed(game),total,"leg start");
            halfRun();leg+=.8275+1./120;tries++;
            close(circuit.elapsed(game),total+leg,"first retry");
            if(game.key()==2||game.key()==100){
                lose();page(Page.RESULTS);leg+=game.time();
                key(T);practiceLoss();page(Page.RESULTS);
                key(ESCAPE);page(Page.END_CIRCUIT);key(ESCAPE);page(Page.RESULTS);
                close(circuit.elapsed(game),total+leg,"post loss");
                key(R);tries++;
            }
            var p=RaceExchange.read(ghosts.resolve((m+1)+"-"+(i+1)+".ctape")).tape();
            if(i<5){
                var g=GuideRuns.get(m,i);
                feed(g,0);leg+=g.duration();page(Page.RESULTS);
                key(R);tries++;
                close(circuit.elapsed(game),total+leg,"post-clear retry");
            }
            feed(p,.875);
            leg+=p.duration()+.875;
            total+=leg;
            if(i<5){page(Page.RESULTS);practiceSuggested(p);}else page(Page.CIRCUIT);
            key(T);practiceEnd();
            close(circuit.elapsed(game),total,"post result practice");
            if(i<5)key(ENTER);
        }
        page(Page.CIRCUIT);
        var score=circuit.result();
        check(score.retries()==tries,"retry mismatch");
        close(score.total(),total,"circuit total");
        close(new CircuitBook(home).best(m).total(),total,"circuit save");
        System.out.println(title+" "+Catalog.time(total)+"; retries "+tries);
        key(ENTER);page(Page.COURSES);
    }
    private void tests()throws IOException{
        try(var list=Files.list(ghosts)){
            for(Path p:list.sorted().toList())if(p.toString().endsWith(".ctape"))rival(p);
        }
        for(int m=0;m<3;m++)tour(m);
        Files.write(folder.resolve("races.csv"),log);
        System.out.printf("PASS %d user files, %d clears, %d stalls, %d losses, %d finish restorations, %d completed drills%n",imported,plays,stalls,fails,restored,practiced);
        System.out.printf("Compared %d progress rows, %d multi-hit groups, %d races in a different order, %d duels, %d rematch ties%n",countLegs,paired,different,duels,rematches);
        System.out.printf("Checked %d active clock samples and %d hidden UI frames%n",checkedTicks,frames);
        done=true;
    }
    @Override public void render(){
        if(done)return;
        Input original=Gdx.input;
        try{
            Gdx.input=virtualInput(original);focused=true;frame();tests();
        }catch(IOException e){throw new AssertionError(e);}
        finally{Gdx.input=original;Gdx.app.exit();}
    }
    public static void main(String[] args)throws IOException{
        RaceNight app=new RaceNight(Files.createDirectories(Path.of(args[0])),Path.of(args[1]));
        var config=Launcher.configuration(app,true,true);
        config.setWindowedMode(Integer.parseInt(args[2]),Integer.parseInt(args[3]));
        new Lwjgl3Application(app,config);
        if(!app.done)throw new AssertionError("aborted");
    }
}
