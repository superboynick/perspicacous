package bell.render;

import bell.Options;
import bell.Session;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Stage;
import bell.game.Trace;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.GLFrameBuffer.FrameBufferBuilder;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

import static com.badlogic.gdx.graphics.GL20.*;
import static java.lang.Math.*;

/**
 * Static geometry and the sun's shadow map are reused for every retry.
 * The landscape and view model use separate perspective projections. The final
 * ink pass reads eye distance from alpha, before the 2D instruments are drawn.
 */
public final class SceneRenderer implements Disposable {
    private final ShaderProgram world=shader("scene","scene"), sky=shader("screen","sky"),
            ink=shader("screen","print"),depth=shader("depth","depth");
    private final InkMesh pen=new InkMesh();
    private final List<InkMesh.Batch> buildings=new ArrayList<>();
    private final InkMesh.Batch actors=new InkMesh.Batch(false), hands=new InkMesh.Batch(false);
    private final Mesh screen;
    private final Texture noise;
    private Texture vaultLight;
    private FrameBuffer sunmap, canvas;
    public final PerspectiveCamera camera=new PerspectiveCamera();
    private final PerspectiveCamera handView=new PerspectiveCamera();
    private final OrthographicCamera light=new OrthographicCamera();
    private final Vector3 sun=new Vector3(.5f,.87f,-.41f).nor();
    private final Vector3 temp=new Vector3();
    private final Gauntlet gun=new Gauntlet();
    private final Spirits spirits=new Spirits();
    private final Sparks sparks=new Sparks();
    private final GhostRunner.Live racer=new GhostRunner.Live();
    private Trace.Sample liveSample;

    private int cachedKey=-1, shadowSize, visibleTris, staticTris, batchCount;
    private String cachedLayout;
    private float smoothedSpeed, tether, lean, recoil, running, crouch, demon, rush;
    private float lastYaw, lastPitch, swayX, swayY, time;
    private Session active;
    private final WellMotion depthMotion=new WellMotion();
    // x and y are the apparent position when facing north, r is angular size.
    private static final float[][][] LIGHTS={
            {{.43f,.32f,.158f},{-.42f,.38f,.096f},{.32f,.39f,.123f},
             {-.19f,.28f,.145f},{-.52f,.41f,.139f},{.29f,.36f,.166f}},
            {{.34f,.36f,.098f},{-.42f,.39f,.108f},{.5f,.32f,.113f},
             {.09f,.46f,.075f},{-.39f,.34f,.109f},{.28f,.33f,.113f}},
            {{.39f,.40f,.092f},{-.38f,.33f,.111f},{.57f,.36f,.116f},
             {-.59f,.27f,.134f},{.28f,.35f,.105f},{-.22f,.34f,.101f}}
    };

    public SceneRenderer() {
        screen=new Mesh(true,3,0,VertexAttribute.Position());
        screen.setVertices(new float[]{-1,-1,0, 3,-1,0, -1,3,0});
        Pixmap pixels=new Pixmap(256,256, Pixmap.Format.RGBA8888);
        Random rng=new Random(53577);
        for(int i=0;i<65536;i++) pixels.drawPixel(i%256,i/256,(rng.nextInt(256)<<24)|255);
        noise=new Texture(pixels);
        pixels.dispose();
        noise.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat);
        noise.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        camera.near=.085f; camera.far=300;
        handView.near=.015f; handView.far=5f; handView.fieldOfView=66;
        handView.direction.set(0,0,-1);
        handView.up.set(0,1,0);
    }

    private static ShaderProgram shader(String vs,String fs) {
        ShaderProgram program=new ShaderProgram(Gdx.files.internal("shaders/"+vs+".vert"),
                Gdx.files.internal("shaders/"+fs+".frag"));
        if(!program.isCompiled()) throw new IllegalStateException(vs+" / "+fs+"\n"+program.getLog());
        return program;
    }

    private static FrameBuffer target(int w,int h) {
        FrameBufferBuilder builder=new FrameBufferBuilder(w,h);
        builder.addBasicColorTextureAttachment(Pixmap.Format.RGBA8888);
        builder.addDepthRenderBuffer(0x81A6); // GL_DEPTH_COMPONENT24, for the long sight lines
        FrameBuffer fb=builder.build();
        fb.getColorBufferTexture().setFilter(Texture.TextureFilter.Nearest,Texture.TextureFilter.Nearest);
        return fb;
    }

    public void prepare(Session session, Options options) {
        if(active!=session) {
            active=session;
            smoothedSpeed=tether=lean=recoil=running=crouch=demon=rush=swayX=swayY=time=0;
            lastYaw=session.player.yaw; lastPitch=session.player.pitch;
            if(session.mode==Session.DEPTHS)depthMotion.reset(session.player);
            sparks.clear();
        }
        int size=options.quality==0?1024:options.quality==1?2048:3072;
        // Different workshop maps can share a stage. Only the static meshes and
        // their shadows depend on the layout. Keep the camera and shaders alive.
        String layout=session.bell==null?null:session.bell.maze.layout;
        boolean changed=cachedKey!=session.key() || !Objects.equals(layout,cachedLayout);
        if(!changed && shadowSize==size) return;
        if(changed) {
            if(cachedKey!=session.key())trimBuildings(0);
            batchCount=0;
            staticTris=0;
            pen.clear();
            if(vaultLight!=null){vaultLight.dispose();vaultLight=null;}
            if(session.mode==Session.DEPTHS)
                vaultLight=new Underkeep(session.bell,pen,session.palette).draw(this::flush);
            else if(session.bell!=null) new Village(session.bell.stage,session.bell.maze,pen).draw(this::flush);
            else session.other.scenery(pen,this::flush);
            flush(pen);
            trimBuildings(batchCount);
            cachedKey=session.key();
            cachedLayout=layout;
        }
        if(sunmap==null || shadowSize!=size) {
            if(sunmap!=null) sunmap.dispose();
            sunmap=target(size,size);
            shadowSize=size;
        }
        bakeShadow(session);
    }

    /** Supply the interpolated opponent for the next draw only. */
    public void liveRacer(Trace.Sample rival) { liveSample=rival; }

    public void emit(Cue e, int style) { sparks.emit(e,style); }
    public void seek(Session session,Options options) {
        active=null;
        prepare(session,options);
        time=(float)session.time();
        smoothedSpeed=min(31,session.player.speed);
        running=session.player.grounded?min(1,smoothedSpeed/10):0;
        crouch=session.player.low?1:0;
        lean=session.player.bank;
        tether=session.player.pull>0?1:0;
        demon=session.player.powered()?1:0;
        rush=min(1,max(0,(smoothedSpeed-10)*.061f));
    }
    public int triangles() { return visibleTris; }
    public int totalTriangles() { return staticTris; }

    private void trimBuildings(int keep) {
        while(buildings.size()>keep)buildings.remove(buildings.size()-1).dispose();
    }

    private void flush(InkMesh data) {
        if(data.size()>0) {
            // A wall edit usually leaves the other districts the same size.
            // Reuse the buffers, but always replace vertices and bounds.
            if(batchCount==buildings.size())buildings.add(new InkMesh.Batch(true));
            InkMesh.Batch batch=buildings.get(batchCount++);
            batch.set(data);
            staticTris+=batch.triangles();
        }
        data.clear();
    }

    private void bakeShadow(Session session) {
        float w=session.width(), d=session.depth();
        float span=(float)hypot(w,d)+24;
        sun.set(.53f,.91f,-.44f).nor();
        light.viewportWidth=light.viewportHeight=span;
        light.near=.1f;
        light.far=span*2.7f;
        light.position.set(sun).scl(span*1.24f).add(w*.5f,4,d*.5f);
        light.direction.set(sun).scl(-1);
        light.up.set(0,1,0);
        light.normalizeUp();
        light.update();
        sunmap.begin();
        Gdx.gl.glDisable(GL_BLEND);
        Gdx.gl.glDisable(GL_CULL_FACE);
        Gdx.gl.glEnable(GL_DEPTH_TEST);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glDepthFunc(GL_LEQUAL);
        Gdx.gl.glClearColor(1,1,1,1);
        Gdx.gl.glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        depth.bind();
        depth.setUniformMatrix("u_light",light.combined);
        for(InkMesh.Batch b:buildings)b.draw(depth);
        sunmap.end();
    }

    private void cameras(Session session,Options options,float dt,int w,int h,CameraOffset offset) {
        Runner p=session.player;
        float motion=options.cameraMotion();
        time+=dt;
        float smooth=1-(float)exp(-15*dt);
        float quick=1-(float)exp(-23*dt);
        float speed=min(31,p.speed);
        smoothedSpeed+=(speed-smoothedSpeed)*smooth;
        running+=((p.grounded?min(1,speed/10):0)-running)*smooth;
        crouch+=((p.low?1:0)-crouch)*quick;
        tether+=((p.pull>0?1:0)-tether)*quick;
        demon+=((p.powered()?1:0)-demon)*smooth;
        lean+=(p.bank-lean)*smooth;
        float peak=p.powered()?.113f:.182f;
        recoil=min(1,max(0,p.gun/peak));
        if(session.mode==Session.DEPTHS){
            var chain=session.bell.chainMoves;
            float since=session.bell.ticks-chain.shotAt+(offset==null?0:offset.fraction);
            recoil=chain.firedInHand()?max(0,1-since/(peak*Run.HZ)):0;
        }
        float dx=(float)IEEEremainder(p.yaw-lastYaw,PI*2), dy=p.pitch-lastPitch;
        float f=1/max(.002f,dt);
        swayX+=(max(-1,min(1,dx*f*.26f))-swayX)*smooth;
        swayY+=(max(-1,min(1,dy*f*.26f))-swayY)*smooth;
        lastYaw=p.yaw; lastPitch=p.pitch;
        rush+=(min(1,max(0,(speed-10f)*.061f))-rush)*smooth;
        boolean well=session.mode==Session.DEPTHS;
        float roll=motion*(1.4f*lean+2.11f*crouch+session.roll());
        float bounce=motion*(.021f*running*(float)sin(p.stride*2)-.087f*(float)sin(p.landing*PI/.19f));
        if(well){
            depthMotion.sample(session.bell,dt,offset==null?0:offset.fraction,motion,
                    smoothedSpeed,rush,demon,lean,crouch,running);
            bounce=depthMotion.bounce;
            roll=depthMotion.roll;
        }
        camera.viewportWidth=w;
        camera.viewportHeight=h;
        camera.fieldOfView=options.fov+motion*(min(4,smoothedSpeed*.36f)+rush*6.6f+demon*1.9f);
        if(well)camera.fieldOfView=options.fov+depthMotion.fov;
        camera.position.set(p.x,p.eyeY()+bounce,p.z);
        if(offset!=null)camera.position.add(offset.x,offset.y,offset.z);
        camera.direction.set(p.fx(),p.fy(),p.fz()).nor();
        camera.up.set(0,1,0);
        camera.normalizeUp();
        camera.rotate(roll,camera.direction.x,camera.direction.y,camera.direction.z);
        camera.update();
        // Wider than 16:9 keeps the hands near the lower right third.
        handView.viewportWidth=max(w,h*1.55f); handView.viewportHeight=h;
        handView.update();
    }

    public void draw(Session s,Options options,Trace ghost,float dt) {
        draw(s,options,ghost,dt,null);
    }

    public void draw(Session s,Options options,Trace ghost,float dt,CameraOffset offset) {
        draw(s,options,ghost,dt,offset,null);
    }

    /** An optional target is used by the movie exporter. Its dimensions
     * are independent of the desktop resolution and window decorations. */
    public void draw(Session s,Options options,Trace ghost,float dt,CameraOffset offset,FrameBuffer output) {
        Trace.Sample opponent=liveSample;
        liveSample=null;
        prepare(s,options);
        int bw=output==null?Gdx.graphics.getBackBufferWidth():output.getWidth();
        int bh=output==null?Gdx.graphics.getBackBufferHeight():output.getHeight();
        if(bw<1||bh<1) return;
        float scale=options.quality==2?min(1.5f,1800f/bh):min(1f,(options.quality==0?720f:1080f)/bh);
        scale=min(scale,3840f/bw);
        int w=max(1,round(bw*scale)),h=max(1,round(bh*scale));
        if(canvas==null||canvas.getWidth()!=w||canvas.getHeight()!=h) {
            if(canvas!=null) canvas.dispose();
            canvas=target(w,h);
            canvas.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        }
        cameras(s,options,dt,w,h,offset);
        Runner p=s.player;
        pen.clear();
        if(s.bell!=null) spirits.build(pen,s.bell,time);
        else s.other.actors(pen,time);
        sparks.draw(pen,dt/(float)s.tickCost(),camera);
        if(opponent!=null) racer.draw(pen,opponent,s,camera);
        else {
            racer.reset();
            if(options.ghost) sparks.ghost(pen,ghost,s,camera);
        }
        actors.set(pen);
        pen.clear();
        float fx=options.cameraMotion();
        if(s.bell!=null) gun.draw(pen,time,p.stride,running*fx,crouch,recoil,tether,demon,
                swayX*fx,swayY*fx,p.speed,s.bell,fx);
        else s.other.hands(pen,time,swayX*fx,swayY*fx);
        hands.set(pen);

        canvas.begin();
        Gdx.gl.glDisable(GL_BLEND);
        Gdx.gl.glDisable(GL_CULL_FACE);
        Gdx.gl.glDisable(GL_DEPTH_TEST);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glClearColor(.22f,.26f,.39f,1);
        Gdx.gl.glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        noise.bind(0);
        drawSky(s);
        Gdx.gl.glEnable(GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(GL_LEQUAL);
        if(vaultLight!=null)vaultLight.bind(2);
        sunmap.getColorBufferTexture().bind(1);
        noise.bind(0);
        world.bind();
        world.setUniformi("u_noise",0);
        world.setUniformi("u_depth",1);
        world.setUniformi("u_vault",vaultLight==null?0:2);
        world.setUniformf("u_vaultScale",1f/s.width(),1f/s.depth());
        world.setUniformf("u_clock",time);
        world.setUniformMatrix("u_camera",camera.combined);
        world.setUniformMatrix("u_light",light.combined);
        world.setUniformf("u_eye",camera.position);
        world.setUniformf("u_sun",sun);
        rgb(world,"u_fog",s.palette.fog()); rgb(world,"u_shade",s.palette.shade());
        world.setUniformf("u_hand",0f);
        world.setUniformf("u_style",(float)s.mode);
        world.setUniformf("u_weather",s.bell!=null&&(s.bell.stage==Stage.MARKET||s.bell.stage==Stage.ECLIPSE)?1:0f);
        world.setUniformf("u_range",s.mode==Session.DEPTHS?40f:s.mode==Session.PORT?117f:s.mode==Session.SNOW?78f:72f);
        world.setUniformf("u_flash",max(0,recoil*3.5f-2.5f)*fx);
        world.setUniformf("u_shadowStep",1f/shadowSize);
        visibleTris=0;
        for(InkMesh.Batch b:buildings) if(camera.frustum.boundsInFrustum(b.x,b.y,b.z,b.w,b.h,b.d)){
            b.draw(world);
            visibleTris+=b.triangles();
        }
        actors.draw(world);
        Gdx.gl.glClear(GL_DEPTH_BUFFER_BIT);
        world.setUniformf("u_eye",0,0,0);
        world.setUniformf("u_hand",1f);
        world.setUniformMatrix("u_camera",handView.combined);
        hands.draw(world);
        visibleTris+=actors.triangles()+hands.triangles();
        canvas.end();
        Gdx.gl.glDisable(GL_DEPTH_TEST);
        if(output!=null)output.begin();
        else Gdx.gl.glViewport(0,0,bw,bh);
        noise.bind(1);
        canvas.getColorBufferTexture().bind(0);
        ink.bind();
        ink.setUniformi("u_world",0); ink.setUniformi("u_noise",1);
        float line=max(1,h/837f);
        ink.setUniformf("u_step",line/w,line/h);
        ink.setUniformf("u_ink",.98f);
        ink.setUniformf("u_style",(float)s.mode);
        ink.setUniformf("u_time",time);
        ink.setUniformf("u_motion",fx);
        boolean well=s.mode==Session.DEPTHS;
        ink.setUniformf("u_flow",well?depthMotion.x:0,well?depthMotion.y:0);
        ink.setUniformf("u_rush",well?depthMotion.lines:rush);
        ink.setUniformf("u_cut",well?depthMotion.cut:0);
        ink.setUniformf("u_pain",min(1,p.hurt*2.1f));
        ink.setUniformf("u_demon",demon);
        screen.render(ink,GL_TRIANGLES);
        if(output!=null)output.end();
    }

    private void drawSky(Session s) {
        sky.bind();
        sky.setUniformi("u_noise",0);
        float tan=(float)tan(toRadians(camera.fieldOfView*.5));
        sky.setUniformf("u_forward",camera.direction);
        sky.setUniformf("u_right",temp.set(camera.direction).crs(camera.up).nor().scl(tan*camera.viewportWidth/camera.viewportHeight));
        sky.setUniformf("u_up",temp.set(camera.up).scl(tan));
        float[] lamp=LIGHTS[s.mode==Session.DEPTHS?0:s.mode][s.index];
        sky.setUniformf("u_sun",temp.set(lamp[0],lamp[1],-1).nor());
        sky.setUniformf("u_radius",lamp[2]);
        rgb(sky,"u_top",s.palette.sky());
        rgb(sky,"u_horizon",s.palette.horizon());
        rgb(sky,"u_disc",s.palette.sun());
        sky.setUniformf("u_time",time);
        sky.setUniformf("u_style",(float)s.mode);
        sky.setUniformf("u_stage",(float)s.index);
        screen.render(sky,GL_TRIANGLES);
    }

    private static void rgb(ShaderProgram shader,String name,int rgb) {
        shader.setUniformf(name,(rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f);
    }

    @Override public void dispose(){
        trimBuildings(0);
        if(vaultLight!=null)vaultLight.dispose();
        world.dispose(); sky.dispose(); ink.dispose(); depth.dispose();
        actors.dispose(); hands.dispose(); screen.dispose(); noise.dispose();
        if(sunmap!=null) sunmap.dispose();
        if(canvas!=null) canvas.dispose();
    }
}
