package game;

import me.ippolitov.fit.snakes.SnakesProto;

public class Coordinate {
    private final int x;
    private final int y;

    public Coordinate(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public int getX() { return x; }
    public int getY() { return y; }

    public Coordinate add(Coordinate offset, int fieldWidth, int fieldHeight) {
        int newX = (x + offset.x) % fieldWidth;
        int newY = (y + offset.y) % fieldHeight;

        if (newX < 0) newX += fieldWidth;
        if (newY < 0) newY += fieldHeight;

        return new Coordinate(newX, newY);
    }

    public SnakesProto.GameState.Coord toProto() {
        return SnakesProto.GameState.Coord.newBuilder()
                .setX(x)
                .setY(y)
                .build();
    }

    public static Coordinate fromProto(SnakesProto.GameState.Coord proto) {
        return new Coordinate(proto.getX(), proto.getY());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Coordinate that = (Coordinate) obj;
        return x == that.x && y == that.y;
    }

    @Override
    public int hashCode() {
        return 31 * x + y;
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ")";
    }
}