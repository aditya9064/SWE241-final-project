package com.chronoshift.model;

/** Opaque, immutable Memento. Only the originator can interpret its payload. */
public final class GameSnapshot {
  // MEMENTO DEMO: the Memento keeps its saved gameplay payload private and has no setters.
  // The UI receives only the display label and move number, not the State payload.
  private final GameWorld.State state;
  private final String label;

  GameSnapshot(GameWorld.State state, String label) {
    this.state = state;
    this.label = label;
  }

  GameWorld.State state() {
    return state;
  }

  public String label() {
    return label;
  }

  public int moveNumber() {
    return state.moves();
  }
}
