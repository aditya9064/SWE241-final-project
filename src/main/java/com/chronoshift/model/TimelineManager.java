package com.chronoshift.model;

import java.util.ArrayList;
import java.util.List;

/** Caretaker: stores opaque snapshots. It never reads or edits gameplay fields. */
public final class TimelineManager {
  private static final int LIMIT = 120;
  private final List<GameSnapshot> history = new ArrayList<>();
  private int cursor = -1;
  private GameSnapshot checkpoint;

  public void begin(GameWorld world) {
    history.clear();
    cursor = -1;
    record(world, "Arrival");
    checkpoint = history.get(0);
  }

  public void record(GameWorld world, String label) {
    if (cursor + 1 < history.size()) history.subList(cursor + 1, history.size()).clear();
    history.add(world.capture(label));
    if (history.size() > LIMIT) history.remove(0);
    cursor = history.size() - 1;
  }

  public boolean undo(GameWorld world) {
    return seek(world, cursor - 1);
  }

  public boolean redo(GameWorld world) {
    return seek(world, cursor + 1);
  }

  public boolean seek(GameWorld world, int index) {
    if (index < 0 || index >= history.size() || index == cursor) return false;
    cursor = index;
    world.restore(history.get(cursor));
    return true;
  }

  public void saveCheckpoint(GameWorld world) {
    checkpoint = world.capture("Saved anchor");
  }

  public boolean restoreCheckpoint(GameWorld world) {
    if (checkpoint == null) return false;
    world.restore(checkpoint);
    record(world, "Anchor restored");
    return true;
  }

  public int cursor() {
    return cursor;
  }

  public List<GameSnapshot> snapshots() {
    return List.copyOf(history);
  }

  public int checkpointMove() {
    return checkpoint == null ? 0 : checkpoint.moveNumber();
  }

  public boolean canUndo() {
    return cursor > 0;
  }

  public boolean canRedo() {
    return cursor + 1 < history.size();
  }
}
