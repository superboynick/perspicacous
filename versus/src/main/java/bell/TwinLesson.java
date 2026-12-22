package bell;

import static bell.game.Run.HZ;

/** Physical ticks in the matching Push and Rookie key files. A teacher can
 * change the clips without recording video or embedding an extra player. */
record TwinLesson(int tick,int lead,int tail,String chinese,String english) {
    static TwinLesson of(int mode,int course){return MOVES[mode*6+course];}
    double in(){return Math.max(0,tick-lead)/(double)HZ;}
    double at(){return tick/(double)HZ;}
    double out(){return (tick+tail)/(double)HZ;}
    String hint(boolean zh){return zh?chinese:english;}

    private static final TwinLesson[] MOVES={
            new TwinLesson(820, 168, 192,
                    "第二枚封印一破，同时按 Q 和 E 掉头化魔",
                    "Break seal two, then press Q + E to turn and transform"),
            new TwinLesson(1351, 168, 192,
                    "化魔冲进雪巷，轻点 T 抬头再按 G 钩圆环",
                    "Sprint into the lane, tap T to look up, then G to hook"),
            new TwinLesson(1305, 168, 192,
                    "拐进灯巷，按住 W 同时点 F 提前打破木门",
                    "Run into the lane and tap F to break the wooden gate"),
            new TwinLesson(1753, 168, 192,
                    "转角瞄准青色封印，按 G 把自己拉过去",
                    "Aim at the cyan seal on the bend and tap G to reel in"),
            new TwinLesson(2250, 168, 228,
                    "正对弹板冲上去，空中按住 W 越过高台",
                    "Hit the launch pad head-on and hold W over the platform"),
            new TwinLesson(1090, 168, 192,
                    "掉头化魔，抬头钩住日蚀下的圆环",
                    "Turn and transform, then hook the ring below the eclipse"),
            new TwinLesson(855, 168, 192,
                    "打完 3 号机先投 5 号，再右转投 4 号",
                    "After drone 3, hit 5 first and turn right for 4"),
            new TwinLesson(190, 168, 192,
                    "滑行时向左回正，接枪后马上按 G 再投",
                    "Turn left mid-slide, then tap G after the catch"),
            new TwinLesson(802, 168, 192,
                    "贴近 3 号机再投，接枪时右转找下一架",
                    "Close in on drone 3, throw, then turn right on the catch"),
            new TwinLesson(118, 168, 192,
                    "开局按 W 和 C 滑进低门，趁滑行按 G 投枪",
                    "Start with W + C, then tap G under the low beam"),
            new TwinLesson(1045, 168, 192,
                    "先打 4 号机，等回枪时左转瞄准 3 号机",
                    "Hit drone 4, then turn left toward 3 during the return"),
            new TwinLesson(3342, 168, 192,
                    "击落 14 号机后左转，接枪就投向 13 号机",
                    "Turn left after 14, then throw at 13 on the catch"),
            new TwinLesson(519, 168, 192,
                    "保持前进和跳跃，过 02 门前后各点一次 D",
                    "Hold W + Space, tap D before and after gate 02"),
            new TwinLesson(321, 168, 192,
                    "直冲蓝轨，保持前进越过 01 门省去复位",
                    "Keep moving through gate 01 to ride the blue rail"),
            new TwinLesson(832, 168, 192,
                    "过 03 门贴黄墙跑，轻点 A 对准下一道门",
                    "Run the yellow wall after gate 03, tap A to line up"),
            new TwinLesson(1071, 168, 192,
                    "过 03 门正对风口，保持前进让气流送你过岸",
                    "Face the vent after gate 03 and ride its lift across"),
            new TwinLesson(470, 168, 192,
                    "助跑时按住空格，到断口自动跳向 02 门",
                    "Hold Space as you run to the edge to leap toward gate 02"),
            new TwinLesson(1254, 240, 192,
                    "跑墙末段提前右转，过 04 门直接接上蓝轨",
                    "Turn right as the wall ends and ride the rail past 04")
    };
}
