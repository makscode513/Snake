package game;

import config.MyConfig;
import ui.GameCanvas;
import javafx.application.Platform;
import network.NetworkManager;

public class GameEngine {
    private GameState gameState;
    private GameCanvas gameCanvas;
    private GameUpdateListener updateListener;
    private String gameMode;

    private volatile boolean paused = false;
    private volatile boolean running = false;

    private NetworkManager networkManager;
    private boolean isNetworkGame = false;
    private int localPlayerId = 1;
    private Thread gameLogicThread;

    private final Object pauseLock = new Object();

    public GameEngine(MyConfig config, GameCanvas gameCanvas,
                      GameUpdateListener updateListener, String gameMode) {
        this.gameState = new GameState(config);
        this.gameCanvas = gameCanvas;
        this.updateListener = updateListener;
        this.gameMode = gameMode;

        System.out.println("GameEngine создан. Режим: " + gameMode);
    }

    public void setLocalPlayerId(int playerId) {
        this.localPlayerId = playerId;
        System.out.println("[GameEngine] setLocalPlayerId: " + playerId);
    }

    private void setupLocalPlayer() {
        if (isNetworkGame) {
            System.out.println("[GameEngine] setupLocalPlayer skipped: network game mode");
            return;
        }

        if (gameState != null && !gameState.getPlayers().isEmpty()) {
            System.out.println("[GameEngine] setupLocalPlayer skipped: players already exist (" +
                    gameState.getPlayers().size() + ")");
            return;
        }

        Coordinate spawnPos = gameState.getGameField().findSpawnPosition();
        if (spawnPos == null) {
            spawnPos = new Coordinate(
                    gameState.getGameField().getConfig().getWidth() / 2,
                    gameState.getGameField().getConfig().getHeight() / 2
            );
        }

        Snake playerSnake = new Snake(1, spawnPos, Direction.RIGHT);
        String playerName = "Player";
        GamePlayer player = new GamePlayer(playerName, 1,
                GamePlayer.NodeRole.NORMAL, GamePlayer.PlayerType.HUMAN);
        player.setSnake(playerSnake);

        gameState.addPlayer(player);
        System.out.println("[GameEngine] Local player created for SOLO mode");
    }


    public void setNetworkManager(NetworkManager networkManager) {
        this.networkManager = networkManager;
        this.isNetworkGame = (networkManager != null);
    }

    public void startGame() {
        System.out.println("Game tick running in thread: " +
                Thread.currentThread().getName() +
                " (ID: " + Thread.currentThread().getId() + ")");

        if (running) {
            System.out.println("Игра уже запущена");
            return;
        }

        System.out.println("Запуск игровой логики...");
        System.out.println("Network game: " + isNetworkGame);
        System.out.println("Game mode: " + gameMode);

        running = true;
        paused = false;

        setupLocalPlayer();

        if (isNetworkGame && "host".equals(gameMode)) {
            System.out.println("Host mode - starting UI render loop");
            startGameLoop();

        } else if (isNetworkGame && "join".equals(gameMode)) {
            System.out.println("Network client mode - waiting for state updates from MASTER");
            Platform.runLater(() -> {
                if (gameCanvas != null) {
                    gameCanvas.render();
                }
            });

        } else {
            startGameLoop();
        }
    }

    private void startGameLoop() {
        gameLogicThread = new Thread(this::gameLoop, "Game-Logic-Thread");
        gameLogicThread.setDaemon(true);
        gameLogicThread.start();
    }

    private void gameLoop() {
        System.out.println("Игровой цикл запущен в потоке: " +
                Thread.currentThread().getName());

        long targetFrameTime = gameState.getGameField().getConfig().getStateDelayMs();

        while (running) {
            if (paused) {
                waitWhilePaused();
                if (!running) break;
            }

            long frameStart = System.currentTimeMillis();

            gameTick();

            long frameTime = System.currentTimeMillis() - frameStart;
            long sleepTime = targetFrameTime - frameTime;

            if (sleepTime > 0) {
                try {
                    Thread.sleep(sleepTime);
                } catch (InterruptedException e) {
                    if (!running) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        System.out.println("Игровой цикл завершен");
    }

    private void gameTick() {
        try {
            if (isNetworkGame) {
                if ("join".equals(gameMode)) {
                    return;
                }
            }
            else {
                gameState.update();
            }

            if ("solo".equals(gameMode) || "host".equals(gameMode)) {
                Platform.runLater(() -> {
                    if (gameCanvas != null) {
                        gameCanvas.render();
                    }

                    if (updateListener != null) {
                        updateListener.onGameStateUpdated(gameState);
                    }
                });
            }

            if ("solo".equals(gameMode) && checkGameEnd()) {
                Platform.runLater(() -> {
                    if (updateListener != null) {
                        updateListener.onGameEnded();
                    }
                });
                stopGame();
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void updateFromNetwork(GameState newState) {
        if (!"join".equals(gameMode) && !"viewer".equals(gameMode)) {
            return;
        }

        System.out.println("[CLIENT] ======= updateFromNetwork START =======");
        System.out.println("[CLIENT] Received state order: " + newState.getStateOrder());
        System.out.println("[CLIENT] Players: " + newState.getPlayers().size());

        if (this.gameState != null) {
            int oldOrder = this.gameState.getStateOrder();
            int newOrder = newState.getStateOrder();
            System.out.println("[CLIENT] Old state order: " + oldOrder + ", New: " + newOrder);

            if (newOrder <= oldOrder) {
                System.out.println("[CLIENT] WARNING: Received stale or duplicate state!");
                System.out.println("[CLIENT] ======= updateFromNetwork END (ignored) =======");
                return;
            }
        }

        this.gameState = newState;

        Platform.runLater(() -> {
            if (gameCanvas != null) {
                System.out.println("[CLIENT] Updating canvas with new state");
                gameCanvas.setGameState(gameState);
                gameCanvas.render();
            }
        });

        System.out.println("[CLIENT] ======= updateFromNetwork END =======");
    }



    private void waitWhilePaused() {
        synchronized (pauseLock) {
            while (paused && running) {
                try {
                    System.out.println("Игровой цикл приостановлен...");
                    pauseLock.wait();
                    System.out.println("Игровой цикл возобновлен");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private boolean checkGameEnd() {
        if (!gameState.getPlayers().isEmpty()) {
            GamePlayer player = gameState.getPlayers().get(0);
            return player.getSnake() != null && !player.getSnake().isAlive();
        }
        return false;
    }

    public void stopGame() {
        if (!running) {
            return;
        }

        System.out.println("Остановка игрового потока...");

        running = false;
        paused = false;

        synchronized (pauseLock) {
            pauseLock.notifyAll();
        }

        if (gameLogicThread != null) {
            gameLogicThread.interrupt();

            try {
                gameLogicThread.join(1000);
                if (gameLogicThread.isAlive()) {
                    System.err.println("Поток не завершился в течение 1 секунды");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            gameLogicThread = null;
        }

        Platform.runLater(() -> {
            if (updateListener != null) {
                updateListener.onGameEnded();
            }
        });

        System.out.println("Игра остановлена");
    }

    public void changeDirection(Direction newDirection) {
        if (gameState == null || gameState.getPlayers().isEmpty()) {
            System.out.println("[ENGINE] Cannot change direction - no game state");
            return;
        }

        GamePlayer localPlayer = null;
        for (GamePlayer player : gameState.getPlayers()) {
            if (player.getId() == localPlayerId) {
                localPlayer = player;
                break;
            }
        }

        if (localPlayer == null) {
            System.out.println("[ENGINE] ERROR: Local player not found! localPlayerId=" + localPlayerId);
            System.out.println("[ENGINE] Available players:");
            for (GamePlayer p : gameState.getPlayers()) {
                System.out.println("[ENGINE]   ID=" + p.getId() + ", Name=" + p.getName());
            }
            return;
        }

        System.out.println("[ENGINE] Local changeDirection(): playerId=" + localPlayer.getId() +
                ", name=" + localPlayer.getName() +
                ", direction=" + newDirection);

        if (localPlayer.getSnake() != null && localPlayer.getSnake().isAlive()) {
            localPlayer.getSnake().setHeadDirection(newDirection);
            System.out.println("[ENGINE] Direction changed successfully");
        } else {
            System.out.println("[ENGINE] Cannot change direction - snake is null or dead");
        }
    }

    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        if (!isSoloMode()) {
            System.out.println("Пауза недоступна в сетевом режиме");
            return;
        }

        this.paused = paused;

        if (paused) {
            System.out.println("Игра приостановлена");
            Platform.runLater(() -> {
                if (updateListener != null) {
                    updateListener.onGamePaused(true);
                }
            });
        } else {
            System.out.println("Игра возобновлена");
            synchronized (pauseLock) {
                pauseLock.notifyAll();
            }
            Platform.runLater(() -> {
                if (updateListener != null) {
                    updateListener.onGamePaused(false);
                }
            });
        }
    }

    public void setGameState(GameState gameState) {
        System.out.println("[GameEngine] setGameState called: " +
                (gameState != null ? "state exists" : "null"));
        this.gameState = gameState;

        if (gameCanvas != null && gameState != null) {
            gameCanvas.setGameState(gameState);
            System.out.println("[GameEngine] GameCanvas updated with new state");
        }
    }


    public GameState getGameState() {
        return gameState;
    }

    public void restartGame() {
        if (!isSoloMode()) {
            System.out.println("Перезапуск недоступен в сетевом режиме");
            return;
        }

        stopGame();

        MyConfig config = gameState.getGameField().getConfig();
        this.gameState = new GameState(config);
        setupLocalPlayer();

        Platform.runLater(() -> {
            if (gameCanvas != null) {
                gameCanvas.setGameState(gameState);
            }
        });

        startGame();
        System.out.println("Игра перезапущена");
    }

    public void promoteToHost() {
        System.out.println("[GameEngine] ===== PROMOTING TO HOST MODE =====");
        System.out.println("[GameEngine] Old game mode: " + gameMode);

        this.gameMode = "host";

        if (gameLogicThread == null || !gameLogicThread.isAlive()) {
            System.out.println("[GameEngine] Starting game loop for new MASTER");
            running = true;
            startGameLoop();
        } else {
            System.out.println("[GameEngine] Game loop already running");
        }

        System.out.println("[GameEngine] New game mode: " + gameMode);
        System.out.println("[GameEngine] ===== PROMOTION COMPLETE =====");
    }

    public boolean isSoloMode() {
        return "solo".equals(gameMode);
    }
}