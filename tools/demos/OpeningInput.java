package bell;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.lang.reflect.Proxy;

/** One virtual keyboard, used by the capture and the timing checks. */
final class OpeningInput {
    static final int W=1, G=2, F=4, SPACE=8, D=16;
    private final Options options;
    private final Controls keys;
    private final Input keyboard;
    private final DashBuffer buffer=new DashBuffer();
    private int held, prev;

    OpeningInput(Options options){
        this.options=options;
        keys=new Controls(options.keys);
        keyboard=(Input) Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},
                (p,method,args)->switch(method.getName()){
                    case "isKeyPressed" -> (held & bit((int)args[0]))!=0;
                    case "isKeyJustPressed" -> (held & ~prev & bit((int)args[0]))!=0;
                    case "isButtonPressed","isButtonJustPressed" -> false;
                    default -> throw new AssertionError(method);
                });
    }

    private static int bit(int key){
        return switch(key){
            case Input.Keys.W->W;
            case Input.Keys.G->G;
            case Input.Keys.F->F;
            case Input.Keys.SPACE->SPACE;
            case Input.Keys.D->D;
            default->0;
        };
    }

    int held(){return held;}

    void reset(){
        prev=held=0;
        buffer.clear();
        Input actual=Gdx.input;
        Gdx.input=keyboard;
        try {keys.resetActions(true);}
        finally {Gdx.input=actual;}
    }

    void read(Session game,int mask,int steps){
        if(Integer.bitCount(mask)>2)throw new AssertionError("More than two keys");
        prev=held;
        held=mask;
        Input actual=Gdx.input;
        Gdx.input=keyboard;
        try {keys.read(game,options,steps/120f);}
        finally {Gdx.input=actual;}
    }

    void step(Session game){
        buffer.before(game,keys.input);
        game.step(keys.input);
        buffer.after(game);
        keys.consumed();
    }
}
