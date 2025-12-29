package game;

import config.MyConfig;
import java.util.*;
import me.ippolitov.fit.snakes.SnakesProto;


public class GameState {
    private int stateOrder = 0;
    private final GameField gameField;
    private final List<GamePlayer> players;
    private final Random random;

    public GameState(MyConfig config) {
        this.gameField = new GameField(config);
        this.players = new ArrayList<>();
        this.random = new Random();
    }

    public static GameState fromProto(SnakesProto.GameState protoState, MyConfig config) {
        GameState gameState = new GameState(config);
        gameState.stateOrder = protoState.getStateOrder();

        gameState.gameField.getSnakes().clear();
        gameState.gameField.getFoods().clear();
        gameState.players.clear();

        for (SnakesProto.GameState.Snake protoSnake : protoState.getSnakesList()) {
            Snake snake = Snake.fromProto(protoSnake);
            gameState.gameField.addSnake(snake);
        }

        for (SnakesProto.GameState.Coord protoFood : protoState.getFoodsList()) {
            Coordinate food = Coordinate.fromProto(protoFood);
            gameState.gameField.getFoods().add(food);
        }

        if (protoState.hasPlayers()) {
            for (SnakesProto.GamePlayer protoPlayer : protoState.getPlayers().getPlayersList()) {
                GamePlayer player = GamePlayer.fromProto(protoPlayer);
                gameState.players.add(player);

                for (Snake snake : gameState.gameField.getSnakes()) {
                    if (snake.getPlayerId() == player.getId()) {
                        player.setSnake(snake);
                        break;
                    }
                }
            }
        }

        return gameState;
    }

    public SnakesProto.GameState toProto() {
        SnakesProto.GameState.Builder builder = SnakesProto.GameState.newBuilder()
                .setStateOrder(stateOrder);

        for (Snake snake : gameField.getSnakes()) {
            builder.addSnakes(snake.toProto());
        }

        for (Coordinate food : gameField.getFoods()) {
            builder.addFoods(food.toProto());
        }

        SnakesProto.GamePlayers.Builder playersBuilder = SnakesProto.GamePlayers.newBuilder();
        for (GamePlayer player : players) {
            playersBuilder.addPlayers(player.toProto());
        }
        builder.setPlayers(playersBuilder.build());

        return builder.build();
    }

    public void update() {
        stateOrder++;
        System.out.println("=== Game State Update #" + stateOrder + " ===");

        List<Snake> snakesThatAteFood = new ArrayList<>();

        for (Snake snake : gameField.getSnakes()) {
            if (snake.getState() == Snake.SnakeState.ZOMBIE || snake.isAlive()) {
                snake.move(false, gameField.getConfig().getWidth(), gameField.getConfig().getHeight());
                System.out.println("Snake " + snake.getPlayerId() + " moved. State: " + snake.getState());
            }
        }

        for (Snake snake : gameField.getSnakes()) {
            if (snake.getState() != Snake.SnakeState.ALIVE && snake.getState() != Snake.SnakeState.ZOMBIE) {
                continue;
            }

            Coordinate head = snake.getHeadPosition();
            boolean ateFood = false;

            for (int i = 0; i < gameField.getFoods().size(); i++) {
                if (gameField.getFoods().get(i).equals(head)) {
                    gameField.getFoods().remove(i);
                    ateFood = true;
                    break;
                }
            }

            if (ateFood) {
                snakesThatAteFood.add(snake);
                GamePlayer player = findPlayerBySnake(snake);
                if (player != null) {
                    player.incrementScore();
                    System.out.println("Player " + player.getName() + " score: " + player.getScore());
                } else {
                    System.out.println("Zombie snake ate food (no score)");
                }

                List<Coordinate> body = snake.getBody();
                if (!body.isEmpty()) {
                    Coordinate tail = body.get(body.size()-1);
                    snake.appendTail(tail);
                }
            }
        }

        List<Snake> snakesToRemove = new ArrayList<>();

        for (Snake snake : gameField.getSnakes()) {
            if ((snake.isAlive() || snake.getState() == Snake.SnakeState.ZOMBIE)
                    && gameField.checkCollisions(snake)) {
                System.out.println("Snake " + snake.getPlayerId() + " died by collision!");
                snakesToRemove.add(snake);
            }
        }

        for (Snake deadSnake : snakesToRemove) {
            gameField.spawnFoodFromDeadSnake(deadSnake);
            GamePlayer deadPlayer = findPlayerBySnake(deadSnake);
            if (deadPlayer != null) {
                System.out.println("Removing player: " + deadPlayer.getName());
                players.remove(deadPlayer);
                deadPlayer.setSnake(null);
            } else {
                System.out.println("Dead snake had no owner (was zombie)");
            }
        }
        gameField.getSnakes().removeAll(snakesToRemove);

        int requiredFood = gameField.getConfig().getFoodStatic() + countAliveSnakes();
        while (gameField.getFoods().size() < requiredFood) {
            gameField.generateFood();
        }

        System.out.println("Food on field: " + gameField.getFoods().size());
        System.out.println("Total snakes: " + gameField.getSnakes().size());
        System.out.println("Alive snakes: " + countAliveSnakes());
    }

    private int countAliveSnakes() {
        int count = 0;
        for (Snake snake : gameField.getSnakes()) {
            if (snake.isAlive()) count++;
        }
        return count;
    }

    private GamePlayer findPlayerBySnake(Snake snake) {
        for (GamePlayer player : players) {
            if (player.getSnake() == snake) {
                return player;
            }
        }
        return null;
    }

    public void clear() {
        System.out.println("[GameState] Clearing all data, order: " + stateOrder);

        players.clear();
        gameField.clear();

        stateOrder = 0;
        System.out.println("[GameState] Cleared: players=" + players.size() +
                ", snakes in field: " + gameField.getSnakes().size());
    }

    public GamePlayer getPlayerById(int playerId) {
        for (GamePlayer player : players) {
            if (player.getId() == playerId) {
                return player;
            }
        }
        return null;
    }

    public int getStateOrder() { return stateOrder; }
    public void setStateOrder(int order) { this.stateOrder = order; }
    public GameField getGameField() { return gameField; }
    public List<GamePlayer> getPlayers() { return players; }

    public void addPlayer(GamePlayer player) {
        players.add(player);
        if (player.getSnake() != null) {
            gameField.addSnake(player.getSnake());
        }
    }
}