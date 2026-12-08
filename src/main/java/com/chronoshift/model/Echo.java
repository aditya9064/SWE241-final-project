package com.chronoshift.model;

import java.util.List;

/**
 * A real replay actor. A finished recording leaves its actor on the final tile.
 *
 * <p>{@code look} is the direction the echo is watching. It turns with every recorded move, even a
 * blocked one, so bumping into a wall makes an echo look at that wall.
 */
public record Echo(
    int id, List<Move> recording, Position position, int cursor, int facing, Move look) {
  public Echo {
    recording = List.copyOf(recording);
    if (recording.isEmpty() || cursor < 0 || cursor > recording.size())
      throw new IllegalArgumentException("Invalid echo recording or playback cursor");
    if (look == null || look == Move.WAIT)
      throw new IllegalArgumentException("An echo must look in a direction");
  }

  public Echo(int id, List<Move> recording, Position position, int cursor, int facing) {
    this(id, recording, position, cursor, facing, firstLook(recording));
  }

  /** Before it moves, an echo looks where its recording is about to take it. */
  static Move firstLook(List<Move> recording) {
    for (Move m : recording) if (m != Move.WAIT) return m;
    return Move.RIGHT;
  }

  public boolean finished() {
    return cursor == recording.size();
  }

  public Echo rewind(Position start) {
    return new Echo(id, recording, start, 0, 1, firstLook(recording));
  }

  public Move nextMove() {
    return finished() ? Move.WAIT : recording.get(cursor);
  }

  public Echo advance(Position next) {
    if (finished()) return this;
    Move m = nextMove();
    return new Echo(id, recording, next, cursor + 1, m.facing(facing), m == Move.WAIT ? look : m);
  }
}
