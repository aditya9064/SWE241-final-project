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
        stage.show();
        view.start();
        if (getParameters().getNamed().containsKey("snapshot")){
            view.exportSnapshot(getParameters().getNamed().get("snapshot"));
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
