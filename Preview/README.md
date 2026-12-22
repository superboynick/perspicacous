# 地图 07BE43 的一次受击

一条随机生成的路线，在某个地方受了一次攻击，最后成功通关。工坊旧的连续测试要求所有示范全程无伤，因而在第 209 次访问停下。保留下来的[地图](Slot5Impact.txt)来自测试专用的第 5 个槽位。初始图和手工挑战的专家示范不包含这种情况。

这次验证直接从本次游戏包读出 `MapReplay`。先用 `seek(ticks)` 从完好的地图独立算一遍，再用工坊的 **V** 播放至结算。两次都要求通关，物理步、受击次数、破印数、所有轨迹点及分段必须相同。再检查观看示范没有写入个人纪录。初始图和专家示范另外要求无伤。

| 游戏运行环境 | 地图 | 通关步 | 受击 | 轨迹和分段 |
| --- | --- | ---: | ---: | --- |
| JDK 17.0.21.1 | 07BE43 | 1,953 | 1 | 一致 |
| JDK 21.0.12.1 | 07BE43 | 1,953 | 1 | 一致 |

在上一级目录运行 `.\Verify.ps1 -App ..\CUTLINE\app -Suite Preview`。`impact` 目录只放上述回归用例。`shift` 目录里是 18 种初始图与手工挑战的组合，分开统计。加 `-Full` 会额外构造高密度地图。加 `-Minutes 10` 会把 `shift` 部分改成按实际时间跑，每秒接近五帧，到时先完成当前组合再退出。

`bench` 存放同机测试的历史数据。`control17.csv` 与 `control21.csv` 记录改动之前的用时，`merge17.csv` 和 `merge21.csv` 记录重用渲染器之后的用时。每个文件前 42 次预热，其余 210 次编辑用于比较。耗时受运行环境影响。

## What the replay checks

Load the same generated map in slot 5 and play its recorded route to the results screen. A clean simulation and the game must agree on the finish, hit count, seals, trajectory and splits. This route takes one hit and clears at tick 1,953. Starter and expert demos still have to clear without damage.

Run `.\Verify.ps1 -App ..\CUTLINE\app -Suite Preview` one directory above this file. `impact` reproduces this map separately from the 18 starter and challenge combinations in `shift`. Optional `-Minutes 10` paces the latter in wall time at about five frames per second, finishing the last visit. `-Full` also exercises dense editor geometry.
