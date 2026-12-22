package bell;

import bell.game.Run;
import bell.render.CameraOffset;
import bell.render.SceneRenderer;
import bell.ui.Canvas;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;

import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static com.badlogic.gdx.graphics.GL20.*;
import static java.lang.Math.*;

/** Two independent cameras and shadow maps. A single output surface can
 * serve both lanes because the first is drawn to the window before reuse. */
final class TwinView implements Disposable {
    private final SceneRenderer[] eyes={new SceneRenderer(),new SceneRenderer()};
    private final CameraOffset[] offsets={new CameraOffset(),new CameraOffset()};
    private final Texture[] posters=new Texture[3];
    private final SpriteBatch batch=new SpriteBatch(64);
    private final Matrix4 projection=new Matrix4();
    private final TwinHud hud=new TwinHud();
    private final Options optical=new Options();
    private final Canvas c;
    private FrameBuffer target;
    private int w,h;
    TwinView(Canvas c) {
        this.c=c;
        String[] names={"bell","snow","port"};
        for(int i=0;i<posters.length;i++){
            Texture t=new Texture(Gdx.files.internal("versus/"+names[i]+".png"),true);
            t.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);
            posters[i]=t;
        }
    }

    void reset(TwinRace race,Options options) {
        hud.reset();
        for(int i=0;i<2;i++){
            offsets[i].reset();
            eyes[i].seek(race.game(i),options);
        }
    }
    void before(TwinRace race){
        for(int i=0;i<2;i++)offsets[i].beforeTick(race.game(i).player);
    }
    void event(int lane,bell.game.Cue cue,int mode){eyes[lane].emit(cue,mode);}
    int triangles(int i){return eyes[i].triangles();}

    void draw(TwinDesk desk,float delta){
        w=max(1,Gdx.graphics.getBackBufferWidth());
        h=max(1,Gdx.graphics.getBackBufferHeight());
        Gdx.gl.glViewport(0,0,w,h);
        Gdx.gl.glClearColor(.04f,.042f,.074f,1);
        Gdx.gl.glClear(GL_COLOR_BUFFER_BIT);
        Gdx.gl.glDisable(GL_DEPTH_TEST);
        projection.setToOrtho2D(0,0,w,h);
        batch.setProjectionMatrix(projection);
        c.resize(w,h);
        if(desk.page==TwinDesk.Page.ROOM || desk.page==TwinDesk.Page.BOARD){
            art(desk.set.mode(),desk.page==TwinDesk.Page.BOARD);
            return;
        }
        // Side-by-side on standard displays. Stacked views give a wide field
        // on 4:3 screens. The player may change this during a race.
        boolean stack=desk.stack();
        // The lesson text and segment actions live between the views. Leave
        // both HUDs their own space even on a tall display or a wide split.
        int gap=stack&&(desk.drill!=null||desk.lesson!=null&&!desk.clean)&&!desk.map
                ?round(64*min(w/1600f,h/900f)):0;
        int width=max(1,stack?w:w/2);
        int height=max(1,stack?(h-gap)/2:h);
        int quality=desk.options.quality;
        float scale=min(1f,min((quality==0?1440f:2560f)/width,(quality==0?900f:1440f)/height));
        int tw=max(1,round(width*scale)),th=max(1,round(height*scale));
        if(target==null || target.getWidth()!=tw || target.getHeight()!=th) {
            if(target!=null)target.dispose();
            target=new FrameBuffer(Pixmap.Format.RGBA8888,tw,th,false);
            target.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        }
        optical.quality=quality;
        optical.motion=desk.options.motion;
        optical.ghost=desk.options.ghost;
        optical.fov=fov(desk.options.fov,tw/(float)th);
        float tail=96f/c.height;
        c.resize(tw,th);
        for(int i=0;i<2;i++){
            Session s=desk.race.game(i),other=desk.race.game(1-i);
            if(desk.still()||desk.race.stopped(i))offsets[i].reset();
            else offsets[i].sample(s.player,desk.phase);
            eyes[i].draw(s,optical,optical.ghost?desk.race.ghost(i):null,
                    desk.race.stopped(i)?0:delta,offsets[i],target);
            target.begin();
            c.begin();
            hud.inset(desk.page==TwinDesk.Page.REVIEW && !desk.clean && !desk.map && (!stack||i==1)
                    ?tail*(stack?(float)h/height:1):0f);
            // A practice copy contains split times from before the countdown.
            // Only the fresh leg is comparable, with its own delta at finish.
            hud.draw(c,s,desk.drill==null?other:null,eyes[i].camera,i,desk.options.zh,desk.race.time(i),
                    desk.race.reaction(i),desk.race.reaction(1-i),desk.tags[i]);
            if(desk.map)hud.map(c,s,other,i,desk.options.zh);
            else if(!desk.clean){
                if(desk.inputs&&desk.page==TwinDesk.Page.REVIEW)
                    desk.actions[i].draw(c,s,desk.options.zh);
                stamp(desk,s,i);
            }
            c.end();
            target.end();
            Gdx.gl.glViewport(0,0,w,h);
            Gdx.gl.glActiveTexture(GL_TEXTURE0);
            int x=i==1&&!stack?width:0;
            int y=i==0&&stack?height+gap:0;
            int dw=stack?w:i==0?width:w-width;
            int dh=stack?(i==0?h-height-gap:height):h;
            // The FBO already has bottom-left coordinates.
            batch.disableBlending();
            batch.begin();
            batch.draw(target.getColorBufferTexture(),x,y,dw,dh,0,0,1,1);
            batch.end();
        }
        c.resize(w,h);
    }

    // Expanding portrait vertical FOV keeps both edges in view. Reduce the
    // vertical span on very wide split screens to limit peripheral stretch.
    static int fov(int setting,float ratio){
        double factor=pow((16.0/9)/max(.4f,ratio),.56);
        double angle=2*toDegrees(atan(tan(toRadians(setting*.5))*factor));
        return (int)round(max(38,min(98,angle)));
    }

    private void art(int mode,boolean result){
        float scale=min(w/1600f,h/900f);
        float x=result?(w*.5f):(w*.5f-91*scale);
        float size=max(h,w-x),centre=(w+x)*.5f;
        batch.disableBlending();
        batch.begin();
        batch.draw(posters[mode],centre-size*.5f,(h-size)*.5f,size,size);
        batch.end();
    }

    private void stamp(TwinDesk desk,Session s,int side){
        int team=side==0?ICE:GOLD;
        float u=min(c.span/1000,c.height/605);
        if(desk.race.stopped(side)||desk.page==TwinDesk.Page.DRILL_END){
            boolean won=desk.race.cleared(side);
            c.fill(BLACK,.39f);
            c.slash(800-208*u,450-79*u,416*u,96*u,20*u,team,1);
            String label=!won?desk.t("OUT","失手"):desk.drill!=null?desk.t("CLEAR","完成"):desk.t("FINISH","冲线");
            c.text(TITLE,label,800,450-32*u,54*u,BLACK,MID,360*u);
            c.slash(800-172*u,450+20*u,344*u,74*u,15*u,BLACK,.95f);
            c.text(MONO,won?Catalog.time(desk.race.time(side)):"DNF",800,450+56*u,33*u,WHITE,MID,318*u);
            if(won&&desk.drill!=null&&desk.page==TwinDesk.Page.DRILL_END){
                long ms=round(desk.race.time(side)*1000)-round(desk.drill.goal*1000);
                c.slash(800-134*u,450+98*u,268*u,52*u,11*u,BLACK,.93f);
                c.text(MONO,Catalog.diff(ms*.001),800,450+124*u,25*u,ms>0?GOLD:ICE,MID,246*u);
            }
        }else if(desk.page==TwinDesk.Page.READY){
            int n=max(1,(int)ceil(desk.countdown/TwinDesk.BEAT));
            c.fill(BLACK,.16f);
            // Each competitor has their own start key on the grid.
            float y=450+126*u;
            c.slash(800-172*u,y-34*u,344*u,68*u,14*u,BLACK,.91f);
            c.slash(800-172*u,y-34*u,70*u,68*u,14*u,team,1);
            c.text(TITLE,Integer.toString(n),800-131*u,y,39*u,BLACK,MID,55*u);
            c.text(LABEL,desk.startHint(side),800+43*u,y,28*u,WHITE,MID,234*u);
            for(int i=0;i<3;i++)c.slash(800+(-163+114*i)*u,y+37*u,108*u,7*u,2*u,i<=3-n?team:WHITE,.95f);
        }else if(desk.page==TwinDesk.Page.RUN && desk.race.elapsed()<.38){
            float a=(float)desk.race.elapsed()/.38f;
            c.slash(800-82*u,450+(94-30*a)*u,164*u,57*u,13*u,team,1);
            c.text(TITLE,"GO",800,450+(122-30*a)*u,39*u,BLACK,MID,145*u);
        }
    }
    @Override public void dispose(){
        for(SceneRenderer eye:eyes)eye.dispose();
        for(Texture t:posters)t.dispose();
        if(target!=null)target.dispose();
        batch.dispose();
    }
}
