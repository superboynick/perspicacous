package bell;

import bell.game.Depth;
import java.util.Locale;

/** Different recordings on the same floor. Choosing one never changes
 * spawns, rules, personal records or the player's starting equipment. */
public enum WellRoute {
    DROP("Drop & catch","踏击夺枪"),
    FISTS("Punch & throw","出拳夺刀"),
    STEEL("Blade run","月刃连斩"),
    DISARM("Disarm","投枪缴械"),
    KICK("Flying kick","飞踢夺枪"),
    FLANK("Slide & fire","滑铲侧袭");

    private static final WellRoute[] ORDER=values();
    public static final int COUNT=ORDER.length;
    private final String label,zhLabel;

    WellRoute(String label,String zhLabel){this.label=label;this.zhLabel=zhLabel;}
    public String title(boolean zh){return zh?zhLabel:label;}
    public WellRoute next(int step){return ORDER[Math.floorMod(ordinal()+step,COUNT)];}
    public static boolean available(int mode,int index){
        return mode==Session.DEPTHS && index==Depth.WELL.ordinal();
    }
    String resource(){
        if(this==DROP)return GuideRuns.resource(Session.DEPTHS*100+Depth.WELL.ordinal());
        return "/guides/well-"+name().toLowerCase(Locale.ROOT)+".ctape";
    }
}
