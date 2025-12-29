package game;

import me.ippolitov.fit.snakes.SnakesProto;
import java.util.ArrayList;
import java.util.List;

public class Snake {
    private int playerId;
    private List<Coordinate> body;
    private SnakeState state;
    private Direction headDirection;

    public enum SnakeState {
        ALIVE, ZOMBIE;
        public static SnakeState fromProto(SnakesProto.GameState.Snake.SnakeState proto) {
            return proto == SnakesProto.GameState.Snake.SnakeState.ALIVE ? ALIVE : ZOMBIE;
        }

        public SnakesProto.GameState.Snake.SnakeState toProto() {
            return this == ALIVE ?
                    SnakesProto.GameState.Snake.SnakeState.ALIVE :
                    SnakesProto.GameState.Snake.SnakeState.ZOMBIE;
        }
    }

    public Snake(int playerId, Coordinate startPosition, Direction startDirection) {
        this.playerId = playerId;
        this.body = new ArrayList<>();
        this.body.add(startPosition);
        Coordinate tail = new Coordinate(
                startPosition.getX() - startDirection.getDx(),
                startPosition.getY() - startDirection.getDy()
        );
        this.body.add(tail);
        this.state = SnakeState.ALIVE;
        this.headDirection = startDirection;
    }

    public static Snake fromProto(SnakesProto.GameState.Snake protoSnake) {
        if (protoSnake.getPointsCount() == 0) {
            throw new IllegalArgumentException("Snake must have points");
        }

        Snake snake = new Snake();
        snake.playerId = protoSnake.getPlayerId();
        snake.state = SnakeState.fromProto(protoSnake.getState());
        snake.headDirection = Direction.fromProtoDirection(protoSnake.getHeadDirection());
        snake.body = new ArrayList<>();

        SnakesProto.GameState.Coord headCoord = protoSnake.getPoints(0);
        Coordinate head = new Coordinate(headCoord.getX(), headCoord.getY());
        snake.body.add(head);

        Coordinate current = head;
        for (int i = 1; i < protoSnake.getPointsCount(); i++) {
            SnakesProto.GameState.Coord relCoord = protoSnake.getPoints(i);
            Coordinate next = new Coordinate(
                    current.getX() + relCoord.getX(),
                    current.getY() + relCoord.getY()
            );
            snake.body.add(next);
            current = next;
        }

        System.out.println("[Snake.fromProto] Created snake: playerId=" + protoSnake.getPlayerId() +
                ", head=" + head + ", length=" + snake.body.size());

        return snake;
    }

    private Snake() {}

    public SnakesProto.GameState.Snake toProto() {
        SnakesProto.GameState.Snake.Builder builder = SnakesProto.GameState.Snake.newBuilder()
                .setPlayerId(playerId)
                .setState(state.toProto())
                .setHeadDirection(headDirection.toProtoDirection());

        if (!body.isEmpty()) {
            builder.addPoints(body.get(0).toProto());

            for (int i = 1; i < body.size(); i++) {
                Coordinate prev = body.get(i - 1);
                Coordinate curr = body.get(i);
                SnakesProto.GameState.Coord relCoord = SnakesProto.GameState.Coord.newBuilder()
                        .setX(curr.getX() - prev.getX())
                        .setY(curr.getY() - prev.getY())
                        .build();
                builder.addPoints(relCoord);
            }
        }

        return builder.build();
    }

    public void move(boolean grow, int fieldWidth, int fieldHeight) {

        Coordinate newHead = calculateNewHead(fieldWidth, fieldHeight);
        body.add(0, newHead);

        if (!grow && body.size() > 1) {
            body.remove(body.size() - 1);
        }

        System.out.println("Snake " + playerId + " moved. Head: " + newHead +
                ", Length: " + body.size() +
                ", State: " + state +
                ", Grow: " + grow);
    }

    public boolean isMoving() {
        return state == SnakeState.ALIVE || state == SnakeState.ZOMBIE;
    }

    private Coordinate calculateNewHead(int fieldWidth, int fieldHeight) {
        Coordinate head = body.get(0);
        int newX = (head.getX() + headDirection.getDx() + fieldWidth) % fieldWidth;
        int newY = (head.getY() + headDirection.getDy() + fieldHeight) % fieldHeight;

        if (newX < 0) newX += fieldWidth;
        if (newY < 0) newY += fieldHeight;

        return new Coordinate(newX, newY);
    }

    public int getPlayerId() { return playerId; }
    public SnakeState getState() { return state; }
    public Direction getHeadDirection() { return headDirection; }
    public List<Coordinate> getBody() { return new ArrayList<>(body); }
    public int getLength() { return body.size(); }
    public Coordinate getHeadPosition() { return body.get(0); }

    public void setHeadDirection(Direction direction) {
        if (!headDirection.isOpposite(direction)) {
            this.headDirection = direction;
        }
    }

    public void appendTail(Coordinate coord) {
        this.body.add(new Coordinate(coord.getX(), coord.getY()));
    }

    public void setState(SnakeState state) { this.state = state; }
    public boolean isAlive() { return state == SnakeState.ALIVE; }

    public boolean containsCoordinate(Coordinate coord) {
        return body.contains(coord);
    }
}