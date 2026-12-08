package com.chronoshift.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Caretaker for the Paradox Rift. When an echo sees the player, the game hands this class a
 * Memento of the moment just before the paradox. The player then clears a short run of Rift
 * chambers, and the Memento goes back to the Originator, so the main chamber continues exactly
 * where it was. Like TimelineManager, this class never reads the saved gameplay fields.
 */
public final class ParadoxRift {
  /** How many Rift chambers one paradox costs. */
  public static final int LENGTH = 2;

  private GameSnapshot returnPoint;
  private List<Integer> route = List.of();
  private List<Integer> lastRoute = List.of();
  private int index;

  /** MEMENTO DEMO: keep the savestate of the main chamber while the player is in the Rift. */
  public void enter(GameSnapshot returnPoint, Random random) {
    if (returnPoint == null) throw new IllegalArgumentException("A return point is required");
    this.returnPoint = returnPoint;
    List<Integer> pool = new ArrayList<>(PuzzleRoom.riftNumbers());
    // Avoid giving the same pair of chambers twice in a row.
    do {
      Collections.shuffle(pool, random);
    } while (pool.size() > LENGTH && sameChambers(pool.subList(0, LENGTH), lastRoute));
    route = List.copyOf(pool.subList(0, LENGTH));
    lastRoute = route;
    index = 0;
  }

  private static boolean sameChambers(List<Integer> a, List<Integer> b) {
    return a.size() == b.size() && a.containsAll(b);
  }

  public boolean active() {
    return returnPoint != null;
  }

  /** The Rift chamber the player is in now. */
  public int chamber() {
    return route.get(index);
  }

  /** 1-based position in the Rift, for the HUD. */
  public int step() {
    return index + 1;
  }

  /** Move on after clearing a chamber. Returns false when the Rift is finished. */
  public boolean next() {
    if (!active()) return false;
    index++;
    return index < route.size();
  }

  /** MEMENTO DEMO: give the saved main-chamber state back to the Originator. */
  public void exit(GameWorld world) {
    if (!active()) throw new IllegalStateException("Not inside the Rift");
    world.restore(returnPoint);
    abandon();
  }

  /** Leave the Rift without restoring, for example when the player picks a different chamber. */
  public void abandon() {
    returnPoint = null;
    route = List.of();
    index = 0;
  }
}
