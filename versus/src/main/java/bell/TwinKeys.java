package bell;

import bell.game.Commands;
import bell.game.Run;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import static com.badlogic.gdx.Input.Keys.*;

/**
 * A solo runner uses the original raw mouse controls. Two local runners have
 * separate key banks, including the two Shift keys. Poll once per display
 * frame and call before/after once per physics step on each live lane.
 */
final class TwinKeys {
    private final Options options;
    private final Controls solo;
    private final Pad[] pads;
    private final Commands resumeJump;
    private boolean waiting;

    TwinKeys(Options options,boolean single) {
        this(options,single,null);
    }
    TwinKeys(Options options,boolean single,Commands resumeJump) {
        this.options=options;
        this.resumeJump=resumeJump;
        solo=single?new Controls(options.keys):null;
        pads=single?null:new Pad[]{
            // Forward/back, steer, strafe, pitch, turn, special, jump, slide, dash, fire, throw.
            new Pad(W,S,A,D,Z,X,T,B,Q,E,SPACE,C,SHIFT_LEFT,F,G),
            new Pad(I,K,J,L,N,M,UP,DOWN,U,O,COMMA,SLASH,SHIFT_RIGHT,SEMICOLON,APOSTROPHE,
                    PERIOD,ENTER)
        };
    }

    void capture(boolean on) {
        if(solo!=null)solo.capture(on);
    }

    void reset() {
        waiting=false;
        if(solo!=null) {
            solo.resetActions(true);
            // A menu may change scenes in the same frame as a mouse press.
            // Use the normal refocus guard until that press is released.
            if(Gdx.input.isButtonPressed(Input.Buttons.LEFT)
                    || Gdx.input.isButtonPressed(Input.Buttons.RIGHT))solo.lostFocus();
            else solo.blockHeld();
        } else for(Pad pad:pads)pad.reset();
    }

    void lostFocus() {
        waiting=false;
        if(solo!=null)solo.lostFocus();
        else for(Pad pad:pads)pad.reset();
    }

    /** Looking around is free on the grid. A tap released during the countdown
     * must not fire later. A key still held at the gun starts on tick one. */
    void prepare(Session left,Session right,float dt) {
        if(solo!=null) {
            if(left==null)return;
            solo.read(left,options,dt);
            solo.input.consumeEdges();
            solo.consumed();
        } else {
            if(left!=null)pads[0].prepare(left,dt);
            if(right!=null)pads[1].prepare(right,dt);
        }
        waiting=true;
    }

    void poll(Session left,Session right,float dt) {
        if(solo!=null) {
            if(left==null)return;
            solo.read(left,options,dt);
            if(waiting) {
                Commands c=solo.input;
                c.jump|=c.heldJump;
                c.dash|=c.heldShift;
                c.grapple|=c.heldRight;
                c.turn|=solo.down(KeyLayout.Action.TURN_AROUND);
                c.transform|=solo.down(KeyLayout.Action.SPECIAL);
            }
        } else {
            if(left!=null)pads[0].poll(left,waiting,resumeJump);
            if(right!=null)pads[1].poll(right,waiting,resumeJump);
        }
        waiting=false;
    }

    Commands before(int side,Session game) {
        if(game==null)return null;
        if(solo==null)return pads[side].before(game);
        if(side!=0)return null;
        solo.beforeTick(game.player,solo.input);
        return solo.input;
    }

    void after(int side,Session game) {
        if(game==null)return;
        if(solo==null)pads[side].after();
        else if(side==0)solo.consumed();
    }

    /** A bit represents a logical button, so a second binding does not change
     * the command format or require a second input processor. */
    private static final class Pad {
        private static final int FORWARD=1, BACK=2, PAN_L=4, PAN_R=8,
                MOVE_L=16, MOVE_R=32, RAISE=64, LOWER=128, TURN=256, SPECIAL=512,
                JUMP=1024, SLIDE=2048, DASH=4096, FIRE=8192, THROW=16384;
        private static final int AXES=FORWARD|BACK|MOVE_L|MOVE_R;
        private static final int WEAPONS=FIRE|THROW;
        private static final int[] ACTIONS={FORWARD,BACK,PAN_L,PAN_R,MOVE_L,MOVE_R,
                RAISE,LOWER,TURN,SPECIAL,JUMP,SLIDE,DASH,FIRE,THROW,FIRE,THROW};

        private final Commands c=new Commands();
        private final TwinAim aim=new TwinAim();
        private final int[] keys;
        private final boolean[] blocked;
        private boolean firstRead;
        private int held,pending,followUp,lockedAxes;

        Pad(int... keys) {
            this.keys=keys;
            blocked=new boolean[keys.length];
        }

        void reset() {
            c.clear();
            aim.reset();
            held=pending=followUp=lockedAxes=0;
            firstRead=true;
            // Enter can both confirm a menu and throw. Suppress only that
            // physical key, so the other throw binding remains usable.
            for(int i=0;i<keys.length;i++)
                blocked[i]=Gdx.input!=null && Gdx.input.isKeyPressed(keys[i]);
        }

        private int read() {
            int edge=0;
            held=0;
            for(int i=0;i<keys.length;i++) {
                boolean down=Gdx.input.isKeyPressed(keys[i]);
                boolean fresh=Gdx.input.isKeyJustPressed(keys[i]);
                if(blocked[i]) {
                    if(!down || fresh && !firstRead)blocked[i]=false;
                    else continue;
                }
                if(down)held|=ACTIONS[i];
                if(fresh)edge|=ACTIONS[i];
            }
            firstRead=false;
            return edge;
        }

        private static int axis(int bits,int plus,int minus) {
            return ((bits&plus)!=0?1:0)-((bits&minus)!=0?1:0);
        }

        void prepare(Session game,float dt) {
            int bits=read()|held;
            pending=followUp=lockedAxes=0;
            aim.turn(game,axis(bits,PAN_R,PAN_L),axis(bits,RAISE,LOWER),dt,false);
        }

        void poll(Session game,boolean starting,Commands resumeJump) {
            int edge=read();
            if(starting){
                edge|=held;
                // A steering change during the countdown is free. New
                // movement or a combination with an ability is a new tap.
                if(resumeJump!=null && (held&JUMP)!=0 && (edge&(DASH|SPECIAL|TURN|WEAPONS|SLIDE))==0
                        && axis(held,FORWARD,BACK)==resumeJump.forward
                        && axis(held,MOVE_R,MOVE_L)==resumeJump.strafe)edge&=~JUMP;
            }
            // A dash and a brief strafe can both end before the next tick.
            int moving=JUMP|DASH|SLIDE|(game.mode==Session.PORT?WEAPONS:0);
            if(lockedAxes==0 && (edge&moving)!=0)lockedAxes=(edge|held)&AXES;

            // Separately polled fire and throw taps keep their order. The
            // game itself decides the priority of a single simultaneous press.
            int first=pending&WEAPONS;
            if(game.mode==Session.SNOW && first!=0 && first!=WEAPONS) {
                int later=edge&WEAPONS&~first;
                followUp|=later;
                edge&=~later;
            }
            pending|=edge;
        }

        Commands before(Session game) {
            int bits=held|pending;
            int axes=lockedAxes!=0?lockedAxes:bits;
            c.forward=axis(axes,FORWARD,BACK);
            c.strafe=axis(axes,MOVE_R,MOVE_L);
            c.turn=(pending&TURN)!=0;
            c.transform=(pending&SPECIAL)!=0;
            c.jump=(pending&JUMP)!=0;
            c.slide=(bits&SLIDE)!=0;
            c.dash=(pending&DASH)!=0;
            c.fire=(bits&FIRE)!=0 && followUp!=FIRE;
            c.grapple=(pending&THROW)!=0;
            c.heldJump=(held&JUMP)!=0;
            c.heldShift=(held&DASH)!=0;
            c.heldRight=(held&THROW)!=0;
            aim.turn(game,axis(bits,PAN_R,PAN_L),axis(bits,RAISE,LOWER),Run.STEP,
                    !c.turn && (game.state()==Run.State.RACING || c.active()));
            return c;
        }

        void after() {
            pending=followUp;
            followUp=lockedAxes=0;
        }
    }
}
