# CHRONO // SHIFT: Echoes of Time

A JavaFX puzzle game with recorded, playable time echoes. Walk a route, press **E**, and the world rewinds. Your past self replays that route alongside you, holding pressure plates so you can reach doors you cannot open alone. Eight distinct maps share the slides' illustrated sci-fi style. The first three introduce replay and branching routes; the five later chambers require releases, alternating visits, overlapping recordings and a pulsed shutter. The character and gold key remain the same.

Gameplay fills the window, with a compact HUD showing the level, echoes used/available, loop turn, total moves, recording length and key/access status. Press **M** (or click the small **M MENU** button) to pause and open options, controls, the chamber briefing and your timeline. Press **M** again to resume.

![Gameplay HUD and an echo holding a pressure plate](docs/game-preview.png)

[View all eight map layouts](docs/campaign-comparison.png)

## Launch the game

### Download and play on macOS (Apple silicon)

1. Open the [v1.5.0 release](https://github.com/aditya9064/SWE241-final-project/releases/tag/v1.5.0).
2. Download **Chrono-Shift-1.5.0-macOS-arm64.zip** from its Assets section.
3. Extract the ZIP, then double-click **Chrono Shift.app**. You can move the app to Applications first if you prefer.

This download includes its Java runtime; Java and Maven are not required. It targets Apple silicon Macs (M1 or newer), not Intel Macs. The app is not notarized; if macOS blocks the downloaded app, use the source launch below. Native Windows/Linux downloads are not provided.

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

The script runs tests and packages version 1.5.0 with its own runtime. It builds for the Mac's current CPU architecture. Existing local app builds are moved to `target/desktop-archives/` before replacement. The generated `target/` folder is excluded from Git; downloadable app builds are attached to GitHub Releases instead.

## How to play

Your goal is to collect the **gold key**, enter the **red gate while plate A is held**, and reach the **cyan exit**. You cannot do everything alone: record your movements, then rewind to cooperate with echoes of your earlier runs.

1. Move with **WASD** or the **arrow keys**. Each move is one turn.
2. Walk to a plate, adding **Space** presses wherever you need to wait.
3. Press **E** to create an echo from that route. You return to the start; retained echoes also restart their playback.
4. Move or wait to advance yourself and every echo together. A finished echo stays on its last tile and can keep a plate pressed.
5. During your final run, collect the key, pass the red gate, then solve the route to the exit. Later levels require echoes to leave plates, revisit them, or synchronize brief openings.

**First-level tutorial:** from the starting position, press **Left, Left, E**, then **Space, Space**. Your echo now holds A. Take the upper route to the gold key and enter the red gate; then loop around the obstacles to the cyan exit. Press **Enter** after winning to continue.

Use **Z** to undo a mistake, including echo playback. **R** restarts the current level. **M** opens the paused menu with controls, sound, fullscreen, chamber selection, anchors and clickable timeline snapshots. Press **M** again to resume. The HUD shows the current level, echoes used/available, loop turn, total moves, recording length and key/access state. Progress and saved anchors last only for the current session.

On modular maps, **bright floor decks are walkable**; dark walls and machinery block movement. Door labels show which plate or timing rule controls them. Cyan frames mark exits; bars mean the exit is still locked. Shutter phase and occupancy update only when you move or wait, so take your time planning.

For exact input sequences through all eight levels, see the [verified walkthroughs](references/WALKTHROUGHS.md). They include timing-sensitive waits; do not add extra turns to the later demonstration routes.

### Controls

| Control | Action |
| --- | --- |
| WASD / arrows | Move one turn; hold to continue walking |
| **E** | Turn your current route into an echo and rewind the loop |
| **Space** | Wait one turn, advancing every echo |
| Z / Backspace | Undo the entire last turn, including all echo playback |
| Y | Redo the entire turn |
| R | Restart the chamber and remove all recordings |
| Click a timeline snapshot in the M menu | Restore every actor and recording at that moment |
| C / V | Save / restore a full-state anchor |
| **M** / Escape | Open / close the paused menu |
| H | Open the menu and controls |
| **L** | Choose a chamber; 1–8 selects its map |
| F | Fullscreen |
| Enter | Continue after solving a chamber |

## How echoes work

Every move or wait records one input. Even a blocked movement consumes a turn, so a blocked input can synchronize your echoes. Creating an echo resets the player, key, access state, and all echo playback to the chamber's starting state. It preserves the previously created recordings and adds your current route as the next echo. Each new loop begins at turn zero.

On each turn, the player and every echo resolve one input against the same door state at the beginning of the turn. Door states then recalculate from the new body positions. Actors do not block one another and can share tiles. An echo plays its recording once, then stays on its final tile indefinitely. It never advances while you are idle or paused.

A pressure plate needs a body on it and cannot be permanently toggled. Normal doors close when the last supporting body leaves. Later shutters can instead require a plate to be empty, both plates occupied, neither occupied, exactly one occupied, or a specific pulse phase. Each shutter displays its rule and changes appearance when open; the M menu also lists its live OPEN/CLOSED state. Your character and actual echoes both hold plates. The cyan figures labeled `ECHO 01`, `ECHO 02`, and `ECHO 03` are real actors from the model. Each displays its replay cursor or the plate it is holding.

The red gate opens while **A** is occupied. Collect the gold key and enter that gate to authorize access. In levels 1–3, reach the cyan exit while the required exit plates remain held. In levels 4–8, traverse the timed shutters after authorizing access; those levels do not require permanently held exit plates. Key collection and gate access reset when you create another echo, so do them during your final run.

## Eight chambers with increasing timing complexity

| Chamber | Design | Puzzle routes |
| --- | --- | --- |
| 01: The first echo | Original 10×6 steel-blue research room | One echo holds A while you collect the key and pass the red gate |
| 02: Reactor split | 12×8 amber industrial maze around a central generator | West corridors lead to A, a separate lower passage reaches B, and the key and gates lie in the north/east wing |
| 03: The prism vault | 13×8 violet vault with separate wings and a luminous core | A lies in the west wing, B in the south, C in the east |
| 04: The release lock | Foundry with two long branches | One echo holds A for entry, then must leave it to open the release shutter |
| 05: Switchback relay | Switchyard with a folded upper route | One echo must visit A, B, A, B with recorded pauses |
| 06: Phase alignment | Interference lab with unequal lower branches | Two recordings must arrive together, overlap briefly, then both release |
| 07: The moving bridge | Archive with an escort lane and a winding crossing | One echo visits A, B and C in sequence while the player catches its windows |
| 08: Singularity protocol | Singularity gauntlet with a vertical launch and hooked exit | Two echoes create one-on, both-on and both-off phases, plus a six-beat pulsed shutter |

Choose **Chambers** in the **M** menu, or press **L**, to open the chamber chooser. Select **1–8** to start a fresh run on that map. Changing chambers clears the current run's history and echoes.

On modular maps, bright metal decks show walkable space, while dark bulkheads and machinery mark blocked tiles. Thin boundary lights trace corridor edges. Reactors, doors and their labels fit inside the tiles they occupy, keeping neighboring paths visible. Cyan arches identify exits; bars show when they are locked.

Each map defines its own starting point, walls, plate positions, key, authorization gate and exit. The later maps render their modular artwork directly from the same tile definitions used by collision and replay. Their differences affect the actual routes, rather than only the room color.

In chamber 1, press **Left, Left, E**, then move or wait twice. Your first echo stops on A and holds it. The later chambers require new routes shown by their maps; C is no longer the starting tile in chamber 3. Levels 1–3 use one, two or three echoes. Levels 4–8 deliberately return to one or two echoes and demand increasingly complex timing.

Actual level screenshots and validated input routes are in `docs/` and `references/WALKTHROUGHS.md`.

## Memento architecture

**Presentation starting point:** open [the highlighted save/restore section in GameWorld.java](src/main/java/com/chronoshift/model/GameWorld.java#L107-L125), or search the code for **`MEMENTO DEMO`**. The actual savestate is created by `return new GameSnapshot(state, label);`; restoration assigns the saved state back with `state = snapshot.state();`.

| Pattern role | Code to show | Responsibility |
| --- | --- | --- |
| Originator | [GameWorld.capture / restore](src/main/java/com/chronoshift/model/GameWorld.java#L107-L125) | Creates and restores the savestate |
| Memento | [GameSnapshot](src/main/java/com/chronoshift/model/GameSnapshot.java#L3-L17) | Holds the private immutable state payload |
| Caretaker | [TimelineManager](src/main/java/com/chronoshift/model/TimelineManager.java#L20-L54) | Stores snapshots and hands them back for undo, redo or anchor restore |

For a one-minute explanation and exact game inputs, use the [Memento presentation walkthrough](references/MEMENTO-DEMO.md). Saves are in memory for the current session.

```mermaid
flowchart LR
    View[GameView: JavaFX input and rendering] --> World[GameWorld: Originator]
    View --> Timeline[TimelineManager: Caretaker]
    World -->|capture / restore full world| Snapshot[GameSnapshot: immutable Memento]
    Timeline -->|store opaque snapshots| Snapshot
    World --> Actors[Echo: immutable recording and playback state]
```

`GameWorld.State` includes the player, key and access state, completion, total move count, loop turn, current recording, and every echo's immutable recording, position, facing, and cursor. Doors derive from current plate occupancy rather than latched switch flags. `GameWorld.createEcho` restores the loop-origin Memento before spawning the retained recordings at the start.

`TimelineManager` stores opaque snapshots for undo, redo, seek, and saved anchors. Creating an echo is itself undoable. An action after undo discards the abandoned future. History stores 120 snapshots; a saved anchor survives independently. A snapshot never contains a mutable list shared with later gameplay.

`DoorRule` evaluates held, clear, all, none, exclusive-or and pulse predicates from body occupancy and the snapshotted turn. There is no independent wall-clock timer. `Move` represents a recorded cardinal input or wait. `Echo` owns one immutable route and its playback state. `PuzzleRoom` supplies each map's geometry, feature positions, projection, theme, required plates and echo limits. `RoomRenderer` uses those tiles for the seven modular illustrated environments. `GameView` handles drawing, input, interpolation, and sound. Its animation clock never advances the model.

## Verify

```sh
mvn test
```

Tests cover exact replay steps, waits, idle behavior, final-tile holding, momentary doors, echo limits, shared tiles, simultaneous resolution, full-state undo/redo, branching, anchors, immutable recordings, winning routes through every room, and exhaustive solo reachability. All eight maps have model-verified solutions. For all five timing levels, tests also prove that parking echoes on their first plates cannot solve them, and that starting only after every recording finishes misses the necessary windows. Incorrect synchronization is explicitly rejected in levels 6 and 8. Desktop verification is recorded in `references/VALIDATION.md`.

For visual QA, passing `--snapshot=<output.png>` to the packaged executable captures the latest stable frame after each input. This is opt-in and does not change gameplay.

## Visual sources and boundaries

`references/slide-1.png` and `references/slide-7.png` were extracted from the user-supplied `CHRONO_SHIFT_Memento_Draft_Slides.pptx`. That deck contains flattened slide images, rather than editable game sprites. The previous build reconstructed its chamber, player and key from those images. The original room remains the tutorial. Levels 2–8 use the modular `level-atlas.png` while preserving the existing player and key sprites. The art remains a close recreation, not a pixel-identical extraction of the original layered artwork.

`references/ASSETS.md` records the original image-generation prompts and paths; `references/LEVEL-ART.md` documents the new atlas and its built-in generation prompt. The visible echo effect uses the same character sprite with a JavaFX color/glow treatment. Gameplay inspiration: [Echo Maze](https://skorven.com/games/echo-maze). This repository contains our Java implementation and slide-based visuals.

Progress and anchors are session-only. Windows and Linux packages have not been built.
