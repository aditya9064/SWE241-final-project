package com.chronoshift.model;

import java.util.Set;

/** A deterministic door predicate. Its only clock is the snapshotted loop turn. */
public record DoorRule(Kind kind, String plates, int period, int offset, int duration) {
  public enum Kind {
    HELD,
    CLEAR,
    ALL,
    NONE,
    XOR,
    PULSE
  }

  public DoorRule {
    if (kind == Kind.PULSE
        && (period < 1 || offset < 0 || offset >= period || duration < 1 || duration > period))
      throw new IllegalArgumentException("Invalid pulse window");
  }

  public static DoorRule held(String plate) {
    return new DoorRule(Kind.HELD, plate, 0, 0, 0);
  }

  public static DoorRule clear(String plate) {
    return new DoorRule(Kind.CLEAR, plate, 0, 0, 0);
  }

  public static DoorRule all(String plates) {
    return new DoorRule(Kind.ALL, plates, 0, 0, 0);
  }

  public static DoorRule none(String plates) {
    return new DoorRule(Kind.NONE, plates, 0, 0, 0);
  }

  public static DoorRule xor(String plates) {
    return new DoorRule(Kind.XOR, plates, 0, 0, 0);
  }

  public static DoorRule pulse(int period, int offset, int duration) {
    return new DoorRule(Kind.PULSE, "", period, offset, duration);
  }

  public boolean open(Set<String> occupied, int turn) {
    long count = plates.chars().filter(c -> occupied.contains(String.valueOf((char) c))).count();
    return switch (kind) {
      case HELD, ALL -> count == plates.length();
      case CLEAR, NONE -> count == 0;
      case XOR -> count == 1;
      case PULSE -> Math.floorMod(turn - offset, period) < duration;
    };
  }

  public String label(int turn) {
    return switch (kind) {
      case HELD -> plates + " ON";
      case CLEAR -> plates + " OFF";
      case ALL -> String.join("+", plates.split(""));
      case NONE -> "ALL OFF";
      case XOR -> "ONE ON";
      case PULSE -> (Math.floorMod(turn, period) + 1) + "/" + period;
    };
  }
}
