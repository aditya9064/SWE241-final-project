package com.chronoshift.model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class GameWorldTest {
  private void move(GameWorld world, Move... moves) {
    for (Move step : moves)
      assertNotNull(
          step == Move.WAIT
              ? world.waitTurn()
              : world.move(
                  step == Move.LEFT ? -1 : step == Move.RIGHT ? 1 : 0,
                  step == Move.UP ? -1 : step == Move.DOWN ? 1 : 0));
  }

  private void walk(GameWorld world, Position target) {
    Position start = world.state().player();
    Map<Position, Position> previous = new HashMap<>();
    ArrayDeque<Position> queue = new ArrayDeque<>();
    queue.add(start);
    previous.put(start, start);
    while (!queue.isEmpty() && !previous.containsKey(target)) {
      Position at = queue.remove();
      for (Move m : List.of(Move.UP, Move.DOWN, Move.LEFT, Move.RIGHT)) {
        Position next = m.from(at);
        if (!world.room().walkable(next) || previous.containsKey(next)) continue;
        if (next.equals(world.room().gate()) && !world.gateOpen()) continue;
        if (next.equals(world.room().exit()) && !world.exitOpen()) continue;
        previous.put(next, at);
        queue.add(next);
      }
    }
    assertTrue(
        previous.containsKey(target), "No path to " + target + " in room " + world.state().room());
    List<Position> route = new ArrayList<>();
    for (Position at = target; !at.equals(start); at = previous.get(at)) route.add(at);
    Collections.reverse(route);
    for (Position next : route) {
      Position at = world.state().player();
      assertNotNull(world.move(next.x() - at.x(), next.y() - at.y()));
      assertEquals(next, world.state().player());
    }
  }

  private void echoOnA(GameWorld world) {
    walk(world, world.room().plate("A"));
    assertNotNull(world.createEcho());
  }

  private void prepareEchoes(GameWorld world) {
    for (Position plate : world.room().exitPlates()) {
      walk(world, plate);
      if (world.state().recording().isEmpty()) world.waitTurn();
      assertNotNull(world.createEcho());
    }
  }

  private void collectKey(GameWorld world) {
    int length =
        world.state().echoes().stream().mapToInt(e -> e.recording().size()).max().orElse(0);
    while (world.state().turn() < length) world.waitTurn();
    walk(world, world.room().key());
    assertTrue(world.state().hasKey());
  }

  private void authorize(GameWorld world) {
    collectKey(world);
    walk(world, world.room().gate());
    assertTrue(world.state().accessGranted());
  }

  private void finish(GameWorld world) {
    authorize(world);
    walk(world, world.room().exit());
    assertTrue(world.state().complete());
  }

  @Test
  void replayActuallyFollowsRecordedMovesAndFreezesOnPlate() {
    var w = new GameWorld(1);
    echoOnA(w);
    assertEquals(w.room().start(), w.state().echoes().get(0).position());
    assertEquals(0, w.state().echoes().get(0).cursor());
    assertFalse(w.gateOpen());
    w.waitTurn();
    assertEquals(new Position(2, 3), w.state().echoes().get(0).position());
    assertFalse(w.gateOpen());
    w.waitTurn();
    assertEquals(w.room().plate("A"), w.state().echoes().get(0).position());
    assertTrue(w.gateOpen());
    for (int i = 0; i < 15; i++) w.waitTurn();
    Echo e = w.state().echoes().get(0);
    assertTrue(e.finished());
    assertEquals(2, e.cursor());
    assertEquals(w.room().plate("A"), e.position());
    assertTrue(w.gateOpen());
  }

  @Test
  void doorClosesAsSoonAsLastBodyLeavesPlate() {
    var w = new GameWorld(1);
    move(w, Move.LEFT, Move.LEFT);
    assertTrue(w.gateOpen());
    move(w, Move.RIGHT);
    assertFalse(w.gateOpen());
    w.createEcho();
    w.waitTurn();
    assertFalse(w.gateOpen());
    w.waitTurn();
    assertTrue(w.gateOpen());
    w.waitTurn();
    assertFalse(w.gateOpen());
  }

  @Test
  void recordedWaitsSynchronizeReplayWithoutSkipping() {
    var w = new GameWorld(1);
    move(w, Move.LEFT, Move.WAIT, Move.LEFT);
    w.createEcho();
    w.waitTurn();
    assertEquals(new Position(2, 3), w.state().echoes().get(0).position());
    w.waitTurn();
    assertEquals(new Position(2, 3), w.state().echoes().get(0).position());
    assertEquals(2, w.state().echoes().get(0).cursor());
    w.waitTurn();
    assertEquals(w.room().plate("A"), w.state().echoes().get(0).position());
  }

  @Test
  void echoNeverAdvancesWhenNoTurnOccurs() {
    var w = new GameWorld(1);
    echoOnA(w);
    var before = w.state();
    for (int i = 0; i < 1000; i++) {
      w.state();
      w.gateOpen();
      w.exitOpen();
      w.platesHeld();
    }
    assertEquals(before, w.state());
  }

  @Test
  void creationRewindsWorldAndEveryExistingActorButKeepsRecordings() {
    var w = new GameWorld(2);
    echoOnA(w);
    var original = w.state().echoes().get(0).recording();
    collectKey(w);
    assertTrue(w.state().hasKey());
    int moves = w.state().moves();
    var route = w.state().recording();
    w.createEcho();
    assertEquals(moves, w.state().moves());
    assertEquals(0, w.state().turn());
    assertFalse(w.state().keyCollected());
    assertFalse(w.state().hasKey());
    assertFalse(w.state().accessGranted());
    assertTrue(w.state().recording().isEmpty());
    for (Echo e : w.state().echoes()) {
      assertEquals(w.room().start(), e.position());
      assertEquals(0, e.cursor());
    }
    assertEquals(original, w.state().echoes().get(0).recording());
    assertEquals(route, w.state().echoes().get(1).recording());
  }

  @Test
  void everyRoomHasWinningRouteWithRequiredLiveEchoes() {
    for (int room = 1; room <= 3; room++) {
      var w = new GameWorld(room);
      prepareEchoes(w);
      finish(w);
      assertEquals(room, w.state().echoes().size());
      assertTrue(w.platesHeld());
      assertTrue(w.exitOpen());
      for (Echo e : w.state().echoes()) assertTrue(e.finished());
      for (Position plate : w.room().exitPlates())
        assertTrue(w.state().echoes().stream().anyMatch(e -> e.position().equals(plate)));
    }
  }

  @Test
  void noRoomCanBeSolvedWithoutCreatingAnEcho() {
    for (int room = 1; room <= 3; room++) {
      var w = new GameWorld(room);
      ArrayDeque<GameSnapshot> queue = new ArrayDeque<>();
      Set<String> seen = new HashSet<>();
      queue.add(w.capture("start"));
      while (!queue.isEmpty()) {
        var root = queue.remove();
        w.restore(root);
        var s = w.state();
        String id =
            s.player() + ":" + s.keyCollected() + ":" + s.hasKey() + ":" + s.accessGranted();
        if (!seen.add(id)) continue;
        assertFalse(s.complete(), "Solo route must not solve room " + room);
        for (Move m : Move.values()) {
          w.restore(root);
          move(w, m);
          queue.add(w.capture("search"));
        }
      }
      assertTrue(seen.size() > 20, "Reachability proof must explore the actual room");
    }
  }

  @Test
  void tooFewBodiesCannotHoldAllRequiredPlatesAtTheExit() {
    for (int room = 1; room <= 3; room++) {
      var w = new GameWorld(room);
      List<Echo> echoes = new ArrayList<>();
      for (int i = 0; i < room - 1; i++)
        echoes.add(new Echo(i + 1, List.of(Move.WAIT), w.room().exitPlates().get(i), 1, 1));
      var state =
          new GameState(
              room, w.room().exit(), true, false, true, false, 0, 1, 1, List.of(), echoes);
      w.restore(new GameSnapshot(state, "too few bodies"));
      assertFalse(w.exitOpen());
      assertFalse(w.platesHeld());
    }
  }

  @Test
  void undoAndRedoRestoreEchoCreationAndEntirePreCreationRoute() {
    var w = new GameWorld(1);
    TimelineManager<GameSnapshot> t = new TimelineManager<>(w);
    t.begin();
    move(w, Move.LEFT, Move.LEFT);
    t.record("walk");
    var before = w.state();
    t.record(w.createEcho());
    var after = w.state();
    assertTrue(t.undo());
    assertEquals(before, w.state());
    assertTrue(w.state().echoes().isEmpty());
    assertTrue(t.redo());
    assertEquals(after, w.state());
  }

  @Test
  void undoAndRedoRestoreEveryActorsCursorAndPosition() {
    var w = new GameWorld(1);
    echoOnA(w);
    TimelineManager<GameSnapshot> t = new TimelineManager<>(w);
    t.begin();
    var before = w.state();
    t.record(w.waitTurn());
    var after = w.state();
    assertTrue(t.undo());
    assertEquals(before, w.state());
    assertTrue(t.redo());
    assertEquals(after, w.state());
    assertEquals(1, w.state().echoes().get(0).cursor());
  }

  @Test
  void snapshotRestoresAllActorsKeysAccessRecordingsAndCompletion() {
    var w = new GameWorld(3);
    prepareEchoes(w);
    var snapshot = w.capture("before replay");
    var expected = w.state();
    finish(w);
    assertTrue(w.state().complete());
    w.restore(snapshot);
    assertEquals(expected, w.state());
    assertFalse(w.state().complete());
    assertFalse(w.state().keyCollected());
    assertEquals(0, w.state().turn());
    finish(w);
    assertTrue(w.state().complete()); // Restored recordings replay deterministically a second time.
  }

  @Test
  void newInputAfterUndoBranchesTimelineWithoutChangingEchoRecording() {
    var w = new GameWorld(1);
    echoOnA(w);
    var original = w.state().echoes().get(0).recording();
    TimelineManager<GameSnapshot> t = new TimelineManager<>(w);
    t.begin();
    t.record(w.waitTurn());
    t.record(w.waitTurn());
    assertTrue(t.undo());
    t.record(w.move(1, 0));
    assertFalse(t.canRedo());
    assertEquals(original, w.state().echoes().get(0).recording());
    assertEquals(3, t.snapshots().size());
  }

  @Test
  void blockedMovementConsumesTurnAndAdvancesEcho() {
    var w = new GameWorld(1);
    echoOnA(w);
    move(w, Move.RIGHT);
    assertEquals(new Position(4, 3), w.state().player());
    var before = w.state().player();
    int turn = w.state().turn();
    assertTrue(w.move(1, 0).startsWith("Blocked"));
    assertEquals(before, w.state().player());
    assertEquals(turn + 1, w.state().turn());
    assertTrue(w.state().echoes().get(0).finished());
    assertEquals(Move.RIGHT, w.state().recording().get(1));
    var state = w.state();
    assertNull(w.move(1, 1));
    assertEquals(state, w.state());
  }

  @Test
  void emptyRecordingsAndEchoLimitsDoNotMutateWorld() {
    var w = new GameWorld(1);
    var original = w.state();
    assertNull(w.createEcho());
    assertEquals(original, w.state());
    echoOnA(w);
    w.waitTurn();
    var limit = w.state();
    assertNull(w.createEcho());
    assertEquals(limit, w.state());
  }

  @Test
  void actorsCanShareTilesAndFinishedEchoesDoNotLoop() {
    var w = new GameWorld(3);
    w.waitTurn();
    w.createEcho();
    w.waitTurn();
    w.createEcho();
    w.waitTurn();
    assertEquals(w.room().start(), w.state().player());
    for (Echo e : w.state().echoes()) {
      assertEquals(w.room().start(), e.position());
      assertTrue(e.finished());
    }
    move(w, Move.LEFT, Move.LEFT);
    assertTrue(w.occupied(w.room().start()));
    assertFalse(w.occupied(w.room().plate("C")));
    assertFalse(w.occupied(w.room().plate("A")));
  }

  @Test
  void immutableSnapshotsDoNotShareMutableLists() {
    var w = new GameWorld(2);
    echoOnA(w);
    var s = w.capture("immutable");
    var before = w.state();
    w.waitTurn();
    assertThrows(UnsupportedOperationException.class, () -> before.echoes().clear());
    assertThrows(
        UnsupportedOperationException.class, () -> before.echoes().get(0).recording().clear());
    w.restore(s);
    assertEquals(before, w.state());
    assertThrows(UnsupportedOperationException.class, () -> w.state().recording().add(Move.WAIT));
  }

  @Test
  void savedAnchorSurvivesHistoryLimitAndPreservesReplayProgress() {
    var w = new GameWorld(2);
    echoOnA(w);
    w.waitTurn();
    TimelineManager<GameSnapshot> t = new TimelineManager<>(w);
    t.begin();
    t.saveCheckpoint();
    var expected = w.state();
    for (int i = 0; i < 160; i++) t.record(w.waitTurn());
    assertEquals(120, t.snapshots().size());
    assertTrue(t.restoreCheckpoint());
    assertEquals(expected, w.state());
  }

  @Test
  void sharedDoorStatePreventsActorOrderFromChangingSimulation() {
    var w = new GameWorld(2);
    Echo opening = new Echo(1, List.of(Move.RIGHT), new Position(1, 1), 0, 1);
    Position belowGate = w.room().gate().step(0, 1);
    Echo crossing = new Echo(2, List.of(Move.UP), belowGate, 0, 1);
    var before =
        new GameState(
            2,
            w.room().start(),
            false,
            false,
            false,
            false,
            0,
            1,
            0,
            List.of(),
            List.of(opening, crossing));
    w.restore(new GameSnapshot(before, "simultaneous"));
    w.waitTurn();
    assertTrue(w.gateOpen());
    assertEquals(belowGate, w.state().echoes().get(1).position());
    var result = w.state();
    w.restore(
        new GameSnapshot(
            new GameState(
                2,
                before.player(),
                false,
                false,
                false,
                false,
                0,
                1,
                0,
                List.of(),
                List.of(crossing, opening)),
            "reverse order"));
    w.waitTurn();
    assertEquals(result.echoes().get(0).position(), w.state().echoes().get(1).position());
    assertEquals(result.echoes().get(1).position(), w.state().echoes().get(0).position());
  }

  @Test
  void levelsHaveDifferentGeometryAndObjectLocations() {
    for (int i = 1; i <= 3; i++)
      for (int j = i + 1; j <= 3; j++) {
        PuzzleRoom a = PuzzleRoom.of(i), b = PuzzleRoom.of(j);
        assertNotEquals(a.tiles(), b.tiles());
        assertNotEquals(a.start(), b.start());
        assertNotEquals(a.key(), b.key());
        assertNotEquals(a.exit(), b.exit());
        assertNotEquals(a.plate("A"), b.plate("A"));
        assertNotEquals(a.theme(), b.theme());
      }
  }

  @Test
  void everyLevelFeatureIsWalkableAndItsBoundaryBlocksMovement() {
    for (int n = 1; n <= 3; n++) {
      PuzzleRoom r = PuzzleRoom.of(n);
      for (Position p : List.of(r.start(), r.key(), r.gate(), r.exit())) assertTrue(r.walkable(p));
      for (Position p : r.exitPlates()) assertTrue(r.walkable(p));
      assertFalse(r.walkable(new Position(-1, 0)));
      assertFalse(r.walkable(new Position(r.width(), r.height())));
      assertEquals(n, r.exitPlates().size());
      for (int y = 0; y < r.height(); y++)
        for (int x = 0; x < r.width(); x++) {
          Position p = new Position(x, y);
          if ("#RV ".indexOf(r.tile(p)) >= 0) assertFalse(r.walkable(p));
          assertTrue(r.pixelX(p) > 0 && r.pixelX(p) < 962);
          assertTrue(r.pixelY(p) > 0 && r.pixelY(p) < 651);
        }
    }
  }

  @Test
  void everyRecordedRouteReplaysAtItsOwnRoomsStartingPoint() {
    for (int n = 1; n <= 3; n++) {
      GameWorld w = new GameWorld(n);
      prepareEchoes(w);
      for (Echo e : w.state().echoes()) {
        assertEquals(w.room().start(), e.position());
        assertEquals(0, e.cursor());
      }
      int length =
          w.state().echoes().stream().mapToInt(e -> e.recording().size()).max().orElseThrow();
      for (int i = 0; i < length + 5; i++) w.waitTurn();
      for (int i = 0; i < n; i++)
        assertEquals(w.room().exitPlates().get(i), w.state().echoes().get(i).position());
      assertTrue(w.platesHeld());
    }
  }

  @Test
  void restoringADifferentRoomAlsoRestoresItsLoopOrigin() {
    GameWorld w = new GameWorld(3);
    walk(w, w.room().plate("A"));
    var before = w.capture("vault route");
    w.reset(2);
    w.restore(before);
    w.createEcho();
    assertEquals(PuzzleRoom.of(3).start(), w.state().player());
    assertEquals(PuzzleRoom.of(3).start(), w.state().echoes().get(0).position());
    w.reset(2);
    assertEquals(PuzzleRoom.of(2).start(), w.state().player());
    assertTrue(w.state().echoes().isEmpty());
  }
}
