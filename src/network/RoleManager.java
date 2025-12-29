package network;

import game.GamePlayer;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class RoleManager {
    private GamePlayer.NodeRole currentRole = GamePlayer.NodeRole.NORMAL;
    private int deputyId = -1;
    private final Map<Integer, PlayerConnection> players = new ConcurrentHashMap<>();
    private PlayerConnection masterConnection = null;

    public GamePlayer.NodeRole getCurrentRole() {
        return currentRole;
    }

    public void setCurrentRole(GamePlayer.NodeRole role) {
        GamePlayer.NodeRole oldRole = this.currentRole;
        this.currentRole = role;
        System.out.println("[RoleManager] Role changed: " + oldRole + " -> " + role);
    }

    public void addPlayer(PlayerConnection player) {
        players.put(player.playerId, player);
        System.out.println("[RoleManager] Player added: " + player.name +
                " (ID: " + player.playerId + ", Role: " + player.role + ")");

        if (player.role == GamePlayer.NodeRole.DEPUTY) {
            deputyId = player.playerId;
            System.out.println("[RoleManager] DEPUTY set to: " + player.name +
                    " (ID: " + player.playerId + ")");
        }
        else if (isMaster() && deputyId == -1 && player.role == GamePlayer.NodeRole.NORMAL) {
            player.role = GamePlayer.NodeRole.DEPUTY;
            deputyId = player.playerId;
            System.out.println("[RoleManager] No DEPUTY found, promoted player " +
                    player.playerId + " to DEPUTY");
        }
    }

    public void setMaster(PlayerConnection master) {
        if (master != null) {
            this.masterConnection = master;
            master.role = GamePlayer.NodeRole.MASTER;

            System.out.println("[RoleManager] MASTER set: " + master.playerId +
                    " (" + master.name + ")");

            if (!players.containsKey(master.playerId)) {
                players.put(master.playerId, master);
                System.out.println("[RoleManager] Added MASTER to players map");
            }
        }
    }

    public void removeMaster() {
        if (masterConnection != null) {
            System.out.println("[RoleManager] Removing MASTER: " +
                    masterConnection.playerId +
                    " (" + masterConnection.name + ")");

            players.remove(masterConnection.playerId);
            masterConnection = null;

            System.out.println("[RoleManager] MASTER removed");
        } else {
            System.out.println("[RoleManager] No MASTER to remove");
        }
    }

    public PlayerConnection getMaster() {
        if (masterConnection != null) {
            return masterConnection;
        }

        return players.values().stream()
                .filter(p -> p.role == GamePlayer.NodeRole.MASTER)
                .findFirst()
                .orElse(null);
    }

    public void removePlayer(int playerId) {
        PlayerConnection removed = players.remove(playerId);
        if (removed != null) {
            System.out.println("[RoleManager] Player removed: " + removed.name +
                    " (ID: " + playerId + ")");
            if (playerId == deputyId) {
                System.out.println("[RoleManager] Removed player was DEPUTY");
                deputyId = -1;

                if (isMaster()) {
                    selectNewDeputy();
                }
            }

            if (masterConnection != null && masterConnection.playerId == playerId) {
                System.out.println("[RoleManager] Removed player was MASTER");
                masterConnection = null;
            }
        }
    }

    public void setDeputy(PlayerConnection player) {
        if (player != null) {
            deputyId = player.playerId;
            player.role = GamePlayer.NodeRole.DEPUTY; // ✅ Обновляем роль
            System.out.println("[RoleManager] DEPUTY set to: " + player.name +
                    " (ID: " + deputyId + ")");
        }
    }

    public void setDeputy(int playerId) {
        PlayerConnection player = players.get(playerId);
        if (player != null) {
            setDeputy(player);
        }
    }

    public PlayerConnection selectNewDeputy() {
        System.out.println("[RoleManager] Selecting new DEPUTY from " +
                players.size() + " players");

        for (PlayerConnection player : players.values()) {
            System.out.println("[RoleManager]   Checking: " + player.name +
                    " (ID: " + player.playerId +
                    ", Role: " + player.role + ")");
            if (player.role == GamePlayer.NodeRole.NORMAL) {
                deputyId = player.playerId;
                player.role = GamePlayer.NodeRole.DEPUTY;

                System.out.println("[RoleManager] ✓ New DEPUTY selected: " +
                        player.name + " (ID: " + deputyId + ")");
                return player;
            }
        }

        deputyId = -1;
        System.out.println("[RoleManager] ✗ No suitable DEPUTY candidate found");
        return null;
    }


    public void handleDeputyTimeout() {
        if (isMaster()) {
            System.out.println("[RoleManager] Handling DEPUTY timeout");
            deputyId = -1;
            selectNewDeputy();
        }
    }

    public boolean isMaster() {
        return currentRole == GamePlayer.NodeRole.MASTER;
    }

    public boolean isDeputy() {
        return currentRole == GamePlayer.NodeRole.DEPUTY;
    }

    public boolean isNormal() {
        return currentRole == GamePlayer.NodeRole.NORMAL;
    }

    public boolean isViewer() {
        return currentRole == GamePlayer.NodeRole.VIEWER;
    }

    public PlayerConnection getDeputy() {
        return players.get(deputyId);
    }
}