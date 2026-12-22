package bell;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.GL20;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Portable --check path. Never opens user profiles, plays audio or captures input. */
final class WorkshopSmoke extends Workshop {
    private boolean done;

    private WorkshopSmoke(Path temporary){
        super(temporary,new Options(),true,true);
    }

    static void verify() throws IOException {
        Path test=Files.createTempDirectory("cutline-workshop-");
        try{
            var app=new WorkshopSmoke(test);
            var cfg=Launcher.configuration(app,true,true);
            cfg.setWindowedMode(960,540);
            new Lwjgl3Application(app,cfg);
            if(!app.done)throw new IllegalStateException("Workshop check interrupted");
        }finally {Files.deleteIfExists(test);}
    }

    @Override public void render(){
        if(done)return;
        focused=false;
        String chars=Gdx.files.internal("fonts/glyphs.txt").readString("UTF-8");
        if(!chars.contains("坊") || !chars.contains("撤"))
            throw new IllegalStateException("Put workshop resources first on the classpath");
        for(int i=0;i<6;i++){
            options.zh=i%2==0;
            command(SLOT+i);
            frame(.02);
            if(slot.walk.steps()<1 || slot.open.steps()>=slot.walk.steps())
                throw new AssertionError("Invalid starter map "+i);
            command(TEST);
            frame(.02);
            if(renderer.triangles()<20 || game.bell==null || Gdx.gl.glGetError()!=GL20.GL_NO_ERROR)
                throw new AssertionError("Workshop scene "+i);
            command(EDIT);
        }
        System.out.println("Workshop OK / rendered 6 boards, 6 previews and 6 races");
        done=true;
        Gdx.app.exit();
    }
}
