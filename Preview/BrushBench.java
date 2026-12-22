package bell;

import bell.game.*;
import bell.render.*;
import bell.workshop.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.glutils.*;
import com.badlogic.gdx.utils.BufferUtils;
import java.nio.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.zip.CRC32;
import static org.lwjgl.glfw.GLFW.*;

public final class BrushBench extends Workshop {
    static Path base;
    static PrintWriter log;
    static int loops, measure;
    static boolean done;
    static int rebuilt, first, strokes, readings;
    static final int W=768,H=432;
    final ByteBuffer pixels = ByteBuffer.allocateDirect(W*H*4);
    final FrameBuffer target;
    public BrushBench(Path home) {
        super(home,new Options(),true,true);
        target=null;
    }
    static void check(boolean v,String label){if(!v)throw new AssertionError(label);}
    static void sync(){
        Gdx.gl.glFinish();
        check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"GL error");
        readings++;
    }
    static int vertices(String text,int stage){
        int[] total={0};
        InkMesh pen=new InkMesh();
        new Village(Stage.values()[stage],new Maze(text),pen).draw(batch->{
            total[0]+=batch.size();
            batch.clear();
        });
        return total[0]+pen.size();
    }
    record Sample(String layout,int count) {}
    static Sample[] cases(int i){
        String source=MazeMaker.create(i,42);
        Maze maze=new Maze(source);
        int x=maze.start.col(),z=maze.start.row();
        int k=source.indexOf('@');
        int col=-1;
        for(int shift:new int[]{-maze.width-1,1,maze.width+1,-1}){
            char v=source.charAt(k+shift);
            if (v=='.'){col=k+shift;break;}
        }
        if(col<0)col=source.indexOf('.');
        String modified=source.substring(0,col)+"#"+source.substring(col+1);
        String radio=source.substring(0,col)+"v"+source.substring(col+1);
        String empty=MazeMaker.create(i,89);
        return Arrays.stream(new String[]{source,modified,source,radio,modified,radio,empty,source})
            .map(s->new Sample(s,vertices(s,i))).toArray(Sample[]::new);
    }
    private FrameBuffer sink;
    private long crc(){
        sink.begin();
        pixels.clear();
        Gdx.gl.glReadPixels(0,0,W,H,GL20.GL_RGBA,GL20.GL_UNSIGNED_BYTE,pixels);
        sink.end();
        var value=new CRC32();
        pixels.rewind();value.update(pixels);
        sync();
        return value.getValue();
    }
    void collect(int lap,int index,int id,Sample s){
        if(!slot.source().equals(s.layout)){
            boolean changed=slot.draft.replace(s.layout);
            check(changed,"no change");
            slot.draft.finish();
            slot.refresh();
        }
        direction=3;
        SceneRenderer last=renderer;
        long begin=System.nanoTime();
        command(CAMERA);
        frame(1./60);
        sync();
        double duration=(System.nanoTime()-begin)*1e-6;
        if(last!=renderer)rebuilt++;
        check(renderer.totalTriangles()*3==s.count,"stale stage "+index+" #"+id+" "+renderer.totalTriangles()*3+" expected "+s.count);
        check(renderer.triangles()>0 && direction==0,"empty preview");
        long nativeBytes=BufferUtils.getAllocatedBytesUnsafe();
        long front=0,right=0;
        if(lap==0||lap==loops-1){
            Options low=new Options();
            low.quality=0;low.motion=0;
            Session view=slot.newRace();
            view.player.look(0,-.07f);
            renderer.seek(view,low);
            renderer.draw(view,low,null,0,null,sink);
            front=crc();
            view.player.look(1.570796f,0);
            renderer.draw(view,low,null,0,null,sink);
            right=crc();
            check(front!=right,"incorrect orientation");
        }
        if(lap>0)strokes++;
        log.printf("%d,%d,%d,%d,%d,%.4f,%d,%08x,%08x,%d%n",lap,index,id,s.count,renderer.triangles(),duration,nativeBytes,front,right,last==renderer?0:1);
    }
    @Override public void render(){
        if(done)return;
        done=true;
        Lwjgl3Graphics gfx=(Lwjgl3Graphics)Gdx.graphics;
        check(glfwGetWindowAttrib(gfx.getWindow().getWindowHandle(),GLFW_VISIBLE)==GLFW_FALSE,"visible");
        check(hidden&&silent,"device");
        focused=false;
        sink=new FrameBuffer(Pixmap.Format.RGBA8888,W,H,false);
        frame(.016);sync();
        Sample[][] cases=new Sample[6][];
        for(int i=0;i<6;i++)cases[i]=cases(i);
        try{
            for(int lap=0;lap<loops;lap++){
                for(int i=0;i<6;i++){
                    command(SLOT+i);
                    frame(.016);sync();
                    for(int j=1;j<cases[i].length;j++)collect(lap,i,j,cases[i][j]);
                    log.flush();
                }
            }
        } finally {sink.dispose();}
        Gdx.app.exit();
    }
    public static void main(String[] args) throws IOException{
        Locale.setDefault(Locale.ROOT);
        base=Path.of(args[0]).toAbsolutePath();
        loops=Integer.parseInt(args[1]);
        try (var file=Files.newBufferedWriter(base.resolve("frames.csv"))){
            log=new PrintWriter(file,true);
            log.println("lap,slot,case,vertices,visible,ms,gdx,front,right,newRenderer");
            var app=new BrushBench(base.resolve("isolated"));
            var cfg=Launcher.configuration(app,true,true);
            cfg.setWindowedMode(960,540);cfg.setInitialVisible(false);cfg.disableAudio(true);
            new Lwjgl3Application(app,cfg);
            check(done&&strokes==(loops-1)*42,"incomplete sweep");
            check(BufferUtils.getAllocatedBytesUnsafe()==0,"leaked native resources");
            System.out.printf("%s checked %d edits, %d renderer replacements incl warmup, %d GL checks, 0 native bytes after dispose%n",
                System.getProperty("java.version"),strokes,rebuilt,readings);
        }
    }
}
