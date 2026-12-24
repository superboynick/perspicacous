# Replay and combat checks for The Well

This optional check runs the game's Java simulation without opening a window or using a player profile. It covers every input tick across the six routes of The Well. The current routes have 5,553 possible positions before the final tick.

## Run the check

From the repository root, use JDK 17 or 21. The Gradle build prepares the same game JAR and libraries as the player. On Windows, run these commands in PowerShell.

```powershell
.\gradlew.bat testClasses installDist
$cp = "build/install/cutline/lib/*;build/classes/java/test;build/resources/test"
javac -encoding UTF-8 --release 17 -d build/qa -cp $cp tools/qa/WellTimeline.java tools/qa/WellPoll.java
java -Xmx128m -cp "build/qa;$cp" bell.WellTimeline build/well-ticks.csv
```

On Linux or macOS, use the shell commands below.

```sh
./gradlew testClasses installDist
cp_game="build/install/cutline/lib/*:build/classes/java/test:build/resources/test"
javac -encoding UTF-8 --release 17 -d build/qa -cp "$cp_game" tools/qa/WellTimeline.java tools/qa/WellPoll.java
java -Xmx128m -cp "build/qa:$cp_game" bell.WellTimeline build/well-ticks.csv
```

Give each run a fresh CSV filename. The default pass simulates different frame intervals and runs as fast as the computer allows. Adding `--wall` plays every case against the system clock at normal speed or half speed. This takes about 19 hours for the current routes. Create an empty file with `.stop` appended to the CSV filename to stop after the current case. A partial run exits with an error.

## What an individual row covers

1. Record the route using game inputs. Test with and without stalls, including consecutive stalls. Count spent rounds after every step and verify each weapon's owner. Read the encoded bytes back and compare them to the original. Verify that every new trigger press survives the round trip.
2. Start practice at the requested time. A takeover within the last quarter second of a recording rewinds to give the player three seconds to finish. The two CSV columns `requested` and `practice` distinguish those cases.
3. Compare the next 84 input ticks or the rest of the run, whichever is shorter, with uninterrupted playback. Check weapons, shots, guard positions, cooldowns, doors, movement, impact times, and sound events. Try a different move and restart again to look for state carried over from the previous attempt.
4. Send two clicks and a final mouse movement before one input poll. Compare each action to a separate simulation that receives the intended aim and buttons one tick at a time. Repeat in the opposite order after a held trigger sample. Check remaining rounds, weapon ownership, hits, events and the final direction of view.
5. Watch the whole recording at the chosen rate. Advance a separate reference player tick by tick. Compare the timing of slowdowns and recorded stalls at each frame boundary, then verify the finish.

The nominal playback frequency in `hz` is a target for the replay clock. To exercise actual drawing, run `verifyGraphics` or `verifyEndurance -PenduranceWell` through Gradle with a graphics driver.

## Test mouse input as frames arrive

Run one of these commands after compiling the two Java files above. The first line is for Windows PowerShell and the second is for a Linux or macOS shell.

```powershell
java -Xmx128m -cp "build/qa;$cp" bell.WellPoll build/well-polls.csv fast 0 2.8
```

```sh
java -Xmx128m -cp "build/qa:$cp_game" bell.WellPoll build/well-polls.csv fast 0 2.8
```

The last two arguments select the number of starting points and the seconds to play at each. Zero selects all 5,553 starting points. Use `wall 45 2.8` and a new CSV filename for a short check paced by the system clock. The full `wall` pass takes about four hours. The same stop-file convention applies.

WellPoll uses the game's input reader and desktop clock without opening a window. It feeds mouse and movement samples into a separate game instance. A reference simulation applies the same events one tick at a time. Both must agree about movement, weapon ownership, ammunition, visible targets hit and gameplay events. When a run ends between two actions, the second must be waiting in the queue and a restart must clear it.

Each row in the CSV records the requested position (`slot`), actual practice start (`start`), number of input polls (`frames`), simulation steps (`ticks`), steps in a slowdown (`weighted`) and polls that advanced several steps (`catchup`). The test varies the nominal refresh rate from 30 to 360 Hz. It includes same-frame and successive-frame clicks, re-pressing a held trigger, a throw while firing, and stalls longer than the game's 250 ms catch-up limit.

`delay_ms` measures the longest wait in the input queue for that row, from a synthetic press to the poll that consumes it. A value of zero means the same poll. Hardware latency, display latency and human comfort need a separate playtest.
