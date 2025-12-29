package ui;

import config.MyConfig;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.geometry.Pos;
import javafx.stage.Stage;

public class LocalGameView {
    private final Stage stage;
    private final MyConfig config;

    private TextField widthField;
    private TextField heightField;
    private TextField foodField;
    private TextField delayField;

    public LocalGameView(Stage stage, MyConfig config) {
        this.stage = stage;
        this.config = config;
    }

    public void show() {
        Label title = new Label("SOLO GAME");
        title.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #00ff88;");

        Label infoLabel = new Label("Настройте параметры одиночной игры");
        infoLabel.setStyle("-fx-text-fill: #88aaff; -fx-font-size: 14px;");

        VBox settingsPanel = createGameConfigPanel();

        Button startBtn = createRectangularButton("START GAME", "#00ff88");
        Button backBtn = createRectangularButton("BACK TO MENU", "#ffaa00");

        startBtn.setOnAction(e -> startGame());
        backBtn.setOnAction(e -> backToMenu());

        VBox root = new VBox(20, title, infoLabel, settingsPanel, startBtn, backBtn);
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: linear-gradient(to bottom, #1a1a2e, #16213e); -fx-padding: 30px;");

        Scene scene = new Scene(root, 500, 600);
        stage.setTitle("Snake - Solo Game");
        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();
    }

    private VBox createGameConfigPanel() {
        Label settingsTitle = new Label("ПАРАМЕТРЫ ИГРЫ");
        settingsTitle.setStyle("-fx-text-fill: #88aaff; -fx-font-weight: bold; -fx-font-size: 12px;");

        Label widthLabel = new Label("Ширина поля (10-70):");
        widthLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 12px;");

        widthField = new TextField();
        widthField.setText(String.valueOf(config.getWidth()));
        widthField.setStyle("-fx-background-color: #2a2a4a; -fx-text-fill: white;");

        Label heightLabel = new Label("Высота поля (10-50):");
        heightLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 12px;");

        heightField = new TextField();
        heightField.setText(String.valueOf(config.getHeight()));
        heightField.setStyle("-fx-background-color: #2a2a4a; -fx-text-fill: white;");

        Label foodLabel = new Label("Статическая еда (0-100):");
        foodLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 12px;");

        foodField = new TextField();
        foodField.setText(String.valueOf(config.getFoodStatic()));
        foodField.setStyle("-fx-background-color: #2a2a4a; -fx-text-fill: white;");

        Label delayLabel = new Label("Задержка хода, мс (100-3000):");
        delayLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 12px;");

        delayField = new TextField();
        delayField.setText(String.valueOf(config.getStateDelayMs()));
        delayField.setStyle("-fx-background-color: #2a2a4a; -fx-text-fill: white;");

        VBox settingsBox = new VBox(8, settingsTitle, widthLabel, widthField, heightLabel, heightField,
                foodLabel, foodField, delayLabel, delayField);
        settingsBox.setAlignment(Pos.CENTER_LEFT);
        settingsBox.setStyle("-fx-background-color: rgba(255,255,255,0.1); -fx-padding: 15px; -fx-background-radius: 8px;");
        settingsBox.setMaxWidth(250);

        return settingsBox;
    }

    private Button createRectangularButton(String text, String color) {
        Button button = new Button(text);

        String normalStyle = String.format(
                "-fx-background-color: %s; " +
                        "-fx-text-fill: white; " +
                        "-fx-font-size: 14px; " +
                        "-fx-font-weight: bold; " +
                        "-fx-background-radius: 8px; " +
                        "-fx-padding: 12px 25px; " +
                        "-fx-min-width: 180px; " +
                        "-fx-cursor: hand;",
                color
        );

        String hoverStyle = String.format(
                "-fx-background-color: %s; " +
                        "-fx-text-fill: white; " +
                        "-fx-effect: dropshadow(gaussian, %s, 15, 0.5, 0, 0);",
                color, color
        );

        button.setStyle(normalStyle);
        button.setOnMouseEntered(e -> button.setStyle(hoverStyle));
        button.setOnMouseExited(e -> button.setStyle(normalStyle));

        return button;
    }

    private void startGame() {
        try {
            System.out.println("Width field: " + widthField.getText());
            config.setWidth(Integer.parseInt(widthField.getText()));
            config.setHeight(Integer.parseInt(heightField.getText()));
            config.setFoodStatic(Integer.parseInt(foodField.getText()));
            config.setStateDelayMs(Integer.parseInt(delayField.getText()));

            if (config.getWidth() < 10 || config.getWidth() > 70) {
                System.out.println("Ширина должна быть от 10 до 70");
                return;
            }
            if (config.getHeight() < 10 || config.getHeight() > 50) {
                System.out.println("Высота должна быть от 10 до 50");
                return;
            }
            if (config.getFoodStatic() < 0 || config.getFoodStatic() > 100) {
                System.out.println("Количество еды должно быть от 0 до 100");
                return;
            }
            if (config.getStateDelayMs() < 100 || config.getStateDelayMs() > 3000) {
                System.out.println("Задержка должна быть от 100 до 3000 мс");
                return;
            }

            new GameView(stage, config, "solo", null).show();

        } catch (NumberFormatException e) {
            System.out.println("Ошибка: введите корректные числа в поля настроек");
        } catch (Exception e) {
            System.out.println("Ошибка при запуске игры: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void backToMenu() {
        new MenuView(stage, config).show();
    }
}