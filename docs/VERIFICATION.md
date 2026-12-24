# 单人版测试

在项目根目录用 JDK 17 或 21 运行以下命令。

```powershell
.\gradlew.bat check checkWorkshop
.\gradlew.bat verifyGraphics verifyWorkshop
```

**鼠标刻度。** [GameChecks](../src/test/java/bell/GameChecks.java) 在临时目录逐档写入、读回 0 到 100，校验每个值对应的旋转量，检查旧设置升级后视场角和上次关卡是否保留。[PlayerJourney](../src/test/java/bell/PlayerJourney.java) 在独立窗口中注入游戏内输入，拖动滑杆到窗口两侧，检查拖出窗口、松手、退出和重载的行为。演示和旧录像使用已记录的角度。

**关卡和存档。** `check` 覆盖锁魂井和原有 18 关的分段、重播、失败后重试和计时。`checkWorkshop` 覆盖地图解析、路线验证和工坊草稿。逻辑检查可在没有显卡的环境运行。课堂包可运行 `.\Lab.cmd test`。

**武器交接。** [ArmoryChecks](../src/test/java/bell/game/ArmoryChecks.java) 让守卫分别开 0 至 6 枪，检查捡起和投出时的武器归属及弹数。[InputEdgeChecks](../src/test/java/bell/InputEdgeChecks.java) 检查同一帧内的点击顺序、方向和按键重映射。桌面测试还会接手一段五发枪录像，分别试先射后扔和直接扔枪，再回看快速松开重按的那一刻。

**逐步接手。** [完整检查](../tools/qa/README.md) 遍历锁魂井六条示范的 5,553 个接手位置。每个位置用两种按键顺序，分别模拟点击后松开、长按后松开重按，共核对 22,212 次操作。默认命令使用模拟帧间隔。`--wall` 会根据实际经过的时间推进回放。两者都在游戏逻辑层运行。

**窗口和图形。** `verifyGraphics` 自动运行菜单、按键、焦点与实机渲染检查。`verifyWorkshop` 运行编辑、保存、导入、试玩与挑战书。课堂包中运行 `.\Lab.cmd --check` 和 `.\Lab.cmd workshop-check` 可检查两个窗口。免安装版可运行 `.\CUTLINE.exe --check` 和 `.\Workshop.exe --check`。这些检查需要 OpenGL 驱动。

**实际手感。** 设置、物理与渲染测试无法测出鼠标的真实移动距离、硬件输入延迟或个人舒适度。请参阅[操作手感测量](FEEL.md)和[按键卡](CUTLINE-Desk.pdf)。
