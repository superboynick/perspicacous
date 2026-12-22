# CUTLINE Workshop · Four hidden routes

[看 60 秒实机教学 / Watch No Footpath](https://github.com/superboynick/perspicacous/raw/refs/heads/lessons/No-Footpath.mp4) · [拍摄源码 / Capture source](../NoFootpath/README.md)

- [Play first · 试玩与练习](PLAY.md)
- [课堂实验与操作解法 · Spoilers](LAB.md)
- [Maps, playable recordings and reference data](runs/)

All four edited layouts that lacked a four-neighbour walking route were completed without damage or terrain edits. The automatic guide can also finish all 14 alternatives in [the one-cell comparison](runs/alternatives.csv).

## Reproduce on Windows

Use a JDK 17 or 21 and the extracted CUTLINE Windows package. Select its `app` directory. From this folder, run

```powershell
.\Verify.ps1 -Lib 'C:\Games\CUTLINE\app' -Graphics
```

Omit `-Graphics` to run without a graphics context. Use `-Screens` to save PNG captures alongside the results. Both graphics options use an invisible, muted window with process-local controls. `-Jdk` accepts a JDK root or bin directory. `-Output` selects a new empty location. Each invocation creates fresh profiles under that location. It does not read or overwrite the player's saves.

The Java tests use only the supplied game JARs. The reference pair from source `7a015cf` has SHA-256 digests

| File | SHA-256 |
|---|---|
| `cutline-1.0.0.jar` | `7BA22864B66A43B4245E3A9392D2CB5FCE89CD4C14436E4379A0B2E5DFDEA6BE` |
| `workshop-1.0.0.jar` | `08870D3890DF591002AEF3220AEF96156054121CB49B89F39112A90C5FF2B2BE` |

## Reading the results

The file stem is the one-based workshop slot followed by the generated seed. The exact edit recipe is in `checks/Closed.java`. Four-way reachability is computed directly on the text with union-find, then checked against the game's reported missing targets. This compares connectivity and leaves distance calculation to the game.

The four `.mazerun` recordings are built from the unmodified edited maps using scripted steering, digital movement and integer mouse deltas at 60 Hz. The workshop verifies each recording by playing the inputs from the start. `-keys.csv` counts input frames from zero. `-events.csv` labels physical ticks starting at one. The simulation uses two ticks per input frame and stops immediately at the exit.

Each run is also played from its input CSV via the normal editor race loop, independently of the recording, with one, two, four or six polls per frame. These are simulated intervals. The checks measure functional consistency. They do not measure physical input latency or human reaction time.
