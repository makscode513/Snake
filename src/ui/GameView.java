package ui;

import config.MyConfig;
import game.*;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import network.NetworkManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class GameView implements GameUpdateListener {
    private final Stage stage;
    private final MyConfig config;
    private String gameMode;
    private final String playerName;
    private NetworkManager networkManager;

    private GameCanvas gameCanvas;
    private GameEngine gameEngine;
    private Label scoreLabel;
    private Label foodLabel;
    private Label statusLabel;
    private Label lengthLabel;
    private Label roleLabel;
    private VBox playersListBox;

    private int localPlayerId = 1;
    private String localPlayerName;

    private volatile boolean isUpdatingUI = false;
    private static final int INFO_PANEL_WIDTH = 300;
    private static final int CONTROL_PANEL_HEIGHT = 70;

    public GameView(Stage stage, MyConfig config, String gameMode, String playerName) {
        this.stage = stage;
        this.config = config;
        this.gameMode = gameMode;
        this.playerName = playerName;
        this.localPlayerName = playerName;
    }

    public void show() {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #1a1a2e;");

        int[] windowSize = calculateWindowSize();
        int windowWidth = windowSize[0];
        int windowHeight = windowSize[1];

        gameCanvas = new GameCanvas(config);
        root.setCenter(gameCanvas);

        VBox infoPanel = createInfoPanel();
        root.setRight(infoPanel);

        HBox controlPanel = createControlPanel();
        root.setBottom(controlPanel);

        if ("solo".equals(gameMode)) {
            gameEngine = new GameEngine(config, gameCanvas, this, gameMode);
            gameCanvas.setGameState(gameEngine.getGameState());
            gameEngine.startGame();

            updateRoleLabel("NORMAL");
            setupKeyboardControls(root);

        } else if ("host".equals(gameMode)) {
            System.out.println("[UI] ===== HOST MODE INITIALIZATION =====");

            gameEngine = new GameEngine(config, gameCanvas, this, gameMode);
            gameEngine.setNetworkManager(networkManager);
            if (networkManager != null) {
                GameState hostGameState = networkManager.getGameStateSync().getLocalGameState();

                if (hostGameState != null) {
                    System.out.println("[UI] GameState from NetworkManager:");
                    System.out.println("[UI]   Players: " + hostGameState.getPlayers().size());
                    System.out.println("[UI]   Snakes: " + hostGameState.getGameField().getSnakes().size());

                    gameEngine.setGameState(hostGameState);
                    gameCanvas.setGameState(hostGameState);

                    Platform.runLater(() -> {
                        gameCanvas.render();
                        System.out.println("[UI] Initial canvas render for HOST");
                    });

                    System.out.println("[UI] ✓ HOST GameState synchronized");
                } else {
                    System.err.println("[UI] ERROR: GameState is NULL in NetworkManager!");
                    gameCanvas.setGameState(gameEngine.getGameState());
                }
            } else {
                System.err.println("[UI] ERROR: NetworkManager is NULL!");
                gameCanvas.setGameState(gameEngine.getGameState());
            }

            gameEngine.startGame();

            updateRoleLabel("MASTER");
            setupKeyboardControls(root);

            System.out.println("[UI] ===== HOST MODE INITIALIZATION COMPLETE =====");

        } else if ("join".equals(gameMode)) {
            gameEngine = new GameEngine(config, gameCanvas, this, gameMode);
            gameEngine.setNetworkManager(networkManager);

            GameState initialState = new GameState(config);
            gameCanvas.setGameState(initialState);
            gameEngine.updateFromNetwork(initialState);
            statusLabel.setText("Status: Connecting...");
            statusLabel.setStyle("-fx-text-fill: #ffff88;");

            updateRoleLabel("CONNECTING...");
            setupKeyboardControls(root);

        } else if ("viewer".equals(gameMode)) {
            gameEngine = new GameEngine(config, gameCanvas, this, gameMode);
            GameState initialState = new GameState(config);
            gameCanvas.setGameState(initialState);
            updateRoleLabel("VIEWER");
        }

        Scene scene = new Scene(root, windowWidth, windowHeight);
        stage.setTitle("Snake - " + getGameTitle());
        stage.setScene(scene);
        stage.setMinWidth(700);
        stage.setMinHeight(400);
        stage.centerOnScreen();
        stage.show();
    }


    public void setNetworkManager(NetworkManager networkManager) {
        this.networkManager = networkManager;
        if (networkManager != null) {
            networkManager.setGameUpdateListener(this);
        }
    }

    @Override
    public void onDirectionChanged(Direction direction) {
        System.out.println("[UI] onDirectionChanged: " + direction + ", mode=" + gameMode +
                ", localPlayerId=" + localPlayerId);

        if (gameEngine != null && !"viewer".equals(gameMode)) {
            if ("solo".equals(gameMode) || "host".equals(gameMode)) {
                System.out.println("[UI] Локальное управление для " + gameMode);
                gameEngine.changeDirection(direction);
            } else if ("join".equals(gameMode)) {
                if (networkManager != null && localPlayerId > 0) {
                    System.out.println("[UI] Отправка STEER команды по сети: " + direction +
                            ", localPlayerId=" + localPlayerId);
                    networkManager.onDirectionChanged(direction);
                } else {
                    System.out.println("[UI] ОШИБКА: Не готово к отправке - " +
                            "networkManager=" + (networkManager != null) +
                            ", localPlayerId=" + localPlayerId);
                }
            }
        }
    }

    @Override
    public void onGameStateUpdated(GameState gameState) {
        Platform.runLater(() -> {
            processGameStateUpdate(gameState);
        });
    }

    private void processGameStateUpdate(GameState gameState) {
        if (gameState == null) return;
        if (isUpdatingUI) {
            System.out.println("[UI] Skipping UI update - already updating");
            return;
        }

        isUpdatingUI = true;
        try {
            if ("join".equals(gameMode) && localPlayerId <= 0) {
                System.out.println("[UI] JOIN mode - инициализируем localPlayerId");
                determineLocalPlayerRole(gameState);

                if (localPlayerId > 0) {
                    System.out.println("[UI] ✓ localPlayerId установлен: " + localPlayerId);
                } else {
                    System.out.println("[UI] ✗ ОШИБКА: localPlayerId все еще не установлен!");
                }
            }

            updateUI(gameState);

            updatePlayersList(gameState);
            if ("join".equals(gameMode) && gameEngine != null) {
                System.out.println("[UI] JOIN mode - updating GameEngine from network");
                gameEngine.updateFromNetwork(gameState);
            }

            if ("join".equals(gameMode) || "viewer".equals(gameMode)) {
                if (gameCanvas != null) {
                    gameCanvas.setGameState(gameState);
                    gameCanvas.render();
                }
            }

        } finally {
            isUpdatingUI = false;
        }
    }

    @Override
    public void onGamePaused(boolean paused) {
        if ("solo".equals(gameMode)) {
            Platform.runLater(() -> {
                updatePauseStatus(paused);
            });
        }
    }

    @Override
    public void onGameEnded() {
        Platform.runLater(() -> {
            updateGameOverStatus();
        });
    }

    private void updateUI(GameState gameState) {
        if (gameState != null && !gameState.getPlayers().isEmpty()) {
            GamePlayer localPlayer = findLocalPlayer(gameState);

            if (localPlayer != null) {
                int score = localPlayer.getScore();
                scoreLabel.setText("Score: " + score);
                foodLabel.setText("Apples: " + score);

                if (localPlayer.getSnake() != null) {
                    int length = localPlayer.getSnake().getLength();
                    lengthLabel.setText("Length: " + length);
                } else {
                    lengthLabel.setText("Length: N/A");
                }

                if (localPlayer.getSnake() != null && !localPlayer.getSnake().isAlive()) {
                    statusLabel.setText("Status: DEAD");
                    statusLabel.setStyle("-fx-text-fill: #ff0000;");
                } else if ("viewer".equals(gameMode)) {
                    statusLabel.setText("Status: Spectating");
                    statusLabel.setStyle("-fx-text-fill: #888888;");
                } else if (!"solo".equals(gameMode)) {
                    String roleText = "host".equals(gameMode) ? "MASTER" : "Playing";
                    statusLabel.setText("Status: " + roleText);
                    statusLabel.setStyle("-fx-text-fill: #88ff88;");
                }
            } else {
                if ("viewer".equals(gameMode)) {
                    int totalPlayers = gameState.getPlayers().size();
                    int alivePlayers = (int) gameState.getPlayers().stream()
                            .filter(p -> p.getSnake() != null && p.getSnake().isAlive())
                            .count();

                    scoreLabel.setText("Players: " + totalPlayers);
                    foodLabel.setText("Alive: " + alivePlayers);
                    lengthLabel.setText("Spectating");
                    statusLabel.setText("Status: Viewer");
                    statusLabel.setStyle("-fx-text-fill: #888888;");
                } else {
                    System.out.println("[UI] WARNING: Local player not found, showing zeros");
                    scoreLabel.setText("Score: 0");
                    foodLabel.setText("Apples: 0");
                    lengthLabel.setText("Length: 0");
                    statusLabel.setText("Status: Syncing...");
                    statusLabel.setStyle("-fx-text-fill: #ffff88;");
                }
            }
        } else {
            scoreLabel.setText("Score: 0");
            foodLabel.setText("Apples: 0");
            lengthLabel.setText("Length: 0");
            statusLabel.setText("Status: Waiting...");
            statusLabel.setStyle("-fx-text-fill: #888888;");
        }
    }


    private void updatePlayersList(GameState gameState) {
        if (playersListBox == null || gameState == null) return;

        playersListBox.getChildren().clear();

        List<GamePlayer> players = gameState.getPlayers();

        if (players.isEmpty()) {
            Label noPlayersLabel = new Label("No players connected");
            noPlayersLabel.setStyle("-fx-text-fill: #888888; -fx-font-size: 12px;");
            playersListBox.getChildren().add(noPlayersLabel);
            return;
        }

        List<GamePlayer> visiblePlayers = new ArrayList<>();
        for (GamePlayer player : players) {
            if (player.getSnake() != null && player.getSnake().isAlive()) {
                visiblePlayers.add(player);
            }
        }

        if (visiblePlayers.isEmpty()) {
            Label noPlayersLabel = new Label("No active players");
            noPlayersLabel.setStyle("-fx-text-fill: #888888; -fx-font-size: 12px;");
            playersListBox.getChildren().add(noPlayersLabel);
            return;
        }

        visiblePlayers.sort(Comparator.comparingInt(GamePlayer::getScore).reversed());

        HBox header = createPlayersListHeader();
        playersListBox.getChildren().add(header);

        for (int i = 0; i < visiblePlayers.size(); i++) {
            GamePlayer player = visiblePlayers.get(i);
            HBox playerEntry = createPlayerEntry(player, i + 1);
            playersListBox.getChildren().add(playerEntry);
        }
    }

    private HBox createPlayersListHeader() {
        HBox header = new HBox(10);
        header.setStyle("-fx-padding: 5px 0; -fx-border-color: #2a3a5a; -fx-border-width: 0 0 1 0;");

        Label rankHeader = new Label("#");
        rankHeader.setStyle("-fx-text-fill: #cccccc; -fx-font-weight: bold; -fx-min-width: 25px;");

        Label nameHeader = new Label("Name");
        nameHeader.setStyle("-fx-text-fill: #cccccc; -fx-font-weight: bold; -fx-min-width: 80px;");

        Label scoreHeader = new Label("Score");
        scoreHeader.setStyle("-fx-text-fill: #cccccc; -fx-font-weight: bold; -fx-min-width: 50px;");

        Label roleHeader = new Label("Role");
        roleHeader.setStyle("-fx-text-fill: #cccccc; -fx-font-weight: bold; -fx-min-width: 70px;");

        Label statusHeader = new Label("Status");
        statusHeader.setStyle("-fx-text-fill: #cccccc; -fx-font-weight: bold; -fx-min-width: 50px;");

        header.getChildren().addAll(rankHeader, nameHeader, scoreHeader, roleHeader, statusHeader);
        return header;
    }

    private HBox createPlayerEntry(GamePlayer player, int rank) {
        HBox entry = new HBox(10);
        entry.setStyle("-fx-padding: 5px 0;");

        Label rankLabel = new Label(rank + ".");
        rankLabel.setStyle("-fx-text-fill: " + getRankColor(rank) + "; -fx-font-weight: bold; -fx-min-width: 25px;");

        String playerDisplayName = player.getName() != null ? player.getName() : "Player " + player.getId();
        if (playerDisplayName.length() > 12) {
            playerDisplayName = playerDisplayName.substring(0, 10) + "...";
        }
        Label nameLabel = new Label(playerDisplayName);
        nameLabel.setStyle("-fx-text-fill: " + getPlayerColor(player) + "; -fx-font-weight: bold;");
        nameLabel.setMinWidth(80);

        Label scoreLabel = new Label(String.valueOf(player.getScore()));
        scoreLabel.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-min-width: 50px;");

        String roleStr = getRoleDisplayString(player);
        Label roleLabel = new Label(roleStr);
        roleLabel.setStyle("-fx-text-fill: " + getRoleColor(player) + "; -fx-font-size: 11px; -fx-min-width: 70px;");

        String statusStr = getPlayerStatus(player);
        Label statusLabel = new Label(statusStr);
        statusLabel.setStyle("-fx-text-fill: " + getStatusColor(player) + "; -fx-font-weight: bold; -fx-min-width: 50px;");

        boolean isLocalPlayer = isLocalPlayer(player);
        if (isLocalPlayer) {
            entry.setStyle("-fx-padding: 5px; -fx-background-color: #2a3a5a; -fx-background-radius: 3px;");
        }

        entry.getChildren().addAll(rankLabel, nameLabel, scoreLabel, roleLabel, statusLabel);
        return entry;
    }

    private String getPlayerStatus(GamePlayer player) {
        if (player.getRole() == GamePlayer.NodeRole.VIEWER && player.getSnake() == null) {
            return "WATCHING";
        }

        if (player.getSnake() == null) {
            return "NO SNAKE";
        }

        if (player.getSnake().getState() == Snake.SnakeState.ZOMBIE) {
            return "ZOMBIE";
        }

        return player.getSnake().isAlive() ? "ALIVE" : "DEAD";
    }

    public void promoteToHost() {
        System.out.println("[UI] ===== PROMOTING TO HOST =====");
        System.out.println("[UI] Old mode: " + gameMode);
        System.out.println("[UI] Current localPlayerId: " + localPlayerId);

        if (gameEngine != null && gameEngine.getGameState() != null) {
            GameState state = gameEngine.getGameState();
            GamePlayer localPlayer = state.getPlayerById(localPlayerId);

            if (localPlayer != null) {
                System.out.println("[UI] Local player found in state: " +
                        localPlayer.getName() + " (ID: " + localPlayerId + ")");
                System.out.println("[UI]   Snake: " + (localPlayer.getSnake() != null ? "exists" : "NULL"));
                System.out.println("[UI]   Role: " + localPlayer.getRole());
            } else {
                System.out.println("[UI] ERROR: Local player NOT FOUND in state!");
                System.out.println("[UI] Available players:");
                for (GamePlayer p : state.getPlayers()) {
                    System.out.println("[UI]   - ID: " + p.getId() + ", Name: " + p.getName() +
                            ", Role: " + p.getRole());
                }
            }
        }

        this.gameMode = "host";
        if (gameEngine != null) {
            gameEngine.promoteToHost();
            System.out.println("[UI] GameEngine promoted to HOST");
        }

        Platform.runLater(() -> {
            updateRoleLabel("MASTER");
            if (statusLabel != null) {
                statusLabel.setText("Status: Now MASTER");
                statusLabel.setStyle("-fx-text-fill: #ffaa00;");
            }
        });

        System.out.println("[UI] New mode: " + gameMode);
        System.out.println("[UI] localPlayerId remains: " + localPlayerId);
        System.out.println("[UI] ===== PROMOTION COMPLETE =====");
    }


    private String getStatusColor(GamePlayer player) {
        if (player.getRole() == GamePlayer.NodeRole.VIEWER && player.getSnake() == null) {
            return "#888888";
        }

        if (player.getSnake() == null) {
            return "#888888";
        }

        if (player.getSnake().getState() == Snake.SnakeState.ZOMBIE) {
            return "#ffaa00";
        }

        return player.getSnake().isAlive() ? "#00ff00" : "#ff0000";
    }


    private String getRoleDisplayString(GamePlayer player) {
        GamePlayer.NodeRole role = player.getRole();
        if (role == null) {
            return "NONE";
        }

        switch (role) {
            case MASTER:
                return "MASTER";
            case DEPUTY:
                return "DEPUTY";
            case NORMAL:
                return "NORMAL";
            case VIEWER:
                return "VIEWER";
            default:
                return "UNKNOWN";
        }
    }

    private boolean isLocalPlayer(GamePlayer player) {
        if (localPlayerName != null && localPlayerName.equals(player.getName())) {
            return true;
        }

        if (localPlayerId > 0 && player.getId() == localPlayerId) {
            return true;
        }

        if (("solo".equals(gameMode) || "host".equals(gameMode)) &&
                player.getId() == 1) {
            return true;
        }

        return false;
    }

    private String getRankColor(int rank) {
        switch (rank) {
            case 1: return "#ffd700";
            case 2: return "#c0c0c0";
            case 3: return "#cd7f32";
            default: return "#cccccc";
        }
    }

    private String getPlayerColor(GamePlayer player) {
        int playerId = player.getId();
        switch (playerId % 8) {
            case 0: return "#ff8888"; // Красный
            case 1: return "#88ff88"; // Зеленый
            case 2: return "#8888ff"; // Синий
            case 3: return "#ffff88"; // Желтый
            case 4: return "#ff88ff"; // Розовый
            case 5: return "#88ffff"; // Голубой
            case 6: return "#ffaa88"; // Оранжевый
            case 7: return "#aa88ff"; // Фиолетовый
            default: return "#ffffff";
        }
    }

    private String getRoleColor(GamePlayer player) {
        GamePlayer.NodeRole role = player.getRole();
        if (role == null) return "#888888";

        switch (role) {
            case MASTER: return "#ffaa00"; // Оранжевый
            case DEPUTY: return "#00aaff"; // Синий
            case NORMAL: return "#00ff88"; // Зеленый
            case VIEWER: return "#888888"; // Серый
            default: return "#888888";
        }
    }

    private void determineLocalPlayerRole(GameState gameState) {
        if (gameState == null || gameState.getPlayers().isEmpty()) {
            System.out.println("[UI] ERROR: Empty state");
            return;
        }

        System.out.println("[UI] ===== Determining local player role =====");
        System.out.println("[UI] localPlayerName: " + localPlayerName);
        System.out.println("[UI] current localPlayerId: " + localPlayerId);
        System.out.println("[UI] gameMode: " + gameMode);
        System.out.println("[UI] Players: " + gameState.getPlayers().size());

        for (GamePlayer player : gameState.getPlayers()) {
            System.out.println("[UI]   Player: ID=" + player.getId() +
                    ", Name=" + player.getName() +
                    ", Role=" + player.getRole() +
                    ", HasSnake=" + (player.getSnake() != null));
        }

        if (localPlayerName != null && !localPlayerName.isEmpty()) {
            for (GamePlayer player : gameState.getPlayers()) {
                if (localPlayerName.equals(player.getName())) {
                    localPlayerId = player.getId();

                    if (networkManager != null) {
                        networkManager.setPlayerId(localPlayerId);
                    }

                    GamePlayer.NodeRole playerRole = player.getRole();
                    String roleStr = getRoleDisplayString(player);
                    updateRoleLabel(roleStr);

                    System.out.println("[UI] Found by name: ID=" + localPlayerId +
                            ", Name=" + player.getName() +
                            ", Role=" + playerRole + " (" + roleStr + ")" +
                            ", HasSnake=" + (player.getSnake() != null));
                    return;
                }
            }
            System.out.println("[UI] Player '" + localPlayerName + "' not found");
        }

        if (localPlayerId > 0) {
            for (GamePlayer player : gameState.getPlayers()) {
                if (player.getId() == localPlayerId) {
                    String roleStr = getRoleDisplayString(player);
                    updateRoleLabel(roleStr);

                    System.out.println("[UI] Found by ID: " + localPlayerId +
                            ", Role=" + player.getRole() + " (" + roleStr + ")");
                    return;
                }
            }
            System.out.println("[UI] Player with ID " + localPlayerId + " not found");
            localPlayerId = 0;
        }

        System.out.println("[UI] CRITICAL ERROR: localPlayerId not set!");
    }

    private GamePlayer findLocalPlayer(GameState gameState) {
        if (gameState == null || gameState.getPlayers().isEmpty()) {
            System.out.println("[UI] findLocalPlayer: empty state");
            return null;
        }

        System.out.println("[UI] ===== Finding local player =====");
        System.out.println("[UI] localPlayerId: " + localPlayerId);
        System.out.println("[UI] localPlayerName: " + localPlayerName);
        System.out.println("[UI] gameMode: " + gameMode);
        System.out.println("[UI] Players in state: " + gameState.getPlayers().size());

        if (localPlayerId > 0) {
            for (GamePlayer player : gameState.getPlayers()) {
                if (player.getId() == localPlayerId) {
                    System.out.println("[UI] Found by ID: " + player.getName() +
                            " (ID: " + localPlayerId + ")");
                    System.out.println("[UI]   Role: " + player.getRole());
                    System.out.println("[UI]   Snake: " +
                            (player.getSnake() != null ? "alive=" + player.getSnake().isAlive() : "NULL"));
                    return player;
                }
            }
            System.out.println("[UI] Player with ID " + localPlayerId + " not found!");
        }

        if (localPlayerName != null && !localPlayerName.isEmpty()) {
            for (GamePlayer player : gameState.getPlayers()) {
                if (localPlayerName.equals(player.getName())) {
                    System.out.println("[UI] Found by name: " + localPlayerName +
                            " (ID: " + player.getId() + ")");
                    localPlayerId = player.getId();
                    return player;
                }
            }
            System.out.println("[UI] Player '" + localPlayerName + "' not found!");
        }

        if ("host".equals(gameMode) || "solo".equals(gameMode)) {
            for (GamePlayer player : gameState.getPlayers()) {
                if (player.getRole() == GamePlayer.NodeRole.MASTER) {
                    System.out.println("[UI] Found MASTER for HOST mode: " +
                            player.getName() + " (ID: " + player.getId() + ")");
                    localPlayerId = player.getId();
                    localPlayerName = player.getName();
                    return player;
                }
            }
        }

        System.out.println("[UI] Local player NOT FOUND! Available players:");
        for (GamePlayer p : gameState.getPlayers()) {
            System.out.println("[UI]   - ID: " + p.getId() +
                    ", Name: " + p.getName() +
                    ", Role: " + p.getRole() +
                    ", Snake: " + (p.getSnake() != null ? "alive=" + p.getSnake().isAlive() : "NULL"));
        }

        return null;
    }


    private void updateRoleLabel(String role) {
        if (roleLabel != null) {
            roleLabel.setText("Your Role: " + role);

            String color;
            switch (role.toUpperCase()) {
                case "MASTER":
                    color = "#ffaa00"; // Оранжевый
                    break;
                case "DEPUTY":
                    color = "#00aaff"; // Синий
                    break;
                case "NORMAL":
                    color = "#00ff88"; // Зеленый
                    break;
                case "VIEWER":
                    color = "#888888"; // Серый
                    break;
                case "CONNECTING...":
                    color = "#ffff88"; // Желтый
                    break;
                default:
                    color = "#ff8888"; // Красный
            }
            roleLabel.setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold; -fx-font-size: 14px;");
        }
    }

    private void updatePauseStatus(boolean paused) {
        if ("solo".equals(gameMode)) {
            if (paused) {
                statusLabel.setText("Status: PAUSED");
                statusLabel.setStyle("-fx-text-fill: #ffff88;");
            } else {
                statusLabel.setText("Status: Playing");
                statusLabel.setStyle("-fx-text-fill: #88ff88;");
            }
        }
    }

    private void updateGameOverStatus() {
        statusLabel.setText("Status: GAME OVER");
        statusLabel.setStyle("-fx-text-fill: #ff8888;");
    }

    private HBox createControlPanel() {
        HBox controlPanel = new HBox(10);
        controlPanel.setStyle("-fx-background-color: #0f3460; -fx-padding: 10px; -fx-alignment: center;");
        controlPanel.setPrefHeight(CONTROL_PANEL_HEIGHT);

        if ("solo".equals(gameMode)) {
            Button pauseBtn = createControlButton("PAUSE", "#ffaa00");
            Button restartBtn = createControlButton("RESTART", "#00ccff");
            Button menuBtn = createControlButton("MAIN MENU", "#ff4444");

            pauseBtn.setOnAction(e -> togglePause());
            restartBtn.setOnAction(e -> restartGame());
            menuBtn.setOnAction(e -> returnToMainMenu());

            controlPanel.getChildren().addAll(pauseBtn, restartBtn, menuBtn);
        } else {
            Button menuBtn = createControlButton("EXIT TO MENU", "#ff4444");
            menuBtn.setOnAction(e -> returnToMainMenu());

            controlPanel.getChildren().add(menuBtn);
        }

        return controlPanel;
    }

    public void onJoinAcknowledged(int playerId, String playerName) {
        System.out.println("[UI] ========== JOIN ACKNOWLEDGED ==========");
        System.out.println("[UI] Received playerId: " + playerId);
        System.out.println("[UI] Received playerName: " + playerName);

        localPlayerId = playerId;
        if (playerName != null && !playerName.isEmpty()) {
            localPlayerName = playerName;
        }

        if (gameEngine != null) {
            gameEngine.setLocalPlayerId(playerId);
            System.out.println("[UI] Set localPlayerId in GameEngine: " + playerId);
        } else {
            System.out.println("[UI] WARNING: GameEngine is NULL!");
        }

        if (networkManager != null) {
            networkManager.setPlayerId(playerId);
        } else {
            System.out.println("[UI] WARNING: NetworkManager is NULL!");
        }

        Platform.runLater(() -> {
            System.out.println("[UI] Updating UI elements on FX thread");

            if (statusLabel != null) {
                statusLabel.setText("Status: Connected (waiting for first update)");
                statusLabel.setStyle("-fx-text-fill: #88ff88;");
                System.out.println("[UI] ✓ Status label updated");
            } else {
                System.out.println("[UI] ✗ WARNING: statusLabel is NULL!");
            }
        });

        System.out.println("[UI] Ready to receive input!");
        System.out.println("[UI] localPlayerId: " + localPlayerId);
        System.out.println("[UI] localPlayerName: " + localPlayerName);
        System.out.println("[UI] ========== JOIN ACKNOWLEDGED END ==========");
    }

    private void setupKeyboardControls(BorderPane root) {
        if ("viewer".equals(gameMode)) {
            System.out.println("[CONTROLS] Viewer mode - keyboard controls disabled");
            return;
        }

        System.out.println("[CONTROLS] ===== Настройка управления =====");
        System.out.println("[CONTROLS] Mode: " + gameMode);
        System.out.println("[CONTROLS] Local player name: " + localPlayerName);
        System.out.println("[CONTROLS] Local player ID: " + localPlayerId);

        root.setOnKeyPressed(event -> {
            Direction direction = null;

            switch (event.getCode()) {
                case W:
                case UP:
                    direction = Direction.UP;
                    break;
                case S:
                case DOWN:
                    direction = Direction.DOWN;
                    break;
                case A:
                case LEFT:
                    direction = Direction.LEFT;
                    break;
                case D:
                case RIGHT:
                    direction = Direction.RIGHT;
                    break;
                case P:
                case SPACE:
                    togglePause();
                    return;
                case R:
                    if (event.isControlDown()) {
                        restartGame();
                        return;
                    }
                    break;
                case ESCAPE:
                    if (!gameEngine.isPaused()) {
                        togglePause();
                    } else {
                        gameEngine.setPaused(false);
                    }
                    return;
                default:
                    return;
            }

            if (direction != null) {
                System.out.println("[CONTROLS] Key pressed: " + event.getCode() +
                        " -> Direction: " + direction +
                        " (localPlayerId=" + localPlayerId + ")");
                onDirectionChanged(direction);
            }
        });

        root.setFocusTraversable(true);
        root.requestFocus();

        System.out.println("[CONTROLS] Keyboard controls setup complete");
    }

    private void togglePause() {
        if ("solo".equals(gameMode) && gameEngine != null) {
            boolean wasPaused = gameEngine.isPaused();
            gameEngine.setPaused(!wasPaused);

            if (!wasPaused) {
                showPauseMenu();
            }
        }
    }

    private void showPauseMenu() {
        if ("solo".equals(gameMode)) {
            if (gameEngine != null) {
                gameEngine.setPaused(true);
            }
            new PauseMenuView(stage, this).show();
        }
    }

    private void restartGame() {
        if ("solo".equals(gameMode) && gameEngine != null) {
            gameEngine.restartGame();
        }
    }

    private void returnToMainMenu() {
        System.out.println("[UI] Returning to main menu...");

        if (gameEngine != null) {
            System.out.println("[UI] Stopping GameEngine...");
            gameEngine.stopGame();
            gameEngine = null;
        }

        if (networkManager != null) {
            System.out.println("[UI] Stopping NetworkManager...");
            networkManager.exitGame();
            networkManager = null;
        }

        System.out.println("[UI] Showing main menu...");
        new MenuView(stage, config).show();
    }

    private Button createControlButton(String text, String color) {
        Button button = new Button(text);
        String style = String.format(
                "-fx-background-color: %s; -fx-text-fill: white; -fx-font-weight: bold; " +
                        "-fx-padding: 8px 15px; -fx-background-radius: 5px; -fx-cursor: hand;", color);
        button.setStyle(style);
        return button;
    }

    private int[] calculateWindowSize() {
        int cellSize = 20;
        int borderWidth = 4;

        int canvasWidth = config.getWidth() * cellSize + (borderWidth * 2);
        int canvasHeight = config.getHeight() * cellSize + (borderWidth * 2);

        int maxCanvasWidth = 1200;
        int maxCanvasHeight = 800;
        int minCanvasWidth = 400;
        int minCanvasHeight = 300;

        canvasWidth = Math.min(Math.max(canvasWidth, minCanvasWidth), maxCanvasWidth);
        canvasHeight = Math.min(Math.max(canvasHeight, minCanvasHeight), maxCanvasHeight);

        int windowWidth = canvasWidth + INFO_PANEL_WIDTH + 20;
        int windowHeight = canvasHeight + CONTROL_PANEL_HEIGHT + 40;

        windowWidth = Math.max(windowWidth, 700);
        windowHeight = Math.max(windowHeight, 400);

        return new int[]{windowWidth, windowHeight};
    }

    private String getGameTitle() {
        switch (gameMode) {
            case "solo": return "Solo Game";
            case "host": return "Host Game";
            case "join": return "Multiplayer";
            case "viewer": return "Spectator";
            default: return "Snake";
        }
    }

    private VBox createInfoPanel() {
        VBox infoPanel = new VBox(10);
        infoPanel.setStyle("-fx-background-color: #16213e; -fx-padding: 15px; -fx-min-width: " + INFO_PANEL_WIDTH + "px;");

        Label title = new Label("SNAKE GAME");
        title.setStyle("-fx-text-fill: #00ff88; -fx-font-size: 18px; -fx-font-weight: bold;");

        Label modeLabel = new Label("Mode: " + gameMode.toUpperCase());
        modeLabel.setStyle("-fx-text-fill: #88aaff; -fx-font-size: 14px;");

        roleLabel = new Label("Your Role: " + getDefaultRole());
        updateRoleLabel(getDefaultRole());

        VBox playerStats = new VBox(5);
        playerStats.setStyle("-fx-padding: 10 0 10 0; -fx-background-color: #1a2a4a; -fx-background-radius: 5px; -fx-padding: 10px;");

        Label playerNameLabel = new Label("Player: " + (localPlayerName != null ? localPlayerName : "Unknown"));
        playerNameLabel.setStyle("-fx-text-fill: #ffaa00; -fx-font-weight: bold; -fx-font-size: 14px;");

        scoreLabel = new Label("Score: 0");
        scoreLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");

        foodLabel = new Label("Apples: 0");
        foodLabel.setStyle("-fx-text-fill: #ff8888; -fx-font-size: 13px;");

        lengthLabel = new Label("Length: 3");
        lengthLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 13px;");

        statusLabel = new Label("Status: " + ("solo".equals(gameMode) ? "Playing" : "Connecting..."));
        statusLabel.setStyle("-fx-text-fill: " + ("solo".equals(gameMode) ? "#88ff88" : "#ffff88") + "; -fx-font-size: 13px;");

        playerStats.getChildren().addAll(playerNameLabel, scoreLabel, foodLabel, lengthLabel, statusLabel);

        Label playersTitle = new Label("PLAYERS LIST");
        playersTitle.setStyle("-fx-text-fill: #00ff88; -fx-font-weight: bold; -fx-font-size: 16px; -fx-padding: 5 0 5 0;");

        playersListBox = new VBox(2);
        playersListBox.setStyle("-fx-padding: 5px;");

        ScrollPane playersScrollPane = new ScrollPane(playersListBox);
        playersScrollPane.setStyle("-fx-background: transparent; -fx-background-color: transparent; -fx-border-color: #2a3a5a; -fx-border-radius: 3px;");
        playersScrollPane.setFitToWidth(true);
        playersScrollPane.setPrefHeight(250);
        playersScrollPane.setMaxHeight(300);

        Label initialPlayersLabel = new Label("Waiting for players...");
        initialPlayersLabel.setStyle("-fx-text-fill: #888888; -fx-font-size: 12px; -fx-padding: 20px; -fx-alignment: center;");
        playersListBox.getChildren().add(initialPlayersLabel);

        VBox fieldInfoBox = new VBox(3);
        fieldInfoBox.setStyle("-fx-padding: 10 0 0 0;");

        Label fieldInfo = new Label("Field: " + config.getWidth() + "x" + config.getHeight());
        fieldInfo.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 12px;");

        Label speedInfo = new Label("Speed: " + config.getStateDelayMs() + "ms");
        speedInfo.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 12px;");

        fieldInfoBox.getChildren().addAll(fieldInfo, speedInfo);

        infoPanel.getChildren().addAll(
                title, modeLabel, roleLabel, playerStats,
                playersTitle, playersScrollPane, fieldInfoBox
        );

        return infoPanel;
    }

    private String getDefaultRole() {
        switch (gameMode) {
            case "solo": return "NORMAL";
            case "host": return "MASTER";
            case "join": return "CONNECTING...";
            case "viewer": return "VIEWER";
            default: return "UNKNOWN";
        }
    }

    public void resumeGame() {
        if ("solo".equals(gameMode) && gameEngine != null) {
            gameEngine.setPaused(false);
        }
    }

    public void restartGameFromPause() {
        restartGame();
    }

    public void returnToMainMenuFromPause() {
        returnToMainMenu();
    }

    public void setLocalPlayerId(int playerId) {
        System.out.println("[UI] ===== setLocalPlayerId =====");
        System.out.println("[UI] Old localPlayerId: " + this.localPlayerId);
        System.out.println("[UI] New localPlayerId: " + playerId);

        this.localPlayerId = playerId;
        if (gameEngine != null) {
            gameEngine.setLocalPlayerId(playerId);
            System.out.println("[UI] Updated localPlayerId in GameEngine");
        }

        System.out.println("[UI] ===== setLocalPlayerId COMPLETE =====");
    }
}