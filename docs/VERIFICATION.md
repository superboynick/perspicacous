# 单人版测试

在项目根目录用 JDK 17 或 21 运行以下命令。

```powershell
.\gradlew.bat check checkWorkshop
.\gradlew.bat verifyGraphics verifyWorkshop
```

**鼠标刻度。** [GameChecks](../src/test/java/bell/GameChecks.java) 在临时目录逐档写入、读回 0 到 100，校验每个值对应的旋转量，检查旧设置升级后视场角和上次关卡是否保留。[PlayerJourney](../src/test/java/bell/PlayerJourney.java) 在独立窗口中注入游戏内输入，拖动滑杆到窗口两侧，检查拖出窗口、松手、退出和重载的行为。演示和旧录像使用已记录的角度。

**关卡和存档。** `check` 覆盖 18 关、分段、重播、失败后重试和计时。`checkWorkshop` 覆盖地图解析、路线验证和工坊草稿。逻辑检查可在没有显卡的环境运行。课堂包可运行 `.\Lab.cmd test`。

**窗口和图形。** `verifyGraphics` 自动运行菜单、按键、焦点与实机渲染检查。`verifyWorkshop` 运行编辑、保存、导入、试玩与挑战书。课堂包中运行 `.\Lab.cmd --check` 和 `.\Lab.cmd workshop-check` 可检查两个窗口。免安装版可运行 `.\CUTLINE.exe --check` 和 `.\Workshop.exe --check`。这些检查需要 OpenGL 驱动。

**实际手感。** 设置、物理与渲染测试无法测出鼠标的真实移动距离、硬件输入延迟或个人舒适度。请参阅[操作手感测量](FEEL.md)和[按键卡](CUTLINE-Desk.pdf)。
