package bell;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.lang.reflect.Proxy;
import java.util.Locale;

import static com.badlogic.gdx.Input.Keys.*;

/** Check the mirrored handoff inputs on all courses without creating any window. */
public final class HandoffCheck {
    static int mode,press;
    static boolean moving;
    static boolean held(int k){
        if(!moving)return k==press;
        return switch(k){
            case W,I,SPACE,COMMA -> true;
            case F,PERIOD,G,ENTER -> mode!=Session.PORT;
            default -> false;
        };
    }
    static boolean check(TwinRace replay,int side,int fps,int jitter) {
        var drill=new TwinDrill(replay,side);
        var race=new TwinRace(drill.seed);
        var a=race.game(0);var b=race.game(1);
        var keys=new TwinKeys(Versus.defaults(),false,drill.continuedJump(a));
        moving=false;
        press=side==0?B:N;
        keys.reset();
        moving=true;
        double dt=1.0/fps+jitter*.002,ready=3*TwinDesk.BEAT,phase=0;
        while(ready>0){
            keys.prepare(a,b,(float)Math.min(.1,ready));
            ready-=Math.min(dt,.25);
        }
        for(int f=0;f<=fps&&!race.done();f++){
            double active=f>0?dt:-ready;
            keys.poll(a,b,(float)Math.min(.1,active));
            race.skip(Math.max(0,active-.25));
            phase+=Math.min(.25,active)*120;
            while(phase+1e-10>=1&&!race.done()){
                race.step(keys.before(0,a),keys.before(1,b));
                keys.after(0,a);keys.after(1,b);
                phase=Math.max(0,phase-1);
            }
            a.events.clear();b.events.clear();
        }
        if(!(a.time()==b.time()&&a.time()>drill.seed.from()&&a.player.x==b.player.x
                &&a.player.y==b.player.y&&a.player.z==b.player.z&&a.state()==b.state()&&race.elapsed()>0
                &&race.cleared(0)==race.cleared(1)&&race.stopped(0)==race.stopped(1)))
            throw new AssertionError("Mismatch "+a.key()+" side "+side+" fps "+fps+" jitter "+jitter);
        return race.done();
    }
    public static void main(String[] args) {
        Gdx.input=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (p,m,a)->switch(m.getName()){
                    case "isKeyPressed" -> held((int)a[0]);
                    case "isKeyJustPressed" -> false;
                    default -> throw new AssertionError(m.getName());
                });
        var set=new TwinSet();
        int done=0,count=0;
        for(mode=0;mode<3;mode++)for(int level=0;level<6;level++){
            set.select(mode,level);
            var tracks=set.lines();
            var replay=new TwinRace(mode,level,tracks.get(1).tape(),tracks.get(0).tape());
            replay.seek(TwinLesson.of(mode,level).at());
            for(int side=0;side<2;side++)for(int fps=4;fps<=5;fps++)for(int j=-1;j<=1;j++){
                if(check(replay,side,fps,j))done++;
                count++;
            }
        }
        System.out.printf(Locale.ROOT,"HandoffCheck courses=18 attempts=%d finished=%d active=%d%n",count,done,count-done);
    }
}
