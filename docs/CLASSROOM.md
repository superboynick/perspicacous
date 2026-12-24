# CUTLINE 的 Java 课堂导览

如果学校电脑已经安装 JDK 17 或 21，可以把[离线 Java 课堂包](https://github.com/superboynick/perspicacous/archive/refs/heads/classroom.zip)带到课堂。解压后在包内打开终端。Windows 用 `.\Lab.cmd maze`，macOS 或 Linux 用 `sh lab.sh maze`。终端会把同一张地图的两条路径画在一起。把 `maze` 换成 `test` 可检查锁魂井和原有的 18 关，省略它会编译并启动游戏。

想画自己的关卡，运行 `.\Lab.cmd workshop`，再按 `1`。按 [工坊实验](WORKSHOP-LAB.md) 改一格墙，记下两条路线的步数。运行 `.\Lab.cmd paths` 对照程序算出的结果。这个命令还会比较开火时加不加钩索的区别，两次都开了两枪，哪一次能在第 23 步拿到封印？在 macOS 或 Linux 上把 `.\Lab.cmd` 换成 `sh lab.sh`。

课堂包会把成绩和草稿保存在解压目录的 `classroom-data/.cutline` 里。替换课堂包前备份 `classroom-data`。使用旧版课堂包留下的纪录仍在用户主目录的 `.cutline`，和正式版共用。

**打碎一道木障能省几步？** 打开终钟的[第三关地图](../src/main/resources/maps/03.txt)，找到这行。两个 `S` 是封印，中间的 `%` 是能打碎的木障。

```text
#..S.....%.....S...g..W##.##..#
```

在主菜单按 `1` 再按 `3`，进入「灯市夜行」。右键钩向正前方的封印，向左转，沿通道朝木障开火。按住 `Tab` 看地图。试着预测，从一枚封印走到另一枚，破障后会少走多少格？

下图截取自课堂包的 `MazeLab.java`。左图是破障前，右图是破障后。程序从终点 B 沿 `parent` 倒推到起点 A，用星号标出路径。

```text
#..B****.%.....A...g..W##.##..#    #..B***********A...g..W##.##..#
#......*###....*.......##.##..#    #.......###............##.##..#
######.*********.####.........#    ######.+...g.....####.........#
```

## 实验 · 接到的是同一把手枪吗

在[锁魂井](WELL.md)保持初始朝向，先预测每次接枪的剩余弹数。看枪尾两侧的亮纹，一道代表一发。按 **R** 重来，换另一种开局。

| 做法 | 守卫已开火 | 接到手时 | 玩家再开一枪后 |
| --- | ---: | ---: | ---: |
| 开场直接按右键飞踢 | 0 发 | 6 发 | 5 发 |
| 直按 W 落到守卫身上 | 1 发 | 5 发 | 4 发 |

在 [Weapon.java](../src/main/java/bell/game/Weapon.java) 找到 `ammo` 和 `fire()`。守卫和玩家开枪都要调用这个方法。在 [Armory.java](../src/main/java/bell/game/Armory.java) 依次读 `drop`、`collect`、`hurl`，跟踪同一个对象如何从守卫手里掉下来，被玩家接住，再被扔出去。

在 [ArmoryChecks.java](../src/test/java/bell/game/ArmoryChecks.java) 找到 `guardMagazine()`。它先用 `Weapon gun=s.weapon` 记住守卫的手枪，接到后检查 `a.hand()==gun`。Java 的 `==` 在这里比较两个引用是否指向同一个对象。再读 `conserved()`，试着说明为什么所有手枪用掉的弹数之和应该等于守卫和玩家的总开枪次数。运行 `test` 会覆盖守卫打出 0 至 6 发的全部情况。

## 一帧里发生了什么

1. [Controls.read](../src/main/java/bell/Controls.java) 读键鼠，把左键或 F 记为 [Commands](../src/main/java/bell/game/Commands.java) 的 `fire`。转动视角会改变玩家的朝向。
2. [Cutline.advance](../src/main/java/bell/Cutline.java) 把经过的时间换算成模拟步数。每步是 1/120 秒。以稳定的 60 FPS 为例，一帧通常执行两次 `Session.step`。起跑前只转头，计时保持为零。
3. 终钟的 [Run.step](../src/main/java/bell/game/Run.java) 更新移动，在开火且冷却结束时调用 `shoot()`。射线打到木障就调用 `breakGate`。同一步稍后调用 `nav.update`，追猎者可以立即走新通道。
4. `Cutline.drainEvents` 遍历本帧积累的事件，把破障消息传给音效、特效和界面，随后清空列表。`display` 调用 [SceneRenderer.draw](../src/main/java/bell/render/SceneRenderer.java) 画出新场景。

## 同一个 E 键在不同关卡中的作用

[Catalog.start](../src/main/java/bell/Catalog.java) 用世界和关卡编号创建一局 [Session](../src/main/java/bell/Session.java)。界面通过它读取玩家、时间、状态和轨迹。试试在锁魂井和三个原有世界里按同一个 E 键。

| 世界 | 处理规则的类 | E 键作用 | 过关条件 |
| --- | --- | --- | --- |
| 锁魂井 | [Run](../src/main/java/bell/game/Run.java) 和 [Chain](../src/main/java/bell/game/Chain.java) | 满能量时化魔 | 破三枚青印，穿过铁闸抵达钟门 |
| 终钟 | [Run](../src/main/java/bell/game/Run.java) | 满能量时化魔 | 以任意顺序破除所有封印，进入钟门 |
| 雪盲 | [Whiteout](../src/main/java/bell/whiteout/Whiteout.java) | 磁吸掉落的装备 | 击落全部无人机，抵达救援门 |
| 断层 | [Breakline](../src/main/java/bell/breakline/Breakline.java) | 回到上一道计时门 | 按编号依次过门 |

`Session.step` 对终钟和锁魂井直接调用 `Run.step`。雪盲与断层都继承抽象类 [Alternative](../src/main/java/bell/Alternative.java)，共用它的 `advance` 计时和记录轨迹。执行到 `simulate` 时，Java 根据对象的实际类型选择子类实现。这就是多态。

## 从地图读出最短路

- **二维数组**　[Maze](../src/main/java/bell/game/Maze.java) 用两层循环逐行、逐列读图。坐标从 0 开始，先写列再写行，所以木障 `(9, 19)` 在数组里是 `cells[19][9]`。
- **列表和一维数组**　遇到 `S` 就把坐标加入由 `ArrayList` 实现的 `seals`。读完才知道封印总数。`Run` 据此创建等长的 `boolean[] taken`。下标为 `i` 的封印被破除后，`taken[i]` 变成 `true`，以后再经过也只计一次。
- **广度优先搜索（BFS）**　[Navigation.update](../src/main/java/bell/game/Navigation.java) 把每格编号为 `行 × 宽度 + 列`。以玩家所在格为起点，用 `int[] queue` 先进先出地检查相邻四格。首次发现一个能走的格子时，`parent` 记录从哪来，`dist` 记下前一格的距离加一。每步成本相同，所以按层搜索第一次到达的距离最短。[追猎者](../src/main/java/bell/game/Pursuit.java) 遇到拐角时可以沿 `parent` 反向找到靠近玩家的下一格。

## 实验 · 打开木障，读三次距离

在项目根目录用 PowerShell 和 JDK 17 或 21 执行下面整段命令。只编译终钟的 Java 逻辑，无需启动图形界面。实验用两枚封印的中心作测量点，地图变化只留在内存中。

```powershell
javac -encoding UTF-8 --release 17 -d .work/classroom src/main/java/bell/game/*.java
@'
import bell.game.*;
Run run = new Run(Stage.MARKET);
Maze.Point start = run.maze.seals.get(4);
Maze.Point goal = run.maze.seals.get(3);
run.nav.update(start.x(), start.z());
System.out.println(run.nav.steps(goal));
run.breakGate(9, 19);
System.out.println(run.nav.steps(goal));
run.nav.update(start.x(), start.z());
System.out.println(run.nav.steps(goal));
'@ | jshell --class-path ".work/classroom;src/main/resources" -
```

预期依次输出 **16、16、12**。最初要绕行。破障时 `Maze.breakGate` 将 `%` 换成 `.` 并递增 `revision`，距离数组暂时保留旧值。再次调用 `update` 时，起点没动，地图版本变了，搜索便重新执行。现在从第 15 列走到第 3 列只需 12 步，省下 4 格，合 16 米。这是网格距离，实战用时还取决于转向、钩索和冲刺。

**改一行再验证。** 把 `run.breakGate(9, 19)` 改成 `run.breakGate(8, 19)`。列号 8 对应平地，三次读数应该相同。

**再试一个循环。** 保留 `import` 行，把下面两行放到它和 `'@` 之间，替换原来的实验代码。它会按读图顺序输出[第一关](../src/main/resources/maps/01.txt)的三枚封印距出生点的步数，依次是 21、21、4。能从地图看出哪两枚左右对称吗？

```java
Run first = new Run(Stage.THRESHOLD);
for (Maze.Point p : first.maze.seals) System.out.println(first.nav.steps(p));
```

想继续读代码，可以从 [GameChecks](../src/test/java/bell/GameChecks.java) 的 `maps()` 开始，看看测试如何发现缺少出生点、封印或出口的地图。
