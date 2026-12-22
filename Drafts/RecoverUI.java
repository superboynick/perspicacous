package bell;

import bell.game.Aim;
import bell.game.Commands;
import bell.game.Run;
import bell.workshop.DraftStore;
import bell.workshop.Challenges;
import bell.workshop.MapReplay;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static com.badlogic.gdx.Input.Keys.*;

/** Exercise the actual menus, renderer, autosave and 120 Hz game with process-local input. */
public final class RecoverUI extends Workshop {
    private static final String STRAIGHT="""
            #######
            #..E..#
            #.....#
            #..S..#
            #.....#
            #.....#
            #.....#
            #..@..#
            #######
            """;
    private final Set<Integer> down=new HashSet<>(), edges=new HashSet<>();
    private final Path report;
    private int checks;
    private int unrecovered;
    private String[] wanted=new String[6];
    private int x,y,button=-1,click=-1,frames;
    private boolean finished, grab;

    private RecoverUI(Path folder){
        super(folder.resolve("profile"),new Options(),true,true);
        report=folder;
        options.zh=true;
    }

    private Input virtual(Input backend){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (p,m,args)->switch(m.getName()){
                    case "getX" -> x;
                    case "getY" -> y;
                    case "isKeyPressed" -> down.contains((Integer)args[0]);
                    case "isKeyJustPressed" -> edges.contains((Integer)args[0]);
                    case "isButtonPressed" -> button==(Integer)args[0];
                    case "isButtonJustPressed" -> click==(Integer)args[0];
                    case "setCursorCatched","setCursorPosition" -> throw new AssertionError("Native pointer");
                    default -> m.invoke(backend,args);
                });
    }

    @Override protected void captureMouse(boolean on){grab=on;}

    private void verify(boolean ok,String name){
        checks++;
        if(!ok)throw new AssertionError(name+" / frame "+frames+" / "+page+" / slot "+(level+1));
    }

    private void step(double seconds){
        ++frames;
        frame(seconds);
        verify(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"OpenGL");
        verify(grab==(page==Page.PLAY && race.mode!=WorkshopRace.Mode.DEMO),"Mouse capture");
        edges.clear();
        click=-1;
    }
    private void step(){step(1./60);}
    private void startKey(int key){down.add(key);edges.add(key);}
    private void key(int key){startKey(key);step();down.remove(key);}

    private void point(float u,float v){
        float scale=Gdx.graphics.getWidth()/canvas.span;
        x=Math.round((u-canvas.left)*scale);
        y=Math.round((v-canvas.top)*scale);
    }

    private void cell(int col,int row){
        point(board.x0+(col+.5f)*board.size,board.z0+(row+.5f)*board.size);
    }
    private void press(int which){click=button=which;step();}
    private void release(){button=-1;step();}

    private void button(float u,float v,int action){
        point(u,v);
        verify(ui.at(canvas.mouseX(x),canvas.mouseY(y))==action,"Button "+action);
        press(Input.Buttons.LEFT);
        release();
    }

    private void save(String name){
        Pixmap p=Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try {PixmapIO.writePNG(Gdx.files.absolute(report.resolve(name+".png").toString()),p,2,true);}
        finally {p.dispose();}
    }

    void paintBrush(char tile){
        int index=MapBoard.TOOLS.indexOf(tile);
        button(50+(index%2)*133,193+(index/2)*56,TILE+index);
        verify(brush==index,"brush");
    }

    private static int deviations(String before,String after){
        int delta=0;
        for(int i=0;i<before.length();i++)if(before.charAt(i)!=after.charAt(i))delta++;
        return delta;
    }

    private void drag(int oldX,int newX,int row,int stride){
        int dir=Integer.signum(newX-oldX);
        cell(oldX,row);press(Input.Buttons.LEFT);
        for(int x=oldX; x!=newX;) {
            x+=Math.min(Math.abs(newX-x),stride)*dir;
            cell(x,row);step();
        }
        release();
    }

    void markers()throws IOException{
        step();step(.2);
        verify(slot.starter(),"fresh start");
        String before=slot.source();
        save("markers-before");
        // Straight line through row 8 includes a seal and breakable gate.
        int[] rows={8,8};
        char[] markers={'@','E'};
        for(int k=0;k<2;k++){
            char marker=markers[k];
            paintBrush(marker);
            drag(1,11,rows[k],10);
            String quick=slot.source();verify(slot.draft.at(11,rows[k])==marker,"quick target");
            key(Z);verify(slot.starter(),"undo quick");
            key(Y);verify(slot.source().equals(quick),"redo quick");
            key(Z);verify(slot.starter(),"undo quick again");
            drag(1,11,rows[k],1);
            String slow=slot.source();verify(slot.draft.at(11,rows[k])==marker,"slow target");
            int changed=deviations(before,slow);
            System.out.printf("move %c target=11,8 quick_delta=%d slow_delta=%d equal=%s seals=%d gate=%c%n",marker,deviations(before,quick),changed,quick.equals(slow),slot.draft.count('S'),slot.draft.at(9,8));
            System.out.printf("    row 8 originally %s%n             at speed %s%n             when slow %s%n",before.split("\n")[8],quick.split("\n")[8],slow.split("\n")[8]);
            verify(slow.equals(maps.store.load(0)),"saved slow move");
            if(k==0){step(.2);step(.2);step(.2);save("markers-slow");}
            key(Z);verify(slot.starter(),"undo slow");
        }
        paintBrush('@');
        cell(6,12);press(Input.Buttons.LEFT);
        for(int z=11;z>=5;z--){cell(6,z);step();}
        for(int z=6;z<=12;z++){cell(6,z);step();}
        release();
        System.out.printf("move spawn over S then back to original tile %s deviations=%d seals=%d gate=%c%n",
                slot.starter()?"unchanged":"CHANGED",deviations(before,slot.source()),slot.draft.count('S'),slot.draft.at(9,8));
        if(!slot.starter())key(Z);
        verify(slot.starter(),"end of markers");
        paintBrush('E');
        cell(12,2);press(Input.Buttons.LEFT);
        for(int z=3;z<=12;z++){cell(12,z);step();}
        for(int z=11;z>=2;z--){cell(12,z);step();}
        release();
        System.out.printf("move bell over S then back to original tile %s deviations=%d seals=%d gate=%c%n",
                slot.starter()?"unchanged":"CHANGED",deviations(before,slot.source()),slot.draft.count('S'),slot.draft.at(9,8));
        if(!slot.starter())key(Z);
        verify(slot.starter(),"end of markers");
    }

    void make(int idx)throws IOException{
        key(NUM_1+idx);
        verify(slot.starter()&&slot.index==idx,"slot before editing");
        paintBrush('^');
        // Hand-edit the top three rows. The slot is now the only copy.
        for(int row=1;row<4;row++){
            cell(2,row);press(Input.Buttons.LEFT);
            cell(4+idx,row);step();
            release();
        }
        String text=slot.source();
        verify(!slot.starter() && text.equals(maps.store.load(idx)),"custom map stored "+idx);
        verify(text.equals(new WorkshopMaps(home).select(idx).source()),"reopen stored draft");
        wanted[idx]=text;
        Files.writeString(report.resolve("proof-only-slot-"+(idx+1)+".txt"),text);
        System.out.printf("drawn slot=%d code=%s springs=%d stored=%s%n",idx+1,slot.code(),slot.draft.count('^'),slot.storage());
    }

    void drop(Path file){
        filesDropped(new String[]{file.toString()});
        step();
        for(int i=0;i<500 && page==Page.HOME;i++)step();
        verify(page==Page.COURSES,"import confirmation");
    }

    void replace(int idx)throws IOException{
        int[] fast={N,B,HOME};
        key(NUM_1+idx);
        verify(slot.source().equals(wanted[idx]),"preserved before replacement");
        if(idx<3)key(fast[idx]);
        if(idx==3){key(J);key(NUM_3);key(ENTER);}
        if(idx==4){drop(Files.writeString(report.resolve("source.maze"),STRAIGHT));key(ENTER);}
        if(idx==5){
            Path path=Challenges.expert(5,1).export(report);
            key(NUM_2);drop(path);key(ENTER);
        }
        verify(slot.index==idx && !slot.source().equals(wanted[idx]) && page==Page.HOME,"replaced right slot");
        String after=slot.source();
        key(Z);verify(wanted[idx].equals(slot.source()),"undo replacement");
        key(Y);verify(after.equals(slot.source()),"redo replacement");
        verify(closeWindow(),"safe close? "+idx);
        var reopened=new WorkshopMaps(home).select(idx);
        verify(after.equals(reopened.source())&&!reopened.draft.canUndo(),"reopen after replacement");
        int copies=0;
        try(var files=Files.walk(home)){
            for(var f:files.filter(Files::isRegularFile).toList()){
                String name=f.getFileName().toString();
                if((name.endsWith(".txt")||name.endsWith(".maze"))&&Files.readString(f).equals(wanted[idx]))copies++;
            }
        }
        if(copies==0)unrecovered++;
        System.out.printf("replaced slot=%d code=%s current=%s undo_then_redo=OK close=allowed reopened_undo=%s prior_copies=%d%n",
            idx+1,slot.code(),reopened.storage(),reopened.draft.canUndo(),copies);
    }

    private void run()throws IOException{
        markers();
        for(int i=0;i<6;i++)make(i);
        key(NUM_1);step(.2);step(.2);step(.2);save("handmade");
        for(int i=0;i<6;i++)replace(i);
        key(NUM_1);step(.2);step(.2);step(.2);key(ESCAPE);
        verify(page==Page.QUIT,"exit message");
        save("reported-safe");key(ESCAPE);
        verify(page==Page.HOME,"cancel exit");
        System.out.printf("checks=%d frames=%d unrecovered=%d/6 JDK=%s%n",checks,frames,unrecovered,System.getProperty("java.version"));
    }

    @Override public void render(){
        if(finished)return;
        Input actual=Gdx.input;
        try {
            Gdx.input=virtual(actual);focused=true;
            run();
            finished=true;
        }catch(IOException bad){
            throw new AssertionError(bad);
        }finally{
            Gdx.input=actual;
            Gdx.app.exit();
        }
    }

    public static void main(String[] args)throws IOException{
        Path report=Files.createDirectory(Path.of(args[0]).toAbsolutePath());
        RecoverUI app=new RecoverUI(report);
        var config=Launcher.configuration(app,true,true);
        config.setWindowedMode(Integer.parseInt(args[1]),Integer.parseInt(args[2]));
        new Lwjgl3Application(app,config);
        if(!app.finished)throw new AssertionError("Interrupted");
    }
}
