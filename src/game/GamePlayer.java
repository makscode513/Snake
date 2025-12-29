package game;

import me.ippolitov.fit.snakes.SnakesProto;
import java.net.InetAddress;

public class GamePlayer {
    private final String name;
    private final int id;
    private NodeRole role;
    private final PlayerType type;
    private int score = 0;
    private Snake snake;
    private InetAddress address;
    private int port;

    public enum NodeRole {
        NORMAL, MASTER, DEPUTY, VIEWER;

        public static NodeRole fromProto(SnakesProto.NodeRole protoRole) {
            switch (protoRole) {
                case MASTER:
                    return NodeRole.MASTER;
                case DEPUTY:
                    return NodeRole.DEPUTY;
                case NORMAL:
                    return NodeRole.NORMAL;
                case VIEWER:
                    return NodeRole.VIEWER;
                default:
                    return NodeRole.NORMAL;
            }
        }

        public SnakesProto.NodeRole toProto() {
            switch (this) {
                case NORMAL: return SnakesProto.NodeRole.NORMAL;
                case MASTER: return SnakesProto.NodeRole.MASTER;
                case DEPUTY: return SnakesProto.NodeRole.DEPUTY;
                case VIEWER: return SnakesProto.NodeRole.VIEWER;
                default: return SnakesProto.NodeRole.NORMAL;
            }
        }
    }

    public enum PlayerType {
        HUMAN, ROBOT;

        public static PlayerType fromProto(SnakesProto.PlayerType proto) {
            return proto == SnakesProto.PlayerType.HUMAN ? HUMAN : ROBOT;
        }

        public SnakesProto.PlayerType toProto() {
            return this == HUMAN ?
                    SnakesProto.PlayerType.HUMAN : SnakesProto.PlayerType.ROBOT;
        }
    }

    public GamePlayer(String name, int id, NodeRole role, PlayerType type) {
        this.name = name;
        this.id = id;
        this.role = role;
        this.type = type;
    }

    public static GamePlayer fromProto(SnakesProto.GamePlayer proto) {
        GamePlayer player = new GamePlayer(
                proto.getName(),
                proto.getId(),
                NodeRole.fromProto(proto.getRole()),
                PlayerType.fromProto(proto.getType())
        );
        player.setScore(proto.getScore());
        return player;
    }

    public SnakesProto.GamePlayer toProto() {
        SnakesProto.GamePlayer.Builder builder = SnakesProto.GamePlayer.newBuilder()
                .setName(name)
                .setId(id)
                .setRole(role.toProto())
                .setType(type.toProto())
                .setScore(score);

        if (address != null && port > 0) {
            builder.setIpAddress(address.getHostAddress());
            builder.setPort(port);
        }

        return builder.build();
    }

    public String getName() {
        return name;
    }
    public int getId() { return id; }
    public NodeRole getRole() { return role; }
    public PlayerType getType() { return type; }
    public int getScore() { return score; }
    public Snake getSnake() { return snake; }
    public InetAddress getAddress() { return address; }
    public int getPort() { return port; }

    public void setSnake(Snake snake) { this.snake = snake; }
    public void incrementScore() { score++; }
    public void setScore(int score) { this.score = score; }
    public void setAddress(InetAddress address) { this.address = address; }
    public void setPort(int port) { this.port = port; }
    public void setRole(NodeRole role) {this.role = role; }

    @Override
    public String toString() {
        return name + " (ID: " + id + ", Score: " + score + ", Role: " + role + ")";
    }
}