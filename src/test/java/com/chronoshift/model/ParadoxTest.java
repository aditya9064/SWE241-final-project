package com.chronoshift.model;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paradox Sector, Paradox Rift, verified solutions, hints and saved progress. */
class ParadoxTest {
  /** Presses one key the way the keyboard does: U/D/L/R arrows, '.' Space, 'E' create echo. */
  static String press(GameWorld w, char key) {
    return switch (key) {
      case 'U' -> w.move(0, -1);
      case 'D' -> w.move(0, 1);
      case 'L' -> w.move(-1, 0);
      case 'R' -> w.move(1, 0);
      case '.' -> w.waitTurn();
      case 'E' -> w.createEcho();
      default -> throw new IllegalArgumentException("Unknown key " + key);
    };
  }

  static void play(GameWorld w, String keys) {
    for (char c : keys.toCharArray())
      assertNotNull(press(w, c), "Key '" + c + "' was rejected in room " + w.state().room());
  }

  static GameWorld recorded(int room, boolean vision, String... recordings) {
    var w = new GameWorld(room);
    w.setVisionEnabled(vision);
    for (String r : recordings) play(w, r + "E");
    return w;
  }

  private record Node(GameSnapshot snapshot, String path) {}

  /** Breadth-first search over live key presses, with recordings already made. */
  static String solve(GameWorld w) {
    var origin = w.capture("search origin");
    ArrayDeque<Node> queue = new ArrayDeque<>();
    Set<String> seen = new HashSet<>();
    queue.add(new Node(origin, ""));
    int last = w.state().echoes().stream().mapToInt(e -> e.recording().size()).max().orElse(0);
    try {
      while (!queue.isEmpty()) {
        Node n = queue.remove();
        w.restore(n.snapshot());
        var s = w.state();
        if (s.complete()) return n.path();
        if (s.paradox() || w.outOfMoves()) continue;
        int clock =
            s.turn() <= last ? s.turn() : last + 1 + Math.floorMod(s.turn() - last - 1, 12);
        String key =
            s.player() + ":" + s.keyCollected() + s.hasKey() + s.accessGranted() + ":" + clock
                + ":" + s.echoes() + (w.room().moveLimit() > 0 ? ":" + s.moves() : "");
        if (!seen.add(key)) continue;
        assertTrue(seen.size() < 300000, "Search exceeded its bound");
        for (char c : "ULDR.".toCharArray()) {
          w.restore(n.snapshot());
          press(w, c);
          queue.add(new Node(w.capture("search"), n.path() + c));
        }
      }
      return null;
    } finally {
      w.restore(origin);
    }
  }

  private static List<Integer> allRooms() {
    List<Integer> rooms = new ArrayList<>();
    for (int n = 1; n <= PuzzleRoom.count(); n++) rooms.add(n);
    rooms.addAll(PuzzleRoom.riftNumbers());
    return rooms;
  }

  // --- Solutions -----------------------------------------------------------------------------

  @Test
  void everyVerifiedSolutionCompletesItsChamberAtPar() {
    for (int room : allRooms()) {
      var w = new GameWorld(room);
      play(w, Solutions.script(room));
      assertTrue(w.state().complete(), "Script does not solve room " + room);
      assertFalse(w.state().paradox());
      assertEquals(Solutions.par(room), w.state().moves(), "Par mismatch in room " + room);
    }
  }

  @Test
  void hintsFollowTheScriptAndDetectLeavingIt() {
    for (int room : allRooms()) {
      var w = new GameWorld(room);
      String script = Solutions.script(room);
      for (char expected : script.toCharArray()) {
        assertEquals(expected, Solutions.nextKey(w), "Wrong hint in room " + room);
        assertNotNull(press(w, expected));
      }
      assertEquals(0, Solutions.nextKey(w), "Finished chamber still gives hints");
    }
    var w = new GameWorld(1);
    play(w, "R");
    assertEquals(0, Solutions.nextKey(w), "Off-route play must not give a misleading hint");
  }

  // --- Paradox Sector ------------------------------------------------------------------------

  @Test
  void visionStartsAtChamberFourAndNeverAppliesInTheRift() {
    for (int n = 1; n <= PuzzleRoom.count(); n++)
      assertEquals(n >= 4, PuzzleRoom.of(n).vision(), "Vision rule in chamber " + n);
    for (int n : PuzzleRoom.riftNumbers()) assertFalse(PuzzleRoom.of(n).vision());
  }

  @Test
  void earlyChambersNeverCauseAParadox() {
    // Chamber 1: the echo walks left and looks left, toward a player who stood still.
    var w = new GameWorld(1);
    play(w, "L.E");
    play(w, "L");
    assertEquals(new Position(2, 3), w.state().player());
    assertEquals(0, w.seenBy());
    assertFalse(w.state().paradox());
  }

  @Test
  void sightIsThreeTilesAheadAndStopsAtWalls() {
    var w = recorded(4, true, "RRRRRU");
    play(w, "......");
    Echo echo = w.state().echoes().get(0);
    assertEquals(PuzzleRoom.of(4).plate("A"), echo.position());
    assertEquals(Move.UP, echo.look());
    // A is at (6,3). Above it are (6,2), the corridor (6,1) and then the wall (6,0).
    assertEquals(List.of(new Position(6, 2), new Position(6, 1)), w.sightLine(echo));
  }

  @Test
  void bumpingIntoAWallTurnsAnEchoWithoutMovingIt() {
    var w = recorded(4, true, "RRRRRUL");
    play(w, ".......");
    Echo echo = w.state().echoes().get(0);
    assertEquals(PuzzleRoom.of(4).plate("A"), echo.position());
    assertEquals(Move.LEFT, echo.look());
    assertTrue(w.sightLine(echo).isEmpty(), "Looking at a wall sees nothing");
  }

  @Test
  void closedShuttersBlockSight() {
    // Chamber 5: an echo below shutter b looks up. It sees through b only while B is held.
    Echo watcher = new Echo(1, List.of(Move.UP), new Position(4, 3), 1, 1, Move.UP);
    var w = new GameWorld(5);
    w.restore(
        new GameSnapshot(
            new GameWorld.State(
                5, new Position(2, 3), false, false, false, false, 0, 1, 1, List.of(),
                List.of(watcher)),
            "b closed"));
    assertFalse(w.doorOpen('b'));
    assertTrue(w.sightLine(watcher).isEmpty());
    w.restore(
        new GameSnapshot(
            new GameWorld.State(
                5, PuzzleRoom.of(5).plate("B"), false, false, false, false, 0, 1, 1, List.of(),
                List.of(watcher)),
            "b open"));
    assertTrue(w.doorOpen('b'));
    assertEquals(List.of(new Position(4, 2), new Position(4, 1)), w.sightLine(watcher));
  }

  @Test
  void beingSeenCausesAParadoxAndFreezesTheWorld() {
    var w = recorded(4, true, "RRRRRU");
    play(w, "UUUUURRRR");
    // The echo holds A, looking up the corridor. Walking to (6,1) puts the player in its sight.
    play(w, "R");
    assertTrue(w.state().paradox());
    assertEquals(1, w.seenBy());
    var frozen = w.state();
    assertNull(w.move(1, 0));
    assertNull(w.waitTurn());
    assertNull(w.createEcho());
    assertEquals(frozen, w.state());
  }

  @Test
  void recordingWhileAnEarlierEchoWatchesCanAlsoCauseAParadox() {
    var w = recorded(6, true, "UUULR");
    play(w, "UUURR");
    assertTrue(w.state().paradox(), "Echo 1 faces east and sees the player recording echo 2");
  }

  @Test
  void lookAwayIsRequiredInChamberFour() {
    assertNotNull(solve(recorded(4, true, "RRRRRUL")));
    assertNotNull(solve(recorded(4, false, "RRRRRU")), "Without vision, parking works");
    assertNull(solve(recorded(4, true, "RRRRRU")), "With vision, parking facing up is a trap");
  }

  @Test
  void hidingIsRequiredInChamberFive() {
    String waitInCorridor = "..RRUUDD....";
    var blind = recorded(5, false, "L.....RRRRRRRRR");
    play(blind, waitInCorridor);
    assertFalse(blind.state().paradox());
    var watched = recorded(5, true, "L.....RRRRRRRRR");
    for (char c : waitInCorridor.toCharArray()) if (press(watched, c) == null) break;
    assertTrue(watched.state().paradox(), "Waiting in front of the echo must be seen");
  }

  @Test
  void arrivalDirectionMattersOnTheWatchtowerCrossroads() {
    assertNotNull(solve(recorded(6, true, "UUUUD", "UUURRRRR")));
    assertNotNull(solve(recorded(6, false, "UUU", "UUURRRRR")));
    assertNull(solve(recorded(6, true, "UUU", "UUURRRRR")), "Facing north guards the gate");
  }

  @Test
  void paradoxChambersHaveNoSoloSolution() {
    for (int n = 4; n <= 6; n++) assertNull(solve(new GameWorld(n)), "Solo bypass in " + n);
  }

  // --- Paradox Rift --------------------------------------------------------------------------

  @Test
  void riftChambersAreMirroredLimitedAndNeedNoKey() {
    for (int n : PuzzleRoom.riftNumbers()) {
      PuzzleRoom room = PuzzleRoom.of(n);
      assertTrue(room.rift());
      assertTrue(room.mirrored());
      assertTrue(room.moveLimit() >= Solutions.par(n), "Budget too small in rift " + n);
      assertNull(room.key());
      assertNull(room.gate());
      assertTrue(new GameWorld(n).state().accessGranted());
    }
    var w = new GameWorld(101);
    Position start = w.state().player();
    w.move(-1, 0); // Pressing LEFT moves right in the Rift.
    assertEquals(start.step(1, 0), w.state().player());
  }

  @Test
  void runningOutOfRiftMovesStopsInput() {
    var w = new GameWorld(104);
    for (int i = 0; i < PuzzleRoom.of(104).moveLimit(); i++) assertNotNull(w.waitTurn());
    assertTrue(w.outOfMoves());
    assertEquals(0, w.movesLeft());
    assertNull(w.waitTurn());
  }

  @Test
  void riftPicksTwoDifferentChambersAndAvoidsRepeatingThePair() {
    var rift = new ParadoxRift();
    var w = new GameWorld(4);
    Random random = new Random(7);
    Set<Integer> previous = Set.of();
    for (int round = 0; round < 20; round++) {
      rift.enter(w.capture("anchor"), random);
      Set<Integer> pair = new HashSet<>();
      pair.add(rift.chamber());
      assertTrue(rift.next());
      pair.add(rift.chamber());
      assertEquals(ParadoxRift.LENGTH, pair.size());
      assertNotEquals(previous, pair);
      for (int n : pair) assertTrue(PuzzleRoom.of(n).rift());
      assertFalse(rift.next());
      rift.abandon();
      previous = pair;
    }
  }

  @Test
  void escapingTheRiftRestoresTheMainChamberMemento() {
    var w = recorded(4, true, "RRRRRU");
    var t = new TimelineManager();
    t.begin(w);
    for (char c : "UUUUURRRR".toCharArray()) t.record(w, press(w, c));
    var beforeParadox = w.state();
    var anchor = t.current();
    press(w, 'R');
    assertTrue(w.state().paradox());

    var rift = new ParadoxRift();
    rift.enter(anchor, new Random(1));
    do {
      w.reset(rift.chamber());
      play(w, Solutions.script(rift.chamber()));
      assertTrue(w.state().complete());
    } while (rift.next());
    rift.exit(w);

    assertFalse(rift.active());
    assertEquals(beforeParadox, w.state(), "Back exactly one turn before being seen");
    assertEquals(4, w.room().number());
    // The loop origin also belongs to chamber 4 again, so a new echo spawns at its start.
    assertNotNull(w.waitTurn());
  }

  @Test
  void aParkedWatcherIsReportedAsWatchingForever() {
    // No bump: after the Rift returns you one turn early, echo 1 still guards (6,1) forever.
    var trapped = recorded(4, true, "RRRRRU");
    play(trapped, "UUUUURRRR");
    assertTrue(trapped.watchesForever(1, new Position(6, 1)));
    // With the bump, the same tile is safe.
    var safe = recorded(4, true, "RRRRRUL");
    play(safe, "UUUUURRRR");
    assertFalse(safe.watchesForever(1, new Position(6, 1)));
    // An echo that is still replaying will move on, so it is not reported.
    var moving = recorded(4, true, "RRRRRU");
    play(moving, "UUU");
    assertFalse(moving.watchesForever(1, new Position(6, 1)));
  }

  @Test
  void paradoxFlagIsPartOfTheMemento() {
    var w = recorded(4, true, "RRRRRU");
    play(w, "UUUUURRRRR");
    var caught = w.capture("caught");
    w.reset(4);
    assertFalse(w.state().paradox());
    w.restore(caught);
    assertTrue(w.state().paradox());
  }

  // --- Saved progress ------------------------------------------------------------------------

  @Test
  void starsDependOnParAndHints() {
    assertEquals(3, Progress.stars(19, 19, false));
    assertEquals(2, Progress.stars(24, 19, false));
    assertEquals(2, Progress.stars(25, 19, false)); // ceil(19 * 1.3) = 25
    assertEquals(1, Progress.stars(26, 19, false));
    assertEquals(1, Progress.stars(19, 19, true));
  }

  @Test
  void progressSurvivesRestartAndKeepsTheBestResult(@TempDir Path dir) {
    Path file = dir.resolve("save").resolve("progress.properties");
    var p = new Progress(file);
    assertFalse(p.solved(4));
    assertEquals(2, p.recordSolve(4, 24, 1, false));
    assertEquals(1, p.recordSolve(4, 40, 1, false));
    assertEquals(3, p.recordSolve(4, 19, 1, false));
    assertEquals(1, p.recordSolve(4, 19, 1, true)); // A hinted solve never lowers a best result.

    var reloaded = new Progress(file);
    assertTrue(reloaded.solved(4));
    assertEquals(3, reloaded.stars(4));
    assertEquals(19, reloaded.bestMoves(4));
    assertEquals(1, reloaded.bestEchoes(4));
    assertEquals(3, reloaded.totalStars());
  }

  @Test
  void damagedSaveFileStartsFresh(@TempDir Path dir) throws Exception {
    Path file = dir.resolve("progress.properties");
    Files.writeString(file, "chamber.4.stars=lots\nchamber.4.moves=\\u00");
    var p = new Progress(file);
    assertEquals(0, p.stars(4));
    assertEquals(1, p.recordSolve(1, 999, 1, false));
  }
}
