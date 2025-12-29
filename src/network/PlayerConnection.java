package network;

import game.GamePlayer;
import java.net.InetAddress;

public class PlayerConnection {
    public final int playerId;
    public final String name;
    public final InetAddress address;
    public final int port;
    public GamePlayer.NodeRole role;
    public long lastSeen;

    public PlayerConnection(int playerId, String name, InetAddress address,
                            int port, GamePlayer.NodeRole role) {
        this.playerId = playerId;
        this.name = name;
        this.address = address;
        this.port = port;
        this.role = role;
        this.lastSeen = System.currentTimeMillis();
    }

    public void setRole(GamePlayer.NodeRole role) {
        this.role = role;
    }


    public void updateLastSeen() {
        this.lastSeen = System.currentTimeMillis();
    }

    @Override
    public String toString() {
        return name + " (ID: " + playerId + ", Role: " + role + ")";
    }
}