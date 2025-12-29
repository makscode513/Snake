package ui;

import config.MyConfig;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class MenuView {
    private final Stage stage;
    private final MyConfig config;

    public MenuView(Stage stage, MyConfig config) {
        this.stage = stage;
        this.config = config;
    }

    public void show() {
        System.out.println("Game tick running in thread: " +
                Thread.currentThread().getName() +
                " (ID: " + Thread.currentThread().getId() + ")");
        Label title = new Label("SNAKE MULTIPLAYER");
        title.setStyle("-fx-font-size: 32px; -fx-font-weight: bold; -fx-text-fill: #00ff88;");
        Button soloBtn = createRectangularButton("SOLO GAME", "#00ff88");
        Button onlineBtn = createRectangularButton("ONLINE MULTIPLAYER", "#00ccff");
        Button exitBtn = createRectangularButton("EXIT", "#ff4444");

        soloBtn.setOnAction(e -> onSolo());
        onlineBtn.setOnAction(e -> onOnline());
        exitBtn.setOnAction(e -> stage.close());

        Label version = new Label("v1.0 • Developed with JavaFX");
        version.setStyle("-fx-text-fill: #888; -fx-font-size: 10px;");

        VBox root = new VBox(20, title, soloBtn, onlineBtn, exitBtn, version);
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: linear-gradient(to bottom, #1a1a2e, #16213e); -fx-padding: 40px;");

        Scene scene = new Scene(root, 500, 500);

        stage.setTitle("Snake Multiplayer");
        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();
    }

    private Button createRectangularButton(String text, String color) {
        Button button = new Button(text);

        String normalStyle = String.format(
                "-fx-background-color: %s; " +
                        "-fx-text-fill: white; " +
                        "-fx-font-size: 16px; " +
                        "-fx-font-weight: bold; " +
                        "-fx-padding: 15px 30px; " +
                        "-fx-background-radius: 10px; " +
                        "-fx-border-radius: 10px; " +
                        "-fx-min-width: 250px; " +
                        "-fx-min-height: 50px; " +
                        "-fx-max-width: 250px; " +
                        "-fx-max-height: 50px; " +
                        "-fx-cursor: hand;",
                color
        );

        String hoverStyle = String.format(
                "-fx-background-color: %s; " +
                        "-fx-text-fill: white; " +
                        "-fx-font-size: 16px; " +
                        "-fx-font-weight: bold; " +
                        "-fx-padding: 15px 30px; " +
                        "-fx-background-radius: 10px; " +
                        "-fx-border-radius: 10px; " +
                        "-fx-min-width: 250px; " +
                        "-fx-min-height: 50px; " +
                        "-fx-max-width: 250px; " +
                        "-fx-max-height: 50px; " +
                        "-fx-cursor: hand; " +
                        "-fx-effect: dropshadow(gaussian, %s, 20, 0.5, 0, 0);",
                color, color
        );

        button.setStyle(normalStyle);

        button.setOnMouseEntered(e -> button.setStyle(hoverStyle));
        button.setOnMouseExited(e -> button.setStyle(normalStyle));

        return button;
    }

    private void onSolo() {
        new LocalGameView(stage, config).show();
    }

    private void onOnline() {
        new OnlineMenuView(stage, config).show();
    }
}