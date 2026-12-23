package bell;

import bell.breakline.BreaklinePilot;
import bell.game.Stage;
import bell.whiteout.WhiteoutPilot;
import java.util.function.Consumer;

/** Present a real input-driven run to a test or film recorder, one tick at a time. */
public final class DemoRuns {
    private DemoRuns() {}
    public static Session visit(int mode,int index,Consumer<Session> frame) {
        Session[] run={null};
        switch(mode) {
            case Session.DEPTHS -> DepthPilot.play(index,null,s->{
                run[0]=s;
                frame.accept(s);
            });
            case Session.BELL -> RoutePilot.play(Stage.values()[index],game -> {
                if(run[0]==null) run[0]=new Session(game);
                frame.accept(run[0]);
            });
            case Session.SNOW -> WhiteoutPilot.play(index,game -> {
                if(run[0]==null) run[0]=new Session(mode,game);
                frame.accept(run[0]);
            });
            case Session.PORT -> BreaklinePilot.play(index,game -> {
                if(run[0]==null) run[0]=new Session(mode,game);
                frame.accept(run[0]);
            });
            default -> throw new IllegalArgumentException("Bad campaign");
        }
        return run[0];
    }
}
