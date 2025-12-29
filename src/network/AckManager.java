package network;

import me.ippolitov.fit.snakes.SnakesProto.GameMessage;

import java.io.IOException;
import java.net.InetAddress;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AckManager {
    private final Map<Long, PendingMessage> pendingMessages = new ConcurrentHashMap<>();
    private final UnicastSocketHandler socketHandler;

    public AckManager(UnicastSocketHandler socketHandler) {
        this.socketHandler = socketHandler;
    }

    public void sendWithRetry(GameMessage message, InetAddress address, int port) throws IOException {
        PendingMessage pending = new PendingMessage(message, address, port);
        pendingMessages.put(message.getMsgSeq(), pending);

        socketHandler.sendUnicastMessage(message, address, port);
    }

    public void handleAck(GameMessage ackMessage) {
        if (ackMessage.hasMsgSeq()) {
            PendingMessage pending = pendingMessages.remove(ackMessage.getMsgSeq());
            if (pending != null) {
                pending.markAsAcked();
                System.out.println("[Network] Ack received for seq=" + ackMessage.getMsgSeq());
            }
        }
    }

    public void resendPendingMessages(long resendInterval) {
        long now = System.currentTimeMillis();

        for (Map.Entry<Long, PendingMessage> entry : pendingMessages.entrySet()) {
            PendingMessage pending = entry.getValue();

            if (!pending.acked && now - pending.lastSent > resendInterval) {
                try {
                    socketHandler.sendUnicastMessage(pending.message, pending.address, pending.port);
                    pending.updateSentTime();
                    System.out.println("[Network] Resent message seq=" + pending.message.getMsgSeq());
                } catch (IOException e) {
                    System.err.println("[Network] Failed to resend: " + e.getMessage());
                }
            }
        }
    }

    public void clear() {
        pendingMessages.clear();
    }
}