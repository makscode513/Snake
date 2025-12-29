package ui;

import config.MyConfig;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class OnlineMenuView {
    private final Stage stage;
    private final MyConfig config;

    public OnlineMenuView(Stage stage, MyConfig config) {
        this.stage = stage;
        this.config = config;
    }

    public void show() {
        Label title = new Label("ONLINE MULTIPLAYER");
        title.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #00ccff;");

        Label subtitle = new Label("Choose your role in the snake world");
        subtitle.setStyle("-fx-text-fill: #88aaff; -fx-font-size: 12px;");

        Button hostBtn = createRectangularButton("HOST GAME", "#00ccff");
        Button joinBtn = createRectangularButton("JOIN GAME", "#00ff88");
        Button backBtn = createRectangularButton("BACK", "#ffaa00");

        hostBtn.setOnAction(e -> onHost());
        joinBtn.setOnAction(e -> onJoin());
        backBtn.setOnAction(e -> back());

        VBox infoPanel = createInfoPanel();

        VBox root = new VBox(15, title, subtitle, hostBtn, joinBtn, backBtn, infoPanel);
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: linear-gradient(to bottom, #1a1a2e, #16213e); -fx-padding: 30px;");

        Scene scene = new Scene(root, 500, 500);

        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();
    }

    private Button createRectangularButton(String text, String color) {
        Button button = new Button(text);

        String normalStyle = String.format(
                "-fx-background-color: %s; " +
                        "-fx-text-fill: white; " +
                        "-fx-font-size: 14px; " +
                        "-fx-font-weight: bold; " +
                        "-fx-background-radius: 8px; " +
                        "-fx-border-radius: 8px; " +
                        "-fx-padding: 12px 25px; " +
                        "-fx-min-width: 180px; " +
                        "-fx-min-height: 45px; " +
                        "-fx-max-width: 180px; " +
                        "-fx-max-height: 45px; " +
                        "-fx-cursor: hand;",
                color
        );

        String hoverStyle = String.format(
                "-fx-background-color: %s; " +
                        "-fx-text-fill: white; " +
                        "-fx-font-size: 14px; " +
                        "-fx-font-weight: bold; " +
                        "-fx-background-radius: 8px; " +
                        "-fx-border-radius: 8px; " +
                        "-fx-padding: 12px 25px; " +
                        "-fx-min-width: 180px; " +
                        "-fx-min-height: 45px; " +
                        "-fx-max-width: 180px; " +
                        "-fx-max-height: 45px; " +
                        "-fx-cursor: hand; " +
                        "-fx-effect: dropshadow(gaussian, %s, 15, 0.5, 0, 0);",
                color, color
        );

        button.setStyle(normalStyle);

        button.setOnMouseEntered(e -> button.setStyle(hoverStyle));
        button.setOnMouseExited(e -> button.setStyle(normalStyle));

        return button;
    }

    private VBox createInfoPanel() {
        Label infoTitle = new Label("NETWORK INFO");
        infoTitle.setStyle("-fx-text-fill: #88aaff; -fx-font-weight: bold; -fx-font-size: 12px;");

        Label info1 = new Label("• Host: Creates game on your machine");
        Label info2 = new Label("• Join: Connect to existing game");
        Label info3 = new Label("• Uses UDP multicast for discovery");

        String infoStyle = "-fx-text-fill: #8899cc; -fx-font-size: 10px;";
        info1.setStyle(infoStyle);
        info2.setStyle(infoStyle);
        info3.setStyle(infoStyle);

        VBox infoBox = new VBox(3, infoTitle, info1, info2, info3);
        infoBox.setAlignment(Pos.CENTER_LEFT);
        infoBox.setStyle("-fx-background-color: rgba(255,255,255,0.1); -fx-padding: 10px; -fx-background-radius: 8px;");
        infoBox.setMaxWidth(250);

        return infoBox;
    }

    private void onHost() {
        new HostGameView(stage, config).show();
    }

    private void onJoin() {
        new JoinGameView(stage, config).show();
    }

    private void back() {
        new MenuView(stage, config).show();
    }
}