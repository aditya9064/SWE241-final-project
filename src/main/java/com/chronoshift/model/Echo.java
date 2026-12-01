package com.chronoshift.model;

import java.util.List;

/** A real replay actor. A finished recording leaves its actor on the final tile. */
public record Echo(int id, List<Move> recording, Position position, int cursor, int facing) {
  public Echo {
    recording = List.copyOf(recording);
    if (recording.isEmpty() || cursor < 0 || cursor > recording.size())
      throw new IllegalArgumentException("Invalid echo recording or playback cursor");
  }

  public boolean finished() {
    return cursor == recording.size();
  }

  public Echo rewind(Position start) {
    return new Echo(id, recording, start, 0, 1);
  }

  public Move nextMove() {
    return finished() ? Move.WAIT : recording.get(cursor);
  }

  public Echo advance(Position next) {
    if (finished()) return this;
    return new Echo(id, recording, next, cursor + 1, nextMove().facing(facing));
  }
}
