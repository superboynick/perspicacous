package bell;
import bell.game.*;
import bell.render.*;
import bell.workshop.*;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.*;
import com.badlogic.gdx.utils.BufferUtils;
import java.io.*;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import static java.lang.Math.*;
import static org.lwjgl.glfw.GLFW.*;
/** CPU sampling, then one invisible game instance. All files stay under the supplied test directory. */
public final class Dense extends Workshop {
    record Layout(String label,int slot,String text,int vertices,int edges){}
    static final long T0=System.nanoTime();
    static final int MIB=1<<20;
    static final int LIMIT=260*MIB;
    static final boolean COLD=Boolean.getBoolean("dense.cold");
    static final InkMesh scratch=new InkMesh();
    static final ArrayList<Layout> cases=new ArrayList<>();
    static Path dir;
    static PrintWriter log;
    static boolean done;
    static int glChecks;
    final Map<String,String> baseline=new HashMap<>();
    static void check(boolean value,String why){if(!value)throw new AssertionError(why);}
    static double ms(long a){return (System.nanoTime()-a)/1e6;}
    static long direct(){return ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream()
        .filter(b->"direct".equals(b.getName())).mapToLong(BufferPoolMXBean::getMemoryUsed).sum();}
    static long heap(){return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();}
    static int number(String status){
        String s=status.substring(status.indexOf('{')+1,status.indexOf('}')).trim();
        return s.isEmpty()?0:Integer.parseInt(s);
    }
    static String resources(){
        return number(Mesh.getManagedStatus())+","+number(Texture.getManagedStatus())+","+
            number(ShaderProgram.getManagedStatus())+","+number(GLFrameBuffer.getManagedStatus());
    }
    static Layout cpu(String label,int slot,String text){
        text=new Draft(text).source();
        Maze maze=new Maze(text);int[] v={0};scratch.clear();
        new Village(Stage.values()[slot],maze,scratch).draw(m->{
            check(m.depth()==0,"Unbalanced mesh stack");
            v[0]+=m.size();m.clear();
        });
        v[0]+=scratch.size();scratch.clear();
        int edges=0;
        for(int z=1;z<maze.depth-1;z++)for(int x=1;x<maze.width-1;x++){
            if(maze.at(x,z)=='#')continue;
            if(maze.at(x+1,z)=='#')edges++;
            if(maze.at(x-1,z)=='#')edges++;
            if(maze.at(x,z+1)=='#')edges++;
            if(maze.at(x,z-1)=='#')edges++;
        }
        return new Layout(label,slot,text,v[0],edges);
    }
    static String custom(int type){
        char[][] cells=new char[41][41];
        for(char[] row:cells)Arrays.fill(row,'#');
        String special="c".repeat(128)+"v".repeat(128)+"=".repeat(128)+"+".repeat(32)
            +"g".repeat(32)+"%".repeat(32)+"^".repeat(32)+"H".repeat(8)+"W".repeat(8);
        int idx=0;
        if(type==0){
            for(int j=0;j<20;j++){
                int z=39-j*2;
                Arrays.fill(cells[z],1,40,'.');
                if(j<19)cells[z-1][j%2==0?39:1]='.';
            }
            for(int i=0;i<8;i++)cells[35-4*i][20]='S';
        }else if(type==3){
            for(int z=1;z<=39;z++)for(int x=1;x<=39;x++)
                cells[z][x]=(x==1||x==39||z==1||(x+z)%3!=0)?'.':'#';
            for(int i=0;i<8;i++)cells[35-4*i][1]='S';
            cells[2][1]='.';
            cells[1][1]='@';cells[39][39]='E';
            StringBuilder data=new StringBuilder();
            for(char[] row:cells)data.append(row).append('\n');
            var floor=new Maze(data.toString());
            var nav=new Navigation(floor);
            nav.update(floor.start.x(),floor.start.z());
            for(int z=1;z<=39;z++)for(int x=1;x<=39;x++)if(cells[z][x]!='#')
                check(nav.steps(new Maze.Point(x,z))<Integer.MAX_VALUE,"disconnected combo");
            cells[39][39]='.';
        }else{
            for(int z=1;z<=39;z++)for(int x=1;x<=39;x++){
                if(x==1)cells[z][x]='.';
                else if((x+z)%2==(type==1?1:0)){
                    cells[z][x]=type==2&&idx<special.length()?special.charAt(idx++):'.';
                }
            }
            for(int i=0;i<8;i++)cells[35-4*i][1]='S';
            if(type==2)check(idx==special.length(),"special fixture incomplete");
        }
        cells[39][1]='@';cells[1][1]='E';
        StringBuilder text=new StringBuilder();
        for(char[] row:cells)text.append(row).append('\n');
        return text.toString();
    }
    static void selectCases()throws IOException{
        if(COLD){
            var store=new DraftStore(dir.resolve("profile"));
            String mixed=custom(2),snake=custom(0);
            store.save(0,null,mixed);store.save(1,null,mixed);store.save(2,null,snake);
            cases.add(cpu("red_disk",0,mixed));
            cases.add(cpu("snow_disk",1,mixed));
            cases.add(cpu("market_disk",2,snake));
            for(Layout map:cases)check(map.vertices*36L<LIMIT,"Skipped oversized mesh "+map.label);
            return;
        }
        Layout[] peaks=new Layout[6];
        try(var out=new PrintWriter(Files.newBufferedWriter(dir.resolve("seeds.csv")))){
            out.println("stage,seed,boundary_edges,static_vertices,static_bytes");
            for(int s=0;s<6;s++){
                for(int seed=0;seed<64;seed++){
                    Layout map=cpu("max"+s+"_"+seed,s,MazeMaker.create(s,seed));
                    out.printf("%d,%d,%d,%d,%d%n",s,seed,map.edges,map.vertices,map.vertices*36);
                    if(peaks[s]==null||peaks[s].vertices<map.vertices)peaks[s]=map;
                    if(seed==42)cases.add(new Layout("starter"+s,s,map.text,map.vertices,map.edges));
                }
                System.out.printf("CPU max %s %.2fMiB%n",peaks[s].label,peaks[s].vertices*36./MIB);
            }
        }
        for(int i=5;i>=0;i--)cases.add(peaks[i]);
        Layout snake=cpu("snake",1,custom(0)),checker=cpu("checker",1,custom(1)),dense=cpu("dense",1,custom(2));
        cases.add(snake);cases.add(cpu("connected",1,custom(3)));cases.add(checker);cases.add(dense);
        cases.add(cases.get(0));cases.add(checker);cases.add(dense);cases.add(snake);cases.add(cases.get(0));
        for(var map:cases){
            var plan=RoutePlan.solve(map.text,false);
            check(plan.steps()>0,"Invalid route "+map.label);
            check(map.vertices*36L<LIMIT,"Skipped oversize mesh "+map.label);
            if(map.label.equals("snake"))check(plan.steps()==798,"Snake length "+plan.steps());
            if(map.label.equals("dense")||map.label.equals("checker"))check(plan.steps()==38,"Checker length");
            Files.writeString(dir.resolve(map.label+".maze"),map.text);
        }
        System.out.printf("CPU preflight %.1f ms, max %.2fMiB%n",ms(T0),cases.stream().mapToInt(Layout::vertices).max().getAsInt()*36./MIB);
    }
    Dense(Path home){super(home,new Options(),true,true);}
    static void sync(){
        Gdx.gl.glFinish();
        int error=Gdx.gl.glGetError();
        check(error==GL20.GL_NO_ERROR,"GL error "+error);glChecks++;
    }
    void sample(Layout map,String phase,double duration,double max){
        check(map.vertices==renderer.totalTriangles()*3,"stale geometry "+map.label+" "+phase);
        check(renderer.triangles()>0,"No draw "+map.label);
        int unsafe=BufferUtils.getAllocatedBytesUnsafe();
        check(unsafe>=0&&unsafe<300*MIB,"GDX allocation guard");
        String counts=resources();
        String key=map.label+"_"+phase;
        String before=baseline.putIfAbsent(key,counts);
        if(before!=null)check(before.equals(counts),"Resource count drift "+key+" "+before+" -> "+counts);
        log.printf("%.2f,%d,%s,%s,%d,%d,%d,%d,%d,%d,%d,%d,%d,%s,%.3f,%.3f,%d%n",
            ms(T0),System.currentTimeMillis(),map.label,phase,map.slot,map.edges,slot.walk.steps(),map.vertices,
            map.vertices*36L,renderer.triangles(),heap(),direct(),unsafe,counts,duration,max,glChecks);
        log.flush();
        if(phase.equals("start"))System.out.printf("GL %-12s static=%6.1fMiB native=%6.1fMiB heap=%6.1fMiB direct=%4.1fMiB start=%.1fms%n",
            map.label,map.vertices*36./MIB,unsafe/(double)MIB,heap()/(double)MIB,direct()/(double)MIB,duration);
    }
    void visit(Layout map){
        options.zh=map.slot%2==1;
        focused=false;
        long t=System.nanoTime();
        command(SLOT+map.slot);
        if(!slot.source().equals(map.text)){
            if(rebuilding){frame(.02);sync();}
            t=System.nanoTime();
            filesDropped(new String[]{dir.resolve(map.label+".maze").toString()});
            focused=true;frame(.01);focused=false;
            check(page==Page.COURSES,"Drop failed "+map.label);
            command(YES);
        }
        for(int i=0;i<5&&rebuilding;i++)frame(.06);
        if(!rebuilding)frame(.01);
        sync();
        check(!rebuilding && slot.source().equals(map.text)&&page==Page.HOME,"preview "+map.label);
        sample(map,"preview",ms(t),0);
        t=System.nanoTime();command(TEST);frame(1./60);sync();
        check(page==Page.PLAY&&game!=null&&game.bell!=null,"race "+map.label);
        sample(map,"start",ms(t),0);
        var input=new Commands();input.forward=1;
        double[] frameTimes=new double[12];
        for(int i=0;i<frameTimes.length;i++){
            t=System.nanoTime();
            game.step(input);game.step(input);drainEvents();
            frame(1./60);sync();frameTimes[i]=ms(t);
        }
        check(game.time()>0,"Not moving");Arrays.sort(frameTimes);
        sample(map,"run",frameTimes[6],frameTimes[11]);
        t=System.nanoTime();command(AGAIN);frame(1./60);sync();
        check(game.time()==0,"bad restart");sample(map,"retry",ms(t),0);
        t=System.nanoTime();command(EDIT);frame(.02);sync();
        sample(map,"return",ms(t),0);
    }
    void disk(){
        focused=false;
        long t=System.nanoTime();
        frame(.015);sync();
        double initial=ms(t);
        check(slot.storage()==WorkshopMaps.Storage.STORED,"slot 1 not restored");
        sample(cases.get(0),"cold_preview",initial,0);
        System.out.printf("First restored red preview %.1f ms, application startup until preview %.1fms%n",initial,ms(boot));
        for(int i=0;i<12;i++){
            Layout map=cases.get(i%2==0?1:i%4==1?2:0);
            t=System.nanoTime();
            command(SLOT+map.slot);
            check(slot.storage()==WorkshopMaps.Storage.STORED&&slot.source().equals(map.text),"Not restored");
            check(rebuilding,"expected pending preview");
            command(TEST);frame(1./60);sync();
            double directTime=ms(t);
            sample(map,"direct_start",directTime,0);
            System.out.printf("Direct %d %s %.1fms native %.2fMiB%n",i,map.label,directTime,BufferUtils.getAllocatedBytesUnsafe()/(double)MIB);
            var input=new Commands();input.forward=1;
            double[] times=new double[48];
            for(int j=0;j<times.length;j++){
                t=System.nanoTime();game.step(input);game.step(input);drainEvents();
                frame(1./60);sync();times[j]=ms(t);
            }
            Arrays.sort(times);
            sample(map,"run",times[24],times[47]);
            t=System.nanoTime();command(AGAIN);frame(1./60);sync();
            sample(map,"retry",ms(t),0);
            t=System.nanoTime();command(EDIT);frame(.016);sync();
            sample(map,"return",ms(t),0);
        }
    }
    static long boot;
    @Override public void render(){
        if(done)return;
        done=true;
        var gfx=(Lwjgl3Graphics)Gdx.graphics;
        check(glfwGetWindowAttrib(gfx.getWindow().getWindowHandle(),GLFW_VISIBLE)==GLFW_FALSE,"Window visible");
        check(gfx.getBackBufferWidth()==960&&gfx.getBackBufferHeight()==540,"Unexpected viewport");
        System.out.printf("Renderer %s, %s, hidden=true, silent=%s, quality=%d%n",
            Gdx.gl.glGetString(GL20.GL_RENDERER),Gdx.gl.glGetString(GL20.GL_VERSION),silent,options.quality);
        int startNative=BufferUtils.getAllocatedBytesUnsafe();
        check(options.quality==2&&silent&&hidden,"unexpected settings");
        if(COLD)disk();else for(Layout map:cases)visit(map);
        System.out.printf("OK %d visits, %d GL checks. Initial libGDX native %d bytes.%n",COLD?12:cases.size(),glChecks,startNative);
        Gdx.app.exit();
    }
    public static void main(String[] args)throws IOException{
        Locale.setDefault(Locale.ROOT);
        dir=Path.of(args[0]).toAbsolutePath().normalize();
        check(dir.equals(Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize()),
                "Use an isolated temporary folder for the generated levels");
        System.out.println("Runtime "+System.getProperty("java.version")+" JVM heap limit "+Runtime.getRuntime().maxMemory()/MIB+"MiB");
        selectCases();
        try(var out=new PrintWriter(Files.newBufferedWriter(dir.resolve("measure.csv")))){
            log=out;
            log.println("elapsed_ms,epoch_ms,map,phase,slot,boundary_edges,walk_tiles,static_vertices,static_bytes,visible_tris,heap_bytes,jmx_direct_bytes,gdx_native_bytes,meshes,textures,shaders,fbos,elapsed_or_median_ms,worst_frame_ms,checks");
            boot=System.nanoTime();
            var app=new Dense(dir.resolve("profile"));
            var cfg=Launcher.configuration(app,true,true);
            cfg.setWindowedMode(960,540);cfg.setInitialVisible(false);cfg.disableAudio(true);
            new Lwjgl3Application(app,cfg);
            check(done,"Incomplete");
            System.out.printf("After dispose libGDX native %d bytes, direct %d bytes, elapsed %.1f ms%n",BufferUtils.getAllocatedBytesUnsafe(),direct(),ms(T0));
        }
    }
}
