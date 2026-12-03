package com.chronoshift.model;

import java.util.ArrayList;
import java.util.List;

/** Originator. All actors resolve one input against the same start-of-turn door state. */
public final class GameWorld {
  /**
   * MEMENTO DEMO: the payload saved by a snapshot. Each turn creates a new State; these lists and
   * their Move/Echo/Position values are immutable, so later play cannot change an earlier save.
   */
  public record State(
      int room,
      Position player,
      boolean keyCollected,
      boolean hasKey,
      boolean accessGranted,
      boolean complete,
      int moves,
      int facing,
      int turn,
      List<Move> recording,
      List<Echo> echoes) {
    public State {
      recording = List.copyOf(recording);
      echoes = List.copyOf(echoes);
    }
  }

  private State state;
  private GameSnapshot loopOrigin;

  public GameWorld(int room) {
    reset(room);
  }

  public void reset(int room) {
    PuzzleRoom.of(room);
    state = initialState(room);
    loopOrigin = capture("Loop origin");
  }

  private State initialState(int room) {
    return new State(
        room,
        PuzzleRoom.of(room).start(),
        false,
        false,
        false,
        false,
        0,
        1,
        0,
        List.of(),
        List.of());
  }

  public State state() {
    return state;
  }

  public PuzzleRoom room() {
    return PuzzleRoom.of(state.room());
  }

  public boolean occupied(Position p) {
    return state.player().equals(p)
        || state.echoes().stream().anyMatch(e -> e.position().equals(p));
  }

  public boolean platesHeld() {
    return room().exitPlates().stream().allMatch(this::occupied);
  }

  public boolean gateOpen() {
    return occupied(room().plate("A"));
  }

  public boolean doorOpen(char id) {
    DoorRule rule = room().doorRule(id);
    if (rule == null) throw new IllegalArgumentException("Unknown shutter: " + id);
    java.util.Set<String> pressed = new java.util.HashSet<>();
    for (var plate : room().plates().entrySet())
      if (occupied(plate.getValue())) pressed.add(plate.getKey());
    return rule.open(pressed, state.turn());
  }

  public boolean exitOpen() {
    return state.accessGranted() && platesHeld();
  }

  public boolean canCreateEcho() {
    return !state.complete()
        && !state.recording().isEmpty()
        && state.echoes().size() < room().maxEchoes();
  }

  public String echoStatus() {
    if (state.complete()) return "Chamber complete. Press Enter to continue.";
    if (state.echoes().size() >= room().maxEchoes())
      return "Echo limit reached. Z undoes creation; R restarts the chamber.";
    if (state.recording().isEmpty())
      return "Record a move or Space to wait before creating an echo.";
    return "Ready to record echo " + (state.echoes().size() + 1) + ".";
  }

  // === MEMENTO DEMO: SAVE AND RESTORE (Originator) ===
  /**
   * Creates the actual savestate. GameSnapshot wraps the current immutable State, including every
   * echo's route, position and playback cursor. No serialization or mutable world copy is needed.
   */
  public GameSnapshot capture(String label) {
    return new GameSnapshot(state, label);
  }

  /** Restores the saved payload as one unit, rather than undoing individual moves or fields. */
  public void restore(GameSnapshot snapshot) {
    if (snapshot == null) throw new IllegalArgumentException("Snapshot is required");
    state = snapshot.state();
    // A cross-chamber restore also needs that chamber's correct origin for the next echo rewind.
    if (loopOrigin == null || loopOrigin.state().room() != state.room())
      loopOrigin = new GameSnapshot(initialState(state.room()), "Loop origin");
  }

  // === END MEMENTO SAVE AND RESTORE ===

  /** Preserve the recordings, use the origin Memento to rewind the world, then spawn all actors. */
  public String createEcho() {
    if (!canCreateEcho()) return null;
    int moves = state.moves();
    List<Echo> actors = new ArrayList<>();
    for (Echo echo : state.echoes()) actors.add(echo.rewind(room().start()));
    actors.add(new Echo(actors.size() + 1, state.recording(), room().start(), 0, 1));
    restore(loopOrigin);
    state =
        new State(
            state.room(),
            state.player(),
            state.keyCollected(),
            state.hasKey(),
            state.accessGranted(),
            false,
            moves,
            1,
            0,
            List.of(),
            actors);
    return "Echo " + actors.size() + " created. All routes rewound; move or wait to replay.";
  }

  public String move(int dx, int dy) {
    if (Math.abs(dx) + Math.abs(dy) != 1) return null;
    return advance(Move.direction(dx, dy));
  }

  public String waitTurn() {
    return advance(Move.WAIT);
  }

  /** A blocked input is still a recorded turn, so it can synchronize other actors. */
  private String advance(Move input) {
    if (state.complete()) return null;
    boolean gateWasOpen = gateOpen(), exitWasOpen = exitOpen();
    Position next = resolve(state.player(), input, gateWasOpen, exitWasOpen);
    List<Echo> actors = new ArrayList<>();
    for (Echo echo : state.echoes()) {
      Position target =
          echo.finished()
              ? echo.position()
              : resolve(echo.position(), echo.nextMove(), gateWasOpen, exitWasOpen);
      actors.add(echo.advance(target));
    }
    boolean collect = !state.keyCollected() && next.equals(room().key());
    boolean hasKey = state.hasKey() || collect;
    boolean authorize = next.equals(room().gate()) && hasKey && !state.accessGranted();
    List<Move> route = new ArrayList<>(state.recording());
    route.add(input);
    boolean allHeld =
        room().exitPlates().stream()
            .allMatch(p -> next.equals(p) || actors.stream().anyMatch(e -> e.position().equals(p)));
    boolean access = state.accessGranted() || authorize;
    boolean complete = next.equals(room().exit()) && access && allHeld;
    boolean blocked = input != Move.WAIT && next.equals(state.player());
    state =
        new State(
            state.room(),
            next,
            state.keyCollected() || collect,
            hasKey && !authorize,
            access,
            complete,
            state.moves() + 1,
            input.facing(state.facing()),
            state.turn() + 1,
            route,
            actors);
    if (complete)
      return room().timingPuzzle()
          ? "Chamber solved. The timing sequence is complete."
          : "Chamber solved. Your echoes are holding the way open.";
    if (authorize)
      return room().timingPuzzle()
          ? "Access granted. Follow the shutter labels; the next gate may need a release."
          : "Access granted. Keep the pressure plates held and reach the cyan exit.";
    if (collect) return "Key collected. Enter the red gate while plate A is held.";
    if (blocked) return "Blocked: turn recorded; echoes advanced. Space also waits a turn.";
    return input == Move.WAIT ? "Waited one turn. Echoes advanced." : "Moved";
  }

  private Position resolve(Position from, Move input, boolean gateOpen, boolean exitOpen) {
    Position to = input.from(from);
    if (!room().walkable(to)
        || (!from.equals(to) && to.equals(room().gate()) && !gateOpen)
        || (!from.equals(to) && to.equals(room().exit()) && !exitOpen)
        || (!from.equals(to)
            && room().doors().containsKey(room().tile(to))
            && !doorOpen(room().tile(to)))) return from;
    return to;
  }
}
