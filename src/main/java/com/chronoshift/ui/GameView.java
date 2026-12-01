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
      RED = Color.web("#ff6c88");
  private final Canvas canvas = new Canvas(W, H);
  private final GraphicsContext g = canvas.getGraphicsContext2D();
  private final Stage stage;
  private final Image room = image("chamber.png"), player = image("player.png");
  private final Image key = image("key.png");
  private final RoomRenderer roomRenderer = new RoomRenderer();
  private final GameWorld world = new GameWorld(1);
  private final TimelineManager timeline = new TimelineManager();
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
              if (!b) {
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
          if (seconds - lastMove > .15) {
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
            default -> 0;
          };
      if (selected > 0 && selected <= PuzzleRoom.count()) selectRoom(selected);
      return;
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
        if (world.state().complete()) nextRoom();
      }
      default -> {}
    }
  }

  private void act(String result) {
    if (result == null) return;
    timeline.record(world, result);
    if (!result.equals("Moved")) {
      message = result;
      if (!result.startsWith("Blocked") && !result.startsWith("Waited")) beep(600);
    }
    if (world.state().complete())
      message =
          world.state().room() == PuzzleRoom.count()
              ? "The loop is broken. Final timing sequence solved."
              : "Chamber restored. The next echo is waiting.";
    requestCapture();
  }

  private void createEcho() {
    if (!world.canCreateEcho()) {
      message = world.echoStatus();
      return;
    }
    act(world.createEcho());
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
    timeline.saveCheckpoint(world);
    message = "Anchor saved. V restores every actor, recording and playback cursor.";
    beep(850);
  }

  private void restore() {
    if (timeline.restoreCheckpoint(world)) {
      resetActorAnimation();
      flash = 1;
      message = "Anchor restored, including every echo and its replay progress.";
      beep(340);
    }
  }

  private void rewind(boolean redo) {
    if (redo ? timeline.redo(world) : timeline.undo(world)) {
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
    if (timeline.seek(world, index)) {
      resetActorAnimation();
      flash = 1;
      message = "Restored move " + world.state().moves() + ": all actors and recordings restored.";
    }
  }

  private void restart() {
    world.reset(world.state().room());
    timeline.begin(world);
    held.clear();
    paused = false;
    message = "Chamber restarted. A new timeline begins.";
    drawX = px(world.state().player());
    drawY = py(world.state().player());
    resetActorAnimation();
  }

  private void nextRoom() {
    if (world.state().room() == PuzzleRoom.count()) {
      world.reset(1);
      seconds = 0;
    } else world.reset(world.state().room() + 1);
    timeline.begin(world);
    message = world.room().briefing();
    resetActorAnimation();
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
    if (choosingRoom) {
      hits.clear();
      levelChooser();
    } else if (paused) {
      hits.clear();
      menu();
    } else if (world.state().complete()) victory();
    else gameplayHud();
  }

  private void gameplayHud() {
    var s = world.state();
    g.setFill(Color.web("#03131e", .92));
    g.fillRoundRect(18, 18, W - 36, 66, 9, 9);
    g.setStroke(Color.web("#31505f", .8));
    g.setLineWidth(1);
    g.strokeRoundRect(18, 18, W - 36, 66, 9, 9);
    text(
        "LEVEL " + String.format("%02d / %02d", s.room(), PuzzleRoom.count()),
        36,
        42,
        10,
        CYAN,
        true);
    text(world.room().title(), 36, 67, 19, WHITE, true);
    hudValue("ECHOES", s.echoes().size() + " / " + world.room().maxEchoes(), 480, CYAN);
    hudValue("TURN", Integer.toString(s.turn()), 630, WHITE);
    hudValue("MOVES", Integer.toString(s.moves()), 745, WHITE);
    hudValue("RECORDING", s.recording().size() + " steps", 860, WHITE);
    hudValue(
        "ACCESS",
        s.accessGranted() ? "Granted" : s.hasKey() ? "Key collected" : "Find the key",
        1050,
        s.accessGranted() ? CYAN : s.hasKey() ? GOLD : MUTED);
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
    if (!world.state().keyCollected()) {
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

    text("CONTROLS", 490, 199, 12, CYAN, true);
    String[][] controls = {
      {"WASD / ARROWS", "Move one turn"},
      {"SPACE", "Wait one turn"},
      {"E", "Record echo / rewind"},
      {"Z / BACKSPACE", "Undo entire turn"},
      {"Y", "Redo entire turn"},
      {"C / V", "Save / restore anchor"},
      {"M / ESC", "Open / close menu"},
      {"L / F", "Chambers / fullscreen"}
    };
    for (int i = 0; i < controls.length; i++) {
      text(controls[i][0], 490, 242 + i * 31, 12, WHITE, true);
      text(controls[i][1], 665, 242 + i * 31, 13, MUTED, false);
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
        "CHAMBER " + String.format("%02d / %02d", s.room(), PuzzleRoom.count()),
        960,
        199,
        12,
        CYAN,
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
    world.reset(number);
    timeline.begin(world);
    held.clear();
    choosingRoom = false;
    paused = false;
    message = world.room().briefing();
    resetActorAnimation();
  }

  private void levelChooser() {
    g.setFill(Color.web("#020c17", .97));
    g.fillRect(0, 0, W, H);
    center("T E M P O R A L   A R C H I V E", W / 2, 122, 12, CYAN, true);
    center("Choose a chamber.", W / 2, 178, 38, WHITE, true);
    for (int i = 1; i <= PuzzleRoom.count(); i++) {
      PuzzleRoom candidate = PuzzleRoom.of(i);
      double x = 92 + ((i - 1) % 4) * 317, y = 225 + ((i - 1) / 4) * 285;
      Color color = Color.web(candidate.accent());
      g.setFill(Color.web("#0a2030"));
      g.fillRoundRect(x, y, 294, 253, 8, 8);
      g.setStroke(color.deriveColor(0, 1, 1, .6));
      g.setLineWidth(1);
      g.strokeRoundRect(x, y, 294, 253, 8, 8);
      center(
          String.format("%02d", i) + " / " + candidate.difficulty(),
          x + 147,
          y + 28,
          10,
          color,
          true);
      double step = Math.min(11, 90.0 / candidate.height()),
          mx = x + 147 - candidate.width() * step / 2,
          my = y + 48;
      for (int row = 0; row < candidate.height(); row++)
        for (int col = 0; col < candidate.width(); col++) {
          Position p = new Position(col, row);
          char tile = candidate.tile(p);
          if (tile == ' ') continue;
          g.setFill(
              candidate.walkable(p) ? color.deriveColor(0, 1, .65, .65) : Color.web("#22364a"));
          g.fillRect(mx + col * step, my + row * step, step - 1, step - 1);
          if (!candidate.plateName(p).isEmpty()) {
            g.setFill(CYAN);
            g.fillRect(
                mx + col * step + 2,
                my + row * step + 2,
                Math.max(2, step - 5),
                Math.max(2, step - 5));
          }
          if (candidate.doors().containsKey(tile)) {
            g.setFill(GOLD);
            g.fillRect(mx + col * step + 1, my + row * step + 1, step - 3, step - 3);
          }
        }
      center(candidate.title(), x + 147, y + 169, 18, WHITE, true);
      center(
          candidate.maxEchoes() + (candidate.maxEchoes() == 1 ? " echo" : " echoes"),
          x + 147,
          y + 190,
          11,
          MUTED,
          false);
      int selected = i;
      button(
          "PLAY CHAMBER " + String.format("%02d", i),
          x + 27,
          y + 205,
          240,
          33,
          () -> selectRoom(selected),
          true);
    }
    center(
        "Press 1–8 to select. Gold tiles are timing shutters. M returns to your run. Escape returns"
            + " to the menu.",
        W / 2,
        842,
        13,
        MUTED,
        false);
  }

  private void victory() {
    g.setFill(Color.web("#020f1a", .88));
    g.fillRect(W / 2 - 525, 230, 1050, 480);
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
    center(
        world.state().moves()
            + " MOVES     /     "
            + world.state().echoes().size()
            + (world.state().echoes().size() == 1 ? " ECHO" : " ECHOES"),
        W / 2,
        493,
        12,
        CYAN,
        true);
    button(
        world.state().room() == PuzzleRoom.count() ? "BEGIN A NEW TIMELINE  ↵" : "NEXT CHAMBER  ↵",
        W / 2 - 160,
        551,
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
