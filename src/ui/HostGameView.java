package ui;

import config.MyConfig;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.geometry.Pos;
import javafx.stage.Stage;
import network.NetworkManager;

public class HostGameView {
    private final Stage stage;
    private final MyConfig config;

    // ОБЯЗАТЕЛЬНО инициализируем все поля
    private TextField nameField;
    private TextField gameNameField;  // ← ДОБАВИТЬ ЭТО!
    private TextField widthField;
    private TextField heightField;
    private TextField foodField;
    private TextField delayField;
    private NetworkManager networkManager;  // ← ДОБАВИТЬ ЭТО!

    public HostGameView(Stage stage, MyConfig config) {
        this.stage = stage;
        this.config = config;
    }

    public void show() {
        Label title = new Label("HOST GAME");
        title.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #00ccff;");

        Label infoLabel = new Label("Создание новой сетевой игры");
        infoLabel.setStyle("-fx-text-fill: #88aaff; -fx-font-size: 14px;");

        // ИНИЦИАЛИЗИРУЕМ поля ввода с значениями ИЗ КОНФИГА
        VBox settingsPanel = createHostSettingsPanel();

        Label statusLabel = new Label("Готов к созданию игры...");
        statusLabel.setStyle("-fx-text-fill: #88ff88; -fx-font-size: 12px;");

        Button startHostBtn = createRectangularButton("START HOSTING", "#00ccff");
        Button backBtn = createRectangularButton("BACK", "#ffaa00");

        startHostBtn.setOnAction(e -> startHosting(statusLabel));
        backBtn.setOnAction(e -> backToOnlineMenu());

        VBox root = new VBox(20, title, infoLabel, settingsPanel, statusLabel, startHostBtn, backBtn);
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: linear-gradient(to bottom, #1a1a2e, #16213e); -fx-padding: 30px;");

        Scene scene = new Scene(root, 500, 700);
        stage.setTitle("Snake - Host Game");
        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();
    }

    private VBox createHostSettingsPanel() {
        Label settingsTitle = new Label("НАСТРОЙКИ ХОСТА");
        settingsTitle.setStyle("-fx-text-fill: #88aaff; -fx-font-weight: bold; -fx-font-size: 12px;");

        // Имя игры - ИНИЦИАЛИЗИРУЕМ
        Label gameNameLabel = new Label("Имя игры:");
        gameNameLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 12px;");

        gameNameField = new TextField();  // ← ИНИЦИАЛИЗИРУЕМ!
        gameNameField.setText("My Snake Game");
        gameNameField.setStyle("-fx-background-color: #2a2a4a; -fx-text-fill: white;");

        // Имя игрока - ИНИЦИАЛИЗИРУЕМ
        Label nameLabel = new Label("Ваше имя:");
        nameLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 12px;");

        nameField = new TextField();
        nameField.setText("HostPlayer");
        nameField.setStyle("-fx-background-color: #2a2a4a; -fx-text-fill: white;");

        // Параметры конфига
        Label widthLabel = new Label("Ширина поля (10-70):");
        widthField = new TextField(String.valueOf(config.getWidth()));

        Label heightLabel = new Label("Высота поля (10-50):");
        heightField = new TextField(String.valueOf(config.getHeight()));

        Label foodLabel = new Label("Статическая еда (0-100):");
        foodField = new TextField(String.valueOf(config.getFoodStatic()));

        Label delayLabel = new Label("Задержка хода, мс (100-3000):");
        delayField = new TextField(String.valueOf(config.getStateDelayMs()));

        // Стили для полей ввода
        String fieldStyle = "-fx-background-color: #2a2a4a; -fx-text-fill: white;";
        widthField.setStyle(fieldStyle);
        heightField.setStyle(fieldStyle);
        foodField.setStyle(fieldStyle);
        delayField.setStyle(fieldStyle);

        VBox settingsBox = new VBox(8, settingsTitle,
                gameNameLabel, gameNameField,  // ← ДОБАВИТЬ В ИЕРАРХИЮ
                nameLabel, nameField,
                widthLabel, widthField, heightLabel, heightField,
                foodLabel, foodField, delayLabel, delayField);

        settingsBox.setAlignment(Pos.CENTER_LEFT);
        settingsBox.setStyle("-fx-background-color: rgba(255,255,255,0.1); -fx-padding: 15px; -fx-background-radius: 8px;");
        settingsBox.setMaxWidth(250);

        return settingsBox;
    }

    private Button createRectangularButton(String text, String color) {
        Button button = new Button(text);
        String normalStyle = String.format("-fx-background-color: %s; -fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold; -fx-background-radius: 8px; -fx-padding: 12px 25px; -fx-min-width: 180px; -fx-cursor: hand;", color);
        String hoverStyle = String.format("-fx-background-color: %s; -fx-text-fill: white; -fx-effect: dropshadow(gaussian, %s, 15, 0.5, 0, 0);", color, color);

        button.setStyle(normalStyle);
        button.setOnMouseEntered(e -> button.setStyle(hoverStyle));
        button.setOnMouseExited(e -> button.setStyle(normalStyle));
        return button;
    }

    private void startHosting(Label statusLabel) {
        try {
            // Берем значения из полей и обновляем конфиг
            config.setWidth(Integer.parseInt(widthField.getText()));
            config.setHeight(Integer.parseInt(heightField.getText()));
            config.setFoodStatic(Integer.parseInt(foodField.getText()));
            config.setStateDelayMs(Integer.parseInt(delayField.getText()));

            String playerName = nameField.getText();
            String gameName = gameNameField.getText();  // ← ТЕПЕРЬ ЭТО СУЩЕСТВУЕТ!

            statusLabel.setText("🔄 Создание игры...");
            statusLabel.setStyle("-fx-text-fill: #ffff88; -fx-font-size: 12px;");

            // Создаем NetworkManager и игру
            networkManager = new NetworkManager(config);
            networkManager.initialize();
            networkManager.createGame(gameName, playerName);

            // Запускаем игровое окно
            GameView gameView = new GameView(stage, config, "host", playerName);
            gameView.setNetworkManager(networkManager);
            gameView.show();

        } catch (NumberFormatException e) {
            statusLabel.setText("Ошибка: проверьте корректность введенных чисел");
            statusLabel.setStyle("-fx-text-fill: #ff8888; -fx-font-size: 12px;");
        } catch (Exception e) {
            e.printStackTrace();
            statusLabel.setText("Ошибка создания игры: " + e.getMessage());
            statusLabel.setStyle("-fx-text-fill: #ff8888; -fx-font-size: 12px;");
        }
    }

    private void backToOnlineMenu() {
        if (networkManager != null) {
            networkManager.exitGame();
        }
        new OnlineMenuView(stage, config).show();
    }
}