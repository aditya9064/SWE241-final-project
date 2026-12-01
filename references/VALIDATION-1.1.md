# Echo mechanics verification

Date: November 29, 2026. Build: 1.1.0. Host: macOS Apple silicon. Java 17 / JavaFX 17.0.21.

## Automated model checks

The final package build ran `mvn test`: **18 tests, 0 failures, 0 errors, 0 skipped**.

- Echoes follow each recorded movement input in order, preserve recorded waits, and stop permanently on their last tile.
- Replay only advances on a player move or wait, never from idle rendering.
- Plates respond to current bodies. A gate closes when its supporting body leaves.
- Actors share tiles without blocking each other. All movement uses the same beginning-of-turn door state, independent of actor iteration order.
- Creating an echo rewinds every actor, resets key/access state, retains old recordings and adds the new recording.
- Empty recordings and echo limits do not mutate the world.
- Undo, redo, anchors, and immutable Mementos restore all actor positions, facing, recordings, playback cursors, turn, inventory, access, and completion.
- New actions after undo branch the timeline; saved anchors survive the 120-snapshot history cap.
- A complete winning route runs for each chamber with its required echoes.
- Exhaustive solo reachability explores each room and finds no solution without creating an echo. The exit also rejects states with insufficient bodies to hold its distinct required plates.

## Real desktop checks

The self-contained Mac app was played with native keyboard input through all three chambers.

1. Recorded **Left, Left**, created Echo 01, and waited one turn: Echo 01 moved to the intermediate tile and displayed `REPLAY 1/2`.
2. Waited again: Echo 01 reached plate A, displayed `HOLDING A`, and opened the red gate. It remained there while the player walked elsewhere.
3. Undid that turn: the echo returned to the intermediate tile and the gate visibly closed. Redo returned it to A.
4. Collected the key, entered the pressure-controlled red gate, and reached the cyan exit. Chamber 1 completed with one echo.
5. Recorded a second route ending on B. Creating Echo 02 reset both actors to the starting tile and both cursors to zero. Both replayed their different routes. Chamber 2 completed with two echoes.
6. Recorded **Space** as a third route on C. Echo 03 remained on C after that wait, while the first two echoes reached A and B. The live character collected the key, authorized gate access, and reached the exit. The final win screen showed **30 moves / 3 echoes**.

The final display update was rechecked in the rebuilt package: overlapping actors have separate labels, and a nearby context hint no longer hides replay progress. All three chambers were completed again in the final package, and the game was returned to the start of chamber 1 for the user.

## Captures

- `docs/echo-replay.png`: real JavaFX canvas capture at replay turn 1 of the two-step route. Echo 01 is between the start and A; the gate is closed.
- `docs/game-preview.png`: real JavaFX canvas capture with three independent echoes holding A, B, and C, while the live character has collected the key.

The captures came from the final app's opt-in `--snapshot` mode after actual native keyboard input. No game state was injected for these captures. They are gameplay images, not generated mockups.

## Artwork preservation and limits

SHA-256 checks confirm that `chamber.png`, `player.png`, and `key.png` are byte-for-byte unchanged by this rebuild. Echoes use the same player sprite with a JavaFX color/glow effect.

The original slide-based art remains reconstructed from flattened reference images, rather than a pixel-identical original sprite set. Progress and anchors are in memory for the current session. Native Windows/Linux packages have not been built.
