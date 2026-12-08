package com.chronoshift.ui;

import com.chronoshift.model.*;
import java.util.Objects;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.paint.*;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/** Modular artwork follows the same tile map that the simulation uses for collisions. */
final class RoomRenderer {
  private final Image atlas =
      new Image(Objects.requireNonNull(getClass().getResourceAsStream("/art/level-atlas.png")));

  private record Region(int x, int y, int w, int h) {}

  private final Region[] regions = new Region[9];

  RoomRenderer() {
    for (int n = 0; n < 9; n++) {
      int x0 = (int) (atlas.getWidth() * (n % 3) / 3),
          x1 = (int) (atlas.getWidth() * ((n % 3) + 1) / 3);
      int y0 = (int) (atlas.getHeight() * (n / 3) / 3),
          y1 = (int) (atlas.getHeight() * ((n / 3) + 1) / 3);
      int left = x1, right = x0, top = y1, bottom = y0;
      for (int y = y0; y < y1; y++)
        for (int x = x0; x < x1; x++)
          if ((atlas.getPixelReader().getArgb(x, y) >>> 24) > 16) {
            left = Math.min(left, x);
            right = Math.max(right, x);
            top = Math.min(top, y);
            bottom = Math.max(bottom, y);
          }
      regions[n] = new Region(left, top, right - left + 1, bottom - top + 1);
    }
  }

  private void asset(GraphicsContext g, int slot, double x, double y, double w, double h) {
    Region r = regions[slot];
    g.drawImage(atlas, r.x, r.y, r.w, r.h, x, y, w, h);
  }

  void draw(GraphicsContext g, GameWorld world, double time) {
    PuzzleRoom room = world.room();
    boolean vault =
        room.theme() == PuzzleRoom.Theme.VAULT
            || room.theme() == PuzzleRoom.Theme.RIFT
            || room.theme() == PuzzleRoom.Theme.INTERFERENCE
            || room.theme() == PuzzleRoom.Theme.SINGULARITY;
    Color accent = Color.web(room.accent());
    g.save();
    if (room.hue() != 0) g.setEffect(new ColorAdjust(room.hue(), 0, 0, 0));
    g.setFill(
        new RadialGradient(
            0,
            0,
            .5,
            .45,
            .8,
            true,
            CycleMethod.NO_CYCLE,
            new Stop(0, Color.web(vault ? "#171832" : "#172229")),
            new Stop(1, Color.web("#03121f"))));
    g.fillRect(0, 0, 962, 651);
    // Tiny lights beneath the vault emphasize the separate raised wings.
    if (vault) {
      g.setFill(Color.web("#b48dff", .3));
      for (int i = 0; i < 44; i++) g.fillOval((i * 173 + 31) % 942, (i * 101 + 67) % 623, 1.5, 1.5);
    }
    double cw = room.cellWidth(), ch = room.cellHeight();
    // Keep artwork inside its collision tile. Bright, continuous decks are walkable;
    // dark, inset machinery and bulkheads are solid.
    for (int y = 0; y < room.height(); y++)
      for (int x = 0; x < room.width(); x++) {
        Position p = new Position(x, y);
        if (room.tile(p) == ' ') continue;
        double left = room.pixelX(p) - cw / 2, top = room.pixelY(p) - ch * .66;
        if (room.walkable(p)) {
          g.save();
          g.setEffect(new ColorAdjust(room.hue(), -.22, .14, 0));
          asset(g, 2, left, top, cw + .5, ch + .5);
          g.restore();
          g.setFill(accent.deriveColor(0, .7, 1, .10));
          g.fillRect(left, top, cw, ch);
          g.setStroke(Color.web("#c6e2eb", .18));
          g.setLineWidth(.65);
          g.strokeRect(left + 2, top + 2, cw - 4, ch - 4);
        } else {
          g.setFill(Color.web("#030b13"));
          g.fillRect(left, top, cw + .5, ch + .5);
          if (room.tile(p) == '#') {
            g.save();
            g.setEffect(new ColorAdjust(room.hue(), -.4, -.43, 0));
            asset(g, vault ? 4 : 3, left + 3, top + 3, cw - 6, ch - 6);
            g.restore();
          }
        }
      }
    // Trace only floor/solid boundaries, so connected tiles read as one corridor.
    g.save();
    g.setEffect(null);
    g.setStroke(accent.deriveColor(0, .55, 1, .75));
    g.setLineWidth(1.7);
    for (int y = 0; y < room.height(); y++)
      for (int x = 0; x < room.width(); x++) {
        Position p = new Position(x, y);
        if (!room.walkable(p)) continue;
        double l = room.pixelX(p) - cw / 2 + 1.5,
            r = l + cw - 3,
            t = room.pixelY(p) - ch * .66 + 1.5,
            b = t + ch - 3;
        if (!room.walkable(p.step(-1, 0))) g.strokeLine(l, t, l, b);
        if (!room.walkable(p.step(1, 0))) g.strokeLine(r, t, r, b);
        if (!room.walkable(p.step(0, -1))) g.strokeLine(l, t, r, t);
        if (!room.walkable(p.step(0, 1))) g.strokeLine(l, b, r, b);
      }
    g.restore();

    java.util.List<Position> cores = new java.util.ArrayList<>();
    for (int y = 0; y < room.height(); y++)
      for (int x = 0; x < room.width(); x++) {
        Position p = new Position(x, y);
        if (room.tile(p) == 'R' || room.tile(p) == 'V') cores.add(p);
      }
    if (!cores.isEmpty()) {
      double left = cores.stream().mapToDouble(room::pixelX).min().orElseThrow() - cw / 2,
          right = cores.stream().mapToDouble(room::pixelX).max().orElseThrow() + cw / 2,
          top = cores.stream().mapToDouble(room::pixelY).min().orElseThrow() - ch * .66,
          bottom = cores.stream().mapToDouble(room::pixelY).max().orElseThrow() + ch * .34;
      double size = Math.min(right - left, bottom - top) * .88;
      g.save();
      g.setEffect(null);
      g.setStroke(accent.deriveColor(0, .65, .8, .65));
      g.setLineWidth(2);
      g.strokeRoundRect(left + 3, top + 3, right - left - 6, bottom - top - 6, 5, 5);
      if (vault) g.setEffect(new ColorAdjust(-.7, 0, .08, 0));
      asset(g, 8, (left + right - size) / 2, (top + bottom - size) / 2, size, size);
      g.restore();
    }
    if (room.gate() != null) portal(g, room, room.gate(), world.gateOpen(), true);
    portal(g, room, room.exit(), world.exitOpen(), false);
    // Ambient glow is cosmetic. It never advances an actor or alters a door.
    g.setGlobalAlpha(.08 + .025 * Math.sin(time * 1.3));
    g.setFill(accent);
    for (Position p : room.plates().values())
      g.fillOval(room.pixelX(p) - 28, room.pixelY(p) - 12, 56, 28);
    g.setGlobalAlpha(1);
    for (var entry : room.doors().entrySet()) shutter(g, world, entry.getKey(), entry.getValue());
    g.restore();
  }

  private void shutter(GraphicsContext g, GameWorld world, char id, Position p) {
    PuzzleRoom room = world.room();
    boolean open = world.doorOpen(id);
    doorTile(
        g, room, p, open, false, false, id + " / " + room.doorRule(id).label(world.state().turn()));
  }

  private void portal(GraphicsContext g, PuzzleRoom room, Position p, boolean open, boolean red) {
    doorTile(g, room, p, open, red, !red, red ? "A / GATE" : "EXIT");
  }

  private void doorTile(
      GraphicsContext g,
      PuzzleRoom room,
      Position p,
      boolean open,
      boolean red,
      boolean exit,
      String label) {
    double cw = room.cellWidth(),
        ch = room.cellHeight(),
        left = room.pixelX(p) - cw / 2,
        top = room.pixelY(p) - ch * .66;
    Color color =
        open || exit ? Color.web("#66f9f0") : red ? Color.web("#ff7695") : Color.web("#ffcd8f");
    g.save();
    g.setEffect(null);
    // Compact arches and labels fit entirely inside their tile, including stacked shutters.
    g.setGlobalAlpha(open ? .55 : 1);
    asset(g, open || exit ? 7 : 6, left + cw * .13, top + ch * .23, cw * .74, ch * .74);
    g.setGlobalAlpha(1);
    g.setFill(Color.web("#03121c", .97));
    g.fillRoundRect(left + 2, top + 2, cw - 4, ch * .22, 3, 3);
    g.setTextAlign(TextAlignment.CENTER);
    g.setFont(Font.font("Avenir Next", FontWeight.BOLD, 8.8));
    g.setFill(color);
    g.fillText(label, room.pixelX(p), top + ch * .17, cw - 8);
    // A bright threshold marks exactly which tile the door controls.
    g.setStroke(color);
    g.setLineWidth(open ? 2 : 3);
    g.strokeLine(left + cw * .15, top + ch - 3, left + cw * .85, top + ch - 3);
    if (!open) {
      g.setFill(Color.web("#09111c", .5));
      g.fillRect(left + cw * .35, top + ch * .52, cw * .3, ch * .4);
      if (exit) {
        g.setStroke(color.deriveColor(0, 1, 1, .8));
        g.setLineWidth(1.3);
        for (int bar = 0; bar < 4; bar++) {
          double y = top + ch * (.55 + bar * .10);
          g.strokeLine(left + cw * .32, y, left + cw * .68, y);
        }
      }
    }
    g.restore();
  }
}
