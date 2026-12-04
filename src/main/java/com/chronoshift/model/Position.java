package com.chronoshift.model;

public record Position(int x, int y) {
    public Position step(int dx, int dy) {
    return new Position(x + dx, y + dy);
  }

    public int distance(Position other) {
    return Math.abs(x - other.x) + Math.abs(y - other.y);
  }
}
