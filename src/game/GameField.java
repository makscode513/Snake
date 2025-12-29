package game;

import config.MyConfig;
import java.util.*;

public class GameField {
    private final MyConfig config;
    private final List<Coordinate> foods;
    private final List<Snake> snakes;
    private final Random random;

    public GameField(MyConfig config) {
        this.config = config;
        this.foods = new ArrayList<>();
        this.snakes = new ArrayList<>();
        this.random = new Random();
        generateInitialFood();
    }

    public boolean isCellEmpty(Coordinate coord) {
        for (Snake snake : snakes) {
            if (snake.isMoving() && snake.containsCoordinate(coord)) {
                return false;
            }
        }
        return true;
    }

    public Coordinate findSpawnPosition() {
        for (int attempt = 0; attempt < 100; attempt++) {
            int centerX = random.nextInt(config.getWidth());
            int centerY = random.nextInt(config.getHeight());

            boolean areaClear = true;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    Coordinate checkCoord = new Coordinate(
                            (centerX + dx + config.getWidth()) % config.getWidth(),
                            (centerY + dy + config.getHeight()) % config.getHeight()
                    );
                    if (!isCellEmpty(checkCoord)) {
                        areaClear = false;
                        break;
                    }
                }
                if (!areaClear) break;
            }

            if (areaClear) {
                return new Coordinate(centerX, centerY);
            }
        }
        return null;
    }

    public void spawnFoodFromDeadSnake(Snake deadSnake) {
        if (deadSnake == null) {
            System.out.println("[GameField] Cannot spawn food: dead snake is null");
            return;
        }

        System.out.println("[GameField] ===== SPAWNING FOOD FROM DEAD SNAKE =====");
        System.out.println("[GameField] Dead snake player ID: " + deadSnake.getPlayerId());
        System.out.println("[GameField] Snake length: " + deadSnake.getBody().size());

        int foodSpawned = 0;

        List<Coordinate> body = new ArrayList<>(deadSnake.getBody()); // ✅ Копия!

        for (Coordinate coord : body) {
            if (random.nextBoolean()) { // 50% шанс
                if (!foods.contains(coord)) {
                    foods.add(coord);
                    foodSpawned++;
                    System.out.println("[GameField] Food spawned at (" +
                            coord.getX() + ", " + coord.getY() + ")");
                } else {
                    System.out.println("[GameField] Food already exists at (" +
                            coord.getX() + ", " + coord.getY() + ")");
                }
            }
        }

        System.out.println("[GameField] Total food spawned: " + foodSpawned +
                " out of " + body.size() + " cells");
        System.out.println("[GameField] Total food on field: " + foods.size());
        System.out.println("[GameField] ===== FOOD SPAWN COMPLETE =====");
    }

    public void generateFood() {
        for (int attempt = 0; attempt < 50; attempt++) {
            int x = random.nextInt(config.getWidth());
            int y = random.nextInt(config.getHeight());
            Coordinate foodCoord = new Coordinate(x, y);

            if (isCellEmpty(foodCoord) && !foods.contains(foodCoord)) {
                foods.add(foodCoord);
                return;
            }
        }
    }

    private void generateInitialFood() {
        int totalFood = config.getFoodStatic();
        for (int i = 0; i < totalFood; i++) {
            generateFood();
        }
    }

    public boolean checkCollisions(Snake movingSnake) {
        if (!movingSnake.isMoving()) return false;

        Coordinate head = movingSnake.getHeadPosition();

        List<Coordinate> body = movingSnake.getBody();
        for (int i = 1; i < body.size(); i++) {
            if (head.equals(body.get(i))) {
                return true;
            }
        }

        for (Snake otherSnake : snakes) {
            if (otherSnake != movingSnake && otherSnake.isMoving()) {
                if (otherSnake.containsCoordinate(head)) {
                    return true;
                }
            }
        }

        return false;
    }

    public void clear() {
        System.out.println("[GameField] Clearing all data");
        snakes.clear();
        foods.clear();
        System.out.println("[GameField] Cleared: snakes=" + snakes.size() +
                ", foods=" + foods.size());
    }

    public List<Coordinate> getFoods() { return foods; }
    public List<Snake> getSnakes() { return snakes; }
    public MyConfig getConfig() { return config; }

    public void addSnake(Snake snake) {
        snakes.add(snake);
    }
}