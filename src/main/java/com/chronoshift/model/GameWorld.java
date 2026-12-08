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
      List<Echo> echoes,
      boolean paradox) {
    public State {
      recording = List.copyOf(recording);
      echoes = List.copyOf(echoes);
    }

    /** A state where no echo has seen the player. */
    public State(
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
      this(
          room,
          player,
          keyCollected,
          hasKey,
          accessGranted,
          complete,
          moves,
          facing,
          turn,
          recording,
          echoes,
          false);
    }
  }

  /** How many tiles an echo can see in front of itself. */
  public static final int SIGHT_RANGE = 3;

  private State state;
  private GameSnapshot loopOrigin;
  private boolean visionEnabled = true;

  public GameWorld(int room) {
    reset(room);
  }

  public void reset(int room) {
    PuzzleRoom.of(room);
    state = initialState(room);
    loopOrigin = capture("Loop origin");
  }

  private State initialState(int room) {
    PuzzleRoom r = PuzzleRoom.of(room);
    return new State(
        room,
        r.start(),
        false,
        false,
        r.gate() == null,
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

  // === PARADOX SECTOR: echoes can see ===
  /** Test hook: lets a test compare a chamber with and without the paradox rule. */
  void setVisionEnabled(boolean enabled) {
    visionEnabled = enabled;
  }

  public boolean visionActive() {
    return visionEnabled && room().vision();
  }

  /**
   * The tiles an echo is watching: up to {@link #SIGHT_RANGE} tiles straight ahead. Walls, closed
   * gates and closed shutters block its view. The echo's own tile is not included.
   */
  public List<Position> sightLine(Echo echo) {
    List<Position> seen = new ArrayList<>();
    Position at = echo.position();
    for (int i = 0; i < SIGHT_RANGE; i++) {
      at = echo.look().from(at);
      if (blocksSight(at)) break;
      seen.add(at);
    }
    return seen;
  }

  private boolean blocksSight(Position p) {
    PuzzleRoom r = room();
    if (!r.walkable(p)) return true;
    if (p.equals(r.gate()) && !gateOpen()) return true;
    if (p.equals(r.exit()) && !exitOpen()) return true;
    return r.doors().containsKey(r.tile(p)) && !doorOpen(r.tile(p));
  }

  /** The id of an echo that can currently see the player, or 0 if none can. */
  public int seenBy() {
    if (!visionActive()) return 0;
    for (Echo echo : state.echoes())
      if (sightLine(echo).contains(state.player())) return echo.id();
    return 0;
  }

  /**
   * True when an echo has finished its recording and is looking at this tile. It will never move
   * again, so the tile stays watched until the player undoes, restarts or re-records.
   */
  public boolean watchesForever(int echoId, Position tile) {
    for (Echo echo : state.echoes())
      if (echo.id() == echoId) return echo.finished() && sightLine(echo).contains(tile);
    return false;
  }

  /** Rift chambers give a small move budget. */
  public int movesLeft() {
    int limit = room().moveLimit();
    return limit == 0 ? Integer.MAX_VALUE : Math.max(0, limit - state.moves());
  }

  public boolean outOfMoves() {
    return !state.complete() && movesLeft() == 0;
  }

  // === END PARADOX SECTOR ===

  public boolean exitOpen() {
    return state.accessGranted() && platesHeld();
  }

  public boolean canCreateEcho() {
    return !state.complete()
        && !state.paradox()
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
    // Inside the Rift the controls are mirrored.
    if (room().mirrored()) return advance(Move.direction(-dx, -dy));
    return advance(Move.direction(dx, dy));
  }

  public String waitTurn() {
    return advance(Move.WAIT);
  }

  /** A blocked input is still a recorded turn, so it can synchronize other actors. */
  private String advance(Move input) {
    if (state.complete() || state.paradox() || outOfMoves()) return null;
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
    int watcher = complete ? 0 : seenBy();
    if (watcher > 0) {
      state =
          new State(
              state.room(),
              state.player(),
              state.keyCollected(),
              state.hasKey(),
              state.accessGranted(),
              false,
              state.moves(),
              state.facing(),
              state.turn(),
              state.recording(),
              state.echoes(),
              true);
      return "PARADOX: Echo 0" + watcher + " saw you. The timeline is tearing apart.";
    }
    if (outOfMoves()) return "Out of moves. The Rift collapses around you.";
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
