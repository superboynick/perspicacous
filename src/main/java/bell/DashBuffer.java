package bell;

import bell.game.Commands;
import bell.game.Run;

/**
 * One live tap may wait up to 50 ms for the end of a cooldown.
 * The recorder sees the exact commands passed to physics, so a recording
 * doesn't depend on OS key repeat, render frequency, or this buffer.
 */
final class DashBuffer {
    static final int TICKS=6;
    private int left;

    void clear(){left=0;}

    void before(Session game,Commands in) {
        boolean port=game.mode==Session.PORT;
        boolean tap=in.dash || port && in.grapple;
        float remaining=game.player.dashCooldown;
        // Each mode subtracts one step of cooldown before testing the edge.
        if(tap) {
            left=remaining>Run.STEP && remaining<=(TICKS+1)*Run.STEP ? TICKS : 0;
            return;
        }
        if(left==0)return;
        if(in.turn || in.transform || in.grapple || game.player.pull>0) {
            clear();
            return;
        }
        left--;
        if(remaining<=Run.STEP) {
            in.dash=true;
            clear();
        }
    }

    void after(Session game) {
        // A tree leap, full recharge, recovery or another action can
        // consume the same tap or replace the ordinary cooldown.
        if(game.player.dashCooldown<=0 || game.player.dashCooldown>TICKS*Run.STEP
                || game.player.pull>0 || game.ended()) clear();
    }
}
