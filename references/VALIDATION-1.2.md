# Distinct map verification

Date: November 29, 2026. Build: 1.2.0. Host: macOS Apple silicon, Java 17 / JavaFX 17.0.21.

## Automated checks

`mvn test` passed **22 tests, 0 failures, 0 errors, 0 skipped** in the packaged build.

The suite retains replay, wait, final-tile holding, momentary door, shared-tile, simultaneous movement, full-state Memento, undo/redo, anchor and branching checks. It now also verifies:

- Every pair of levels has different geometry, themes, starts, keys, exits and A positions.
- Features lie on walkable tiles. Walls, cores, void tiles and out-of-bounds coordinates block movement.
- All map coordinates project inside the rendered chamber area.
- Recordings spawn at their own room's start and replay to the correct required plate.
- Restoring across rooms also restores the correct loop origin.
- Every new level has a verified winning route with its required echoes.
- Exhaustive solo reachability finds no solution without echoes in any level.

## Native desktop playthrough

All three maps were played through in the packaged Mac app using normal keyboard input. No world-state injection was used.

| Level | Verified behavior | Win screen |
| --- | --- | --- |
| 01: The first echo | Original layout and two-step A recording still work | 27 moves / 1 echo |
| 02: Reactor split | Ten-step west route reaches A, eight-step lower route reaches B, final route follows the north/east corridor | 51 moves / 2 echoes |
| 03: The prism vault | Separate six-, four- and seven-step recordings reach west A, south B and east C; the live player uses the north gate and southwest exit | 40 moves / 3 echoes |

The L chooser and its 1/2/3 shortcuts were checked in the desktop app. Choosing a chamber starts that room at its own start with empty history and recordings. The chooser displays each map's distinct footprint.

## Visual evidence

These are actual JavaFX canvas captures after keyboard play:

- `docs/level-1-research.png`: original steel-blue room with Echo 01 holding A.
- `docs/level-2-reactor.png`: amber reactor maze with two echoes on its new A/B locations.
- `docs/level-3-vault.png`: violet three-wing vault with three separate echoes holding A/B/C.
- `docs/level-comparison.png`: labeled side-by-side crops of those three real game frames.

The two modular environments render floor and wall tiles directly from the same `PuzzleRoom` maps used by collision. The renderer uses the generated transparent texture atlas documented in `LEVEL-ART.md`.

## Limits

Progress is session-only. Native Windows/Linux packages have not been built. The original reference art is a reconstruction from flattened slide imagery. The earlier mechanics-only verification is preserved in `VALIDATION-1.1.md`.
