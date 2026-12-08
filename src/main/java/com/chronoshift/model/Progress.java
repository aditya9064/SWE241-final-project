package com.chronoshift.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Saved progress: which chambers are solved, the best move count, echoes used and stars. Stored as
 * a small text file so it survives closing the game.
 */
public final class Progress {
  private final Path file;
  private final Properties data = new Properties();

  public Progress(Path file) {
    this.file = file;
    load();
  }

  /** The default save file: ~/.chronoshift/progress.properties */
  public static Progress forCurrentUser() {
    return new Progress(
        Path.of(System.getProperty("user.home"), ".chronoshift", "progress.properties"));
  }

  /**
   * Stars for one solve. Three stars at or under par, two stars within 30% of par, one star for any
   * solve. A hint or the watch-solution feature caps the result at one star.
   */
  public static int stars(int moves, int par, boolean hinted) {
    if (hinted) return 1;
    if (moves <= par) return 3;
    if (moves <= Math.ceil(par * 1.3)) return 2;
    return 1;
  }

  /** Records a solve and saves it. Returns the stars earned by this solve. */
  public int recordSolve(int chamber, int moves, int echoes, boolean hinted) {
    int earned = stars(moves, Solutions.par(chamber), hinted);
    if (earned > stars(chamber)) set(chamber, "stars", earned);
    if (!solved(chamber) || moves < bestMoves(chamber)) {
      set(chamber, "moves", moves);
      set(chamber, "echoes", echoes);
    }
    save();
    return earned;
  }

  public boolean solved(int chamber) {
    return get(chamber, "moves") > 0;
  }

  public int stars(int chamber) {
    return get(chamber, "stars");
  }

  public int bestMoves(int chamber) {
    return get(chamber, "moves");
  }

  public int bestEchoes(int chamber) {
    return get(chamber, "echoes");
  }

  public int totalStars() {
    int total = 0;
    for (int n = 1; n <= PuzzleRoom.count(); n++) total += stars(n);
    return total;
  }

  public void reset() {
    data.clear();
    save();
  }

  private int get(int chamber, String field) {
    try {
      return Integer.parseInt(data.getProperty("chamber." + chamber + "." + field, "0"));
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  private void set(int chamber, String field, int value) {
    data.setProperty("chamber." + chamber + "." + field, Integer.toString(value));
  }

  private void load() {
    if (!Files.isRegularFile(file)) return;
    try (InputStream in = Files.newInputStream(file)) {
      data.load(in);
    } catch (IOException | IllegalArgumentException e) {
      // A damaged save file should not stop the game; start fresh instead.
      data.clear();
    }
  }

  private void save() {
    try {
      if (file.getParent() != null) Files.createDirectories(file.getParent());
      try (OutputStream out = Files.newOutputStream(file)) {
        data.store(out, "CHRONO SHIFT progress");
      }
    } catch (IOException e) {
      System.err.println("Could not save progress: " + e.getMessage());
    }
  }
}
