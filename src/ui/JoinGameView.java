package ui;

import config.MyConfig;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import me.ippolitov.fit.snakes.SnakesProto;
import network.NetworkGame;
import network.NetworkManager;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

public class JoinGameView implements GameAnnouncementListener {
    private final Stage stage;
    private final MyConfig config;
    private NetworkManager networkManager;
    private List<NetworkGame> discoveredGames = new ArrayList<>();
    private VBox gamesListPanel;
    private TextField nameField;
    private NetworkGame selectedGame;
    private CheckBox viewerModeCheckBox;

    public JoinGameView(Stage stage, MyConfig config) {
        this.stage = stage;
        this.config = config;

        try {
            networkManager = new NetworkManager(config);
            networkManager.setAnnouncementListener(this);
            networkManager.initialize();
        } catch (Exception e) {
            e.printStackTrace();
            showError("Ошибка инициализации сети: " + e.getMessage());
        }
    }

    public void show() {
        Label title = new Label("JOIN GAME");
        title.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #00ff88;");

        Label infoLabel = new Label("Поиск и присоединение к играм");
        infoLabel.setStyle("-fx-text-fill: #88aaff; -fx-font-size: 14px;");

        VBox searchPanel = createSearchPanel();

        viewerModeCheckBox = new CheckBox("Join as Viewer (spectator mode)");
        viewerModeCheckBox.setStyle("-fx-text-fill: white; -fx-font-size: 13px; -fx-font-weight: bold;");
        viewerModeCheckBox.setSelected(false);

        Label viewerHint = new Label("Viewers can watch the game but cannot control a snake");
        viewerHint.setStyle("-fx-text-fill: #888888; -fx-font-size: 11px; -fx-padding: 0 0 0 25; -fx-font-style: italic;");

        VBox viewerPanel = new VBox(5, viewerModeCheckBox, viewerHint);
        viewerPanel.setAlignment(Pos.CENTER_LEFT);
        viewerPanel.setStyle("-fx-background-color: rgba(136, 170, 255, 0.15); " +
                "-fx-padding: 10px; " +
                "-fx-background-radius: 8px; " +
                "-fx-border-color: #88aaff; " +
                "-fx-border-radius: 8px; " +
                "-fx-border-width: 1px;");
        viewerPanel.setMaxWidth(300);

        gamesListPanel = createGamesListPanel();

        Button refreshBtn = createRectangularButton("REFRESH LIST", "#00ff88");
        Button joinBtn = createRectangularButton("JOIN SELECTED", "#00ccff");
        Button backBtn = createRectangularButton("BACK", "#ffaa00");
        Button createOnServerBtn = createRectangularButton("CREATE GAME ON SERVER", "#ff8800");

        createOnServerBtn.setOnAction(e -> createGameOnServer());
        refreshBtn.setOnAction(e -> refreshGamesListAction());
        joinBtn.setOnAction(e -> joinSelectedGame());
        backBtn.setOnAction(e -> backToOnlineMenu());

        VBox root = new VBox(15,
                title,
                infoLabel,
                searchPanel,
                viewerPanel,
                gamesListPanel,
                refreshBtn,
                joinBtn,
                createOnServerBtn,
                backBtn
        );
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: linear-gradient(to bottom, #1a1a2e, #16213e); -fx-padding: 30px;");

        Scene scene = new Scene(root, 550, 650);

        stage.setTitle("Snake - Join Game");
        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();

        refreshGamesListAction();
    }

    private VBox createSearchPanel() {
        Label searchTitle = new Label("ПОИСК ИГР");
        searchTitle.setStyle("-fx-text-fill: #88aaff; -fx-font-weight: bold; -fx-font-size: 12px;");

        Label nameLabel = new Label("Ваше имя:");
        nameLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 12px;");

        nameField = new TextField();
        String randomName = "Player" + (1000 + new java.util.Random().nextInt(9000));
        nameField.setText(randomName);
        nameField.setStyle("-fx-background-color: #2a2a4a; -fx-text-fill: white;");

        VBox searchBox = new VBox(8, searchTitle, nameLabel, nameField);
        searchBox.setAlignment(Pos.CENTER_LEFT);
        searchBox.setStyle("-fx-background-color: rgba(255,255,255,0.1); -fx-padding: 15px; -fx-background-radius: 8px;");
        searchBox.setMaxWidth(250);

        return searchBox;
    }

    private void createGameOnServer() {
        String playerName = nameField.getText().trim();
        if (playerName.isEmpty()) {
            showError("Enter your name");
            return;
        }

        TextInputDialog gameDialog = new TextInputDialog("Game" + new Random().nextInt(1000));
        gameDialog.setTitle("Create Game");
        gameDialog.setHeaderText("Create new game on server");
        gameDialog.setContentText("Game name:");

        Optional<String> gameResult = gameDialog.showAndWait();
        if (!gameResult.isPresent() || gameResult.get().trim().isEmpty()) {
            return;
        }

        String gameName = gameResult.get().trim();

        try {
            System.out.println("[JoinGameView] Creating game on server: " + gameName);

            String serverAddress = "127.0.0.1";
            int serverPort = 9193;
            boolean isViewer = viewerModeCheckBox.isSelected();

            System.out.println("[JoinGameView] Connecting to: " + serverAddress + ":" + serverPort);

            networkManager.joinGame(
                    gameName,
                    playerName,
                    InetAddress.getByName(serverAddress),
                    serverPort,
                    isViewer
            );

            Thread.sleep(1000);

            MyConfig serverConfig = new MyConfig(40, 30, 1, 500);
            String gameMode = isViewer ? "viewer" : "join";

            GameView gameView = new GameView(stage, serverConfig, gameMode, playerName);
            gameView.setNetworkManager(networkManager);
            gameView.show();

        } catch (Exception e) {
            e.printStackTrace();
            showError("Error: " + e.getMessage());
        }
    }

    private VBox createGamesListPanel() {
        Label listTitle = new Label("НАЙДЕННЫЕ ИГРЫ");
        listTitle.setStyle("-fx-text-fill: #88aaff; -fx-font-weight: bold; -fx-font-size: 12px;");

        Label noGamesLabel = new Label("Игры не найдены. Нажмите 'Refresh List' для поиска.");
        noGamesLabel.setStyle("-fx-text-fill: #888; -fx-font-size: 11px; -fx-font-style: italic;");

        VBox gamesBox = new VBox(5, listTitle, noGamesLabel);
        gamesBox.setAlignment(Pos.CENTER_LEFT);
        gamesBox.setStyle("-fx-background-color: rgba(255,255,255,0.05); -fx-padding: 15px; -fx-background-radius: 8px;");
        gamesBox.setMinHeight(150);
        gamesBox.setMaxWidth(300);

        return gamesBox;
    }

    @Override
    public void onGameAnnounced(NetworkGame game) {
        System.out.println("[JoinGameView] Game announced callback: " + game.gameName +
                " at " + game.hostAddress.getHostAddress() + ":" + game.hostPort);

        Platform.runLater(() -> {
            boolean exists = false;
            for (NetworkGame existing : discoveredGames) {
                if (existing.gameName.equals(game.gameName) &&
                        existing.hostAddress.equals(game.hostAddress) &&
                        existing.hostPort == game.hostPort) {
                    exists = true;
                    break;
                }
            }

            if (!exists) {
                System.out.println("[JoinGameView] Adding new game: " + game.gameName);
                discoveredGames.add(game);
                updateGamesListPanel();
            }
        });
    }

    private void updateGamesListPanel() {
        gamesListPanel.getChildren().clear();

        Label listTitle = new Label("НАЙДЕННЫЕ ИГРЫ");
        listTitle.setStyle("-fx-text-fill: #88aaff; -fx-font-weight: bold; -fx-font-size: 12px;");
        gamesListPanel.getChildren().add(listTitle);

        if (discoveredGames.isEmpty()) {
            Label noGamesLabel = new Label("Игры не найдены. Нажмите 'Refresh List' для поиска.");
            noGamesLabel.setStyle("-fx-text-fill: #888; -fx-font-size: 11px; -fx-font-style: italic;");
            gamesListPanel.getChildren().add(noGamesLabel);
        } else {
            for (int i = 0; i < discoveredGames.size(); i++) {
                NetworkGame game = discoveredGames.get(i);
                Button gameBtn = createGameButton(game, i);
                gamesListPanel.getChildren().add(gameBtn);
            }
        }
    }

    private Button createGameButton(NetworkGame game, int index) {
        String info = game.toString();

        Button button = new Button(info);
        button.setStyle("-fx-background-color: #2a2a4a; -fx-text-fill: white; " +
                "-fx-font-size: 11px; -fx-padding: 5px; -fx-alignment: center-left; " +
                "-fx-min-width: 280px;");

        button.setOnAction(e -> {
            selectGame(game, index);
            for (int i = 0; i < gamesListPanel.getChildren().size(); i++) {
                if (i > 0) {
                    Button btn = (Button) gamesListPanel.getChildren().get(i);
                    if (i == index + 1) {
                        btn.setStyle("-fx-background-color: #00ccff; -fx-text-fill: white; " +
                                "-fx-font-size: 11px; -fx-padding: 5px; -fx-alignment: center-left; " +
                                "-fx-min-width: 280px;");
                    } else {
                        btn.setStyle("-fx-background-color: #2a2a4a; -fx-text-fill: white; " +
                                "-fx-font-size: 11px; -fx-padding: 5px; -fx-alignment: center-left; " +
                                "-fx-min-width: 280px;");
                    }
                }
            }
        });

        return button;
    }

    private void selectGame(NetworkGame game, int index) {
        selectedGame = game;
        System.out.println("Выбрана игра: " + game.gameName);
    }

    private void refreshGamesListAction() {
        System.out.println("[JoinGameView] Refreshing games list...");

        // Очищаем старый список
        discoveredGames.clear();
        updateGamesListPanel();

        try {
            networkManager.sendDiscoverMessage();
            Platform.runLater(() -> {
                Label searchingLabel = new Label("Searching for games on server...");
                searchingLabel.setStyle("-fx-text-fill: #00ccff; -fx-font-size: 12px; -fx-font-style: italic;");

                if (gamesListPanel.getChildren().size() > 1) {
                    gamesListPanel.getChildren().add(searchingLabel);
                }
            });

            new Thread(() -> {
                try {
                    Thread.sleep(2000);
                    Platform.runLater(() -> {
                        System.out.println("[JoinGameView] Search complete. Found: " +
                                discoveredGames.size() + " game(s)");
                        updateGamesListPanel();
                    });
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }).start();

        } catch (Exception e) {
            e.printStackTrace();
            showError("Search error: " + e.getMessage());
        }
    }

    private void joinSelectedGame() {
        if (selectedGame == null) {
            showError("Please select a game");
            return;
        }

        String playerName = nameField.getText().trim();
        if (playerName.isEmpty()) {
            showError("Enter your name");
            return;
        }

        try {
            MyConfig serverConfig = convertProtoConfig(selectedGame.announcement.getConfig());
            if (networkManager != null) {
                System.out.println("[JoinGameView] Reusing existing NetworkManager");
                networkManager.updateConfig(serverConfig);
            } else {
                System.out.println("[JoinGameView] Creating NEW NetworkManager");
                networkManager = new NetworkManager(serverConfig);
                networkManager.initialize();
            }

            boolean isViewer = viewerModeCheckBox.isSelected();
            networkManager.joinGame(selectedGame, playerName, isViewer);

            String gameMode = isViewer ? "viewer" : "join";
            GameView gameView = new GameView(stage, serverConfig, gameMode, playerName);
            gameView.setNetworkManager(networkManager);
            gameView.show();

        } catch (Exception e) {
            e.printStackTrace();
            showError("Join error: " + e.getMessage());
        }
    }

    private MyConfig convertProtoConfig(SnakesProto.GameConfig protoConfig) {
        System.out.println("[JoinGameView] Converting proto config...");

        MyConfig config = new MyConfig(
                protoConfig.getWidth(),
                protoConfig.getHeight(),
                protoConfig.getFoodStatic(),
                protoConfig.getStateDelayMs()
        );

        System.out.println("[JoinGameView] Converted to MyConfig:");
        System.out.println("[JoinGameView]   Width: " + config.getWidth());
        System.out.println("[JoinGameView]   Height: " + config.getHeight());
        System.out.println("[JoinGameView]   FoodStatic: " + config.getFoodStatic());
        System.out.println("[JoinGameView]   StateDelayMs: " + config.getStateDelayMs());

        return config;
    }

    private void showError(String message) {
        Platform.runLater(() -> {
            if (gamesListPanel != null) {
                Label errorLabel = new Label("Ошибка: " + message);
                errorLabel.setStyle("-fx-text-fill: #ff8888; -fx-font-size: 12px;");
                gamesListPanel.getChildren().add(errorLabel);

                new Thread(() -> {
                    try {
                        Thread.sleep(3000);
                        Platform.runLater(() -> {
                            if (gamesListPanel.getChildren().contains(errorLabel)) {
                                gamesListPanel.getChildren().remove(errorLabel);
                            }
                        });
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }).start();
            }
        });
    }

    private void backToOnlineMenu() {
        if (networkManager != null) {
            networkManager.exitGame();
        }
        new OnlineMenuView(stage, config).show();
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
}