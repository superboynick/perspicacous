package bell;

import bell.game.*;
import bell.whiteout.Whiteout;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.GL20;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import static com.badlogic.gdx.Input.Keys.*;

/** Hidden game integration. The analog axes, jumps and non-weapon buttons come
 * from the guides. The weapon channel is sampled twice per physics tick.
 * Injected cursor changes after a click must affect the camera immediately and
 * leave the recorded edge where it was taken. */
public final class AimJourney extends Cutline {
    boolean left,right,click,alt,captured,complete,guide,full;
    int key=-1,tick,frames,draws,actions,routes,tests,advances;
    double dt;
    Commands replay=new Commands();
    AimJourney(Path home,boolean full) {
        super(home,new Options(),true);
        this.full=full;
        options.quality=0;
        options.zh=true;
    }
    private Input virtual(Input orig){
        return (Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
            (proxy,method,a)->switch(method.getName()){
                case "getX","getY" -> 0;
                case "isKeyPressed","isKeyJustPressed" -> (int)a[0]==key;
                case "isButtonPressed" -> (int)a[0]==Input.Buttons.LEFT?left:(int)a[0]==Input.Buttons.RIGHT&&right;
                case "isButtonJustPressed" -> (int)a[0]==Input.Buttons.LEFT?click:(int)a[0]==Input.Buttons.RIGHT&&alt;
                case "setCursorCatched","setCursorPosition" -> throw new AssertionError("native cursor request");
                default -> method.invoke(orig,a);
            });
    }
    void check(boolean condition,String label) {
        if(!condition)throw new AssertionError(label+" at "+mode+"-"+level+" #"+tick+" "+page+" frame"+frames);
    }
    @Override protected void captureMouse(boolean on){captured=on;}
    @Override public void advance(double seconds,Commands c){
        if(guide){
            check(c.fire==replay.fire && c.grapple==replay.grapple,"wrong button edge");
            c.forward=replay.forward;c.strafe=replay.strafe;
            c.jump=replay.jump;c.slide=replay.slide;c.turn=replay.turn;
            c.dash=replay.dash;c.transform=replay.transform;
            c.heldJump=replay.heldJump;c.heldShift=replay.heldShift;
            check(c.heldRight==replay.heldRight,"wrong right hold");
        }
        super.advance(dt,c);
        advances++;
    }
    @Override protected void display(float dt) {
        if(full || !guide || page!=Page.PLAY || tick<3 || tick%137==0){
            super.display((float)this.dt);draws++;
            check(Gdx.gl.glGetError()==GL20.GL_NO_ERROR,"GL");
        }
    }
    private void poll(double elapsed){
        dt=elapsed;frames++;super.render();click=alt=false;key=-1;
        check(captured==page.controlsRunner(),"cursor capture");
    }
    private void reset(){left=right=click=alt=false;key=-1;}
    private void inspect() {
        reset();start(Session.SNOW,0,false);poll(0);
        left=click=true;poll(1./240);
        check(game.time()==0,"early fire");
        reset();game.player.look(.34f,-.15f);right=alt=true;poll(1./240);
        check(((Whiteout)game.other).count()==1,"shot changed after click");
        check(game.player.yaw==.34f && game.player.pitch==-.15f,"first camera");
        reset();game.player.look(-.9f,.2f);float view=game.player.yaw;
        poll(1./240);poll(1./240);
        check(((Whiteout)game.other).tool()==0 && game.player.yaw==view,"ordered throw");
        poll(1./120);game.player.yaw=0;game.player.pitch=0;
        for(int i=0;i<6;i++){key=W;poll(1./12);}
        for(int i=0;page==Page.PLAY&&i<300;i++)poll(.16);
        check(page==Page.RESULTS && canReplay(),"missing retry tape");
        key=T;poll(0);
        check(page==Page.REPLAY,"watch");
        Tape tape=viewer.recording();
        Tape.Player p=tape.player();
        check(p.step() && p.session().player.yaw==0,"shot tick yaw");
        check(p.step() && p.session().player.yaw==.34f && p.session().player.pitch==-.15f,"throw tick yaw");
        check(p.step() && p.session().player.yaw==view,"following tick yaw");
        p.seek(tape.duration());check(p.valid()&&p.finished(),"lose replay");
        System.out.println("Ordered flick shot, throw, restored view and loss replay verified at "+tape.ticks()+" ticks");
        key=ESCAPE;poll(0);
        reset();start(Session.SNOW,0,false);
        poll(0);click=left=true;poll(1./240);reset();
        key=R;poll(1./240);
        game.player.look(.32f,.16f);poll(1./60);
        check(game.time()==0 && game.player.yaw==.32f,"reset leak");
        click=left=true;poll(1./240);focus(false);reset();poll(.016);focus(true);
        click=left=true;poll(0);reset();poll(.016);
        check(page==Page.PAUSE,"focus click");
        key=ESCAPE;poll(0);
        game.player.look(-.42f,-.3f);view=game.player.yaw;poll(1./60);
        check(game.state()==Run.State.READY && game.player.yaw==view,"resume leak");
        key=R;poll(0);game.player.look(-.12f,0);view=game.player.yaw;
        left=click=true;poll(1./240);key=Q;poll(1./240);
        check(Math.abs(game.player.yaw-view-Math.PI)<1e-6,"quick turn");
        reset();key=R;poll(0);click=left=true;poll(1./240);
        while(game.time()<1.1){game.player.look(.001f,0);poll(1./240);}
        check(game.player.yaw>.25f,"held fire hijacked camera");
        reset();
        System.out.println("Reset, focus, quick turn and held fire verified");
    }
    int ticks(){return game.mode==Session.BELL?game.bell.ticks:game.other.ticks;}
    void route(int m,int n){
        reset();
        Tape tape=GuideRuns.get(m,n);
        ByteBuffer blob=ByteBuffer.wrap(tape.encoded());
        int pos=36+tape.splits().size()*16;
        int before=actions;
        start(m,n,false);poll(0);
        guide=true;
        for(tick=1;tick<=tape.ticks();tick++,pos+=18){
            check(page==Page.PLAY,"ended early");
            tape.inputs().read(tick,replay);
            click=replay.fire&&!left;left=replay.fire;
            right=replay.heldRight;alt=replay.grapple;
            boolean flick=m!=Session.PORT && !replay.turn && (alt||click);
            game.player.yaw=blob.getFloat(pos+2);game.player.pitch=blob.getFloat(pos+6);
            poll(1./240);
            check(ticks()==tick-1,"early step");
            if(flick) {
                game.player.look(.42f,-.23f);
                actions++;
            }
            float yaw=game.player.yaw,pitch=game.player.pitch;
            poll(1./240);
            if(flick)check(game.player.yaw==yaw && game.player.pitch==pitch,"camera changed");
            check(ticks()==tick,"late step");
            tests++;
        }
        guide=false;
        check(page==Page.RESULTS && record && game.state()==Run.State.CLEARED,"did not finish");
        Tape saved=Tape.load(home,game.key());
        check(saved!=null,"replay missing");
        byte[] fresh=saved.encoded(),old=tape.encoded();
        if(m==Session.PORT&&old[7]==1&&fresh[7]==2) {
            // The bundled port guides use v1. Current recordings use v2.
            check(old.length==fresh.length,"format size");
            check(Arrays.equals(fresh,0,7,old,0,7)&&Arrays.equals(fresh,8,fresh.length-4,old,8,old.length-4),"port tape payload");
        } else check(Arrays.equals(fresh,old),"saved route bytes");
        Tape.Player p=saved.player();p.seek(saved.duration());check(p.valid()&&p.finished(),"route mismatch");
        routes++;
        System.out.printf("course %d-%d verified %d tape ticks and %d altered look polls%n",m+1,n+1,tape.ticks(),actions-before);
    }
    @Override public void render(){
        if(complete)return;
        Input orig=Gdx.input;
        Gdx.input=virtual(orig);
        try {
            inspect();
            for(int m=0;m<3;m++)for(int n=0;n<6;n++)route(m,n);
            complete=true;
            System.out.printf("%dx%d, %d guides, %d ticks, %d synthetic aim changes, %d total input frames, %d drawn frames.%n",
                Gdx.graphics.getWidth(),Gdx.graphics.getHeight(),routes,tests,actions,frames,draws);
        }finally{Gdx.input=orig;Gdx.app.exit();}
    }
    public static void main(String[] args)throws Exception{
        Path root=Files.createDirectories(Path.of(args[0]));
        AimJourney game=new AimJourney(root,args.length>3);
        var config=Launcher.configuration(game,true,true);
        config.setWindowedMode(Integer.parseInt(args[1]),Integer.parseInt(args[2]));
        new Lwjgl3Application(game,config);
        if(!game.complete)throw new AssertionError("incomplete run");
    }
}
