package network;

import game.*;
import me.ippolitov.fit.snakes.SnakesProto;
import me.ippolitov.fit.snakes.SnakesProto.GameMessage;
import java.net.InetAddress;
import java.text.SimpleDateFormat;
import java.util.Date;

public class MessageProcessor {
    private final NetworkManager networkManager;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("HH:mm:ss.SSS");

    public MessageProcessor(NetworkManager networkManager) {
        this.networkManager = networkManager;
    }

    public void processMessage(GameMessage message, InetAddress senderAddress, int senderPort) {
        String timestamp = dateFormat.format(new Date());
        String threadName = Thread.currentThread().getName();
        long threadId = Thread.currentThread().getId();

        if (isMyOwnMessage(senderAddress, senderPort)) {
            System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                    "(" + threadId + ")] [MessageProcessor] Ignoring my own message from " +
                    senderAddress.getHostAddress() + ":" + senderPort);
            return;
        }

        System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                "(" + threadId + ")] [MessageProcessor] Processing " +
                getMessageType(message) + " from " + senderAddress.getHostAddress() + ":" + senderPort);

        System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                "(" + threadId + ")] [MessageProcessor] Message seq: " + message.getMsgSeq());

        if (message.hasJoin()) {
            System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                    "(" + threadId + ")] [MessageProcessor] JoinMsg details:");
            System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                    "(" + threadId + ")] [MessageProcessor]   Game: " +
                    message.getJoin().getGameName());
            System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                    "(" + threadId + ")] [MessageProcessor]   Player: " +
                    message.getJoin().getPlayerName());
        }

        try {
            if (message.hasAck()) {
                System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                        "(" + threadId + ")] [MessageProcessor] Routing to handleAck");
                networkManager.handleAck(message);
            } else if (message.hasJoin()) {
                System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                        "(" + threadId + ")] [MessageProcessor] Routing to handleJoin");
                networkManager.handleJoin(message, senderAddress, senderPort);
            } else if (message.hasSteer()) {
                System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                        "(" + threadId + ")] [MessageProcessor] Routing to handleSteer");
                networkManager.handleSteer(message, senderAddress, senderPort);
            } else if (message.hasState()) {
                System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                        "(" + threadId + ")] [MessageProcessor] Routing to handleState");
                networkManager.handleState(message);
            } else if (message.hasAnnouncement()) {
                System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                        "(" + threadId + ")] [MessageProcessor] Routing to handleAnnouncement");
                handleAnnouncementFromServer(message, senderAddress, senderPort);
            } else if (message.hasPing()) {
                System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                        "(" + threadId + ")] [MessageProcessor] Routing to handlePing");
                networkManager.handlePing(message);
            } else if (message.hasRoleChange()) {
                System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                        "(" + threadId + ")] [MessageProcessor] Routing to handleRoleChange");
                networkManager.handleRoleChange(message);
            } else if (message.hasError()) {
                System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                        "(" + threadId + ")] [MessageProcessor] Routing to handleError");
                networkManager.handleError(message);
            } else if (message.hasDiscover()) {
                System.out.println("[" + timestamp + "] [DEBUG] [" + threadName +
                        "(" + threadId + ")] [MessageProcessor] Discover message (should be handled by server)");
            }
        } catch (Exception e) {
            System.err.println("[" + timestamp + "] [ERROR] [" + threadName +
                    "(" + threadId + ")] [MessageProcessor] Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleAnnouncementFromServer(GameMessage message, InetAddress senderAddress, int senderPort) {
        System.out.println("[MessageProcessor] ===== ANNOUNCEMENT FROM SERVER =====");
        System.out.println("[MessageProcessor] From: " + senderAddress.getHostAddress() + ":" + senderPort);

        SnakesProto.GameMessage.AnnouncementMsg announcement = message.getAnnouncement();

        int gamesCount = announcement.getGamesCount();
        System.out.println("[MessageProcessor] Games in announcement: " + gamesCount);

        if (gamesCount == 0) {
            System.out.println("[MessageProcessor] No games in announcement");
            return;
        }

        for (int i = 0; i < gamesCount; i++) {
            SnakesProto.GameAnnouncement gameInfo = announcement.getGames(i);

            String gameName = gameInfo.getGameName();
            int playerCount = gameInfo.getPlayers().getPlayersCount();
            boolean canJoin = gameInfo.getCanJoin();

            System.out.println("[MessageProcessor] Game #" + (i+1) + ": " + gameName);
            System.out.println("[MessageProcessor]   Players: " + playerCount);
            System.out.println("[MessageProcessor]   Can join: " + canJoin);
            System.out.println("[MessageProcessor]   Config: " +
                    gameInfo.getConfig().getWidth() + "x" + gameInfo.getConfig().getHeight());

            NetworkGame game = new NetworkGame(gameName, gameInfo, senderAddress, senderPort);
            networkManager.onGameDiscovered(game);
        }

        System.out.println("[MessageProcessor] ===== ANNOUNCEMENT PROCESSED =====");
    }

    private boolean isMyOwnMessage(InetAddress senderAddress, int senderPort) {
        try {
            InetAddress localAddress = InetAddress.getLocalHost();
            if (senderAddress.equals(localAddress) || senderAddress.isLoopbackAddress()) {
                int myPort = networkManager.getLocalPort();
                return senderPort == myPort;
            }
        } catch (Exception e) {
        }
        return false;
    }

    private String getMessageType(GameMessage message) {
        if (message.hasPing()) return "PING";
        if (message.hasSteer()) return "STEER";
        if (message.hasAck()) return "ACK";
        if (message.hasState()) return "STATE";
        if (message.hasAnnouncement()) return "ANNOUNCEMENT";
        if (message.hasJoin()) return "JOIN";
        if (message.hasError()) return "ERROR";
        if (message.hasRoleChange()) return "ROLE_CHANGE";
        if (message.hasDiscover()) return "DISCOVER";
        return "UNKNOWN";
    }
}