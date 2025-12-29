package game;

import me.ippolitov.fit.snakes.SnakesProto;

public enum Direction {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    private final int dx;
    private final int dy;

    Direction(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    public int getDx() { return dx; }
    public int getDy() { return dy; }

    public Coordinate getOffset() {
        return new Coordinate(dx, dy);
    }

    public SnakesProto.Direction toProtoDirection() {
        switch (this) {
            case UP: return SnakesProto.Direction.UP;
            case DOWN: return SnakesProto.Direction.DOWN;
            case LEFT: return SnakesProto.Direction.LEFT;
            case RIGHT: return SnakesProto.Direction.RIGHT;
            default: return SnakesProto.Direction.UP;
        }
    }

    public static Direction fromProtoDirection(SnakesProto.Direction protoDir) {
        switch (protoDir) {
            case UP: return UP;
            case DOWN: return DOWN;
            case LEFT: return LEFT;
            case RIGHT: return RIGHT;
            default: return UP;
        }
    }

    public boolean isOpposite(Direction other) {
        return (this == UP && other == DOWN) ||
                (this == DOWN && other == UP) ||
                (this == LEFT && other == RIGHT) ||
                (this == RIGHT && other == LEFT);
    }

    public Direction getOpposite() {
        switch (this) {
            case UP: return DOWN;
            case DOWN: return UP;
            case LEFT: return RIGHT;
            case RIGHT: return LEFT;
            default: return this;
        }
    }
}