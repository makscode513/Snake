package network;

import config.MyConfig;
import game.*;
import game.Direction;
import game.GamePlayer;
import game.GameState;
import javafx.application.Platform;
import me.ippolitov.fit.snakes.SnakesProto;
import me.ippolitov.fit.snakes.SnakesProto.*;
import ui.GameAnnouncementListener;
import ui.GameView;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class NetworkManager implements GameUpdateListener {
    private final UnicastSocketHandler unicastHandler;
    private final MulticastReceiver multicastReceiver;
    private final AckManager ackManager;
    private final MessageProcessor messageProcessor;
    private final RoleManager roleManager;
    private TimerManager timerManager;
    private final GameStateSync gameStateSync;

    private MyConfig config;
    private String playerName;
    private String gameName;
    private int playerId = -1;

    private InetAddress masterAddress = null;
    private int masterPort = -1;

    private final Map<String, NetworkGame> discoveredGames = new ConcurrentHashMap<>();
    private final Map<Integer, PlayerConnection> activeConnections = new ConcurrentHashMap<>();
    private final Map<Integer, Direction> pendingSteerCommands = new ConcurrentHashMap<>();

    private final AtomicLong msgSequence = new AtomicLong(0);

    private GameAnnouncementListener announcementListener;
    private GameUpdateListener gameUpdateListener;

    private volatile boolean running = false;
    private Thread networkThread;

    private long lastStateMsgTime = System.currentTimeMillis();

    public NetworkManager(MyConfig config) {
        this.config = config;
        this.unicastHandler = new UnicastSocketHandler();
        this.multicastReceiver = new MulticastReceiver();
        this.ackManager = new AckManager(unicastHandler);
        this.roleManager = new RoleManager();
        this.gameStateSync = new GameStateSync(config);
        this.messageProcessor = new MessageProcessor(this);
        this.timerManager = new TimerManager(this);
    }

    public void initialize() throws IOException {
        try {
            unicastHandler.initialize();
            multicastReceiver.initialize();

            running = true;
            networkThread = new Thread(this::networkLoop, "Network-Thread");
            networkThread.setDaemon(true);
            networkThread.start();
        } catch (IOException e) {
            throw e;
        }
    }

    public void createGame(String gameName, String playerName) {
        this.gameName = gameName;
        this.playerName = playerName;
        this.playerId = 1;

        roleManager.setCurrentRole(GamePlayer.NodeRole.MASTER);

        GameState gameState = new GameState(config);
        gameStateSync.setLocalGameState(gameState);

        Coordinate spawnPos = gameState.getGameField().findSpawnPosition();
        if (spawnPos == null) {
            spawnPos = new Coordinate(
                    config.getWidth() / 2,
                    config.getHeight() / 2
            );
        }

        Snake masterSnake = new Snake(playerId, spawnPos, Direction.RIGHT);

        GamePlayer masterPlayer = new GamePlayer(
                playerName,
                playerId,
                GamePlayer.NodeRole.MASTER,
                GamePlayer.PlayerType.HUMAN
        );
        masterPlayer.setSnake(masterSnake);
        masterPlayer.setScore(0);

        gameState.addPlayer(masterPlayer);

        PlayerConnection master = new PlayerConnection(
                playerId, playerName, null, 0, GamePlayer.NodeRole.MASTER);
        roleManager.addPlayer(master);
        activeConnections.put(playerId, master);

        timerManager.startAllTimers(config);
        timerManager.startMasterTimers(config);
    }

    public void setPlayerId(int playerId) {
        this.playerId = playerId;
    }

    public int getPlayerId() {
        return playerId;
    }

    public void joinGame(String gameName, String playerName, InetAddress hostAddress,
                         int hostPort, boolean isViewer) {
        this.masterAddress = hostAddress;
        this.masterPort = hostPort;
        this.gameName = gameName;
        this.playerName = playerName;

        try {
            NodeRole requestedRole = isViewer ? NodeRole.VIEWER : NodeRole.NORMAL;
            GameMessage joinMsg = createJoinMessage(gameName, playerName, requestedRole);
            ackManager.sendWithRetry(joinMsg, hostAddress, hostPort);
            Thread.sleep(100);
        } catch (Exception e) {
        }
    }

    public void sendDiscoverMessage() throws IOException {
        System.out.println("[NetworkManager] Sending DiscoverMessage");

        GameMessage message = GameMessage.newBuilder()
                .setMsgSeq(msgSequence.incrementAndGet())
                .setDiscover(GameMessage.DiscoverMsg.newBuilder().build())
                .build();

        unicastHandler.sendMulticastMessage(message);

        System.out.println("[NetworkManager] DiscoverMsg sent");
    }

    public void joinGame(NetworkGame game, String playerName, boolean isViewer) throws IOException {
        System.out.println("[NetworkManager] Joining game: " + game.gameName);
        System.out.println("[NetworkManager] Server: " + game.hostAddress.getHostAddress() + ":" + game.hostPort);

        this.masterAddress = game.hostAddress;
        this.masterPort = game.hostPort;
        this.gameName = game.gameName;
        this.playerName = playerName;

        NodeRole requestedRole = isViewer ? NodeRole.VIEWER : NodeRole.NORMAL;

        GameMessage.JoinMsg joinMsg = GameMessage.JoinMsg.newBuilder()
                .setPlayerName(playerName)
                .setGameName(game.gameName)
                .setRequestedRole(requestedRole)
                .setPlayerType(PlayerType.HUMAN)
                .build();

        GameMessage message = GameMessage.newBuilder()
                .setMsgSeq(msgSequence.incrementAndGet())
                .setJoin(joinMsg)
                .build();

        ackManager.sendWithRetry(message, game.hostAddress, game.hostPort);

        System.out.println("[NetworkManager] JoinMsg sent to server");
    }

    public void onGameDiscovered(NetworkGame game) {
        System.out.println("[NetworkManager] Game discovered: " + game.gameName);

        if (announcementListener != null) {
            announcementListener.onGameAnnounced(game);
        }
    }

    public int getLocalPort() {
        return unicastHandler.getLocalPort();
    }

    public void exitGame() {
        running = false;

        if (timerManager != null) {
            timerManager.stopAllTimers();
        }

        if (networkThread != null) {
            networkThread.interrupt();
            try {
                networkThread.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            networkThread = null;
        }

        ackManager.clear();
        discoveredGames.clear();
        activeConnections.clear();
        pendingSteerCommands.clear();

        if (unicastHandler != null) {
            unicastHandler.close();
        }

        if (multicastReceiver != null) {
            multicastReceiver.close();
        }

        roleManager.setCurrentRole(GamePlayer.NodeRole.NORMAL);
        playerId = -1;
        gameName = null;
        playerName = null;
    }

    private void networkLoop() {
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                DatagramPacket unicastPacket = unicastHandler.receivePacket();
                if (unicastPacket != null) {
                    GameMessage message = unicastHandler.parsePacket(unicastPacket);
                    if (message != null) {
                        if (message.hasSenderId() && message.getSenderId() > 0) {
                            PlayerConnection pc = activeConnections.get(message.getSenderId());
                            if (pc != null) {
                                pc.updateLastSeen();
                            }
                        }

                        sendAckFor(message, unicastPacket.getAddress(), unicastPacket.getPort());

                        messageProcessor.processMessage(
                                message,
                                unicastPacket.getAddress(),
                                unicastPacket.getPort()
                        );
                    }
                }

                DatagramPacket multicastPacket = multicastReceiver.receivePacket();
                if (multicastPacket != null) {
                    GameMessage message = multicastReceiver.parsePacket(multicastPacket);
                    if (message != null) {
                        messageProcessor.processMessage(
                                message,
                                multicastPacket.getAddress(),
                                multicastPacket.getPort()
                        );
                    }
                }

                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (IOException e) {
                if (running) {
                }
            } catch (Exception e) {
            }
        }
    }

    void handleAck(GameMessage message) {
        if (message.hasSenderId()) {
            PlayerConnection pc = activeConnections.get(message.getSenderId());
            if (pc != null) {
                pc.updateLastSeen();
            }
        }

        if (message.hasReceiverId() && message.getReceiverId() > 0) {
            if (getPlayerId() == -1) {
                setPlayerId(message.getReceiverId());
                if (gameUpdateListener != null && playerName != null) {
                    gameUpdateListener.onJoinAcknowledged(message.getReceiverId(), playerName);
                }
            }
        }

        ackManager.handleAck(message);
    }

    private void sendAckFor(GameMessage incoming, InetAddress senderAddress, int senderPort) {
        if (incoming.hasAnnouncement() || incoming.hasDiscover() ||
                incoming.hasAck() || incoming.hasJoin()) {
            return;
        }

        if (playerId <= 0) {
            return;
        }

        try {
            GameMessage ack = GameMessage.newBuilder()
                    .setMsgSeq(incoming.getMsgSeq())
                    .setAck(GameMessage.AckMsg.newBuilder().build())
                    .setSenderId(playerId)
                    .setReceiverId(incoming.hasSenderId() ? incoming.getSenderId() : 0)
                    .build();

            unicastHandler.sendUnicastMessage(ack, senderAddress, senderPort);
        } catch (IOException e) {
        }
    }

    void handleJoin(GameMessage message, InetAddress senderAddress, int senderPort) {
        if (!roleManager.isMaster()) {
            return;
        }

        GameMessage.JoinMsg join = message.getJoin();
        String playerName = join.getPlayerName();
        NodeRole requestedRole = join.getRequestedRole();

        int newPlayerId = generatePlayerId();

        try {
            GameMessage ackMsg = GameMessage.newBuilder()
                    .setMsgSeq(message.getMsgSeq())
                    .setAck(GameMessage.AckMsg.newBuilder().build())
                    .setSenderId(playerId)
                    .setReceiverId(newPlayerId)
                    .build();

            unicastHandler.sendUnicastMessage(ackMsg, senderAddress, senderPort);
        } catch (IOException e) {
            return;
        }

        GameState gameState = gameStateSync.getLocalGameState();
        if (gameState == null) {
            return;
        }

        Snake newSnake = null;
        GamePlayer.NodeRole assignedRole;

        if (requestedRole == NodeRole.VIEWER) {
            assignedRole = GamePlayer.NodeRole.VIEWER;
        } else {
            newSnake = createSnakeForNewPlayer(newPlayerId, playerName);

            if (newSnake == null) {
                try {
                    sendError("No space for new player on the field", senderAddress, senderPort);
                } catch (IOException e) {
                }
                return;
            }

            assignedRole = determineRoleForNewPlayer();
        }

        GamePlayer newPlayer = new GamePlayer(
                playerName,
                newPlayerId,
                assignedRole,
                GamePlayer.PlayerType.fromProto(join.getPlayerType())
        );

        if (newSnake != null) {
            newPlayer.setSnake(newSnake);
        }

        newPlayer.setAddress(senderAddress);
        newPlayer.setPort(senderPort);
        newPlayer.setScore(0);

        gameState.addPlayer(newPlayer);

        PlayerConnection connection = new PlayerConnection(
                newPlayerId,
                playerName,
                senderAddress,
                senderPort,
                assignedRole
        );

        roleManager.addPlayer(connection);
        activeConnections.put(newPlayerId, connection);

        if (assignedRole == GamePlayer.NodeRole.DEPUTY) {
            try {
                sendRoleChangeMessage(newPlayerId, GamePlayer.NodeRole.DEPUTY,
                        senderAddress, senderPort);
            } catch (IOException e) {
            }
        }

        try {
            SnakesProto.GameState protoState = gameStateSync.getCurrentProtoState();
            GameMessage stateMsg = GameMessage.newBuilder()
                    .setMsgSeq(msgSequence.incrementAndGet())
                    .setState(GameMessage.StateMsg.newBuilder()
                            .setState(protoState)
                            .build())
                    .setSenderId(playerId)
                    .setReceiverId(newPlayerId)
                    .build();

            ackManager.sendWithRetry(stateMsg, senderAddress, senderPort);
        } catch (IOException e) {
        }
    }

    public GameStateSync getGameStateSync() {
        return gameStateSync;
    }

    private GamePlayer.NodeRole determineRoleForNewPlayer() {
        boolean hasDeputy = false;
        for (PlayerConnection pc : activeConnections.values()) {
            if (pc.role == GamePlayer.NodeRole.DEPUTY) {
                hasDeputy = true;
                break;
            }
        }

        if (!hasDeputy) {
            return GamePlayer.NodeRole.DEPUTY;
        }

        return GamePlayer.NodeRole.NORMAL;
    }

    private Snake createSnakeForNewPlayer(int playerId, String playerName) {
        if (gameStateSync.getLocalGameState() == null) {
            return null;
        }

        GameField field = gameStateSync.getLocalGameState().getGameField();
        Coordinate spawnCenter = find5x5SpawnPosition(field);
        if (spawnCenter == null) {
            return null;
        }

        Direction[] directions = {Direction.UP, Direction.DOWN, Direction.LEFT, Direction.RIGHT};
        Random random = new Random();
        Direction tailDirection = directions[random.nextInt(directions.length)];

        Snake snake = new Snake(playerId, spawnCenter, tailDirection.getOpposite());

        return snake;
    }

    private Coordinate find5x5SpawnPosition(GameField field) {
        MyConfig config = field.getConfig();
        int width = config.getWidth();
        int height = config.getHeight();

        for (int centerX = 0; centerX < width; centerX++) {
            for (int centerY = 0; centerY < height; centerY++) {
                boolean areaClear = true;

                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -2; dy <= 2; dy++) {
                        int checkX = (centerX + dx + width) % width;
                        int checkY = (centerY + dy + height) % height;

                        Coordinate coord = new Coordinate(checkX, checkY);
                        if (!field.isCellEmpty(coord)) {
                            areaClear = false;
                            break;
                        }
                    }
                    if (!areaClear) break;
                }

                if (areaClear) {
                    return new Coordinate(centerX, centerY);
                }
            }
        }
        return null;
    }

    private void sendError(String errorMessage, InetAddress address, int port) throws IOException {
        GameMessage errorMsg = GameMessage.newBuilder()
                .setMsgSeq(msgSequence.incrementAndGet())
                .setError(GameMessage.ErrorMsg.newBuilder()
                        .setErrorMessage(errorMessage)
                        .build())
                .build();

        ackManager.sendWithRetry(errorMsg, address, port);
    }

    void handleSteer(GameMessage message, InetAddress senderAddress, int senderPort) {
        if (!roleManager.isMaster()) {
            return;
        }

        int senderId = message.getSenderId();
        Direction direction = Direction.fromProtoDirection(message.getSteer().getDirection());

        PlayerConnection player = activeConnections.get(senderId);
        if (player == null) {
            return;
        }

        pendingSteerCommands.put(senderId, direction);

        try {
            GameMessage ackMsg = GameMessage.newBuilder()
                    .setMsgSeq(message.getMsgSeq())
                    .setAck(GameMessage.AckMsg.newBuilder().build())
                    .setSenderId(playerId)
                    .setReceiverId(senderId)
                    .build();

            unicastHandler.sendUnicastMessage(ackMsg, senderAddress, senderPort);
        } catch (IOException e) {
        }
    }

    void handleState(GameMessage message) {
        SnakesProto.GameState protoState = message.getState().getState();

        lastStateMsgTime = System.currentTimeMillis();

        if (roleManager.isMaster()) {
            return;
        }

        gameStateSync.updateFromNetwork(protoState);
        GameState localState = gameStateSync.getLocalGameState();

        if (localState == null) {
            return;
        }

        determineMasterFromState(localState);

        if (gameUpdateListener != null) {
            gameUpdateListener.onGameStateUpdated(localState);
        }
    }

    private void determineMasterFromState(GameState gameState) {
        GamePlayer newMasterInState = null;

        for (GamePlayer player : gameState.getPlayers()) {
            if (player.getRole() == GamePlayer.NodeRole.MASTER) {
                newMasterInState = player;
                break;
            }
        }

        if (newMasterInState != null) {
            int masterId = newMasterInState.getId();

            PlayerConnection currentMaster = roleManager.getMaster();
            if (currentMaster == null || currentMaster.playerId != masterId) {
            }

            PlayerConnection masterConnection = activeConnections.get(masterId);

            if (masterConnection == null) {
                if (masterAddress != null && masterPort > 0) {
                    masterConnection = new PlayerConnection(
                            masterId,
                            newMasterInState.getName(),
                            masterAddress,
                            masterPort,
                            GamePlayer.NodeRole.MASTER
                    );
                    activeConnections.put(masterId, masterConnection);
                }
            } else {
                masterConnection.role = GamePlayer.NodeRole.MASTER;
                masterConnection.updateLastSeen();
            }

            if (masterConnection != null) {
                roleManager.setMaster(masterConnection);
            }
        }
    }

    void handlePing(GameMessage message) {
        if (message.hasSenderId() && message.getSenderId() > 0) {
            int senderId = message.getSenderId();
            PlayerConnection player = activeConnections.get(senderId);
            if (player != null) {
                player.updateLastSeen();
            }
        }
    }

    void handleRoleChange(GameMessage message) {
        GameMessage.RoleChangeMsg roleChange = message.getRoleChange();

        if (roleChange.hasSenderRole() && roleChange.hasReceiverRole()) {
            GamePlayer.NodeRole receiverRole = GamePlayer.NodeRole.fromProto(roleChange.getReceiverRole());

            int receiverId = message.getReceiverId();

            if (receiverId == playerId) {
                roleManager.setCurrentRole(receiverRole);

                if (receiverRole == GamePlayer.NodeRole.MASTER) {
                    playerId = 1;
                    timerManager.startMasterTimers(config);
                } else if (receiverRole == GamePlayer.NodeRole.VIEWER) {
                    if (gameStateSync.getLocalGameState() != null) {
                        GamePlayer player = findPlayerInState(playerId);
                        if (player != null && player.getSnake() != null) {
                            player.getSnake().setState(Snake.SnakeState.ZOMBIE);
                        }
                    }
                }
            }
        }
    }

    private GamePlayer findPlayerInState(int playerId) {
        GameState gameState = gameStateSync.getLocalGameState();
        if (gameState != null) {
            for (GamePlayer player : gameState.getPlayers()) {
                if (player.getId() == playerId) {
                    return player;
                }
            }
        }
        return null;
    }

    void handleError(GameMessage message) {
    }

    public void resendPendingMessages(long timeout) {
        ackManager.resendPendingMessages(timeout);
    }

    void sendPingIfNeeded() {
        if (!roleManager.isMaster() && !roleManager.isNormal()) {
            return;
        }

        long pingThreshold = config.getStateDelayMs() / 2;
        long now = System.currentTimeMillis();

        for (PlayerConnection player : activeConnections.values()) {
            if (player.playerId != playerId) {
                long timeSinceLastSeen = now - player.lastSeen;

                if (timeSinceLastSeen > pingThreshold) {
                    try {
                        GameMessage pingMsg = GameMessage.newBuilder()
                                .setMsgSeq(msgSequence.incrementAndGet())
                                .setPing(GameMessage.PingMsg.newBuilder().build())
                                .setSenderId(playerId)
                                .setReceiverId(player.playerId)
                                .build();

                        ackManager.sendWithRetry(pingMsg, player.address, player.port);
                    } catch (IOException e) {
                    }
                }
            }
        }
    }

    void sendGameAnnouncement() {
        if (!roleManager.isMaster()) {
            return;
        }

        if (gameName == null) {
            return;
        }

        try {
            GameAnnouncement announcement = GameAnnouncement.newBuilder()
                    .setGameName(gameName)
                    .setConfig(createProtoConfig())
                    .setPlayers(createProtoPlayers())
                    .setCanJoin(true)
                    .build();

            GameMessage message = GameMessage.newBuilder()
                    .setMsgSeq(msgSequence.incrementAndGet())
                    .setAnnouncement(GameMessage.AnnouncementMsg.newBuilder()
                            .addGames(announcement)
                            .build())
                    .build();

            unicastHandler.sendMulticastMessage(message);
        } catch (Exception e) {
        }
    }

    public void processGameTick() {
        if (!roleManager.isMaster()) {
            return;
        }

        GameState gameState = gameStateSync.getLocalGameState();
        if (gameState == null) {
            return;
        }

        applyPendingSteerCommands(gameState);
        gameState.update();

        if (gameUpdateListener != null) {
            gameUpdateListener.onGameStateUpdated(gameState);
        }

        broadcastGameState(gameState);
    }

    void checkPlayerTimeouts() {
        if (!roleManager.isMaster() && !roleManager.isDeputy()) {
            return;
        }

        long timeout = config.getStateDelayMs() * 3;
        long now = System.currentTimeMillis();

        List<Integer> timedOutPlayers = new ArrayList<>();

        for (PlayerConnection player : activeConnections.values()) {
            if (player.playerId != playerId) {
                long timeSinceLastSeen = now - player.lastSeen;
                if (timeSinceLastSeen > timeout) {
                    timedOutPlayers.add(player.playerId);
                }
            }
        }

        for (int playerId : timedOutPlayers) {
            handlePlayerTimeout(playerId);
        }
    }

    void checkMasterConnection() {
        if (roleManager.isMaster()) {
            return;
        }

        long now = System.currentTimeMillis();
        long timeSinceLastState = now - lastStateMsgTime;
        long masterTimeout = config.getStateDelayMs() * 4;

        if (timeSinceLastState > masterTimeout) {
            if (roleManager.isDeputy()) {
                becomeMaster();
            }
        }
    }

    private void becomeMaster() {
        roleManager.setCurrentRole(GamePlayer.NodeRole.MASTER);

        if (gameUpdateListener instanceof GameView) {
            final int newMasterPlayerId = this.playerId;
            Platform.runLater(() -> {
                GameView gameView = (GameView) gameUpdateListener;
                gameView.setLocalPlayerId(newMasterPlayerId);
                gameView.promoteToHost();
            });
        }

        GameState gameState = gameStateSync.getLocalGameState();
        if (gameState == null) {
            return;
        }

        GamePlayer self = gameState.getPlayerById(playerId);
        if (self != null) {
            self.setRole(GamePlayer.NodeRole.MASTER);
        }

        PlayerConnection oldMasterConnection = roleManager.getMaster();
        if (oldMasterConnection != null) {
            int oldMasterId = oldMasterConnection.playerId;

            activeConnections.remove(oldMasterId);

            GamePlayer oldMaster = gameState.getPlayerById(oldMasterId);
            if (oldMaster != null && oldMaster.getId() != playerId) {
                Snake snake = oldMaster.getSnake();
                if (snake != null && snake.getState() == Snake.SnakeState.ALIVE) {
                    snake.setState(Snake.SnakeState.ZOMBIE);
                }

                oldMaster.setSnake(null);
                gameState.getPlayers().remove(oldMaster);
            }
        }

        PlayerConnection selfConnection = activeConnections.get(playerId);
        if (selfConnection == null) {
            selfConnection = new PlayerConnection(
                    playerId,
                    playerName != null ? playerName : "Player" + playerId,
                    null,
                    0,
                    GamePlayer.NodeRole.MASTER
            );
            activeConnections.put(playerId, selfConnection);
        } else {
            selfConnection.role = GamePlayer.NodeRole.MASTER;
        }

        roleManager.removeMaster();
        roleManager.setMaster(selfConnection);

        selectAndNotifyNewDeputy();

        if (timerManager != null) {
            timerManager.startMasterTimers(config);
        }

        lastStateMsgTime = System.currentTimeMillis();

        if (gameUpdateListener != null) {
            gameUpdateListener.onGameStateUpdated(gameState);
        }
    }

    private void selectAndNotifyNewDeputy() {
        GameState gameState = gameStateSync.getLocalGameState();
        if (gameState == null) {
            return;
        }

        GamePlayer newDeputyCandidate = null;

        for (GamePlayer player : gameState.getPlayers()) {
            if (player.getId() == playerId) continue;
            if (player.getRole() == GamePlayer.NodeRole.VIEWER) continue;
            if (player.getSnake() == null || !player.getSnake().isAlive()) continue;

            newDeputyCandidate = player;
            break;
        }

        if (newDeputyCandidate != null) {
            newDeputyCandidate.setRole(GamePlayer.NodeRole.DEPUTY);

            PlayerConnection deputyConnection = activeConnections.get(newDeputyCandidate.getId());
            if (deputyConnection != null) {
                deputyConnection.role = GamePlayer.NodeRole.DEPUTY;
                roleManager.setDeputy(deputyConnection);
            }

            try {
                sendRoleChangeMessage(
                        newDeputyCandidate.getId(),
                        GamePlayer.NodeRole.DEPUTY,
                        newDeputyCandidate.getAddress(),
                        newDeputyCandidate.getPort()
                );
            } catch (IOException e) {
            }
        }
    }

    private void handlePlayerTimeout(int timedOutPlayerId) {
        PlayerConnection timedOutPlayer = activeConnections.get(timedOutPlayerId);
        if (timedOutPlayer == null) {
            return;
        }

        if (roleManager.isMaster()) {
            if (timedOutPlayer.role == GamePlayer.NodeRole.DEPUTY) {
                roleManager.handleDeputyTimeout();
                PlayerConnection newDeputy = roleManager.getDeputy();
                if (newDeputy != null) {
                    try {
                        sendRoleChangeMessage(newDeputy.playerId, GamePlayer.NodeRole.DEPUTY,
                                newDeputy.address, newDeputy.port);
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }

            GameState gameState = gameStateSync.getLocalGameState();
            if (gameState != null) {
                GamePlayer timedOutGamePlayer = gameState.getPlayerById(timedOutPlayerId);

                if (timedOutGamePlayer != null) {
                    boolean isViewer = (timedOutGamePlayer.getRole() == GamePlayer.NodeRole.VIEWER);

                    if (isViewer && timedOutGamePlayer.getSnake() == null) {
                        gameState.getPlayers().remove(timedOutGamePlayer);
                    } else {
                        Snake snake = timedOutGamePlayer.getSnake();
                        if (snake != null && snake.getState() == Snake.SnakeState.ALIVE) {
                            snake.setState(Snake.SnakeState.ZOMBIE);
                        }
                        timedOutGamePlayer.setRole(GamePlayer.NodeRole.VIEWER);
                    }
                }
            }
            roleManager.removePlayer(timedOutPlayerId);
            activeConnections.remove(timedOutPlayerId);
            pendingSteerCommands.remove(timedOutPlayerId);
        }
    }

    private void applyPendingSteerCommands(GameState gameState) {
        for (Map.Entry<Integer, Direction> entry : pendingSteerCommands.entrySet()) {
            int playerId = entry.getKey();
            Direction direction = entry.getValue();

            for (GamePlayer player : gameState.getPlayers()) {
                if (player.getId() == playerId) {
                    if (player.getSnake() != null) {
                        player.getSnake().setHeadDirection(direction);
                    }
                    break;
                }
            }
        }

        pendingSteerCommands.clear();
    }

    private void broadcastGameState(GameState gameState) {
        try {
            SnakesProto.GameState protoState = gameStateSync.getCurrentProtoState();

            GameMessage stateMsg = GameMessage.newBuilder()
                    .setMsgSeq(msgSequence.incrementAndGet())
                    .setState(GameMessage.StateMsg.newBuilder()
                            .setState(protoState)
                            .build())
                    .setSenderId(playerId)
                    .build();

            for (PlayerConnection player : activeConnections.values()) {
                if (player.playerId != playerId) {
                    try {
                        ackManager.sendWithRetry(stateMsg, player.address, player.port);
                    } catch (IOException e) {
                    }
                }
            }
        } catch (Exception e) {
        }
    }

    private int generatePlayerId() {
        int maxId = 1;
        for (Integer id : activeConnections.keySet()) {
            if (id > maxId) maxId = id;
        }
        return maxId + 1;
    }

    private GameConfig createProtoConfig() {
        return GameConfig.newBuilder()
                .setWidth(this.config.getWidth())
                .setHeight(this.config.getHeight())
                .setFoodStatic(this.config.getFoodStatic())
                .setStateDelayMs(this.config.getStateDelayMs())
                .build();
    }

    private GamePlayers createProtoPlayers() {
        GamePlayers.Builder builder = GamePlayers.newBuilder();

        for (PlayerConnection player : activeConnections.values()) {
            builder.addPlayers(SnakesProto.GamePlayer.newBuilder()
                    .setName(player.name)
                    .setId(player.playerId)
                    .setRole(player.role.toProto())
                    .setType(PlayerType.HUMAN)
                    .setScore(0)
                    .build());
        }

        return builder.build();
    }

    private GameMessage createJoinMessage(String gameName, String playerName, NodeRole role) {
        return GameMessage.newBuilder()
                .setMsgSeq(msgSequence.incrementAndGet())
                .setJoin(GameMessage.JoinMsg.newBuilder()
                        .setGameName(gameName)
                        .setPlayerName(playerName)
                        .setRequestedRole(role)
                        .setPlayerType(PlayerType.HUMAN)
                        .build())
                .build();
    }

    private void sendRoleChangeMessage(int targetPlayerId, GamePlayer.NodeRole newRole,
                                       InetAddress address, int port) throws IOException {
        GameMessage roleChangeMsg = GameMessage.newBuilder()
                .setMsgSeq(msgSequence.incrementAndGet())
                .setRoleChange(GameMessage.RoleChangeMsg.newBuilder()
                        .setSenderRole(roleManager.getCurrentRole().toProto())
                        .setReceiverRole(newRole.toProto())
                        .build())
                .setSenderId(playerId)
                .setReceiverId(targetPlayerId)
                .build();

        ackManager.sendWithRetry(roleChangeMsg, address, port);
    }

    public void updateConfig(MyConfig newConfig) {
        this.config = newConfig;

        if (timerManager != null) {
            timerManager.stopAllTimers();
            timerManager = new TimerManager(this);
            timerManager.startAllTimers(newConfig);

            if (roleManager.isMaster()) {
                timerManager.startMasterTimers(newConfig);
            }
        }
    }

    @Override
    public void onJoinAcknowledged(int playerId, String playerName) {
    }

    @Override
    public void onDirectionChanged(Direction direction) {
        if (playerId <= 0) {
            return;
        }

        if (roleManager.isMaster()) {
            return;
        }

        InetAddress targetAddress = null;
        int targetPort = -1;
        int targetPlayerId = -1;

        PlayerConnection master = roleManager.getMaster();
        if (master != null) {
            targetAddress = master.address;
            targetPort = master.port;
            targetPlayerId = master.playerId;
        } else if (masterAddress != null && masterPort > 0) {
            targetAddress = masterAddress;
            targetPort = masterPort;
            targetPlayerId = 1;
        } else {
            return;
        }

        try {
            GameMessage steerMsg = GameMessage.newBuilder()
                    .setMsgSeq(msgSequence.incrementAndGet())
                    .setSteer(GameMessage.SteerMsg.newBuilder()
                            .setDirection(direction.toProtoDirection())
                            .build())
                    .setSenderId(playerId)
                    .setReceiverId(targetPlayerId)
                    .build();

            ackManager.sendWithRetry(steerMsg, targetAddress, targetPort);
        } catch (IOException e) {
        }
    }

    @Override
    public void onGameStateUpdated(GameState gameState) {
        if (roleManager.isMaster())
            gameStateSync.setLocalGameState(gameState);
    }

    @Override
    public void onGamePaused(boolean paused) {
    }

    @Override
    public void onGameEnded() {
    }

    public void setAnnouncementListener(GameAnnouncementListener listener) {
        this.announcementListener = listener;
    }

    public void setGameUpdateListener(GameUpdateListener listener) {
        this.gameUpdateListener = listener;
    }
}