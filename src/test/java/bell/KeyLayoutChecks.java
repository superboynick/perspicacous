package bell;

import java.util.Properties;
import static bell.KeyLayout.Action.*;
import static com.badlogic.gdx.Input.Keys.*;

/** No desktop or real player profile is needed to check mappings. */
public final class KeyLayoutChecks {
    private KeyLayoutChecks(){}
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);
    }

    private static void unique(KeyLayout keys){
        boolean[] seen=new boolean[MAX_KEYCODE+1];
        for(KeyLayout.Action a:KeyLayout.Action.values()){
            int code=keys.code(a);
            check(!seen[code] && keys.label(a)!=null && keys.label(a).length()<=5,"Invalid binding "+a);
            seen[code]=true;
        }
    }

    public static void run(){
        KeyLayout keys=new KeyLayout();
        unique(keys);
        check(!keys.custom() && keys.movement(false).equals("WASD"),"Movement defaults");
        for(int key:new int[]{ESCAPE,F1,F3,F11,P,L,UNKNOWN,-1,MAX_KEYCODE+1})
            check(KeyLayout.name(key)==null,"Reserved shortcut allowed "+key);
        check(keys.bind(RUN_FORWARD,UP)==LOOK_UP && keys.code(LOOK_UP)==W,"No control exchange");
        keys.bind(STRAFE_LEFT,LEFT);keys.bind(RUN_BACK,DOWN);keys.bind(STRAFE_RIGHT,RIGHT);
        check(keys.movement(false).equals("ARROWS") && keys.lookKeys().equals("WASD"),"Left-handed movement");
        keys.bind(SPECIAL,C);
        keys.bind(TURN_AROUND,NUMPAD_7);
        keys.bind(JUMP,CONTROL_RIGHT);
        keys.bind(DASH,SHIFT_RIGHT);
        keys.bind(RETRY,T);
        check(keys.menuRetry()==R && keys.code(RETRY)==T,"Replay key collision");
        check(keys.code(JUMP)==CONTROL_LEFT && keys.code(DASH)==SHIFT_LEFT,"Right modifier");
        check(keys.hint("WASD    Q Turn    E Reset    Hold C",false).equals("ARROWS    NUM7 Turn    C Reset    Hold E"),
                "Conflicting labels translated recursively");
        check(keys.hint("Shift 突进   E 复位   长按空格跳跃",true).equals("SHIFT 突进   C 复位   长按 CTRL 跳跃"),
                "Chinese key hint");
        check(keys.hint("SPACE Q SHIFT CTRL E C RMB LMB SPARK",false).equals("CTRL NUM7 SHIFT SPACE C E RMB LMB SPARK"),
                "Translation changed an unrelated word");
        keys.bind(MAP,H);
        check(keys.hint("Hold TAB for map",false).equals("Hold H for map")
                && keys.hint("按住 TAB 看地图",true).equals("按住 H 看地图"),"Stale map key in gate hint");
        keys.hint("LMB   RMB",false);
        keys.bind(PRIMARY,NUM_1);keys.bind(SECONDARY,K);
        check(keys.hint("LMB   RMB",false).equals("LMB/1   RMB/K")
                && keys.hint("左键开火，右键投掷",true).equals("左键/1开火，右键/K投掷"),"Stale mouse key legend");
        Properties p=new Properties();
        keys.save(p);
        KeyLayout saved=new KeyLayout();
        saved.load(p);
        for(KeyLayout.Action a:KeyLayout.Action.values())
            check(keys.code(a)==saved.code(a),"Setting lost "+a);
        for(String bad:new String[]{"", "bad", "-1", "9999999999999", ""+P,""+LEFT,""+F11,""+CONTROL_RIGHT}){
            p.setProperty("key.RUN_FORWARD",bad);
            saved.load(p);
            check(!saved.custom() && saved.code(RUN_FORWARD)==W && saved.code(SPECIAL)==E,"Corrupt keys accepted "+bad);
            unique(saved);
        }
        saved.load(new Properties());
        check(!saved.custom(),"Legacy settings");
        int count=0;
        for(int key=0;key<=MAX_KEYCODE;key++)if(KeyLayout.name(key)!=null){
            for(KeyLayout.Action a:KeyLayout.Action.values()){
                keys.bind(a,key);
                unique(keys);
                count++;
            }
        }
        keys.reset();
        check(!keys.custom(),"Reset did not clear custom flag");
        for(KeyLayout.Action a:KeyLayout.Action.values())check(!keys.changed(a),"Default lost "+a);
        System.out.println("Verified "+count+" key assignments, label swaps and invalid settings.");
    }

    public static void main(String[] args){run();}
}
