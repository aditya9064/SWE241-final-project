package com.chronoshift.ui;

import com.chronoshift.model.*;
import java.io.File;
import java.util.*;
import javafx.animation.AnimationTimer;
import javafx.animation.PauseTransition;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.*;
import javafx.scene.text.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import javax.imageio.ImageIO;

/** JavaFX rendering and input. World rules and snapshot ownership stay in the model. */
public final class GameView {
  private static final double W = 1440,
      H = 960,
      RH = H,
      RW = RH * 962 / 651,
      RX = (W - RW) / 2,
      RY = 0;
  private static final Color CYAN = Color.web("#66f9f0"),
      WHITE = Color.web("#e7f3f7"),
      MUTED = Color.web("#7897aa"),
      GOLD = Color.web("#ffdc80"),
      RED = Color.web("#ff6c88"),
      PARADOX = Color.web("#ff4fd8"),
      SIGHT = Color.web("#ff5a4f");
  private final Canvas canvas = new Canvas(W, H);
  private final GraphicsContext g = canvas.getGraphicsContext2D();
  private final Stage stage;
  private final Image room = image("chamber.png"), player = image("player.png");
  private final Image key = image("key.png");
  private final RoomRenderer roomRenderer = new RoomRenderer();
  private final GameWorld world = new GameWorld(1);
  private final TimelineManager timeline = new TimelineManager();
  // Paradox Rift: a second caretaker holds the main chamber's Memento while the player escapes.
  private final ParadoxRift rift = new ParadoxRift();
  private final TimelineManager riftTimeline = new TimelineManager();
  private final Progress progress = Progress.forCurrentUser();
  private final Random random = new Random();
  private GameSnapshot pendingReturn;
  private Position caughtAt;
  // Shown until the player undoes or restarts: the way ahead is permanently watched.
  private String blockedHint = "";
  private boolean warning, hintUsed, autoplay, scripted;
  private double paradoxFx, riftAdvance, riftCollapse, nextAutoplay, toastTime;
  private String toast = "";
  private int watcher, lastStars;
  private final Set<KeyCode> held = new HashSet<>();
  private final List<Hit> hits = new ArrayList<>();
  private boolean paused, choosingRoom, sound = true;
  private String message = "Walk left to plate A, then press E to record your first echo.";
  private double seconds, lastMove = -1, flash, mouseX, mouseY, drawX = 358, drawY = 428;
  private long lastTime;
  private String capturePath;
  private PauseTransition captureDelay;
  private final Map<Integer, double[]> echoPositions = new HashMap<>();

  private record Hit(double x, double y, double w, double h, Runnable action) {
    boolean contains(double px, double py) {
      return px >= x && px <= x + w && py >= y && py <= y + h;
    }
  }

  public GameView(Stage stage) {
    this.stage = stage;
    timeline.begin(world);
  }

  private Image image(String file) {
    return new Image(Objects.requireNonNull(getClass().getResourceAsStream("/art/" + file), file));
  }

  public Canvas canvas() {
    return canvas;
  }

  public void bind(StackPane root, Scene scene) {
    root.widthProperty().addListener((o, a, b) -> resize(root));
    root.heightProperty().addListener((o, a, b) -> resize(root));
    scene.setOnKeyPressed(
        e -> {
          KeyCode k = e.getCode();
          if (held.add(k)) keyPress(k);
          e.consume();
        });
    scene.setOnKeyReleased(e -> held.remove(e.getCode()));
    stage
        .focusedProperty()
        .addListener(
            (o, a, b) -> {
              if (!b && !scripted) {
                held.clear();
                paused = true;
              }
            });
    canvas.setOnMouseMoved(
        e -> {
          mouseX = e.getX() / canvas.getWidth() * W;
          mouseY = e.getY() / canvas.getHeight() * H;
        });
    canvas.setOnMouseClicked(
        e -> {
          double x = e.getX() / canvas.getWidth() * W, y = e.getY() / canvas.getHeight() * H;
          for (int i = hits.size() - 1; i >= 0; i--) {
            if (hits.get(i).contains(x, y)) {
              hits.get(i).action.run();
              break;
            }
          }
        });
  }

  private void resize(StackPane root) {
    double scale = Math.min(root.getWidth() / W, root.getHeight() / H);
    canvas.setWidth(W * scale);
    canvas.setHeight(H * scale);
  }

  public void start() {
    new AnimationTimer() {
      public void handle(long now) {
        double dt = lastTime == 0 ? 0 : Math.min(.05, (now - lastTime) / 1e9);
        lastTime = now;
        if (!paused && !choosingRoom) {
          seconds += dt;
          tickTimers(dt);
          if (!busy() && seconds - lastMove > .15) {
            int dx = 0, dy = 0;
            if (held.contains(KeyCode.W) || held.contains(KeyCode.UP)) dy = -1;
            else if (held.contains(KeyCode.S) || held.contains(KeyCode.DOWN)) dy = 1;
            else if (held.contains(KeyCode.A) || held.contains(KeyCode.LEFT)) dx = -1;
            else if (held.contains(KeyCode.D) || held.contains(KeyCode.RIGHT)) dx = 1;
            if (dx != 0 || dy != 0) {
              act(world.move(dx, dy));
              lastMove = seconds;
            }
          }
        }
        flash = Math.max(0, flash - dt * 1.8);
        drawX += (px(world.state().player()) - drawX) * Math.min(1, dt * 22);
        drawY += (py(world.state().player()) - drawY) * Math.min(1, dt * 22);
        Set<Integer> activeIds = new HashSet<>();
        for (Echo echo : world.state().echoes()) {
          activeIds.add(echo.id());
          double[] at =
              echoPositions.computeIfAbsent(
                  echo.id(), id -> new double[] {px(echo.position()), py(echo.position())});
          at[0] += (px(echo.position()) - at[0]) * Math.min(1, dt * 22);
          at[1] += (py(echo.position()) - at[1]) * Math.min(1, dt * 22);
        }
        echoPositions.keySet().retainAll(activeIds);
        render();
      }
    }.start();
  }

  /** Paradox animation, Rift transitions and watch-solution playback run on the frame clock. */
  private void tickTimers(double dt) {
    toastTime = Math.max(0, toastTime - dt);
    if (paradoxFx > 0 && (paradoxFx -= dt) <= 0) {
      paradoxFx = 0;
      enterRift(pendingReturn);
      pendingReturn = null;
    }
    if (riftAdvance > 0 && (riftAdvance -= dt) <= 0) {
      riftAdvance = 0;
      if (rift.next()) startRiftChamber();
      else exitRift();
    }
    if (riftCollapse > 0 && (riftCollapse -= dt) <= 0) {
      riftCollapse = 0;
      restart();
      showToast("The Rift chamber resets. Try again.", 2.5);
    }
    if (autoplay && !busy() && seconds >= nextAutoplay) {
      char key = Solutions.nextKey(world);
      if (key == 0) autoplay = false;
      else {
        pressScripted(key);
        nextAutoplay = seconds + .28;
      }
    }
  }

  /** True while the game is showing an effect and should ignore gameplay keys. */
  private boolean busy() {
    return warning || paradoxFx > 0 || riftAdvance > 0 || riftCollapse > 0;
  }

  private TimelineManager tl() {
    return rift.active() ? riftTimeline : timeline;
  }

  private void showToast(String text, double time) {
    toast = text;
    toastTime = time;
  }

  private void keyPress(KeyCode k) {
    if (k == KeyCode.M) {
      boolean menuOpen = paused || choosingRoom;
      choosingRoom = false;
      paused = !menuOpen;
      held.clear();
      requestCapture();
      return;
    }
    if (k == KeyCode.ESCAPE) {
      if (choosingRoom) choosingRoom = false;
      else paused = !paused;
      held.clear();
      requestCapture();
      return;
    }
    if (k == KeyCode.H) {
      paused = true;
      choosingRoom = false;
      held.clear();
      requestCapture();
      return;
    }
    if (k == KeyCode.F) {
      stage.setFullScreenExitHint("");
      stage.setFullScreen(!stage.isFullScreen());
      return;
    }
    if (k == KeyCode.L) {
      choosingRoom = !choosingRoom;
      paused = true;
      held.clear();
      requestCapture();
      return;
    }
    if (choosingRoom) {
      int selected =
          switch (k) {
            case DIGIT1 -> 1;
            case DIGIT2 -> 2;
            case DIGIT3 -> 3;
            case DIGIT4 -> 4;
            case DIGIT5 -> 5;
            case DIGIT6 -> 6;
            case DIGIT7 -> 7;
            case DIGIT8 -> 8;
            case DIGIT9 -> 9;
            case DIGIT0 -> 10;
            case MINUS -> 11;
            default -> 0;
          };
      if (selected > 0 && selected <= PuzzleRoom.count()) selectRoom(selected);
      return;
    }
    if (warning) {
      if (k == KeyCode.ENTER || k == KeyCode.SPACE) dismissWarning();
      return;
    }
    if (busy()) return;
    if (autoplay && k != KeyCode.P) {
      autoplay = false;
      showToast("Solution playback stopped. You are in control.", 2.5);
    }
    if (paused) {
      switch (k) {
        case R -> restart();
        case C -> save();
        case V -> restore();
        case Z, BACK_SPACE -> rewind(false);
        case Y -> rewind(true);
        default -> {}
      }
      requestCapture();
      return;
    }
    switch (k) {
      case W, UP -> {
        act(world.move(0, -1));
        lastMove = seconds;
      }
      case S, DOWN -> {
        act(world.move(0, 1));
        lastMove = seconds;
      }
      case A, LEFT -> {
        act(world.move(-1, 0));
        lastMove = seconds;
      }
      case D, RIGHT -> {
        act(world.move(1, 0));
        lastMove = seconds;
      }
      case E -> createEcho();
      case SPACE -> act(world.waitTurn());
      case Z, BACK_SPACE -> rewind(false);
      case Y -> rewind(true);
      case C -> save();
      case V -> restore();
      case R -> restart();
      case ENTER -> {
        if (world.state().complete() && !rift.active()) nextRoom();
      }
      case SLASH -> hint();
      case P -> watchSolution();
      default -> {}
    }
  }

  /** Plays one key of a verified script exactly as if the player pressed it. */
  private void pressScripted(char key) {
    switch (key) {
      case 'U' -> act(world.move(0, -1));
      case 'D' -> act(world.move(0, 1));
      case 'L' -> act(world.move(-1, 0));
      case 'R' -> act(world.move(1, 0));
      case '.' -> act(world.waitTurn());
      case 'E' -> createEcho();
      default -> {}
    }
  }

  private void hint() {
    char key = Solutions.nextKey(world);
    if (world.state().complete()) return;
    if (key == 0) {
      showToast("You have left the verified route. Press Z to undo or R to restart, then ? again.", 4);
      return;
    }
    if (!hintUsed && !rift.active()) message = "Hint used: this chamber is capped at one star.";
    hintUsed = true;
    showToast("HINT: press " + Solutions.describe(key), 3.5);
  }

  private void watchSolution() {
    if (autoplay) {
      autoplay = false;
      showToast("Solution playback stopped.", 2);
      return;
    }
    restart();
    hintUsed = true;
    autoplay = true;
    nextAutoplay = seconds + .6;
    showToast("Watching the verified solution. Press any key to take over.", 3);
  }

  // === PARADOX RIFT FLOW ===
  /** An echo saw the player. Keep the Memento from just before that turn, then glitch out. */
  private void paradox(String result) {
    autoplay = false;
    held.clear();
    watcher = world.seenBy();
    caughtAt = world.state().player();
    message = result;
    // MEMENTO DEMO: the paradox turn was never recorded, so current() is one turn earlier.
    pendingReturn = timeline.current();
    paradoxFx = 1.8;
    beep(140);
    requestCapture();
  }

  private void enterRift(GameSnapshot returnPoint) {
    if (returnPoint == null || rift.active()) return;
    rift.enter(returnPoint, random);
    startRiftChamber();
    showToast("PARADOX RIFT: clear " + ParadoxRift.LENGTH + " chambers to repair the timeline.", 4);
  }

  /** Demo button: open the Rift on purpose from wherever the player is. */
  private void enterRiftOnPurpose() {
    if (rift.active()) return;
    paused = false;
    choosingRoom = false;
    warning = false;
    enterRift(timeline.current());
  }

  private void startRiftChamber() {
    world.reset(rift.chamber());
    riftTimeline.begin(world);
    message = world.room().briefing();
    flash = 1;
    resetActorAnimation();
    beep(260);
  }

  private void exitRift() {
    rift.exit(world);
    message = "Timeline repaired. You are back one turn before you were seen.";
    showToast("TIMELINE REPAIRED: back one turn before the paradox.", 4);
    if (caughtAt != null && world.watchesForever(watcher, caughtAt)) {
      blockedHint =
          "Echo 0" + watcher + " has finished its route and will watch that tile forever."
              + " Press R to restart and re-record it (bump a wall so it looks away), or Z to undo.";
      message = blockedHint;
    }
    flash = 1;
    resetActorAnimation();
    beep(720);
  }

  private void dismissWarning() {
    warning = false;
    held.clear();
    message = world.room().briefing();
    requestCapture();
  }
  // === END PARADOX RIFT FLOW ===

  private void act(String result) {
    if (result == null) return;
    if (world.state().paradox()) {
      paradox(result);
      return;
    }
    tl().record(world, result);
    if (!result.equals("Moved")) {
      message = result;
      if (!result.startsWith("Blocked") && !result.startsWith("Waited")) beep(600);
    }
    if (rift.active()) {
      if (world.state().complete()) {
        autoplay = false;
        riftAdvance = 1.1;
        showToast("RIFT CHAMBER " + rift.step() + " / " + ParadoxRift.LENGTH + " CLEARED", 2);
        beep(880);
      } else if (world.outOfMoves()) {
        autoplay = false;
        riftCollapse = 1.3;
        showToast("OUT OF MOVES: the Rift collapses.", 2);
        beep(200);
      }
    } else if (world.state().complete()) {
      lastStars =
          progress.recordSolve(
              world.state().room(), world.state().moves(), world.state().echoes().size(), hintUsed);
      message =
          world.state().room() == PuzzleRoom.count()
              ? "The loop is broken. Final timing sequence solved."
              : "Chamber restored. The next echo is waiting.";
    }
    requestCapture();
  }

  private void createEcho() {
    if (!world.canCreateEcho()) {
      message = world.echoStatus();
      return;
    }
    act(world.createEcho());
    if (world.state().paradox()) return;
    resetActorAnimation();
    flash = 1;
    held.removeIf(k -> k != KeyCode.E);
    beep(420);
  }

  private void resetActorAnimation() {
    drawX = px(world.state().player());
    drawY = py(world.state().player());
    echoPositions.clear();
    requestCapture();
  }

  private void save() {
    tl().saveCheckpoint(world);
    message = "Anchor saved. V restores every actor, recording and playback cursor.";
    beep(850);
  }

  private void restore() {
    if (tl().restoreCheckpoint(world)) {
      resetActorAnimation();
      flash = 1;
      message = "Anchor restored, including every echo and its replay progress.";
      beep(340);
    }
  }

  private void rewind(boolean redo) {
    if (redo ? tl().redo(world) : tl().undo(world)) {
      blockedHint = "";
      resetActorAnimation();
      flash = 1;
      message =
          redo
              ? "Turn restored, including all echo playback."
              : "Turn undone, including all echo playback.";
      beep(redo ? 540 : 300);
    }
  }

  private void seek(int index) {
    if (tl().seek(world, index)) {
      blockedHint = "";
      resetActorAnimation();
      flash = 1;
      message = "Restored move " + world.state().moves() + ": all actors and recordings restored.";
    }
  }

  private void restart() {
    blockedHint = "";
    world.reset(world.state().room());
    tl().begin(world);
    autoplay = false;
    held.clear();
    paused = false;
    message = "Chamber restarted. A new timeline begins.";
    drawX = px(world.state().player());
    drawY = py(world.state().player());
    resetActorAnimation();
  }

  private void nextRoom() {
    selectRoom(world.state().room() == PuzzleRoom.count() ? 1 : world.state().room() + 1);
  }

  private void beep(int frequency) {
    if (!sound) return;
    Thread t =
        new Thread(
            () -> {
              try {
                var format = new javax.sound.sampled.AudioFormat(22050, 8, 1, true, false);
                var line = javax.sound.sampled.AudioSystem.getSourceDataLine(format);
                line.open(format, 2205);
                line.start();
                byte[] b = new byte[1400];
                for (int i = 0; i < b.length; i++)
                  b[i] =
                      (byte)
                          (Math.sin(i * 2 * Math.PI * frequency / 22050)
                              * 16
                              * (1.0 - i / (double) b.length));
                line.write(b, 0, b.length);
                line.drain();
                line.close();
              } catch (Exception ignored) {
              }
            },
            "chrono-audio");
    t.setDaemon(true);
    t.start();
  }

  private double px(Position p) {
    return world.room().pixelX(p);
  }

  private double py(Position p) {
    return world.room().pixelY(p);
  }

  private void render() {
    g.setTransform(canvas.getWidth() / W, 0, 0, canvas.getHeight() / H, 0, 0);
    hits.clear();
    g.setFill(Color.web("#041421"));
    g.fillRect(0, 0, W, H);
    chamber();
    if (world.room().rift()) riftGlitch();
    if (choosingRoom) {
      hits.clear();
      levelChooser();
    } else if (paused) {
      hits.clear();
      menu();
    } else if (warning) {
      hits.clear();
      paradoxWarning();
    } else if (paradoxFx > 0) {
      paradoxScreen();
    } else if (world.state().complete() && !rift.active()) victory();
    else {
      gameplayHud();
      blockedBanner();
      toastBanner();
    }
  }

  /** A persistent warning when the route ahead can never be passed with these recordings. */
  private void blockedBanner() {
    if (blockedHint.isEmpty() || rift.active()) return;
    double w = 1040, x = W / 2 - w / 2, y = 104;
    g.setFill(Color.web("#1d0a14", .94));
    g.fillRoundRect(x, y, w, 64, 10, 10);
    g.setStroke(SIGHT.deriveColor(0, 1, 1, .6 + .4 * Math.abs(Math.sin(seconds * 3))));
    g.setLineWidth(2);
    g.strokeRoundRect(x, y, w, 64, 10, 10);
    text("WAY BLOCKED", x + 22, y + 26, 12, SIGHT, true);
    wrap(blockedHint, x + 22, y + 47, w - 44, 14, WHITE, 18);
  }

  // === PARADOX VISUALS ===
  /** Tile rectangle used by the modular renderer: [left, top, width, height]. */
  private double[] tileRect(Position p) {
    PuzzleRoom r = world.room();
    double cw = r.cellWidth(), ch = r.cellHeight();
    return new double[] {r.pixelX(p) - cw / 2, r.pixelY(p) - ch * .66, cw, ch};
  }

  /** Each echo's line of sight, drawn on the floor so the player can plan around it. */
  private void sightBeams() {
    if (!world.visionActive()) return;
    double pulse = .5 + .5 * Math.sin(seconds * 4);
    for (Echo echo : world.state().echoes()) {
      List<Position> line = world.sightLine(echo);
      for (int i = 0; i < line.size(); i++) {
        double[] t = tileRect(line.get(i));
        boolean caught = world.state().paradox() && line.get(i).equals(world.state().player());
        double fade = 1 - i * .22;
        g.setFill(SIGHT.deriveColor(0, 1, 1, (caught ? .6 : .2 + .1 * pulse) * fade));
        g.fillRect(t[0] + 3, t[1] + 3, t[2] - 6, t[3] - 6);
        g.setStroke(SIGHT.deriveColor(0, 1, 1, .55 * fade));
        g.setLineWidth(1.2);
        g.strokeRect(t[0] + 3, t[1] + 3, t[2] - 6, t[3] - 6);
      }
      // A small arrow at the echo's feet shows which way it is looking.
      double[] at = tileRect(echo.position());
      double cx = at[0] + at[2] / 2, cy = at[1] + at[3] / 2, r = Math.min(at[2], at[3]) * .42;
      double dx = 0, dy = 0;
      switch (echo.look()) {
        case UP -> dy = -1;
        case DOWN -> dy = 1;
        case LEFT -> dx = -1;
        default -> dx = 1;
      }
      double tipX = cx + dx * r, tipY = cy + dy * r, baseX = cx + dx * r * .45, baseY = cy + dy * r * .45;
      g.setFill(SIGHT.deriveColor(0, 1, 1, .85));
      g.fillPolygon(
          new double[] {tipX, baseX - dy * r * .3, baseX + dy * r * .3},
          new double[] {tipY, baseY - dx * r * .3, baseY + dx * r * .3},
          3);
    }
  }

  /** Scan lines and colour bands so the Rift always looks unstable. */
  private void riftGlitch() {
    Random noise = new Random((long) (seconds * 12));
    g.setFill(Color.web("#ff4fd8", .05));
    g.fillRect(0, 0, W, H);
    g.setStroke(Color.web("#000000", .18));
    g.setLineWidth(1);
    for (double y = 0; y < H; y += 4) g.strokeLine(0, y, W, y);
    for (int i = 0; i < 5; i++) {
      double y = noise.nextDouble() * H, h = 2 + noise.nextDouble() * 10;
      g.setFill((i % 2 == 0 ? PARADOX : CYAN).deriveColor(0, 1, 1, .08 + noise.nextDouble() * .08));
      g.fillRect(0, y, W, h);
    }
  }

  /** The moment an echo sees you: a full-screen tear before the Rift opens. */
  private void paradoxScreen() {
    double t = 1 - paradoxFx / 1.8;
    Random noise = new Random((long) (seconds * 30));
    g.setFill(Color.web("#12000e", Math.min(.8, t * 1.4)));
    g.fillRect(0, 0, W, H);
    for (int i = 0; i < 26; i++) {
      double y = noise.nextDouble() * H, h = 3 + noise.nextDouble() * 26;
      double shift = (noise.nextDouble() - .5) * 120;
      g.setFill((noise.nextBoolean() ? PARADOX : SIGHT).deriveColor(0, 1, 1, .12 + noise.nextDouble() * .25));
      g.fillRect(shift, y, W, h);
    }
    double jitter = (noise.nextDouble() - .5) * 10;
    center("P A R A D O X", W / 2 - 4 + jitter, H / 2 - 20, 86, CYAN.deriveColor(0, 1, 1, .6), true);
    center("P A R A D O X", W / 2 + 4 - jitter, H / 2 - 20, 86, PARADOX.deriveColor(0, 1, 1, .7), true);
    center("P A R A D O X", W / 2, H / 2 - 20, 86, WHITE, true);
    center(
        "Echo 0" + Math.max(1, watcher) + " saw you. The timeline is tearing apart.",
        W / 2,
        H / 2 + 40,
        20,
        Color.web("#ffd0f4"),
        true);
    center("Falling into the Paradox Rift...", W / 2, H / 2 + 76, 15, MUTED, false);
  }

  /** Shown once before chamber 4: the rules change from here on. */
  private void paradoxWarning() {
    Random noise = new Random((long) (seconds * 8));
    g.setFill(Color.web("#0c0210", .94));
    g.fillRect(0, 0, W, H);
    for (int i = 0; i < 10; i++) {
      double y = noise.nextDouble() * H;
      g.setFill(PARADOX.deriveColor(0, 1, 1, .05 + noise.nextDouble() * .06));
      g.fillRect(0, y, W, 2 + noise.nextDouble() * 12);
    }
    double blink = .55 + .45 * Math.abs(Math.sin(seconds * 3));
    g.setStroke(PARADOX.deriveColor(0, 1, 1, blink));
    g.setLineWidth(3);
    g.strokeRoundRect(W / 2 - 520, 150, 1040, 660, 14, 14);
    center("W A R N I N G", W / 2, 222, 16, PARADOX.deriveColor(0, 1, 1, blink), true);
    center("ENTERING THE PARADOX SECTOR", W / 2, 290, 46, WHITE, true);
    center(
        "From here on, your echoes can see you.", W / 2, 345, 22, Color.web("#ffd0f4"), false);

    // A tiny diagram: an echo, three watched tiles and the player standing in them.
    double cell = 92, x0 = W / 2 - cell * 2, y0 = 420;
    for (int i = 0; i < 4; i++) {
      g.setFill(i == 0 ? Color.web("#0b2a33") : SIGHT.deriveColor(0, 1, 1, .22));
      g.fillRect(x0 + i * cell + 4, y0, cell - 8, cell - 8);
      g.setStroke(i == 0 ? CYAN.deriveColor(0, 1, 1, .5) : SIGHT.deriveColor(0, 1, 1, .7));
      g.setLineWidth(1.5);
      g.strokeRect(x0 + i * cell + 4, y0, cell - 8, cell - 8);
    }
    double ph = 76, pw = ph * player.getWidth() / player.getHeight();
    g.setGlobalAlpha(.6);
    var glow = new DropShadow(13, CYAN);
    glow.setInput(new ColorAdjust(0, -.85, .35, .1));
    g.setEffect(glow);
    g.drawImage(player, x0 + cell / 2 - pw / 2, y0 + 4, pw, ph);
    g.setEffect(null);
    g.setGlobalAlpha(1);
    g.drawImage(player, x0 + cell * 2.5 - pw / 2, y0 + 4, pw, ph);
    center("ECHO", x0 + cell / 2, y0 + cell + 14, 11, CYAN, true);
    center("SEES 3 TILES AHEAD", x0 + cell * 2.5, y0 + cell + 14, 11, SIGHT, true);

    String[] rules = {
      "If your past self sees you, you cause a PARADOX.",
      "A paradox pulls you into the Rift: clear " + ParadoxRift.LENGTH
          + " short chambers with mirrored controls to get back.",
      "Walls and closed doors block sight. Bumping into a wall turns your echo to face it."
    };
    for (int i = 0; i < rules.length; i++)
      center(rules[i], W / 2, 600 + i * 34, 17, i == 0 ? WHITE : Color.web("#c9b6d6"), i == 0);
    button("ENTER THE PARADOX SECTOR  ↵", W / 2 - 200, 718, 400, 56, this::dismissWarning, true);
  }

  private void toastBanner() {
    if (toastTime <= 0 || toast.isEmpty()) return;
    double alpha = Math.min(1, toastTime * 2);
    Text measure = new Text(toast);
    measure.setFont(Font.font("Avenir Next", FontWeight.BOLD, 17));
    double w = measure.getLayoutBounds().getWidth() + 60;
    g.setFill(Color.web("#03131e", .92 * alpha));
    g.fillRoundRect(W / 2 - w / 2, H - 98, w, 50, 10, 10);
    Color edge = toast.startsWith("HINT") ? GOLD : rift.active() || toast.startsWith("PARADOX") ? PARADOX : CYAN;
    g.setStroke(edge.deriveColor(0, 1, 1, alpha));
    g.setLineWidth(1.5);
    g.strokeRoundRect(W / 2 - w / 2, H - 98, w, 50, 10, 10);
    center(toast, W / 2, H - 67, 17, WHITE.deriveColor(0, 1, 1, alpha), true);
  }

  /** Five-point star, filled when earned. */
  private void star(double cx, double cy, double r, boolean filled) {
    double[] xs = new double[10], ys = new double[10];
    for (int i = 0; i < 10; i++) {
      double radius = i % 2 == 0 ? r : r * .45, angle = -Math.PI / 2 + i * Math.PI / 5;
      xs[i] = cx + Math.cos(angle) * radius;
      ys[i] = cy + Math.sin(angle) * radius;
    }
    if (filled) {
      g.setFill(GOLD);
      g.fillPolygon(xs, ys, 10);
    }
    g.setStroke(filled ? Color.web("#c99a3a") : Color.web("#4a6575"));
    g.setLineWidth(1.4);
    g.strokePolygon(xs, ys, 10);
  }

  private void stars(double cx, double cy, double r, int count) {
    for (int i = 0; i < 3; i++) star(cx + (i - 1) * r * 2.5, cy, r, i < count);
  }
  // === END PARADOX VISUALS ===

  private void gameplayHud() {
    var s = world.state();
    boolean inRift = rift.active();
    g.setFill(Color.web(inRift ? "#1a0418" : "#03131e", .92));
    g.fillRoundRect(18, 18, W - 36, 66, 9, 9);
    g.setStroke(inRift ? PARADOX.deriveColor(0, 1, 1, .7) : Color.web("#31505f", .8));
    g.setLineWidth(1);
    g.strokeRoundRect(18, 18, W - 36, 66, 9, 9);
    if (inRift)
      text("PARADOX RIFT  " + rift.step() + " / " + ParadoxRift.LENGTH, 36, 42, 10, PARADOX, true);
    else {
      text(
          "LEVEL " + String.format("%02d / %02d", s.room(), PuzzleRoom.count()),
          36,
          42,
          10,
          CYAN,
          true);
      if (world.room().vision()) text("PARADOX SECTOR", 150, 42, 10, PARADOX, true);
    }
    text(world.room().title(), 36, 67, 19, WHITE, true);
    if (inRift) {
      int left = world.movesLeft();
      hudValue("MOVES LEFT", Integer.toString(left), 480, left <= 3 ? RED : PARADOX);
      hudValue("CONTROLS", "MIRRORED", 640, PARADOX);
      if (world.room().maxEchoes() > 0)
        hudValue("ECHOES", s.echoes().size() + " / " + world.room().maxEchoes(), 820, CYAN);
      hudValue("GOAL", "Reach the exit", 960, WHITE);
    } else {
      hudValue("ECHOES", s.echoes().size() + " / " + world.room().maxEchoes(), 480, CYAN);
      hudValue("TURN", Integer.toString(s.turn()), 610, WHITE);
      hudValue("MOVES", s.moves() + "  (par " + Solutions.par(s.room()) + ")", 700, WHITE);
      hudValue("RECORDING", s.recording().size() + " steps", 880, WHITE);
      hudValue(
          "ACCESS",
          s.accessGranted() ? "Granted" : s.hasKey() ? "Key collected" : "Find the key",
          1040,
          s.accessGranted() ? CYAN : s.hasKey() ? GOLD : MUTED);
    }
    button(
        "M  MENU",
        W - 144,
        34,
        108,
        34,
        () -> {
          paused = true;
          held.clear();
          requestCapture();
        },
        false);
  }

  private void hudValue(String label, String value, double x, Color color) {
    text(label, x, 42, 10, MUTED, true);
    text(value, x, 67, 18, color, true);
  }

  private void chamber() {
    if (world.room().legacyArtwork()) g.drawImage(room, RX, RY, RW, RH);
    // All interactive overlays share the reference room's coordinate system.
    g.save();
    g.translate(RX, RY);
    g.scale(RW / 962, RH / 651);
    if (!world.room().legacyArtwork()) roomRenderer.draw(g, world, seconds);
    for (var plate : world.room().plates().entrySet()) {
      pad(plate.getValue(), CYAN, world.occupied(plate.getValue()), plate.getKey());
    }
    if (world.room().plateName(world.room().start()).isEmpty()) {
      pad(world.room().start(), Color.web("#7d9ba9"), false, "S");
    }
    sightBeams();
    if (world.room().key() != null && !world.state().keyCollected()) {
      double size =
          world.room().legacyArtwork()
              ? 60
              : Math.min(world.room().cellWidth(), world.room().cellHeight()) * .78;
      drawKey(
          px(world.room().key()) - size / 2,
          py(world.room().key()) - size * .82 + Math.sin(seconds * 2.8) * 3,
          size);
    }
    if (world.room().legacyArtwork()) {
      // Clip the opening to the illustrated arch; the original red frame stays visible.
      if (world.gateOpen()) {
        g.save();
        g.beginPath();
        g.moveTo(747, 228);
        g.lineTo(747, 145);
        g.lineTo(765, 128);
        g.lineTo(823, 128);
        g.lineTo(842, 146);
        g.lineTo(842, 228);
        g.closePath();
        g.clip();
        g.setFill(
            new LinearGradient(
                0,
                128,
                0,
                228,
                false,
                CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#030e18")),
                new Stop(.65, Color.web("#0a2634")),
                new Stop(1, Color.web("#365565"))));
        g.fillRect(746, 127, 98, 103);
        g.setStroke(Color.web("#648795", .4));
        g.setLineWidth(1);
        g.strokeLine(747, 213, 842, 213);
        g.strokeLine(747, 225, 842, 225);
        g.strokeLine(794, 200, 794, 228);
        g.restore();
      }
      if (!world.exitOpen()) {
        g.setFill(Color.web("#061a23", .65));
        g.fillRect(764, 356, 84, 95);
        g.setStroke(Color.web("#53ddd5", .4));
        g.setLineWidth(2);
        for (int y = 363; y < 451; y += 12) g.strokeLine(765, y, 847, y);
      }
    }
    // These are the model's replay actors, never decorative stand-ins.
    for (Echo echo : world.state().echoes()) {
      double[] at =
          echoPositions.getOrDefault(
              echo.id(), new double[] {px(echo.position()), py(echo.position())});
      List<Echo> sharing =
          world.state().echoes().stream()
              .filter(other -> other.position().equals(echo.position()))
              .toList();
      int labelOffset = sharing.indexOf(echo) * 14;
      g.setGlobalAlpha(.58 / sharing.size());
      var glow = new DropShadow(13, CYAN);
      glow.setInput(new ColorAdjust(0, -.85, .35, .1));
      g.setEffect(glow);
      sprite(at[0], at[1], echo.facing());
      g.setEffect(null);
      g.setGlobalAlpha(1);
      center(
          "ECHO 0" + echo.id(),
          at[0],
          at[1] - world.room().actorHeight() + 5 - labelOffset,
          9,
          CYAN,
          true);
      String plate = world.room().plateName(echo.position());
      String status =
          echo.finished()
              ? (plate.isEmpty() ? "FINISHED" : "HOLDING " + plate)
              : "REPLAY " + echo.cursor() + "/" + echo.recording().size();
      center(
          status,
          at[0],
          at[1] + (world.room().legacyArtwork() ? 42 : 34) + labelOffset,
          8,
          CYAN,
          false);
      g.setFill(Color.web("#69fff2", .5));
      for (int i = 0; i < 3; i++) {
        double phase = (seconds * .7 + i * .3) % 1;
        g.fillRect(at[0] - 32 + i * 17, at[1] - phase * 76, 3, 3);
      }
    }
    g.setFill(Color.web("#03131d", .34));
    g.fillOval(drawX - 24, drawY - 10, 48, 18);
    double bob =
        held.stream()
                .anyMatch(
                    k ->
                        Set.of(
                                KeyCode.W,
                                KeyCode.A,
                                KeyCode.S,
                                KeyCode.D,
                                KeyCode.UP,
                                KeyCode.DOWN,
                                KeyCode.LEFT,
                                KeyCode.RIGHT)
                            .contains(k))
            ? Math.sin(seconds * 18) * 2
            : Math.sin(seconds * 2) * .65;
    sprite(drawX, drawY + bob, world.state().facing());
    if (flash > 0) {
      g.setStroke(Color.web("#65fff4", flash * .6));
      g.setLineWidth(3);
      g.strokeOval(
          drawX - 40 - flash * 35, drawY - 26 - flash * 20, 80 + flash * 70, 40 + flash * 40);
    }
    g.restore();
  }

  private void sprite(double x, double y, int facing) {
    double h = world.room().actorHeight(), w = h * player.getWidth() / player.getHeight();
    g.save();
    g.translate(x, y);
    g.scale(facing, 1);
    g.drawImage(player, -w / 2, -h + 5, w, h);
    g.restore();
  }

  private void pad(Position p, Color color, boolean active, String label) {
    g.save();
    g.translate(
        px(p), py(p) - (world.room().legacyArtwork() ? 0 : world.room().cellHeight() * .15));
    double scale =
        world.room().legacyArtwork()
            ? 1
            : .90 * Math.min(world.room().cellWidth() / 84, world.room().cellHeight() / 79);
    g.scale(scale, scale);
    double x = -35, y = -17;
    g.setFill(Color.web("#081c2b"));
    g.setStroke(Color.web("#020e17"));
    g.setLineWidth(4);
    g.fillRoundRect(x - 5, y - 5, 80, 52, 5, 5);
    g.strokeRoundRect(x - 5, y - 5, 80, 52, 5, 5);
    g.setFill(color.deriveColor(0, 1, .7, active ? .3 : .1));
    g.fillRoundRect(x, y, 70, 42, 4, 4);
    g.setStroke(color.deriveColor(0, 1, 1, active ? 1 : .5));
    g.setLineWidth(3);
    g.setEffect(new DropShadow(active ? 12 : 4, color));
    g.strokeRoundRect(x + 2, y + 2, 66, 38, 3, 3);
    g.setEffect(null);
    g.setStroke(color.deriveColor(0, 1, 1, .25));
    g.setLineWidth(1);
    g.strokeRoundRect(x + 7, y + 7, 56, 28, 2, 2);
    center(label, x + 35, y + 26, 13, color.deriveColor(0, 1, 1, .95), true);
    g.restore();
  }

  private void drawKey(double x, double y, double size) {
    g.drawImage(key, x, y, size, size);
  }

  private void timeline() {
    double x = 100, y = 824;
    line(x, y + 32, 1332, y + 32, Color.web("#36576a"));
    text("T I M E L I N E", x, y - 21, 10, MUTED, true);
    text("Click a snapshot to restore it", 1100, y - 21, 10, MUTED, false);
    button("◀◀", x, y, 62, 56, () -> rewind(false), true);
    var snapshots = timeline.snapshots();
    int start = Math.max(0, Math.min(timeline.cursor() - 4, snapshots.size() - 10));
    int count = Math.min(10, snapshots.size() - start);
    for (int i = 0; i < count; i++) {
      int index = start + i;
      double cx = x + 84 + i * 108;
      boolean current = index == timeline.cursor(), future = index > timeline.cursor();
      g.setFill(current ? Color.web("#123f4a") : Color.web("#082030"));
      g.fillRoundRect(cx, y - 4, 65, 53, 6, 6);
      g.setStroke(current ? CYAN : Color.web("#34556a"));
      g.setLineWidth(current ? 2 : 1);
      g.strokeRoundRect(cx, y - 4, 65, 53, 6, 6);
      g.setGlobalAlpha(future ? .25 : current ? 1 : .45);
      g.drawImage(player, cx + 23, y - 1, 22, 37);
      g.setGlobalAlpha(1);
      if (snapshots.get(index).label().startsWith("Echo ")) {
        center("ECHO", cx + 33, y + 45, 7, CYAN, true);
      }
      center(
          String.format("%02d", snapshots.get(index).moveNumber()),
          cx + 33,
          y + 66,
          9,
          current ? CYAN : MUTED,
          false);
      hits.add(new Hit(cx, y - 4, 65, 60, () -> seek(index)));
    }
    button("▶▶", 1270, y, 62, 56, () -> rewind(true), false);
    text(
        "LOOP TURN "
            + String.format("%02d", world.state().turn())
            + " / ROUTE "
            + world.state().recording().size(),
        x + 220,
        y - 21,
        9,
        MUTED,
        false);
  }

  private void resume() {
    paused = false;
    choosingRoom = false;
    held.clear();
    requestCapture();
  }

  private void menu() {
    g.setFill(Color.web("#020c17", .96));
    g.fillRect(0, 0, W, H);
    text("CHRONO // SHIFT", 100, 87, 30, WHITE, true);
    text("MENU", 100, 122, 12, CYAN, true);
    text("M / ESC   RETURN TO GAME", 1100, 94, 12, MUTED, false);
    line(100, 155, 1332, 155, Color.web("#244051"));

    text("OPTIONS", 100, 199, 12, CYAN, true);
    button("RESUME   M", 100, 226, 310, 50, this::resume, true);
    button("RESTART CHAMBER   R", 100, 290, 310, 46, this::restart, false);
    button(
        "CHOOSE CHAMBER   L",
        100,
        350,
        310,
        46,
        () -> {
          choosingRoom = true;
          held.clear();
          requestCapture();
        },
        false);
    button("SOUND   " + (sound ? "ON" : "OFF"), 100, 410, 310, 46, () -> sound = !sound, false);
    button(
        stage.isFullScreen() ? "LEAVE FULLSCREEN   F" : "FULLSCREEN   F",
        100,
        470,
        310,
        46,
        () -> {
          stage.setFullScreenExitHint("");
          stage.setFullScreen(!stage.isFullScreen());
        },
        false);
    button(
        "HINT   ?",
        100,
        530,
        150,
        46,
        () -> {
          resume();
          hint();
        },
        false);
    button(
        "WATCH SOLUTION   P",
        260,
        530,
        150,
        46,
        () -> {
          resume();
          watchSolution();
        },
        false);
    if (!rift.active())
      button("ENTER THE RIFT", 100, 590, 310, 46, this::enterRiftOnPurpose, false);
    else text("YOU ARE INSIDE THE PARADOX RIFT", 100, 618, 12, PARADOX, true);

    text("CONTROLS", 490, 199, 12, CYAN, true);
    String[][] controls = {
      {"WASD / ARROWS", "Move one turn"},
      {"SPACE", "Wait one turn"},
      {"E", "Record echo / rewind"},
      {"Z / BACKSPACE", "Undo entire turn"},
      {"Y", "Redo entire turn"},
      {"C / V", "Save / restore anchor"},
      {"M / ESC", "Open / close menu"},
      {"L / F", "Chambers / fullscreen"},
      {"?", "Hint: next key (max 1 star)"},
      {"P", "Watch the solution"}
    };
    for (int i = 0; i < controls.length; i++) {
      text(controls[i][0], 490, 240 + i * 26, 12, WHITE, true);
      text(controls[i][1], 665, 240 + i * 26, 13, MUTED, false);
    }
    button("UNDO   Z", 490, 506, 190, 42, () -> rewind(false), false);
    button("REDO   Y", 695, 506, 190, 42, () -> rewind(true), false);
    button("SAVE ANCHOR   C", 490, 560, 190, 42, this::save, false);
    button("RESTORE ANCHOR   V", 695, 560, 190, 42, this::restore, false);
    wrap(
        "Walk a route and press E. Every move or wait advances your echoes. Finished echoes stay on"
            + " their last tile.",
        490,
        642,
        395,
        14,
        MUTED,
        23);

    var s = world.state();
    text(
        rift.active()
            ? "PARADOX RIFT " + rift.step() + " / " + ParadoxRift.LENGTH
            : "CHAMBER " + String.format("%02d / %02d", s.room(), PuzzleRoom.count()),
        960,
        199,
        12,
        rift.active() ? PARADOX : CYAN,
        true);
    wrap(world.room().title(), 960, 242, 365, 26, WHITE, 34);
    wrap(world.room().briefing(), 960, 306, 365, 15, Color.web("#b4cdd9"), 25);
    text("TURN " + s.turn() + "     MOVES " + s.moves(), 960, 455, 13, WHITE, true);
    text(
        "ECHOES "
            + s.echoes().size()
            + "/"
            + world.room().maxEchoes()
            + "     ROUTE "
            + s.recording().size(),
        960,
        486,
        13,
        CYAN,
        true);
    text(
        s.accessGranted() ? "ACCESS GRANTED" : s.hasKey() ? "KEY COLLECTED" : "KEY NOT FOUND",
        960,
        517,
        12,
        s.hasKey() ? GOLD : MUTED,
        true);
    int row = 0;
    for (char id : world.room().doors().keySet()) {
      boolean open = world.doorOpen(id);
      text(
          id + " / " + world.room().doorRule(id).label(s.turn()),
          960,
          560 + row * 28,
          12,
          WHITE,
          false);
      text(open ? "OPEN" : "CLOSED", 1240, 560 + row++ * 28, 12, open ? CYAN : GOLD, true);
    }
    line(100, 723, 1332, 723, Color.web("#244051"));
    wrap(message, 100, 758, 1220, 13, Color.web("#b4d4de"), 20);
    timeline();
  }

  public void selectRoom(int number) {
    blockedHint = "";
    rift.abandon();
    paradoxFx = riftAdvance = riftCollapse = 0;
    pendingReturn = null;
    autoplay = false;
    hintUsed = false;
    world.reset(number);
    timeline.begin(world);
    held.clear();
    choosingRoom = false;
    paused = false;
    message = world.room().briefing();
    // Entering chamber 4 always shows the Paradox Sector warning first.
    warning = number == PuzzleRoom.PARADOX_START;
    resetActorAnimation();
  }

  private void levelChooser() {
    g.setFill(Color.web("#020c17", .97));
    g.fillRect(0, 0, W, H);
    center("T E M P O R A L   A R C H I V E", W / 2, 62, 12, CYAN, true);
    center("Choose a chamber.", W / 2, 108, 34, WHITE, true);
    text("SECTOR 1  /  ECHOES", 92, 162, 12, CYAN, true);
    text("PARADOX SECTOR  /  YOUR ECHOES CAN SEE YOU", 92, 428, 12, PARADOX, true);
    for (int i = 1; i <= PuzzleRoom.count(); i++) {
      double x, y;
      if (i <= 3) {
        x = 92 + (i - 1) * 317;
        y = 176;
      } else {
        x = 92 + ((i - 4) % 4) * 317;
        y = 442 + ((i - 4) / 4) * 240;
      }
      chamberCard(i, x, y);
    }
    // Summary card: saved stars and the Rift demo entrance.
    double x = 92 + 3 * 317, y = 176;
    g.setFill(Color.web("#140818"));
    g.fillRoundRect(x, y, 294, 222, 8, 8);
    g.setStroke(PARADOX.deriveColor(0, 1, 1, .6));
    g.setLineWidth(1);
    g.strokeRoundRect(x, y, 294, 222, 8, 8);
    center("SAVED PROGRESS", x + 147, y + 28, 10, PARADOX, true);
    star(x + 100, y + 72, 18, true);
    text(progress.totalStars() + " / " + PuzzleRoom.count() * 3, x + 128, y + 82, 26, WHITE, true);
    center("Stars are kept after you close the game.", x + 147, y + 118, 11, MUTED, false);
    button("ENTER THE RIFT", x + 27, y + 150, 240, 33, this::enterRiftOnPurpose, false);
    center("Demo: open the Rift on purpose", x + 147, y + 204, 10, MUTED, false);
    center(
        "Press 1–9, 0 for 10, − for 11. Red tiles show where echoes look. M returns to your run.",
        W / 2,
        930,
        13,
        MUTED,
        false);
  }

  private void chamberCard(int number, double x, double y) {
    PuzzleRoom candidate = PuzzleRoom.of(number);
    Color color = Color.web(candidate.accent());
    double w = 294, h = 222;
    g.setFill(Color.web(candidate.vision() ? "#170c1c" : "#0a2030"));
    g.fillRoundRect(x, y, w, h, 8, 8);
    g.setStroke(color.deriveColor(0, 1, 1, .6));
    g.setLineWidth(1);
    g.strokeRoundRect(x, y, w, h, 8, 8);
    center(
        String.format("%02d", number) + " / " + candidate.difficulty(),
        x + w / 2,
        y + 24,
        10,
        color,
        true);
    double step = Math.min(Math.min(9, 72.0 / candidate.height()), 250.0 / candidate.width()),
        mx = x + w / 2 - candidate.width() * step / 2,
        my = y + 36;
    for (int row = 0; row < candidate.height(); row++)
      for (int col = 0; col < candidate.width(); col++) {
        Position p = new Position(col, row);
        char tile = candidate.tile(p);
        if (tile == ' ') continue;
        g.setFill(candidate.walkable(p) ? color.deriveColor(0, 1, .65, .65) : Color.web("#22364a"));
        g.fillRect(mx + col * step, my + row * step, step - 1, step - 1);
        if (!candidate.plateName(p).isEmpty()) {
          g.setFill(CYAN);
          g.fillRect(mx + col * step + 1, my + row * step + 1, step - 3, step - 3);
        }
        if (candidate.doors().containsKey(tile)) {
          g.setFill(GOLD);
          g.fillRect(mx + col * step + 1, my + row * step + 1, step - 3, step - 3);
        }
      }
    center(candidate.title(), x + w / 2, y + 132, 17, WHITE, true);
    stars(x + w / 2 - 50, y + 156, 8, progress.stars(number));
    String best =
        progress.solved(number)
            ? "Best " + progress.bestMoves(number) + "  /  par " + Solutions.par(number)
            : "Par " + Solutions.par(number) + "  /  " + candidate.maxEchoes()
                + (candidate.maxEchoes() == 1 ? " echo" : " echoes");
    text(best, x + w / 2 - 14, y + 161, 11, MUTED, false);
    button(
        "PLAY CHAMBER " + String.format("%02d", number),
        x + 27,
        y + 176,
        240,
        32,
        () -> selectRoom(number),
        true);
  }

  private void victory() {
    g.setFill(Color.web("#020f1a", .88));
    g.fillRect(W / 2 - 525, 230, 1050, 450);
    center("T I M E L I N E   R E S T O R E D", W / 2, 328, 12, CYAN, true);
    center(
        world.state().room() == PuzzleRoom.count() ? "The loop is broken." : "An echo, recovered.",
        W / 2,
        396,
        43,
        WHITE,
        true);
    center(
        world.state().room() == PuzzleRoom.count()
            ? "The final sequence is complete."
            : "Every state restored. Every choice remembered.",
        W / 2,
        447,
        16,
        MUTED,
        false);
    int room = world.state().room();
    center(
        world.state().moves()
            + " MOVES  (PAR "
            + Solutions.par(room)
            + ")     /     "
            + world.state().echoes().size()
            + (world.state().echoes().size() == 1 ? " ECHO" : " ECHOES"),
        W / 2,
        486,
        12,
        CYAN,
        true);
    stars(W / 2, 523, 15, lastStars);
    center(
        hintUsed
            ? "Hint used: capped at one star.   Best: " + progress.bestMoves(room) + " moves"
            : "Best: " + progress.bestMoves(room) + " moves   /   " + progress.stars(room) + " of 3 stars saved",
        W / 2,
        556,
        12,
        MUTED,
        false);
    button(
        world.state().room() == PuzzleRoom.count() ? "BEGIN A NEW TIMELINE  ↵" : "NEXT CHAMBER  ↵",
        W / 2 - 160,
        590,
        320,
        53,
        this::nextRoom,
        true);
  }

  private void button(
      String label,
      double x,
      double y,
      double width,
      double height,
      Runnable action,
      boolean primary) {
    boolean hover = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    g.setFill(Color.web(primary ? hover ? "#1d666c" : "#103e48" : hover ? "#173445" : "#0a2332"));
    g.fillRoundRect(x, y, width, height, 5, 5);
    g.setStroke(primary ? CYAN : Color.web("#355164"));
    g.setLineWidth(primary ? 1.4 : 1);
    g.strokeRoundRect(x, y, width, height, 5, 5);
    center(
        label,
        x + width / 2,
        y + height / 2 + 4,
        primary ? 12 : 11,
        primary ? CYAN : Color.web("#b6ced8"),
        true);
    hits.add(new Hit(x, y, width, height, action));
  }

  private void line(double x, double y, double x2, double y2, Color color) {
    g.setStroke(color);
    g.setLineWidth(1);
    g.strokeLine(x, y, x2, y2);
  }

  private void text(String text, double x, double y, double size, Color color, boolean bold) {
    g.setFont(Font.font("Avenir Next", bold ? FontWeight.BOLD : FontWeight.NORMAL, size));
    g.setFill(color);
    g.setTextAlign(TextAlignment.LEFT);
    g.fillText(text, x, y);
  }

  private void center(String text, double x, double y, double size, Color color, boolean bold) {
    g.setFont(Font.font("Avenir Next", bold ? FontWeight.BOLD : FontWeight.NORMAL, size));
    g.setFill(color);
    g.setTextAlign(TextAlignment.CENTER);
    g.fillText(text, x, y);
    g.setTextAlign(TextAlignment.LEFT);
  }

  private void wrap(
      String text, double x, double y, double width, double size, Color color, double spacing) {
    String line = "";
    for (String word : text.split(" ")) {
      String next = line.isEmpty() ? word : line + " " + word;
      Text measure = new Text(next);
      measure.setFont(Font.font("Avenir Next", size));
      if (measure.getLayoutBounds().getWidth() > width && !line.isEmpty()) {
        text(line, x, y, size, color, false);
        y += spacing;
        line = word;
      } else line = next;
    }
    text(line, x, y, size, color, false);
  }

  // Optional developer capture mode: debounce input so the PNG shows a stable, real frame.
  private void requestCapture() {
    if (captureDelay != null) captureDelay.playFromStart();
  }

  public void exportSnapshot(String path) {
    capturePath = path;
    if (captureDelay == null) {
      captureDelay = new PauseTransition(Duration.seconds(.6));
      captureDelay.setOnFinished(e -> writeCapture());
    }
    requestCapture();
  }

  /**
   * Developer QA only: plays a comma-separated script such as {@code P,WAIT:9000,SHOT:win,ENTER}
   * through the same keyPress handler the keyboard uses. No operating-system keystrokes are sent.
   */
  public void runScript(List<String> steps, File shotDir) {
    scripted = true;
    if (steps.isEmpty()) return;
    String step = steps.get(0).trim();
    List<String> rest = steps.subList(1, steps.size());
    double delay = .14;
    if (step.startsWith("WAIT:")) delay = Integer.parseInt(step.substring(5)) / 1000.0;
    else if (step.startsWith("SHOT:")) {
      capturePath = new File(shotDir, step.substring(5) + ".png").getPath();
      writeCapture();
    } else if (step.equals("QUIT")) {
      javafx.application.Platform.exit();
      return;
    } else if (!step.isEmpty()) keyPress(KeyCode.valueOf(step));
    var pause = new PauseTransition(Duration.seconds(delay));
    pause.setOnFinished(e -> runScript(rest, shotDir));
    pause.play();
  }

  private void writeCapture() {
    try {
      render();
      var snap = canvas.snapshot(null, null);
      var out =
          new java.awt.image.BufferedImage(
              (int) snap.getWidth(),
              (int) snap.getHeight(),
              java.awt.image.BufferedImage.TYPE_INT_ARGB);
      for (int y = 0; y < out.getHeight(); y++)
        for (int x = 0; x < out.getWidth(); x++)
          out.setRGB(x, y, snap.getPixelReader().getArgb(x, y));
      ImageIO.write(out, "png", new File(capturePath));
    } catch (Exception ex) {
      System.err.println("Could not save gameplay capture: " + ex.getMessage());
    }
  }
}
