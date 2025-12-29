package network;

import me.ippolitov.fit.snakes.SnakesProto.GameMessage;
import java.net.InetAddress;

public class PendingMessage {
    public final GameMessage message;
    public final InetAddress address;
    public final int port;
    public long lastSent;
    public boolean acked;

    public PendingMessage(GameMessage message, InetAddress address, int port) {
        this.message = message;
        this.address = address;
        this.port = port;
        this.lastSent = System.currentTimeMillis();
        this.acked = false;
    }

    public void markAsAcked() {
        this.acked = true;
    }

    public void updateSentTime() {
        this.lastSent = System.currentTimeMillis();
    }
}