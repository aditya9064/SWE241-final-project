# Memento pattern: one-minute presentation guide

Start at [GameWorld.java: the highlighted save/restore section](../src/main/java/com/chronoshift/model/GameWorld.java#L195-L213). Search **`MEMENTO DEMO`** in the editor to find the other marked sections.

## 1. Show the actual savestate creation

From `GameWorld.capture()`:

```java
public GameSnapshot capture(String label) {
  return new GameSnapshot(state, label);
}
```

Say: **“GameWorld is the Originator. It creates a Memento containing the entire current game state.”**

The [State record](../src/main/java/com/chronoshift/model/GameWorld.java#L8-L57) includes the chamber, player position, key and access flags, completion, move count, facing, loop turn, current recording, the paradox flag, and every echo. Each [Echo](../src/main/java/com/chronoshift/model/Echo.java#L11-L20) includes its immutable recording, position, cursor, facing and look direction.

`capture()` keeps a reference to this immutable State. Turns replace the State with a new value; they do not modify a saved State. `List.copyOf` protects the lists, and their elements are immutable values. That is why capture does not need to serialize the world or deep-copy mutable actors.

## 2. Show the Memento and its Caretaker

Open [GameSnapshot.java](../src/main/java/com/chronoshift/model/GameSnapshot.java#L3-L17). Its payload is private and final, with no setters. The state accessor is package-private; the UI can read only the snapshot's display label and move number.

Then show [TimelineManager.record()](../src/main/java/com/chronoshift/model/TimelineManager.java#L20-L26):

```java
history.add(world.capture(label));
```

Say: **“TimelineManager is the Caretaker. It stores snapshots without inspecting or editing their saved gameplay fields.”**

The explicit C-key anchor follows the same pattern in [saveCheckpoint()](../src/main/java/com/chronoshift/model/TimelineManager.java#L44-L47):

```java
checkpoint = world.capture("Saved anchor");
```

## 3. Show restoration

In [GameWorld.restore()](../src/main/java/com/chronoshift/model/GameWorld.java#L205-L211), point to:

```java
state = snapshot.state();
```

Say: **“The Originator restores the saved state as one unit. This brings back the player, inventory, recordings, and each echo's playback progress together.”**

Undo/redo and timeline clicks call [seek()](../src/main/java/com/chronoshift/model/TimelineManager.java#L36-L42); the V-key anchor calls [restoreCheckpoint()](../src/main/java/com/chronoshift/model/TimelineManager.java#L49-L54). Both pass the Memento back to `world.restore(...)`. Doors recalculate from restored body positions and loop turn, so plate occupancy and pulse timing also return correctly. Cross-chamber restoration additionally resets the loop origin used when creating the next echo.

## 4. Show the second Caretaker: the Paradox Rift

Open [ParadoxRift.java](../src/main/java/com/chronoshift/model/ParadoxRift.java#L23-L68). When an echo sees the player, `GameView` takes the Memento from one turn earlier and hands it over:

```java
pendingReturn = timeline.current();   // the paradox turn was never recorded
rift.enter(pendingReturn, random);    // Caretaker keeps it while you are in the Rift
...
rift.exit(world);                     // world.restore(returnPoint)
```

Say: **"Getting caught by your past self sends you to a different chamber entirely. The game keeps a Memento of where you were, and escaping the Rift hands it back to the Originator. You come back exactly one turn before you were seen."**

Like `TimelineManager`, `ParadoxRift` stores the snapshot without reading its gameplay fields. Verified by [escapingTheRiftRestoresTheMainChamberMemento](../src/test/java/com/chronoshift/model/ParadoxTest.java#L275).

## 5. Demonstrate it in the game

1. Press **L**, then **1** to start the tutorial fresh.
2. Press **Left, Left, E**, then **Space once**. The echo is midway through its recording, one step short of A.
3. Press **C** to save this state.
4. Press **Space**, then **Up**. The echo now holds A and the player has moved.
5. Press **V**. Both the player and echo return to their saved positions, the echo's playback cursor rewinds, and the HUD turn/move counts return too.
6. Press **Space**. The restored echo takes its saved next step onto A again.

Closing the game clears these in-memory saves. The PNG screenshot exporter in `GameView` is separate from the Memento mechanism.

Existing verification: [full-state restoration](../src/test/java/com/chronoshift/model/GameWorldTest.java#L260), [snapshot immutability](../src/test/java/com/chronoshift/model/GameWorldTest.java#L343), [saved-anchor replay progress](../src/test/java/com/chronoshift/model/GameWorldTest.java#L358), and [timed-door restoration](../src/test/java/com/chronoshift/model/TimingPuzzleTest.java#L212).

### Paradox demo (about 45 seconds)

1. Press **L**, then **4**, then **Enter** on the Paradox Sector warning.
2. Press **Right ×5, Up, E**. This records the echo onto A *without* the wall bump.
3. Press **Up ×5, Right ×5**. On the last step the echo, looking up the corridor, sees you: **PARADOX**.
4. In the Rift, press **P** to watch each chamber solve itself, or play it with mirrored controls.
5. After the second Rift chamber, the HUD shows turn 9 and 15 moves. You are back one turn before the paradox, with the echo still holding A.
6. For contrast, press **R** and record **Right ×5, Up, Left, E**. The bump makes the echo look at the wall, so you can walk past.

The **Enter the Rift** button in the M menu opens the Rift on purpose if you want to skip straight to step 4.
