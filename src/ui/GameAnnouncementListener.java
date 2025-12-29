package ui;

import network.NetworkGame;

public interface GameAnnouncementListener {
    void onGameAnnounced(NetworkGame game);
}