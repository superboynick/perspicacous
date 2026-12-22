package bell;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.GL20;

/** Smoke test the actual player and all packaged recordings. No profile,
 * visible window, audio device or pointer capture is involved. */
final class TwinCheck extends TwinDesk {
    private boolean complete;

    private TwinCheck(){ super(null,Versus.defaults(),true); }
    @Override protected void capture(boolean on){}
    @Override void focus(boolean on){}
    static void check(){
        TwinCheck check=new TwinCheck();
        var conf=Versus.configuration(check,true,true);
        conf.setWindowedMode(960,540);
        new Lwjgl3Application(check,conf);
        if(!check.complete)throw new IllegalStateException("Incomplete desktop check");
    }
    @Override public void render(){
        if(complete)return;
        int sources=0;
        for(int m=0;m<Catalog.MODES;m++){
            for(int n=0;n<Catalog.COUNTS[m];n++){
                choose(m,n);
                sources+=set.lines().size();
                options.zh=n%2==0;
                paint(0);
                start(TwinSet.Event.WATCH);
                advance(.125);
                paint(.02f);
                inspect();
                layout();
                seek(race.duration()*.52);
                paint(0);
                inspect();
                seek(race.duration());
                if(!race.done())throw new IllegalStateException("Short replay");
                finish();
                paint(0);
                room();
            }
        }
        System.out.println("VERSUS / "+Catalog.TOTAL+" courses, "+sources+" recordings, both layouts");
        complete=true;
        Gdx.app.exit();
    }
    private void inspect(){
        if(view.triangles(0)<20||view.triangles(1)<20||Gdx.gl.glGetError()!=GL20.GL_NO_ERROR)
            throw new IllegalStateException("Invalid split-screen rendering");
    }
}
