package ui;

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.geometry.Pos;
import javafx.stage.Stage;
import javafx.stage.Modality;

public class PauseMenuView {
    private final Stage parentStage;
    private final GameView gameView;
    private Stage pauseStage;

    public PauseMenuView(Stage parentStage, GameView gameView) {
        this.parentStage = parentStage;
        this.gameView = gameView;
    }

    public void show() {
        pauseStage = new Stage();
        pauseStage.initModality(Modality.APPLICATION_MODAL);
        pauseStage.initOwner(parentStage);
        pauseStage.setTitle("Game Paused");

        Label title = new Label("GAME PAUSED");
        title.setStyle("-fx-font-size: 32px; -fx-font-weight: bold; -fx-text-fill: #ffaa00;");

        Button resumeBtn = createMenuButton("RESUME GAME", "#00ff88");
        Button restartBtn = createMenuButton("RESTART GAME", "#00ccff");
        Button menuBtn = createMenuButton("MAIN MENU", "#ff4444");

        resumeBtn.setOnAction(e -> resumeGame());
        restartBtn.setOnAction(e -> restartGame());
        menuBtn.setOnAction(e -> returnToMenu());

        VBox root = new VBox(20, title, resumeBtn, restartBtn, menuBtn);
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: linear-gradient(to bottom, #1a1a2e, #16213e); -fx-padding: 40px;");

        Scene scene = new Scene(root, 400, 400);
        pauseStage.setScene(scene);
        pauseStage.centerOnScreen();

        pauseStage.setOnCloseRequest(e -> {
            resumeGame();
        });

        pauseStage.showAndWait();
    }

    private Button createMenuButton(String text, String color) {
        Button button = new Button(text);

        String normalStyle = String.format(
                "-fx-background-color: %s; " +
                        "-fx-text-fill: white; " +
                        "-fx-font-size: 16px; " +
                        "-fx-font-weight: bold; " +
                        "-fx-padding: 15px 30px; " +
                        "-fx-background-radius: 10px; " +
                        "-fx-min-width: 200px; " +
                        "-fx-cursor: hand;",
                color
        );

        String hoverStyle = normalStyle + " -fx-effect: dropshadow(gaussian, " + color + ", 20, 0.5, 0, 0);";

        button.setStyle(normalStyle);
        button.setOnMouseEntered(e -> button.setStyle(hoverStyle));
        button.setOnMouseExited(e -> button.setStyle(normalStyle));

        return button;
    }

    private void resumeGame() {
        if (gameView != null) {
            gameView.resumeGame();
        }
        pauseStage.close();
    }

    private void restartGame() {
        if (gameView != null) {
            gameView.restartGameFromPause();
        }
        pauseStage.close();
    }

    private void returnToMenu() {
        if (gameView != null) {
            gameView.returnToMainMenuFromPause();
        }
        pauseStage.close();
    }
}