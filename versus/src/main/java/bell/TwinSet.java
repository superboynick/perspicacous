package bell;

import bell.game.Run;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Only the actual input tapes are distributed. A lane always runs the
 * complete physics of its own copy of the course. There is no movie player. */
final class TwinSet {
    enum Event { PAIR, CHASE, WATCH }
    record Line(Tape tape, String tag, String label, String chinese) {
        String name(boolean zh) { return zh ? chinese : label; }
    }
    record Pair(Line a,Line b) {}

    private final Catalog catalog = new Catalog();
    private final List<Line>[][] library;
    private Line firstFile, secondFile;
    private int other=1,selection;
    private int mode = Session.PORT, course;
    private Event event = Event.PAIR;

    @SuppressWarnings("unchecked")
    TwinSet() {
        library = (List<Line>[][])new List<?>[Catalog.MODES][];
        for(int i=0;i<Catalog.MODES;i++) library[i] = (List<Line>[])new List<?>[Catalog.COUNTS[i]];
    }

    int mode(){return mode;}
    int course(){return course;}
    Event event(){return event;}
    Session preview(){return catalog.preview(mode,course);}

    void select(int world,int map) {
        if(world==mode && map==course) return;
        if(world<0 || world>=Catalog.MODES || map<0 || map>=Catalog.COUNTS[world])
            throw new IllegalArgumentException("Unknown course");
        mode=world;
        course=map;
        selection=0;
        other=1;
    }
    void choose(Event pick) { event=pick; }

    private boolean hasDrop() {
        return secondFile!=null && secondFile.tape.mode()==mode && secondFile.tape.index()==course;
    }
    int count(){return lines().size()+(hasDrop()?(firstFile==null?1:2):0);}
    int picked(){return selection;}
    boolean usingDrop(){return hasDrop() && selection>=lines().size();}
    void cycle(int direction){
        int old=selection;
        selection=Math.floorMod(selection+direction,count());
        if(selection==other)other=old;
    }
    void cycleLeft(int direction){
        other=Math.floorMod(other+direction,count());
        if(other==selection)other=Math.floorMod(other+direction,count());
    }
    void swap(){int old=other;other=selection;selection=old;}
    private Line at(int slot){
        int n=lines().size();
        return slot<n?lines().get(slot):slot==n?secondFile:firstFile;
    }
    Line selected(){return at(selection);}

    /** Racing a recording always leaves the first lane free for the player.
     * In the two-replay view either camera can pick any of the tapes. */
    Pair heat(Event pick) {
        if(pick==Event.PAIR) return new Pair(null,null);
        Line rival=selected();
        if(pick==Event.CHASE)return new Pair(null,rival);
        return new Pair(at(other),rival);
    }

    /** Keep both previous selections intact if either file fails to load. */
    void load(String[] paths) throws IOException {
        if(paths==null || paths.length<1 || paths.length>2)throw new IOException("Choose one or two files");
        Tape first=paths.length==2?RaceExchange.read(Path.of(paths[0])).tape():null;
        Tape second=RaceExchange.read(Path.of(paths[paths.length-1])).tape();
        if(first!=null && first.key()!=second.key())throw new IOException("Courses differ");
        select(second.mode(),second.index());
        firstFile=first==null?null:new Line(first,"A","File A","录像 A");
        secondFile=new Line(second,"B",first==null?"Imported":"File B",first==null?"导入录像":"录像 B");
        selection=lines().size();
        other=first==null?0:selection+1;
        event=first==null?Event.CHASE:Event.WATCH;
    }

    List<Line> lines(){
        if(library[mode][course]==null) library[mode][course]=read();
        return library[mode][course];
    }
    private List<Line> read(){
        List<Line> list=new ArrayList<>();
        String id=(mode+1)+"-"+(course+1)+".ctape";
        readPath(list,"/versus/Relay/Rookie/"+id,"ROOKIE","Rookie","入门");
        readPath(list,"/versus/Relay/Push/"+id,"PUSH","Push","进阶");
        if(course==0 || mode==Session.PORT)add(list,"-easy","EASY","First run","首通");
        if(mode==Session.SNOW && course==0){
            add(list,"-fast","FAST","Fast throws","快投");
            add(list,"-s","FIVE","Five catches","五次接枪");
            add(list,"-chain","CHAIN","Chain","连弯");
        }
        if(mode==Session.PORT)add(list,"-keys","KEYS","Keys only","纯键盘");
        add(list,"","RIVAL","Challenger","挑战者");
        Tape guide=GuideRuns.get(mode,course);
        if(guide==null)throw new IllegalStateException("Missing course guide");
        list.add(new Line(guide,"GUIDE","S guide","S 级示范"));
        return List.copyOf(list);
    }
    private void add(List<Line> out,String suffix,String tag,String en,String zh){
        String path="/versus/lines/"+(mode+1)+"-"+(course+1)+suffix+".ctape";
        readPath(out,path,tag,en,zh);
    }
    private void readPath(List<Line> out,String path,String tag,String en,String zh){
        try(InputStream input=TwinSet.class.getResourceAsStream(path)){
            Tape t=Tape.read(input,mode*100+course);
            if(t==null || t.state()!= Run.State.CLEARED)throw new IOException("Recording header");
            Tape.Player p=t.player();
            p.seek(t.duration());
            if(!p.finished() || !p.valid() || p.session().state()!=Run.State.CLEARED)
                throw new IOException("Recording playback");
            out.add(new Line(t,tag,en,zh));
        }catch(IOException bad){throw new IllegalStateException("Cannot replay "+path,bad);}
    }
}
