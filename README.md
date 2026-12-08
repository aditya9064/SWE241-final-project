# CHRONO // SHIFT: Echoes of Time

A JavaFX puzzle game with recorded, playable time echoes. Walk a route, press **E**, and the world rewinds. Your past self replays that route alongside you, holding pressure plates so you can reach doors you cannot open alone. Eleven chambers share the slides' illustrated sci-fi style. The first three introduce replay and branching routes. Then comes the **Paradox Sector**: from chamber 4 on, your echoes can *see* you. If your past self sees you, you cause a paradox and fall into the **Paradox Rift**. There you clear two short chambers with mirrored controls to repair the timeline. The last five chambers add releases, alternating visits, overlapping recordings and a pulsed shutter, all under the paradox rule.

Version 2.0 also adds **saved progress with 1–3 star ratings**, a **hint key** and **watch-the-solution** playback.

Gameplay fills the window, with a compact HUD showing the level, echoes used/available, loop turn, total moves, recording length and key/access status. Press **M** (or click the small **M MENU** button) to pause and open options, controls, the chamber briefing and your timeline. Press **M** again to resume.

![Gameplay HUD and an echo holding a pressure plate](docs/game-preview.png)

![An echo's line of sight (red tiles) in the Paradox Sector](docs/paradox-sight.png)

[View the original eight map layouts](docs/campaign-comparison.png) · [View the chamber chooser with all eleven](docs/chamber-chooser.png)

## Launch the game

### Download and play on macOS (Apple silicon)

1. Open the [v1.5.0 release](https://github.com/aditya9064/SWE241-final-project/releases/tag/v1.5.0).
2. Download **Chrono-Shift-1.5.0-macOS-arm64.zip** from its Assets section.
3. Extract the ZIP, then double-click **Chrono Shift.app**. You can move the app to Applications first if you prefer.

The v1.5.0 download predates the Paradox Sector, stars and hints. To play version 2.0, run from source (below) or build your own Mac app. This download includes its Java runtime; Java and Maven are not required. It targets Apple silicon Macs (M1 or newer), not Intel Macs. The app is not notarized; if macOS blocks the downloaded app, use the source launch below. Native Windows/Linux downloads are not provided.

### Run from source (macOS, Windows or Linux)

Install **JDK 17 or newer**, **Apache Maven**, and **Git**. Use a graphical desktop session. Confirm that Java and Maven are available in your terminal:

```sh
java -version
mvn -version
```

Maven's output should show Java 17 or newer. Then clone and start the game:

```sh
git clone https://github.com/aditya9064/SWE241-final-project.git
cd SWE241-final-project
mvn javafx:run
```

To start directly at a chamber, for example the first Paradox Sector chamber during a demo:

```sh
mvn javafx:run -Djavafx.args="--room=4"
```

Run the Maven command in the folder containing `pom.xml`. The first launch needs internet access to download dependencies. Leave the terminal open while playing; close the game window to quit. Source launch and the packaged app have been tested on macOS Apple silicon; Windows and Linux source launches have not been verified here.

On macOS, after installing Java and Maven, you can also double-click **Launch Game.command** in the cloned folder. It runs the same Maven launch. If it is not executable, run:

```sh
chmod +x "Launch Game.command"
./"Launch Game.command"
```

If `mvn` is not found, install Maven and reopen the terminal. If compilation reports a Java release/version error, select JDK 17+ and check `mvn -version` again. Use `mvn javafx:run` to launch from source; the Maven JAR alone does not bundle JavaFX and its native dependencies.

### Build your own Mac app

With JDK 17+ and Maven installed, run from the repository folder on macOS:

```sh
./scripts/package-macos.sh
open "target/desktop/Chrono Shift.app"
```

The script runs tests and packages version 2.0.0 with its own runtime. It builds for the Mac's current CPU architecture. Existing local app builds are moved to `target/desktop-archives/` before replacement. The generated `target/` folder is excluded from Git; downloadable app builds are attached to GitHub Releases instead.

## How to play

Your goal is to collect the **gold key**, enter the **red gate while plate A is held**, and reach the **cyan exit**. You cannot do everything alone: record your movements, then rewind to cooperate with echoes of your earlier runs.

1. Move with **WASD** or the **arrow keys**. Each move is one turn.
2. Walk to a plate, adding **Space** presses wherever you need to wait.
3. Press **E** to create an echo from that route. You return to the start; retained echoes also restart their playback.
4. Move or wait to advance yourself and every echo together. A finished echo stays on its last tile and can keep a plate pressed.
5. During your final run, collect the key, pass the red gate, then solve the route to the exit. Later levels require echoes to leave plates, revisit them, or synchronize brief openings.

**First-level tutorial:** from the starting position, press **Left, Left, E**, then **Space, Space**. Your echo now holds A. Take the upper route to the gold key and enter the red gate; then loop around the obstacles to the cyan exit. Press **Enter** after winning to continue.

Use **Z** to undo a mistake, including echo playback. **R** restarts the current level. **M** opens the paused menu with controls, sound, fullscreen, chamber selection, anchors, hints, watch-solution, **Enter the Rift** and clickable timeline snapshots. Press **M** again to resume. The HUD shows the current level, echoes used/available, loop turn, total moves with par, recording length and key/access state. Stars and best scores are saved; anchors last only for the current session.

On modular maps, **bright floor decks are walkable**; dark walls and machinery block movement. Door labels show which plate or timing rule controls them. Cyan frames mark exits; bars mean the exit is still locked. Shutter phase and occupancy update only when you move or wait, so take your time planning.

For exact input sequences through all eleven chambers and the five Rift chambers, see the [verified walkthroughs](references/WALKTHROUGHS.md). They include timing-sensitive waits; do not add extra turns to the later demonstration routes.

### The Paradox Sector (chambers 4–11)

After you clear chamber 3, a warning screen announces the **Paradox Sector**. From chamber 4 on:

- Every echo watches the **3 tiles straight ahead** of it, drawn as red tiles on the floor. A small red arrow at its feet shows which way it is looking.
- An echo looks in the direction of its last recorded input. A blocked move still turns it, so **bumping into a wall makes your echo look at the wall**.
- Walls, the closed red gate, a locked exit and closed shutters block sight. An echo never sees its own tile.
- If you end a turn inside an echo's sight, you cause a **PARADOX**. This applies while you record later echoes, too.

![Paradox](docs/paradox-tear.png)

A paradox pulls you into the **Paradox Rift**: two random chambers from a pool of five. Controls are **mirrored** (left moves right, up moves down) and each chamber has a small move budget. If you run out, that Rift chamber resets. Clear both and the timeline repairs itself: you return to the main chamber **one turn before you were seen**, with every echo and recording as it was. Getting caught costs no stars. If the echo that caught you has finished its route, it will watch that tile forever. A **WAY BLOCKED** banner then tells you to press **R** and re-record it (for example with a wall bump), or **Z** to undo. **Enter the Rift** in the M menu, or in the chamber chooser, opens it on purpose for a demo.

![The Paradox Rift](docs/paradox-rift.png)

### Stars, hints and saved progress

Each chamber has a **par**: the move count of its verified solution. Solving at or under par earns ★★★, within 30% of par earns ★★, and any solve earns ★. Your best moves, echoes and stars are saved to `~/.chronoshift/progress.properties` and shown in the chamber chooser.

Press **?** for the next key of the verified solution, or **P** to watch the game play the solution. Either one caps that chamber at ★ for this attempt. If you have left the verified route, the hint tells you to undo (Z) or restart (R) first.

![Stars on the victory screen](docs/stars-victory.png)

### Controls

| Control | Action |
| --- | --- |
| WASD / arrows | Move one turn; hold to continue walking |
| **E** | Turn your current route into an echo and rewind the loop |
| **Space** | Wait one turn, advancing every echo |
| Z / Backspace | Undo the entire last turn, including all echo playback |
| Y | Redo the entire turn |
| R | Restart the chamber and remove all recordings |
| **?** | Hint: show the next key of the verified solution (caps the chamber at one star) |
| **P** | Watch the verified solution play; press any key to take over |
| Click a timeline snapshot in the M menu | Restore every actor and recording at that moment |
| C / V | Save / restore a full-state anchor |
| **M** / Escape | Open / close the paused menu |
| H | Open the menu and controls |
| **L** | Choose a chamber; 1–9 select, 0 is chamber 10, − is chamber 11 |
| F | Fullscreen |
| Enter | Continue after solving a chamber |

## How echoes work

Every move or wait records one input. Even a blocked movement consumes a turn, so a blocked input can synchronize your echoes. Creating an echo resets the player, key, access state, and all echo playback to the chamber's starting state. It preserves the previously created recordings and adds your current route as the next echo. Each new loop begins at turn zero.

On each turn, the player and every echo resolve one input against the same door state at the beginning of the turn. Door states then recalculate from the new body positions. Actors do not block one another and can share tiles. An echo plays its recording once, then stays on its final tile indefinitely. It never advances while you are idle or paused.

A pressure plate needs a body on it and cannot be permanently toggled. Normal doors close when the last supporting body leaves. Later shutters can instead require a plate to be empty, both plates occupied, neither occupied, exactly one occupied, or a specific pulse phase. Each shutter displays its rule and changes appearance when open; the M menu also lists its live OPEN/CLOSED state. Your character and actual echoes both hold plates. The cyan figures labeled `ECHO 01`, `ECHO 02`, and `ECHO 03` are real actors from the model. Each displays its replay cursor or the plate it is holding.

The red gate opens while **A** is occupied. Collect the gold key and enter that gate to authorize access. In levels 1–3, reach the cyan exit while the required exit plates remain held. In levels 4–11, traverse the shutters after authorizing access; those levels do not require permanently held exit plates. Key collection and gate access reset when you create another echo, so do them during your final run.

## Eleven chambers in two sectors

| Chamber | Design | Puzzle routes |
| --- | --- | --- |
| 01: The first echo | Original 10×6 steel-blue research room | One echo holds A while you collect the key and pass the red gate |
| 02: Reactor split | 12×8 amber industrial maze around a central generator | West corridors lead to A, a separate lower passage reaches B, and the key and gates lie in the north/east wing |
| 03: The prism vault | 13×8 violet vault with separate wings and a luminous core | A lies in the west wing, B in the south, C in the east |
| **04: Don't look back** | Paradox observatory | Your echo holds A but looks straight up the corridor you need. Record a bump into a wall so it looks away |
| **05: Blind spot** | Paradox corridor | Your echo holds B for the key shutter, then walks the corridor toward you. Hide out of sight and follow behind it |
| **06: Watchtower** | Paradox crossroads | Plate A sits on a four-way junction, so bumping is impossible. Choose the direction your echo arrives from; a second echo holds B |
| 07: The release lock | Foundry with two long branches | One echo holds A for entry, then must leave it to open the release shutter |
| 08: Switchback relay | Switchyard with a folded upper route | One echo must visit A, B, A, B with recorded pauses |
| 09: Phase alignment | Interference lab with unequal lower branches | Two recordings must arrive together, overlap briefly, then both release |
| 10: The moving bridge | Archive with an escort lane and a winding crossing | One echo visits A, B and C in sequence while the player catches its windows |
| 11: Singularity protocol | Singularity gauntlet with a vertical launch and hooked exit | Two echoes create one-on, both-on and both-off phases, plus a six-beat pulsed shutter |

Chambers 7–11 are the earlier timing chambers. They keep their layouts and verified solutions, which were rechecked under the paradox rule.

Choose **Chambers** in the **M** menu, or press **L**, to open the chamber chooser. It shows each chamber's stars, best moves and par. Select **1–9**, **0** (chamber 10) or **−** (chamber 11) to start a fresh run on that map. Changing chambers clears the current run's history and echoes.

![Chamber chooser](docs/chamber-chooser.png)

On modular maps, bright metal decks show walkable space, while dark bulkheads and machinery mark blocked tiles. Thin boundary lights trace corridor edges. Reactors, doors and their labels fit inside the tiles they occupy, keeping neighboring paths visible. Cyan arches identify exits; bars show when they are locked.

Each map defines its own starting point, walls, plate positions, key, authorization gate and exit. The later maps render their modular artwork directly from the same tile definitions used by collision and replay. Their differences affect the actual routes, rather than only the room color.

In chamber 1, press **Left, Left, E**, then move or wait twice. Your first echo stops on A and holds it. The later chambers require new routes shown by their maps; C is no longer the starting tile in chamber 3. Levels 1–3 use one, two or three echoes. Levels 4–11 use one or two echoes and demand increasingly careful timing and sight lines.

Actual level screenshots and validated input routes are in `docs/` and `references/WALKTHROUGHS.md`.

## Memento architecture

**Presentation starting point:** open [the highlighted save/restore section in GameWorld.java](src/main/java/com/chronoshift/model/GameWorld.java#L195-L213), or search the code for **`MEMENTO DEMO`**. The actual savestate is created by `return new GameSnapshot(state, label);`; restoration assigns the saved state back with `state = snapshot.state();`.

| Pattern role | Code to show | Responsibility |
| --- | --- | --- |
| Originator | [GameWorld.capture / restore](src/main/java/com/chronoshift/model/GameWorld.java#L195-L213) | Creates and restores the savestate |
| Memento | [GameSnapshot](src/main/java/com/chronoshift/model/GameSnapshot.java#L3-L17) | Holds the private immutable state payload |
| Caretaker | [TimelineManager](src/main/java/com/chronoshift/model/TimelineManager.java#L20-L61) | Stores snapshots and hands them back for undo, redo or anchor restore |
| Caretaker | [ParadoxRift](src/main/java/com/chronoshift/model/ParadoxRift.java#L23-L68) | Holds the main chamber's Memento while the player is in the Rift, then hands it back |

For a one-minute explanation and exact game inputs, use the [Memento presentation walkthrough](references/MEMENTO-DEMO.md). Saves are in memory for the current session.

```mermaid
flowchart LR
    View[GameView: JavaFX input and rendering] --> World[GameWorld: Originator]
    View --> Timeline[TimelineManager: Caretaker]
    World -->|capture / restore full world| Snapshot[GameSnapshot: immutable Memento]
    Timeline -->|store opaque snapshots| Snapshot
    World --> Actors[Echo: immutable recording and playback state]
    View --> Rift[ParadoxRift: Caretaker]
    Rift -->|hold return point / restore on escape| Snapshot
```

**The Paradox Rift is the Memento pattern in action.** When an echo sees the player, the paradox turn is never recorded. `TimelineManager.current()` is therefore the Memento from one turn earlier. `GameView` hands it to `ParadoxRift.enter(...)`, resets the world into the Rift chambers, and on escape calls `ParadoxRift.exit(world)`, which passes the Memento back to `GameWorld.restore(...)`. A cross-chamber restore also resets the loop origin, so the next echo still rewinds to the main chamber's start. Like `TimelineManager`, `ParadoxRift` never reads the saved gameplay fields.

`GameWorld.State` includes the player, key and access state, completion, total move count, loop turn, current recording, the paradox flag, and every echo's immutable recording, position, facing, look direction and cursor. Doors derive from current plate occupancy rather than latched switch flags. `GameWorld.createEcho` restores the loop-origin Memento before spawning the retained recordings at the start.

`TimelineManager` stores opaque snapshots for undo, redo, seek, and saved anchors. Creating an echo is itself undoable. An action after undo discards the abandoned future. History stores 120 snapshots; a saved anchor survives independently. A snapshot never contains a mutable list shared with later gameplay.

`GameWorld.sightLine` and `seenBy` implement the paradox rule from the same snapshotted state, so undo, anchors and the Rift return all restore sight lines exactly. `Solutions` stores verified key scripts used for hints, watch-solution and par; `Progress` saves stars and best scores. `DoorRule` evaluates held, clear, all, none, exclusive-or and pulse predicates from body occupancy and the snapshotted turn. There is no independent wall-clock timer. `Move` represents a recorded cardinal input or wait. `Echo` owns one immutable route and its playback state. `PuzzleRoom` supplies each map's geometry, feature positions, projection, theme, required plates and echo limits. `RoomRenderer` uses those tiles for the seven modular illustrated environments. `GameView` handles drawing, input, interpolation, and sound. Its animation clock never advances the model.

## Verify

```sh
mvn test
```

The suite has **55 tests**. They cover exact replay steps, waits, idle behavior, final-tile holding, momentary doors, echo limits, shared tiles, simultaneous resolution, full-state undo/redo, branching, anchors, immutable recordings, winning routes through every room, and exhaustive solo reachability. For the five timing chambers (7–11), tests prove that parking echoes on their first plates cannot solve them, that starting only after every recording finishes misses the necessary windows, and that incorrect synchronization fails in chambers 9 and 11.

Paradox tests check that:

- Vision starts at chamber 4 and never applies in the Rift.
- Sight is three tiles, stops at walls and closed shutters, and turns with bumps.
- A paradox freezes the world, and recording under an echo's gaze can cause one.
- Chambers 4–6 cannot be solved solo, and the "naive" recording in chambers 4 and 6 works with vision off but becomes impossible with vision on.
- Escaping the Rift restores the main chamber's state exactly.

Every verified script, for all eleven chambers and five Rift chambers, completes its chamber at par, and hints follow those scripts move by move. Progress tests cover star thresholds, saving and reloading, best-result tracking and damaged save files. Desktop verification is recorded in `references/VALIDATION.md`.

For visual QA, passing `--snapshot=<output.png>` to the packaged executable captures the latest stable frame after each input. Developers can also pass `--offscreen=1 --shots=<folder> --keys=P,WAIT:9000,SHOT:name,QUIT` to play a scripted key sequence through the normal input handler, without sending operating-system keystrokes. These options are opt-in and do not change gameplay.

## Visual sources and boundaries

`references/slide-1.png` and `references/slide-7.png` were extracted from the user-supplied `CHRONO_SHIFT_Memento_Draft_Slides.pptx`. That deck contains flattened slide images, rather than editable game sprites. The previous build reconstructed its chamber, player and key from those images. The original room remains the tutorial. Levels 2–8 use the modular `level-atlas.png` while preserving the existing player and key sprites. The art remains a close recreation, not a pixel-identical extraction of the original layered artwork.

`references/ASSETS.md` records the original image-generation prompts and paths; `references/LEVEL-ART.md` documents the new atlas and its built-in generation prompt. The visible echo effect uses the same character sprite with a JavaFX color/glow treatment. Gameplay inspiration: [Echo Maze](https://skorven.com/games/echo-maze). This repository contains our Java implementation and slide-based visuals.

Stars and best scores are saved between sessions; anchors are session-only. Windows and Linux packages have not been built.
