# Memento pattern: one-minute presentation guide

Start at [GameWorld.java: the highlighted save/restore section](../src/main/java/com/chronoshift/model/GameWorld.java#L107-L125). Search **`MEMENTO DEMO`** in the editor to find the other marked sections.

## 1. Show the actual savestate creation

From `GameWorld.capture()`:

```java
public GameSnapshot capture(String label) {
  return new GameSnapshot(state, label);
}
```

Say: **“GameWorld is the Originator. It creates a Memento containing the entire current game state.”**

The [State record](../src/main/java/com/chronoshift/model/GameWorld.java#L8-L28) includes the chamber, player position, key and access flags, completion, move count, facing, loop turn, current recording, and every echo. Each [Echo](../src/main/java/com/chronoshift/model/Echo.java#L6-L11) includes its immutable recording, position, cursor and facing.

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

In [GameWorld.restore()](../src/main/java/com/chronoshift/model/GameWorld.java#L116-L123), point to:

```java
state = snapshot.state();
```

Say: **“The Originator restores the saved state as one unit. This brings back the player, inventory, recordings, and each echo's playback progress together.”**

Undo/redo and timeline clicks call [seek()](../src/main/java/com/chronoshift/model/TimelineManager.java#L36-L42); the V-key anchor calls [restoreCheckpoint()](../src/main/java/com/chronoshift/model/TimelineManager.java#L49-L54). Both pass the Memento back to `world.restore(...)`. Doors recalculate from restored body positions and loop turn, so plate occupancy and pulse timing also return correctly. Cross-chamber restoration additionally resets the loop origin used when creating the next echo.

## 4. Demonstrate it in the game

1. Press **L**, then **1** to start the tutorial fresh.
2. Press **Left, Left, E**, then **Space once**. The echo is midway through its recording, one step short of A.
3. Press **C** to save this state.
4. Press **Space**, then **Up**. The echo now holds A and the player has moved.
5. Press **V**. Both the player and echo return to their saved positions, the echo's playback cursor rewinds, and the HUD turn/move counts return too.
6. Press **Space**. The restored echo takes its saved next step onto A again.

Closing the game clears these in-memory saves. The PNG screenshot exporter in `GameView` is separate from the Memento mechanism.

Existing verification: [full-state restoration](../src/test/java/com/chronoshift/model/GameWorldTest.java#L260), [snapshot immutability](../src/test/java/com/chronoshift/model/GameWorldTest.java#L343), [saved-anchor replay progress](../src/test/java/com/chronoshift/model/GameWorldTest.java#L358), and [timed-door restoration](../src/test/java/com/chronoshift/model/TimingPuzzleTest.java#L211).
