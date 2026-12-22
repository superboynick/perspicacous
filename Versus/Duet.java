package bell;

import bell.ui.Canvas;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;

import java.io.*;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static bell.TwinDesk.Page.*;
import static bell.TwinDesk.Panel.NONE;
import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static com.badlogic.gdx.Input.Keys.*;
import static com.badlogic.gdx.graphics.GL20.*;
import static java.lang.Math.*;

/** A silent 60 Hz capture of the shipped app. The two players are virtual
 * keys. The comparison shots are real input tapes. The only edit during
 * the full live race is an explicit cut from its second gate to the end. */
public final class Duet extends TwinDesk {
    static final int LENGTH=3600, FPS=60;
    static final int[] CUTS={0,240,340,440,960,1260,1360,1440,1800,2160,2400,2640,2760,3060,3360,3460};
    final Path out;
    final boolean proof;
    final int width,height;
    final byte[] rgba;
    final ByteBuffer pixels;
    final boolean[] held=new boolean[512],old=new boolean[512];
    final int[] progress={0,0},after={-1,-1};
    int f,sourceFrame,skipped,stillCount;
    boolean hiddenGap,done;
    PrintWriter marks;
    Process encoder;
    OutputStream pipe;
    DuetClips voices;
    TwinResult match;
    final Set<Integer> photos=new TreeSet<>();

    Duet(Path dir,int width,boolean proof){
        super(null,Versus.defaults(),true);
        out=dir;
        this.proof=proof;
        this.width=width;
        height=width*9/16;
        rgba=new byte[width*height*4];
        pixels=ByteBuffer.allocateDirect(rgba.length);
        options.zh=true;
        options.quality=2;
        options.showFps=false;
        options.motion=58;
        options.effects=82;
        options.music=68;
        for(int i:CUTS){photos.add(i+22);photos.add(i+61);}
        photos.addAll(List.of(7,95,118,126,198,222,518,580,690,697,704,733,797,865,929,957,960,965,1013,1080,1110,1146,
                1210,1338,1420,1568,1608,1720,1784,1927,1980,2095,2115,2133,2190,2269,2338,2455,2511,
                2588,2696,2743,2844,2928,3009,3044,3118,3212,3288,3328,3351,3426,3500,3558,3589));
    }

    private Input virtual(Input real){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (self,method,args)->switch(method.getName()){
                case "getX","getY"->0;
                case "isKeyPressed"->held[(int)args[0]];
                case "isKeyJustPressed"->{int k=(int)args[0];yield held[k]&&!old[k];}
                case "isButtonJustPressed","isButtonPressed"->false;
                case "setCursorCatched","setCursorPosition"->throw new AssertionError("System input");
                default->method.invoke(real,args);
            });
    }
    @Override protected void capture(boolean enable){}
    @Override protected void open(Path path){ throw new AssertionError("Unexpected export"); }
    @Override void focus(boolean focused){}
    @Override void paint(float dt){if(!hiddenGap)super.paint(dt);}
    private void require(boolean ok,String problem){
        if(!ok)throw new AssertionError(problem+" at "+f+" / "+page);
    }
    @Override public void create(){
        super.create();
        sound.dispose();
        voices=new DuetClips(out);
        sound=new TwinAudio(options,voices);
        try{
            int w=Gdx.graphics.getBackBufferWidth(),h=Gdx.graphics.getBackBufferHeight();
            require(w==width&&h==height,"Back buffer was "+w+"x"+h);
            Files.createDirectories(out.resolve("stills"));
            marks=new PrintWriter(Files.newBufferedWriter(out.resolve("play.csv")));
            marks.println("frame,cut,world,map,page,menu,layout,action,playhead,left,right,goals1,goals2,won,keys1,keys2,skipped");
            if(proof)return;
            encoder=new ProcessBuilder("ffmpeg","-hide_banner","-loglevel","error","-n","-f","rawvideo",
                    "-pixel_format","rgba","-video_size",width+"x"+height,"-framerate","60","-i","pipe:0",
                    "-vf","vflip,scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv420p",
                    "-color_range","tv","-colorspace","bt709","-color_primaries","bt709","-color_trc","bt709",
                    "-c:v","libx264","-threads","5","-preset","fast","-crf","17","-movflags","+faststart",
                    out.resolve("master.mp4").toString()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            pipe=encoder.getOutputStream();
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private void keys(int... buttons){
        System.arraycopy(held,0,old,0,held.length);
        Arrays.fill(held,false);
        for(int key:buttons)held[key]=true;
    }
    private void either(int side,boolean forward,boolean reset){
        if(forward){held[side==0?W:I]=true;held[side==0?SPACE:COMMA]=true;}
        if(reset)held[side==0?Input.Keys.E:O]=true;
    }
    private void raceKeys(){
        for(int i=0;i<2;i++){
            int n=race.game(i).trace.splits.size();
            if(n!=progress[i]){
                progress[i]=n;
                after[i]=i==0?14:24;
            }
            either(i,true,--after[i]==0);
        }
    }
    private void apply(){
        frame(1d/FPS);
        sourceFrame++;
    }
    private void cutToFinish(){
        require(page==RUN&&progress[0]>=2&&progress[1]>=2,"Gate 2");
        TwinAudio real=sound;
        real.stopEffects();
        sound=new TwinAudio(options,false);
        hiddenGap=true;
        try{
            while(race.elapsed()<14.20){
                raceKeys();
                apply();
                keys();
                skipped++;
                require(page==RUN&&skipped<=630,"Live cut");
            }
        }finally{
            hiddenGap=false;
            sound.dispose();
            sound=real;
        }
        require(progress[0]>=5&&progress[1]>=5,"Gate 5");
    }
    private void lobby(int world,int index){
        if(page!=ROOM)room();
        if(stack())layout();
        choose(world,index);
        chooseEvent(TwinSet.Event.PAIR);
    }
    private void compare(int world,int index,double start,boolean wide){
        lobby(world,index);
        start(TwinSet.Event.WATCH);
        require(tags[0].equals("PUSH")&&tags[1].equals("ROOKIE"),"Route order");
        seek(start);
        if(wide)layout();
        clean=true;
        frozen=false;
    }
    private void script(){
        voices.frame=f;
        keys();
        if(f==0)compare(0,5,7.10,false);
        if(f==240)lobby(2,0);
        if(f==340)keys(F1);
        if(f>348&&f<434){
            either(0,true,f>392&&f<421);
            either(1,true,f>392&&f<421);
        }
        if(f==438)keys(ESCAPE);
        if(f==440)keys(ENTER);
        if(f==960)cutToFinish();
        if(f>440&&f<1260&&(page==READY||page==RUN))raceKeys();
        if(f==1260){
            require(page==BOARD&&result.replayable()&&result.winner==0,"Keyboard finish");
            match=result;
            lobby(1,0);
        }
        if(f==1360)keys(F6);
        if(f==1440){
            require(looping&&frozen&&lesson.tick()==855,"F6");
            keys(SPACE);
        }
        if(f==1800){
            require(looping&&rate==1,"Half speed");
            compare(1,0,7.62,false);
        }
        if(f==2160){
            require(race.game(0).trace.splits.size()==5&&race.game(1).trace.splits.size()==5,"Five drones");
            compare(0,0,5.88,false);
        }
        if(f==2400)compare(2,2,5.67,true);
        if(f==2640){
            // Reopen the round recorded at 440, including both start delays.
            lobby(2,0);
            event=TwinSet.Event.PAIR;
            result=match;
            tags[0]="P1";tags[1]="P2";
            sound.stage(2,0);
            resultReplay(false);
            seek(.85);
        }
        if(f==2760)keys(B);
        if(f==3060){
            require(page==DRILL_END&&race.winner()==1,"P2 beats a late start");
            keys(R);
        }
        if(f>2760&&f<3360&&f!=3060&&(page==READY||page==RUN)){
            either(0,f>=2898,false);
            either(1,true,false);
        }
        if(f==3360)require(page==DRILL_END&&race.winner()==-1,"Same reaction, tie");
        if(f==3460)lobby(2,0);
        apply();
        if(f==441)require(page==READY&&panel==NONE,"Countdown");
        if(f==2761)require(drill!=null&&drill.seed.from()==0,"Same start");
        if(f==3461)require(page==ROOM&&panel==NONE,"Lobby outro");
    }
    private final DuetBoard captions=new DuetBoard(this);
    private void compose(){captions.paint();}
    private static int chapter(int frame){
        int i=CUTS.length-1;
        while(i>0&&CUTS[i]>frame)i--;
        return i;
    }
    private String chord(int i){
        StringBuilder s=new StringBuilder();
        if(held[i==0?W:I])s.append(i==0?"W":"I");
        if(held[i==0?SPACE:COMMA])s.append(i==0?"+SPACE":"+COMMA");
        if(held[i==0?Input.Keys.E:O])s.append(i==0?"+E":"+O");
        return s.toString();
    }
    private void index(){
        var r=race;
        marks.printf(Locale.ROOT,"%d,%d,%d,%d,%s,%s,%s,%s,%.9f,%.9f,%.9f,%d,%d,%d,%s,%s,%d%n",f,chapter(f),
                set.mode()+1,set.course()+1,page,panel,stack()?"stack":"side",
                drill!=null?"drill":lesson!=null?"lesson":event,r==null?0:r.elapsed(),r==null?0:r.time(0),
                r==null?0:r.time(1),r==null?-1:r.game(0).trace.splits.size(),r==null?-1:r.game(1).trace.splits.size(),
                r==null?-2:r.winner(),chord(0),chord(1),skipped);
        if(Arrays.binarySearch(CUTS,f)>=0)System.out.printf(Locale.ROOT,"%4d %d-%d %s %.3f%n",
                f,set.mode()+1,set.course()+1,page,r==null?0:r.elapsed());
    }
    private void write() throws IOException{
        if(proof&&!photos.contains(f))return;
        pixels.clear();
        Gdx.gl.glPixelStorei(GL_PACK_ALIGNMENT,1);
        Gdx.gl.glReadPixels(0,0,width,height,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
        pixels.rewind().get(rgba);
        if(pipe!=null)pipe.write(rgba);
        if(photos.contains(f)){
            Pixmap p=new Pixmap(width,height,Pixmap.Format.RGBA8888);
            try{
                for(int i=3;i<rgba.length;i+=4)rgba[i]=(byte)255;
                p.getPixels().put(rgba).rewind();
                String name=String.format(Locale.ROOT,"%04d.png",f);
                PixmapIO.writePNG(Gdx.files.absolute(out.resolve("stills").resolve(name).toString()),p,2,true);
                stillCount++;
            }finally{p.dispose();}
        }
    }
    @Override public void render(){
        if(done)return;
        Input oldInput=Gdx.input;
        Gdx.input=virtual(oldInput);
        try{
            for(;f<LENGTH;f++){
                script();
                index();
                compose();
                write();
                require(Gdx.gl.glGetError()==GL_NO_ERROR,"GL error");
            }
            require(stillCount==photos.size()&&sourceFrame==LENGTH+skipped,"Frame count");
            marks.close();
            if(marks.checkError())throw new IOException("Could not write frame table");
            if(pipe!=null){
                pipe.close();
                if(!encoder.waitFor(180,TimeUnit.SECONDS)||encoder.exitValue()!=0)
                    throw new IOException("FFmpeg failed");
            }
            voices.frame=LENGTH;
            done=true;
            System.out.println("Done "+LENGTH+" frames + "+skipped+" omitted, "+stillCount+" photos");
            Gdx.app.exit();
        }catch(Exception e){
            throw new RuntimeException(e);
        }finally{
            Gdx.input=oldInput;
            if(!done&&marks!=null)marks.close();
            if(!done&&encoder!=null)encoder.destroy();
        }
    }
    @Override public void dispose(){
        super.dispose();
        voices.close();
    }
    public static void main(String[] args)throws Exception{
        if(args.length<1)throw new IllegalArgumentException("Choose a fresh folder for the capture.");
        Path dir=Path.of(args[0]).toAbsolutePath();
        Files.createDirectory(dir);
        boolean proof=Arrays.asList(args).contains("--proof");
        int width=Arrays.asList(args).contains("--preview")?960:1920;
        Duet app=new Duet(dir,width,proof);
        var cfg=Versus.configuration(app,true,true);
        cfg.setDecorated(false);
        cfg.setResizable(false);
        cfg.setWindowedMode(app.width,app.height);
        new Lwjgl3Application(app,cfg);
        if(!app.done)throw new AssertionError("Incomplete capture");
    }
}
