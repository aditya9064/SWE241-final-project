package com.chronoshift.model;

/** Opaque, immutable Memento. Only the originator can interpret its payload. */
public final class GameSnapshot {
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
