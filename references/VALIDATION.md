# Timed campaign verification

Date: November 29, 2026. Build: 1.3.0. Host: macOS Apple silicon, Java 17 / JavaFX 17.0.21.

## Automated checks

`mvn -o -q test` passed **33 tests, 0 failures, 0 errors, 0 skipped**: 22 existing world/Memento checks and 11 timing checks. The self-contained app was packaged with `./scripts/package-macos.sh` from the same production source.

The timing suite searches actual model transitions with movement, waits, inventory, gate authorization, all echo positions and playback cursors, and pulse phase. It executes the discovered winning inputs for each new room. The finite search normalizes the clock only after all recorded inputs finish; after that only the six-turn pulse phase can affect future transitions.

Verified:

- All eight maps have different tile geometry and executable solutions.
- All five new rooms have no solo solution.
- Truncating each supplied recording on its first plate leaves no winning live route in any new room.
- Waiting until the supplied recordings finish before departing leaves no winning live route in any new room.
- Removing the shorter route's alignment waits in level 6 prevents overlap and makes those recordings unsolvable.
- Delaying the second recording in level 8 by four additional turns destroys the overlap window and makes those recordings unsolvable.
- Release shutters invert actual body occupancy; the alternating echo really revisits A after B.
- ALL, NONE, XOR and pulse predicates evaluate correctly.
- Snapshots restore the exact loop turn, echo cursor and occupancy-derived door states.

These negative checks concern the specified alternate recording programs. They do not claim that the demonstration scripts are the only possible solutions.

## Native desktop playthrough

All five new levels were completed in the packaged Mac app with ordinary arrow/WASD, Space, E and Enter key input. No model-state injection was used.

| Level | Verified behavior | Win screen |
| --- | --- | --- |
| 04: The release lock | Hold A for gate entry, step off for inverse shutter | 21 moves / 1 echo |
| 05: Switchback relay | A → B → A → B handoff across a folded route | 39 moves / 1 echo |
| 06: Phase alignment | Two different-length routes overlap, then release together | 36 moves / 2 echoes |
| 07: The moving bridge | One echo escorts the player through three sequential windows | 48 moves / 1 echo |
| 08: Singularity protocol | Exactly-one, both-on, pulse and both-off sequence | 46 moves / 2 echoes |

Enter advanced correctly through levels 4–8. The final screen reports completion of the final sequence. The eight-card L chooser and numeric selection were checked. Levels 1–3 retain their previously verified geometry and solutions; their native playthrough evidence is preserved in `VALIDATION-1.2.md`.

## Visual evidence

Actual JavaFX canvas captures:

- `docs/level-4-release.png`
- `docs/level-5-switchback.png`
- `docs/level-6-alignment.png`
- `docs/level-7-bridge.png`
- `docs/level-8-singularity.png`
- `docs/final-sequence-win.png`
- `docs/campaign-comparison.png`: labeled crops of all eight real chamber frames.

New rooms render the same modular atlas with theme color treatments, preserving the existing player, key and illustrated sci-fi style. Tiles used for rendering also define collision. These are in-game frames, not concept images.

## Limits

Progress remains session-only. Windows/Linux packages have not been built. The slide art is a close reconstruction from flattened imagery, not a pixel-identical extraction. Earlier verification is preserved in `VALIDATION-1.1.md` and `VALIDATION-1.2.md`.

## Game-only interface — 1.4.0

The chamber now fills the window with only a small M MENU entry point. Header, sidebar, mission text, counters and timeline are visible only through the paused menu. That menu includes controls, chamber briefing and live timing status, resume/restart, level selection, sound, fullscreen, undo/redo, saved anchors and clickable timeline snapshots. M toggles back to the game from the menu or chooser. Escape backs out of the chooser to the menu. H also opens the menu.

The packaged 1.4.0 app passed all 33 model tests. Native visual checks confirmed the expanded play area, the M menu layout, and that movement, wait and echo keys leave turn, route and echo count unchanged while the menu is open. Resume advances turns again; undo from the menu restores them. Level chooser navigation returns through the menu to unobstructed play. `docs/menu.png` and `docs/game-preview.png` record actual menu and gameplay frames.

## Compact gameplay HUD — 1.4.1

The full-window chamber now has a slim top HUD: current level/total and title, echoes used/limit, loop turn, total moves, recording length, key/access status, and the M menu button. Full options, controls and the timeline remain in the menu.

The packaged app passed all 33 model tests. Native keyboard verification confirmed the HUD changing from zero to one echo, the turn resetting on echo creation while total moves persist, and access status progressing from Find the key to Key collected to Granted. The actual final frame showed 1/1 echoes, turn 12, 14 total moves, a 12-step recording, and Granted. `docs/gameplay-hud.png` records the real frame.

## Map navigation clarity — 1.5.0

The shared renderer for levels 2–8 now uses uniform bright floor decks, darker inset bulkheads, and perimeter lighting only at floor/solid boundaries. Wall art is contained within its collision tile. Reactors are contained within their actual blocked footprint instead of extending over adjacent corridors. Door arches, thresholds and rule labels also fit their individual tiles, including the vertically stacked shutters in level 8. Exits retain their cyan appearance, with bars when locked. Modular actor/key/plate sizing has been adjusted to expose more floor and keep labels readable.

No map layouts, collision rules, recordings or timing rules changed. All 33 tests pass in the packaged 1.5.0 build. Native checks inspected levels 2, 3, 5 and 8: reactor paths, the vault's single core, narrow relay corridors, and all four final shutter labels remain visible. On level 2, ordinary keyboard recordings and replay reached both plates: the live HUD showed 2/2 echoes, turn 10, 28 total moves, with Echo 01 holding A and Echo 02 holding B. This is a navigation/replay check rather than a new complete campaign playthrough.

The live-app observations above were checked through native screenshots. During GitHub preparation, the exported files labeled as readable levels 3, 5 and 8 were found to be duplicate reactor previews and removed. `docs/level-2-readable.png` retains the reactor readability preview before the final cyan-exit correction. The older campaign montage preserves the earlier visual treatment. `docs/game-preview.png` shows the tutorial HUD and a real echo holding A.

## Paradox Sector, Rift, stars and hints — 2.0.0

Date: December 7, 2026. Host: Windows 11, Java 25 / JavaFX 17.0.21, Maven 3.9.9.

`mvn test` passed **54 tests, 0 failures, 0 errors, 0 skipped**: 22 world/Memento checks, 11 timing checks and 21 paradox checks. The campaign now has 11 chambers: the original 1–3, the new Paradox chambers 4–6, and the earlier timing chambers renumbered 7–11. Their recordings and live routes were rechecked under the paradox rule and still complete at their original move counts.

The solver-based tests confirm:

- Chambers 4–6 have no solo solution.
- In chambers 4 and 6, the naive recording can be solved with vision off and becomes impossible with vision on.
- In chamber 5, waiting in the corridor is seen, while the verified route hides on the shutter tile.
- All five Rift chambers fit their move budgets.

Native JavaFX frames were captured with the new `--keys` QA script mode. It drives the real `GameView.keyPress` handler, with the window kept off the visible desktop. One scripted run covered:

1. Watch-solution in chamber 3: 40 moves (par 40), capped at one star because the solution was watched.
2. Enter: the Paradox Sector warning.
3. Chamber 4 with the no-bump recording: the red sight tiles appeared, then a paradox on the watched corridor tile.
4. The Rift: Echo bridge, then Twin shutters, both with mirrored controls, solved with watch-solution.
5. The return: turn 9, 15 moves, one tile before the watched corridor, with the echo still holding A.

A second run solved chamber 4 by hand with the bump in 19 moves for three stars, then showed the hint banner and watch-solution in chamber 5.

Captures: `docs/paradox-warning.png`, `docs/paradox-sight.png`, `docs/paradox-tear.png`, `docs/paradox-rift.png`, `docs/stars-victory.png`, `docs/chamber-chooser.png`.

Limits: no new macOS app was packaged for 2.0.0 on this Windows host; run from source or use `scripts/package-macos.sh` on a Mac. The QA runs' save file was deleted afterwards so play starts fresh.
