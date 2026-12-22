package bell.breakline;

import bell.game.Runner;

/** Compact route instructions for two different keyboard layouts. */
public final class TwinSightPort {
    private TwinSightPort() {}

    public static String next(Breakline game, boolean zh) {
        int i = game.gates;
        if (i >= game.gateCount()) return zh ? "冲线" : "FINISH";
        Runner p = game.player;
        Course.Leg leg = game.course.legs.get(i);
        if (leg.gate.along(p.x, p.z) > leg.reach) return zh ? "错过计时门" : "MISSED GATE";
        float progress = leg.along(p.x, p.z);
        boolean bend = Math.abs(leg.turn) > .34f;
        if (progress > leg.length - (bend ? 10 : 6)) {
            if (i + 1 == game.gateCount()) return zh ? "冲过终点" : "FINISH";
            if (bend) return leg.turn < 0 ? (zh ? "过门左转" : "GATE   /   LEFT")
                    : (zh ? "过门右转" : "GATE   /   RIGHT");
            return zh ? "过门直行" : "STRAIGHT";
        }
        if (game.wallRunning()) return zh ? "跑墙中" : "WALL RUN";
        if (game.grinding()) return zh ? "磁轨加速" : "RAIL RIDE";
        if (progress > leg.exit + .5f) return zh ? "穿过金门" : "GOLD GATE";
        return switch (leg.kind) {
            case GAP -> zh ? "长按跳跃" : "HOLD JUMP";
            case WALL -> zh ? "贴黄墙跑" : "YELLOW WALL";
            case RAIL -> zh ? "蓝色磁轨" : "BLUE RAIL";
            case LOW -> zh ? "按住滑铲" : "HOLD SLIDE";
            case LIFT -> zh ? "直冲风口" : "LAUNCH FAN";
            case ROAD -> zh ? "穿过金门" : "GOLD GATE";
        };
    }
}
