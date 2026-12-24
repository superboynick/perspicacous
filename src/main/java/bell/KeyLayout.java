package bell;

import java.util.Properties;

import static bell.KeyLayout.Action.*;
import static com.badlogic.gdx.Input.Keys.*;

/** Player actions map to logical keys. Menu and replay navigation keep their
 * own shortcuts. Only resolved game commands enter the race simulation. */
public final class KeyLayout {
    public enum Action {
        RUN_FORWARD(W,"Forward","前进"),
        STRAFE_LEFT(A,"Move left","左移"),
        RUN_BACK(S,"Back","后退"),
        STRAFE_RIGHT(D,"Move right","右移"),
        JUMP(SPACE,"Jump","跳跃"),
        DASH(SHIFT_LEFT,"Dash","冲刺"),
        SLIDE(C,"Slide","滑铲"),
        SLIDE_ALT(CONTROL_LEFT,"Slide / alternate","滑铲备用键"),
        MAP(TAB,"Hold for map","按住看地图"),
        PRIMARY(F,"Left mouse action","代替鼠标左键"),
        SECONDARY(G,"Right mouse action","代替鼠标右键"),
        SPECIAL(E,"Special ability","特殊能力"),
        TURN_AROUND(Q,"Turn around","掉头"),
        RETRY(R,"Retry","重试"),
        LOOK_UP(UP,"Look up","抬头"),
        LOOK_LEFT(LEFT,"Look left","向左转"),
        LOOK_DOWN(DOWN,"Look down","低头"),
        LOOK_RIGHT(RIGHT,"Look right","向右转");

        final int initial;
        private final String en,zh;
        Action(int initial,String en,String zh){this.initial=initial;this.en=en;this.zh=zh;}
        public String title(boolean chinese){return chinese?zh:en;}
    }

    private static final Action[] ACTIONS=Action.values();
    private static final String[] LABELS=new String[MAX_KEYCODE+1];
    static {
        for(int i=0;i<LABELS.length;i++)LABELS[i]=keyName(i);
    }
    public static final int COUNT=ACTIONS.length;
    private final int[] keys=new int[COUNT];
    private boolean custom;
    private String previousHint,translated;
    private boolean previousLanguage;

    public KeyLayout(){reset();}
    public static Action action(int index){return ACTIONS[index];}
    public int code(Action a){return keys[a.ordinal()];}
    boolean matches(Action action,int key){return code(action)==canonical(key);}
    public String label(Action a){return name(code(a));}
    public boolean changed(Action a){return code(a)!=a.initial;}
    public boolean custom(){return custom;}

    public void reset(){
        for(Action a:ACTIONS) keys[a.ordinal()]=a.initial;
        custom=false;previousHint=null;
    }

    // Both sides remain available to left- and right-handed players.
    private static int canonical(int key){
        return switch(key) {
            case CONTROL_RIGHT -> CONTROL_LEFT;
            case SHIFT_RIGHT -> SHIFT_LEFT;
            default -> key;
        };
    }

    /** Return the other action in a swap, or null for a free key. */
    public Action bind(Action action,int key){
        int value=canonical(key);
        if(name(value)==null)throw new IllegalArgumentException("Unavailable key");
        int old=code(action);
        if(old==value)return null;
        Action swapped=null;
        for(Action a:ACTIONS)if(code(a)==value){
            keys[a.ordinal()]=old;
            swapped=a;
            break;
        }
        keys[action.ordinal()]=value;
        custom=false;previousHint=null;
        for(Action a:ACTIONS) if(changed(a)){custom=true;break;}
        return swapped;
    }

    /** A short label is also the whitelist for imported settings. */
    static String name(int key){return key<0 || key>=LABELS.length?null:LABELS[key];}

    private static String keyName(int key){
        if(key==L || key==P)return null;
        if(key>=A && key<=Z)return String.valueOf((char)('A'+key-A));
        if(key>=NUM_0 && key<=NUM_9)return Integer.toString(key-NUM_0);
        if(key>=NUMPAD_0 && key<=NUMPAD_9)return "NUM"+(key-NUMPAD_0);
        return switch(canonical(key)){
            case CONTROL_LEFT -> "CTRL";
            case SHIFT_LEFT -> "SHIFT";
            case SPACE -> "SPACE";
            case TAB -> "TAB";
            case UP -> "UP";
            case LEFT -> "LEFT";
            case DOWN -> "DOWN";
            case RIGHT -> "RIGHT";
            case PAGE_UP -> "PGUP";
            case PAGE_DOWN -> "PGDN";
            case HOME -> "HOME";
            case END -> "END";
            case INSERT -> "INS";
            case FORWARD_DEL -> "DEL";
            case ENTER -> "ENTER";
            case COMMA -> ",";
            case PERIOD -> ".";
            case MINUS -> "-";
            case EQUALS -> "=";
            case APOSTROPHE -> "'";
            case SEMICOLON -> ";";
            case SLASH -> "/";
            case BACKSLASH -> "\\";
            case LEFT_BRACKET -> "[";
            case RIGHT_BRACKET -> "]";
            case GRAVE -> "`";
            case NUMPAD_ADD -> "NUM+";
            case NUMPAD_SUBTRACT -> "NUM-";
            case NUMPAD_MULTIPLY -> "NUM*";
            case NUMPAD_DIVIDE -> "NUM/";
            case NUMPAD_DOT -> "NUM.";
            case NUMPAD_ENTER -> "NUMEN";
            default -> null;
        };
    }

    // Retry can follow its custom binding in result menus unless it would
    // take over navigation, replay or circuit controls in those screens.
    int menuRetry(){
        int key=code(RETRY);
        return switch(key){
            case W,A,S,D,UP,LEFT,DOWN,RIGHT,SPACE,ENTER,NUMPAD_ENTER,T,M -> R;
            default -> key;
        };
    }
    public String retryLabel(){return "["+name(menuRetry())+"]";}

    public String movement(boolean zh) {
        if(code(RUN_FORWARD)==UP && code(STRAFE_LEFT)==LEFT && code(RUN_BACK)==DOWN && code(STRAFE_RIGHT)==RIGHT)
            return zh?"方向键":"ARROWS";
        return group(RUN_FORWARD,STRAFE_LEFT,RUN_BACK,STRAFE_RIGHT);
    }

    public String lookKeys(){return group(LOOK_UP,LOOK_LEFT,LOOK_DOWN,LOOK_RIGHT);}

    private String group(Action a,Action b,Action c,Action d) {
        String first=label(a),left=label(b),back=label(c),right=label(d);
        String gap=first.length()+left.length()+back.length()+right.length()==4?"":" ";
        return first+gap+left+gap+back+gap+right;
    }

    /** Course hints belong to the simulations and use the original key
     * names. Translate whole key tokens once so swapping C and E works. */
    public String hint(String text,boolean zh){
        if(!custom)return text;
        if(text.equals(previousHint) && previousLanguage==zh)return translated;
        StringBuilder out=new StringBuilder();
        for(int i=0;i<text.length();){
            if(text.startsWith("空格",i)) {
                out.append(changed(JUMP)?" "+label(JUMP)+" ":"空格");
                i+=2;
                continue;
            }
            if(text.startsWith("左键",i) || text.startsWith("右键",i)){
                String mouse=text.substring(i,i+2);
                out.append(mouseHint(mouse,mouse.equals("左键")?PRIMARY:SECONDARY));
                i+=2;
                continue;
            }
            if(!latin(text.charAt(i))){out.append(text.charAt(i++));continue;}
            int start=i;
            while(i<text.length() && latin(text.charAt(i))) i++;
            String word=text.substring(start,i);
            out.append(switch(word){
                case "WASD" -> movement(zh);
                case "SPACE" -> label(JUMP);
                case "TAB" -> label(MAP);
                case "SHIFT","Shift" -> label(DASH);
                case "CTRL","Ctrl" -> label(SLIDE_ALT);
                case "C" -> label(SLIDE);
                case "Q" -> label(TURN_AROUND);
                case "E" -> label(SPECIAL);
                case "LMB" -> mouseHint(word,PRIMARY);
                case "RMB" -> mouseHint(word,SECONDARY);
                default -> word;
            });
        }
        previousHint=text;
        previousLanguage=zh;
        translated=out.toString();
        return translated;
    }

    private String mouseHint(String token,Action action){
        return changed(action)?token+"/"+label(action):token;
    }

    private static boolean latin(char c){return c>='A' && c<='Z' || c>='a' && c<='z';}

    void save(Properties p){
        for(Action a:ACTIONS) p.setProperty("key."+a.name(),Integer.toString(code(a)));
    }

    /** A partial layout may be from an older version. Any conflict or
     * invalid key restores the keyboard alone, leaving other settings alone. */
    void load(Properties p){
        reset();
        boolean[] used=new boolean[MAX_KEYCODE+1];
        try {
            for(Action a:ACTIONS){
                int key=canonical(Integer.parseInt(p.getProperty("key."+a.name(),Integer.toString(a.initial))));
                if(name(key)==null || used[key]){
                    reset();
                    return;
                }
                used[key]=true;
                keys[a.ordinal()]=key;
                custom |= changed(a);
            }
        } catch(NumberFormatException e){reset();}
    }
}
