package com.chronoshift.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Verified key-press solutions for every chamber, used for hints, "watch solution" and par.
 *
 * <p>Letters are the keys the player presses: U/D/L/R are arrow keys, '.' is Space (wait) and 'E'
 * creates an echo. In mirrored Rift chambers the key and the actual movement are opposite.
 */
public final class Solutions {
  private static final Map<Integer, String> SCRIPTS =
      Map.ofEntries(
          Map.entry(1, "LLE..UURURDRRRUDLLLLDDDRRRRU"),
          Map.entry(2, "URRUULLUURE" + "RRRRURRRE" + ".........." + "URRUULLUURRRRRRRRRDDDDD"),
          Map.entry(3, "ULLLLLE" + "RDRRE" + "RRRUURRE" + "......." + "ULLRUUURDLDDDDDL"),
          Map.entry(4, "RRRRRULE" + "UUUUURRRRRRR"),
          Map.entry(5, "L.....RRRRRRRRRE" + "UURRUUDLLDRRRRRUU"),
          Map.entry(6, "UUUUDE" + "UUURRRRRE" + "UUULLLLLRRRRRUUURRRRR"),
          Map.entry(7, "DDRR...LE" + ".UURRRRRRRRRR"),
          Map.entry(8, "DRR...RR..LL..RRE" + "..UUUUR..RR..RRDDRRUURR"),
          Map.entry(9, "...LLLU..DE" + "RRRRUUR..LE" + ".....UUUUURRRRDR"),
          Map.entry(10, "DRRR....RRRR....RRRRE" + "..UUURRUU......RRRRDDRRDRRUR"),
          Map.entry(11, "LLLL........RE" + "......RRRR..LE" + "......UUUURRRUURRRDD"),
          Map.entry(101, "LLLUUUULLL"),
          Map.entry(102, "...LLLLLLL"),
          Map.entry(103, ".LLL..LLLLUUUU"),
          Map.entry(104, "DDDDLLL"),
          Map.entry(105, "UUUE" + "LLLLLLL"));

  private Solutions() {}

  public static String script(int room) {
    String s = SCRIPTS.get(room);
    if (s == null) throw new IllegalArgumentException("No solution for room " + room);
    return s;
  }

  /** Par is the move count of the verified solution. Creating an echo is not a move. */
  public static int par(int room) {
    return (int) script(room).chars().filter(c -> c != 'E').count();
  }

  /** The move a key press produces in this room. */
  static Move actual(char key, PuzzleRoom room) {
    Move m =
        switch (key) {
          case 'U' -> Move.UP;
          case 'D' -> Move.DOWN;
          case 'L' -> Move.LEFT;
          case 'R' -> Move.RIGHT;
          case '.' -> Move.WAIT;
          default -> throw new IllegalArgumentException("Not a move key: " + key);
        };
    if (!room.mirrored() || m == Move.WAIT) return m;
    return switch (m) {
      case UP -> Move.DOWN;
      case DOWN -> Move.UP;
      case LEFT -> Move.RIGHT;
      default -> Move.LEFT;
    };
  }

  /**
   * The next key of the verified solution from the current state, or 0 when the player has left
   * the verified route (or already finished). The state says how far along the script the player
   * is: each finished echo is one recorded segment, and the current recording is the next one.
   */
  public static char nextKey(GameWorld world) {
    var s = world.state();
    if (s.complete() || s.paradox()) return 0;
    PuzzleRoom room = world.room();
    List<String> segments = segments(script(room.number()));
    int done = s.echoes().size();
    if (done >= segments.size()) return 0;
    for (int i = 0; i < done; i++)
      if (!s.echoes().get(i).recording().equals(moves(segments.get(i), room))) return 0;
    String current = segments.get(done);
    List<Move> recorded = s.recording();
    if (recorded.size() > current.length()) return 0;
    if (!recorded.equals(moves(current.substring(0, recorded.size()), room))) return 0;
    if (recorded.size() == current.length()) return done < segments.size() - 1 ? 'E' : 0;
    return current.charAt(recorded.size());
  }

  private static List<String> segments(String script) {
    List<String> parts = new ArrayList<>(List.of(script.split("E", -1)));
    return parts;
  }

  private static List<Move> moves(String keys, PuzzleRoom room) {
    List<Move> result = new ArrayList<>();
    for (char c : keys.toCharArray()) result.add(actual(c, room));
    return result;
  }

  /** A readable name for a key, for the hint banner. */
  public static String describe(char key) {
    return switch (key) {
      case 'U' -> "UP";
      case 'D' -> "DOWN";
      case 'L' -> "LEFT";
      case 'R' -> "RIGHT";
      case '.' -> "SPACE (wait)";
      case 'E' -> "E (create echo)";
      default -> "?";
    };
  }
}
