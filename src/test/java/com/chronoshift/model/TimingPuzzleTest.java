package com.chronoshift.model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

/**
 * Positive solutions and counterexamples verify that the later puzzles require temporal behavior.
 */
class TimingPuzzleTest {
  static List<Move> route(String text) {
    return text.chars()
        .mapToObj(
            c ->
                switch (c) {
                  case 'U' -> Move.UP;
                  case 'D' -> Move.DOWN;
                  case 'L' -> Move.LEFT;
                  case 'R' -> Move.RIGHT;
                  case '.' -> Move.WAIT;
                  default -> throw new IllegalArgumentException();
                })
        .toList();
  }

  static List<List<Move>> programs(int level) {
    return switch (level) {
      case 7 -> List.of(route("DDRR...L"));
      case 8 -> List.of(route("DRR...RR..LL..RR"));
      case 9 -> List.of(route("...LLLU..D"), route("RRRRUUR..L"));
      case 10 -> List.of(route("DRRR....RRRR....RRRR"));
      case 11 -> List.of(route("LLLL........R"), route("......RRRR..L"));
      default -> throw new IllegalArgumentException();
    };
  }

  static void step(GameWorld w, Move m) {
    Position p = w.state().player();
    Position n = m.from(p);
    assertNotNull(m == Move.WAIT ? w.waitTurn() : w.move(n.x() - p.x(), n.y() - p.y()));
  }

  static GameWorld prepare(int level, List<List<Move>> programs) {
    var w = new GameWorld(level);
    for (List<Move> recording : programs) {
      for (Move m : recording) step(w, m);
      assertNotNull(w.createEcho());
    }
    return w;
  }

  static GameWorld prepare(int level) {
    return prepare(level, programs(level));
  }

  private record Node(GameSnapshot snapshot, List<Move> path) {}

  /**
   * Search actual turn transitions, including waits, inventory, all replay positions and pulse
   * phase.
   */
  static List<Move> solve(GameWorld w) {
    GameSnapshot original = w.capture("search origin");
    ArrayDeque<Node> queue = new ArrayDeque<>();
    Set<String> visited = new HashSet<>();
    queue.add(new Node(original, List.of()));
    int lastReplay =
        w.state().echoes().stream().mapToInt(e -> e.recording().size()).max().orElse(0);
    try {
      while (!queue.isEmpty()) {
        Node node = queue.remove();
        w.restore(node.snapshot());
        var s = w.state();
        int clock =
            s.turn() <= lastReplay
                ? s.turn()
                : lastReplay + 1 + Math.floorMod(s.turn() - lastReplay - 1, 6);
        String key =
            s.player()
                + ":"
                + s.keyCollected()
                + ":"
                + s.hasKey()
                + ":"
                + s.accessGranted()
                + ":"
                + clock
                + ":"
                + s.echoes();
        if (!visited.add(key)) continue;
        if (s.complete()) return node.path();
        if (s.paradox()) continue; // Being seen ends this branch: the Rift is not a solution.
        if (visited.size() > 50000)
          throw new AssertionError("Timed search exceeded its finite state bound");
        for (Move m : List.of(Move.WAIT, Move.UP, Move.DOWN, Move.LEFT, Move.RIGHT)) {
          w.restore(node.snapshot());
          step(w, m);
          List<Move> next = new ArrayList<>(node.path());
          next.add(m);
          queue.add(new Node(w.capture("search"), List.copyOf(next)));
        }
      }
      return null;
    } finally {
      w.restore(original);
    }
  }

  @Test
  void allFiveTimingLevelsHaveExecutableSolutions() {
    for (int level = 7; level <= 11; level++) {
      var w = prepare(level);
      List<Move> path = solve(w);
      assertNotNull(path, "Missing timed solution for level " + level);
      if (Boolean.getBoolean("chrono.solutions"))
        System.out.println("LEVEL " + level + " RECORD " + programs(level) + " LIVE " + path);
      for (Move m : path) step(w, m);
      assertTrue(w.state().complete());
      assertEquals(w.room().maxEchoes(), w.state().echoes().size());
    }
  }

  @Test
  void timingLevelsHaveNoSoloSolution() {
    for (int level = 7; level <= 11; level++)
      assertNull(solve(new GameWorld(level)), "Solo bypass in level " + level);
  }

  @Test
  void parkingOnFirstPlateCannotSolveAnyTimingLevel() {
    for (int level = 7; level <= 11; level++) {
      var room = PuzzleRoom.of(level);
      List<List<Move>> parked = new ArrayList<>();
      for (List<Move> full : programs(level)) {
        Position at = room.start();
        List<Move> prefix = new ArrayList<>();
        for (Move m : full) {
          prefix.add(m);
          Position next = m.from(at);
          if (room.walkable(next)) at = next;
          if (!room.plateName(at).isEmpty()) break;
        }
        parked.add(prefix);
      }
      assertNull(
          solve(prepare(level, parked)), "Static plate parking unexpectedly solved level " + level);
    }
  }

  @Test
  void waitingUntilAllRecordingsFinishMissesTheRequiredWindows() {
    for (int level = 7; level <= 11; level++) {
      var w = prepare(level);
      int length = programs(level).stream().mapToInt(List::size).max().orElseThrow();
      for (int i = 0; i < length + 1; i++) w.waitTurn();
      assertNull(solve(w), "Late departure bypassed timing in level " + level);
    }
  }

  @Test
  void removingAlignmentWaitsMakesTheDuetUnsolvable() {
    assertNotNull(solve(prepare(9)));
    assertNull(solve(prepare(9, List.of(route("LLLU..D"), programs(9).get(1)))));
  }

  @Test
  void delayingTheSecondGauntletEchoDestroysTheOverlapWindow() {
    assertNotNull(solve(prepare(11)));
    assertNull(solve(prepare(11, List.of(programs(11).get(0), route("..........RRRR..L")))));
  }

  @Test
  void releaseDoorIsTheInverseOfOccupancy() {
    var w = prepare(7);
    assertTrue(w.doorOpen('a'));
    for (int i = 0; i < 4; i++) w.waitTurn();
    assertTrue(w.gateOpen());
    assertFalse(w.doorOpen('a'));
    for (int i = 0; i < 4; i++) w.waitTurn();
    assertFalse(w.gateOpen());
    assertTrue(w.doorOpen('a'));
  }

  @Test
  void alternatingEchoActuallyReturnsToTheFirstPlate() {
    var w = prepare(8);
    for (int i = 0; i < 3; i++) w.waitTurn();
    assertTrue(w.occupied(w.room().plate("A")));
    assertFalse(w.doorOpen('a'));
    for (int i = 3; i < 8; i++) w.waitTurn();
    assertTrue(w.occupied(w.room().plate("B")));
    assertTrue(w.doorOpen('a'));
    assertFalse(w.doorOpen('b'));
    for (int i = 8; i < 12; i++) w.waitTurn();
    assertTrue(w.occupied(w.room().plate("A")));
    assertTrue(w.doorOpen('b'));
    assertFalse(w.doorOpen('c'));
  }

  @Test
  void pulseUsesOnlyTheSnapshottedTurnAndOccupancyPredicatesAreExact() {
    DoorRule pulse = DoorRule.pulse(6, 1, 2);
    for (int t = 0; t < 24; t++) assertEquals(t % 6 == 1 || t % 6 == 2, pulse.open(Set.of(), t));
    assertTrue(DoorRule.xor("AB").open(Set.of("A"), 0));
    assertFalse(DoorRule.xor("AB").open(Set.of("A", "B"), 0));
    assertTrue(DoorRule.all("AB").open(Set.of("A", "B"), 0));
    assertFalse(DoorRule.none("AB").open(Set.of("B"), 0));
  }

  @Test
  void mementosRestoreEveryTimedDoorAndReplayPhase() {
    var w = prepare(11);
    for (int i = 0; i < 11; i++) w.waitTurn();
    var before = w.state();
    var snapshot = w.capture("overlap");
    Map<Character, Boolean> doors = new HashMap<>();
    for (char id : w.room().doors().keySet()) doors.put(id, w.doorOpen(id));
    for (int i = 0; i < 20; i++) w.waitTurn();
    w.restore(snapshot);
    assertEquals(before, w.state());
    for (char id : doors.keySet()) assertEquals(doors.get(id), w.doorOpen(id));
  }

  @Test
  void timedCampaignHasDistinctLayoutsWithVaryingEchoBudgets() {
    assertEquals(11, PuzzleRoom.count());
    Set<List<String>> layouts = new HashSet<>();
    Set<Integer> budgets = new HashSet<>();
    for (int level = 1; level <= 11; level++) {
      PuzzleRoom room = PuzzleRoom.of(level);
      assertTrue(layouts.add(room.tiles()));
      if (level > 3) {
        budgets.add(room.maxEchoes());
        assertTrue(room.timingPuzzle());
        if (level >= 7) assertFalse(room.doors().isEmpty());
        assertTrue(room.exitPlates().isEmpty());
      }
      for (var door : room.doors().entrySet()) {
        assertTrue(room.walkable(door.getValue()));
        assertNotNull(room.doorRule(door.getKey()));
      }
      for (int y = 0; y < room.height(); y++)
        for (int x = 0; x < room.width(); x++) {
          Position p = new Position(x, y);
          assertTrue(room.pixelX(p) > 0 && room.pixelX(p) < 962);
          assertTrue(room.pixelY(p) > 0 && room.pixelY(p) < 651);
        }
    }
    assertEquals(Set.of(1, 2), budgets);
  }
}
