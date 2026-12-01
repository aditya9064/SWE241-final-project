package com.chronoshift.model;

/** One recorded input consumes one turn, including waits and blocked movement. */
public enum Move {
  UP(0, -1),
  DOWN(0, 1),
  LEFT(-1, 0),
  RIGHT(1, 0),
  WAIT(0, 0);

  private final int dx;
  private final int dy;

  Move(int dx, int dy) {
    this.dx = dx;
    this.dy = dy;
  }

  public Position from(Position position) {
    return position.step(dx, dy);
  }

  public int facing(int previous) {
    return dx == 0 ? previous : dx;
  }

  public static Move direction(int dx, int dy) {
    for (Move move : values()) if (move.dx == dx && move.dy == dy) return move;
    throw new IllegalArgumentException("Move must be one cardinal step or wait");
  }
}
