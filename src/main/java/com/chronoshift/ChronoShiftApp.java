package com.chronoshift;

import com.chronoshift.ui.GameView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public final class ChronoShiftApp extends Application {
  @Override
  public void start(Stage stage) {
    var view = new GameView(stage);
    var root = new StackPane(view.canvas());
    var scene = new Scene(root, 1440, 960);
    root.setStyle("-fx-background-color: #041421;");
    view.bind(root, scene);
    stage.setTitle("CHRONO // SHIFT — Echoes of Time");
    stage.setMinWidth(1000);
    stage.setMinHeight(700);
    stage.setScene(scene);
    var named = getParameters().getNamed();
    // Developer QA: keep the window off the visible desktop.
    if (named.containsKey("offscreen")) {
      stage.setX(-6000);
      stage.setY(-6000);
    }
    stage.show();
    view.start();
    // Optional: --room=4 starts at a chamber, handy for a class demo.
    if (getParameters().getNamed().containsKey("room"))
      view.selectRoom(Integer.parseInt(getParameters().getNamed().get("room")));
    if (named.containsKey("snapshot")) view.exportSnapshot(named.get("snapshot"));
    if (named.containsKey("keys"))
      view.runScript(
          java.util.List.of(named.get("keys").split(",")),
          new java.io.File(named.getOrDefault("shots", ".")));
  }

  public static void main(String[] args) {
    launch(args);
  }
}
