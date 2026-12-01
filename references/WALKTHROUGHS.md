# Verified map walkthroughs

Build 1.3.0. Select a level using L, then 1–8. These routes were generated against the actual model and completed through the native desktop controls.

W/A/S/D mean up/left/down/right. E creates an echo. Space waits one turn. Spaces between letters are separate key presses. Move count includes recording and wait turns; echo creation itself does not consume a turn.

## 01: The first echo

1. Record A: `A A E`.
2. Wait: Space twice.
3. Collect the key, authorize access and exit: `W W D W D S D D D W S A A A A S S S D D D D W`.

Result: 27 moves, 1 echo.

## 02: Reactor split

1. Record the west A route: `W D D W W A A W W D E`.
2. Record the lower B route: `D D D D W D D D E`.
3. Wait: Space ten times. The two echoes hold A and B.
4. Take the north/east route: `W D D W W A A W W D D D D D D D D D S S S S S`.

Result: 51 moves, 2 echoes.

## 03: The prism vault

1. Record west A: `W A A A A A E`.
2. Record south B: `D S D D E`.
3. Record east C: `D D D W W D D E`.
4. Wait: Space seven times. All three echoes hold their own plates.
5. Collect the key, enter the north gate, then reach the southwest exit: `W A A D W W W D S A S S S S S A`.

Result: 40 moves, 3 echoes.

These are reliable demonstration routes, not claimed minimum-move solutions. In levels 1–3, the waits make completed recordings easy to see before the final run. In levels 4–8, waits are part of the timing sequence: do not add extra turns or wait for the echoes to finish.


## Timing route notation for 04–08

The compact scripts below use **U/D/L/R for arrow keys**, **`.` for one Space press**, and **E to create the echo** after each recording. Read each character as one key press. These letters are directions, not WASD keys. After the last E, start the live route immediately. All five routes were completed through the packaged app's keyboard controls.

## 04: The release lock

- Record: `DDRR...L`, then E.
- Live: `.UURRRRRRRRRR`.

Result: 21 moves, 1 echo. A holds the red gate long enough for entry, then the echo steps off to open the inverse shutter.

## 05: Switchback relay

- Record: `DRR...RR..LL..RR`, then E.
- Live: `..UUUUR..RR..RRDDRRUURR`.

Result: 39 moves, 1 echo. The recording returns from B to A before visiting B again. The live player crosses a different matching shutter during each visit.

## 06: Phase alignment

- Record echo 1: `...LLLU..D`, then E.
- Record echo 2: `RRRRUUR..L`, then E.
- Live: `.....UUUUURRRRDR`.

Result: 36 moves, 2 echoes. Three initial waits align the shorter A recording with B. Both must overlap for shutter i, then both must release for shutter o. Removing those alignment waits makes these recordings unsolvable.

## 07: The moving bridge

- Record: `DRRR....RRRR....RRRR`, then E.
- Live: `..UUURRUU......RRRRDDRRDRRUR`.

Result: 48 moves, 1 echo. The echo travels A → B → C with pauses; the live player follows a longer winding path and meets each opening.

## 08: Singularity protocol

- Record echo 1: `LLLL........R`, then E.
- Record echo 2: `......RRRR..L`, then E.
- Live: `......UUUURRRUURRRDD`.

Result: 46 moves, 2 echoes. Pass q with exactly one occupied plate, r during the brief overlap, p during its six-turn pulse, then s after both echoes release. Shutter p is open when its displayed phase is 2/6 or 3/6. Doors use the phase at the start of the input turn.
