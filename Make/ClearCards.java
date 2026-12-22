package bell;

import static bell.Session.*;

/** Cue points refer to the raw run at 60 Hz, before any half-speed passages. */
final class ClearCards {
    record Note(int frame,String zh,String en){}
    private static Note at(int frame,String zh,String en){return new Note(frame,zh,en);}
    static final String[] EN={"LAST BELL","WHITEOUT","BREAKLINE"};
    static final String[] CN={"朱门落照","缆车口","晨风栈道"};
    private static final Note[][] CUES={
        {
            at(-1,"不转头走迷宫，贴墙后换方向","Leave the mouse still. Change direction when your speed reaches zero."),
            at(0,"F + G 破印，看到 1/3 接 W","Fire and hook together. At 1/3, go straight ahead."),
            at(45,"贴上红墙，等速度归零","Run into the red wall. Watch the speed at bottom right."),
            at(130,"按 A 左移，走到红柱旁","Strafe left until you stop at the red pillar."),
            at(228,"按 S 后退，左侧出现格窗","Back up until a lattice window appears on your left."),
            at(292,"按 A 走到底，找青色封印","Keep moving left. Stop when the seal is straight ahead."),
            at(480,"出现钩索提示，点 G","Tap G when the hook prompt appears."),
            at(530,"看到蓝色双山帘，按住 D","At the blue mountain banner, hold D to move right."),
            at(641,"一路向右，直到矮墙挡住你","Keep D held. The low wall will stop you."),
            at(767,"别松 D，点 E 化魔，再跳","Keep D down. Tap E to transform, then Space to jump."),
            at(838,"越过矮墙，继续向右","Keep moving right across the low wall."),
            at(973,"拿齐三枚也别停，走到墙边","Pass the last seal. Keep going until the next wall."),
            at(1048,"按 W 贴墙，准备左移","Move forward to the wall and get ready to strafe."),
            at(1093,"按 A 左移，经过落日门帘","Strafe left past the orange sunset banner."),
            at(1218,"再按 W，一直贴到墙边","Move forward until you stop again."),
            at(1291,"按 A 左移，看右前方的灯笼","Go left. Look for the lantern over the double doors."),
            at(1387,"按 W 贴墙，看右侧路线图","Go forward. Follow the white arrow on the map."),
            at(1477,"先按 A 起步，再加 S","Start moving left. Add S once you start to slide across."),
            at(1530,"按住 A 和 S，斜退进钟门","Hold both keys to back diagonally into the gold gate."),
            at(1636,"化魔越墙，三枚封印全收齐","All three seals. Try taking the same wall at full speed.")
        },
        {
            at(-1,"五投五接，鼠标不用动","Five throws, five catches. Leave the mouse still."),
            at(0,"按住 W 和 G，向前投出第一枪","Hold W and G. Throw straight ahead."),
            at(48,"翻上第一根横木，松开两键","Release both keys as you vault the first log."),
            at(84,"向左转，看条纹松树旁边","Turn left. Look through the gap beside the striped pine."),
            at(122,"金色双箭头亮起，点 G","Tap G when the two gold arrows appear."),
            at(195,"接回武器，沿车辙向前","Catch the tool and follow the tracks."),
            at(268,"第二根横木前停下，向右转","Stop before the second log. Turn right."),
            at(332,"瞄准飞近的红色无人机，点 G","Throw at the red drone coming straight at you."),
            at(384,"接住红枪，跑过第二根横木","Catch the red tool and vault the next log."),
            at(451,"微微右转，穿过树与橙房之间","Turn slightly right and run between the pine and the hut."),
            at(565,"黄箱到了右手边，松开 W","When the yellow box comes alongside, release W."),
            at(637,"往右转，瞄准黄箱对面","Look right across the yellow box."),
            at(683,"点 G，等闪锥回手","Throw again. Wait for the Spark to fly back."),
            at(733,"向前助跑，翻过黄箱","Run up and over the yellow box."),
            at(788,"右转，瞄准缆车下方","Turn right. Look under the cable car."),
            at(834,"最后一投，确认 5/5","Throw one last time and check for 5/5."),
            at(891,"按 Q 掉头，微调对准绿门","Press Q to turn around. Center the green gate."),
            at(949,"穿过绿色救援门","Run through the green rescue gate."),
            at(994,"五投全中，下次挑战 13.975 秒","Five catches. Race the 13.975-second route next.")
        },
        {
            at(-1,"全程按住 W 和空格","Keep W and Space held all the way to the finish."),
            at(0,"直行过门，看顶部数字","Run straight. Watch the gate counter at the top."),
            at(98,"数字一变，轻点一次 E","When the count goes up, tap E once."),
            at(147,"复位会自动对准下一段","Each reset faces the next stretch of track."),
            at(236,"继续按住 W 和空格","Hold W and Space to jump from the yellow edge."),
            at(292,"看到 2/6，再点一下 E","At 2/6, tap E again to face the ramp."),
            at(342,"保持按住，沿右侧上坡","Keep both keys held and follow the slope."),
            at(463,"到 3/6，点 E 对准横梁","At 3/6, tap E to line up with the low beam."),
            at(545,"直接跑过横梁，角色会低头","Keep going. You duck under the beam automatically."),
            at(643,"到 4/6，点 E 转向磁轨","At 4/6, tap E to turn onto the rail."),
            at(734,"沿蓝轨滑行，空格别松","Ride the blue rail. Keep Space down."),
            at(800,"到 5/6，最后一次点 E","At 5/6, tap E one last time."),
            at(877,"保持直行，冲过方格门","Keep going through the checkered gate."),
            at(998,"五次复位，无掉落完赛","Five resets. No falls. Try skipping the first tap.")
        }
    };
    static Note note(int world,int point){
        Note[] notes=CUES[world];
        int i=0;
        while(i+1<notes.length && point>=notes[i+1].frame)i++;
        return notes[i];
    }
}
