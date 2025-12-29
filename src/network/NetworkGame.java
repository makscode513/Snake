package network;

import me.ippolitov.fit.snakes.SnakesProto.GameAnnouncement;
import java.net.InetAddress;

public class NetworkGame {
    public final String gameName;
    public final GameAnnouncement announcement;
    public final InetAddress hostAddress;
    public final int hostPort;
    public final long discoveredTime;

    public NetworkGame(String gameName, GameAnnouncement announcement,
                       InetAddress hostAddress, int hostPort) {
        this.gameName = gameName;
        this.announcement = announcement;
        this.hostAddress = hostAddress;
        this.hostPort = hostPort;
        this.discoveredTime = System.currentTimeMillis();
    }

    @Override
    public String toString() {
        return String.format("%s [%dx%d, %d players]",
                gameName,
                announcement.getConfig().getWidth(),
                announcement.getConfig().getHeight(),
                announcement.getPlayers().getPlayersCount());
    }
}