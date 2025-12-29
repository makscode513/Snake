package ui;

import config.MyConfig;
import game.*;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public class GameCanvas extends Canvas {
    private final MyConfig config;
    private final int cellSize = 20;
    private GameState gameState;

    private final int borderWidth = 4;
    private final Color borderColor = Color.web("#ffaa00");
    private final Color cornerColor = Color.web("#00ff88");
    private final Color borderInnerColor = Color.web("#1a2a4a");
    private final Color gridColor = Color.rgb(40, 40, 60);
    private final Color backgroundColor = Color.web("#1a1a2e");

    private static final Color[] SNAKE_COLORS = {
            Color.web("#ff4444"), // Красный
            Color.web("#44ff44"), // Зеленый
            Color.web("#4444ff"), // Синий
            Color.web("#ffff44"), // Желтый
            Color.web("#ff44ff"), // Розовый
            Color.web("#44ffff"), // Голубой
            Color.web("#ff8844"), // Оранжевый
            Color.web("#8844ff")  // Фиолетовый
    };

    public GameCanvas(MyConfig config) {
        this.config = config;
        int width = config.getWidth() * cellSize + (borderWidth * 2);
        int height = config.getHeight() * cellSize + (borderWidth * 2);

        setWidth(width);
        setHeight(height);
    }

    public void setGameState(GameState gameState) {
        this.gameState = gameState;
    }

    public void render() {
        GraphicsContext gc = getGraphicsContext2D();
        gc.clearRect(0, 0, getWidth(), getHeight());

        drawBackgroundWithBorders(gc);

        if (gameState != null) {
            gc.save();
            gc.translate(borderWidth, borderWidth);

            drawGrid(gc);
            drawFood(gc);
            drawSnakes(gc);

            gc.restore();
        }
    }

    private void drawBackgroundWithBorders(GraphicsContext gc) {
        gc.setFill(backgroundColor);
        gc.fillRect(0, 0, getWidth(), getHeight());

        gc.setStroke(borderColor);
        gc.setLineWidth(borderWidth);
        gc.strokeRect(
                borderWidth/2.0,
                borderWidth/2.0,
                getWidth() - borderWidth,
                getHeight() - borderWidth
        );

        gc.setStroke(borderInnerColor);
        gc.setLineWidth(1);
        gc.strokeRect(
                borderWidth + 1,
                borderWidth + 1,
                getWidth() - 2*borderWidth - 2,
                getHeight() - 2*borderWidth - 2
        );

        gc.setFill(cornerColor);
        int cornerSize = 8;

        gc.fillRect(0, 0, cornerSize, cornerSize);
        gc.fillRect(getWidth() - cornerSize, 0, cornerSize, cornerSize);
        gc.fillRect(0, getHeight() - cornerSize, cornerSize, cornerSize);
        gc.fillRect(getWidth() - cornerSize, getHeight() - cornerSize, cornerSize, cornerSize);
        gc.setStroke(Color.web("#ffcc00"));
        gc.setLineWidth(1);

        for (int i = 0; i < getWidth(); i += 10) {
            gc.strokeLine(i, borderWidth/2, i + 5, borderWidth/2);
        }

        for (int i = 0; i < getWidth(); i += 10) {
            gc.strokeLine(i, getHeight() - borderWidth/2, i + 5, getHeight() - borderWidth/2);
        }

        for (int i = 0; i < getHeight(); i += 10) {
            gc.strokeLine(borderWidth/2, i, borderWidth/2, i + 5);
        }

        for (int i = 0; i < getHeight(); i += 10) {
            gc.strokeLine(getWidth() - borderWidth/2, i, getWidth() - borderWidth/2, i + 5);
        }
    }

    private void drawGrid(GraphicsContext gc) {
        gc.setStroke(gridColor);
        gc.setLineWidth(0.5);

        for (int x = 0; x <= config.getWidth(); x++) {
            gc.strokeLine(x * cellSize, 0, x * cellSize, config.getHeight() * cellSize);
        }

        for (int y = 0; y <= config.getHeight(); y++) {
            gc.strokeLine(0, y * cellSize, config.getWidth() * cellSize, y * cellSize);
        }
    }

    private void drawFood(GraphicsContext gc) {
        if (gameState.getGameField() == null) return;

        gc.setFill(Color.RED);
        for (Coordinate food : gameState.getGameField().getFoods()) {
            gc.fillOval(
                    food.getX() * cellSize,
                    food.getY() * cellSize,
                    cellSize, cellSize
            );

            gc.setFill(Color.rgb(255, 200, 200));
            gc.fillOval(
                    food.getX() * cellSize + 4,
                    food.getY() * cellSize + 4,
                    cellSize / 3, cellSize / 3
            );
            gc.setFill(Color.RED);

            gc.setStroke(Color.web("#cc0000"));
            gc.setLineWidth(1);
            gc.strokeOval(
                    food.getX() * cellSize,
                    food.getY() * cellSize,
                    cellSize, cellSize
            );
        }
    }

    private void drawSnakes(GraphicsContext gc) {
        if (gameState.getGameField() == null) return;

        for (Snake snake : gameState.getGameField().getSnakes()) {
            if (snake.isAlive()) {
                drawAliveSnake(gc, snake);
            } else {
                drawZombieSnake(gc, snake);
            }
        }
    }

    private void drawAliveSnake(GraphicsContext gc, Snake snake) {
        java.util.List<Coordinate> body = snake.getBody();
        if (body.isEmpty()) return;

        int colorIndex = (snake.getPlayerId() - 1) % SNAKE_COLORS.length;
        Color snakeColor = SNAKE_COLORS[colorIndex];
        Color snakeDarkColor = snakeColor.darker().darker();

        gc.setFill(snakeColor);
        for (int i = 1; i < body.size(); i++) {
            Coordinate segment = body.get(i);
            gc.fillRect(segment.getX() * cellSize, segment.getY() * cellSize, cellSize, cellSize);
            gc.setStroke(snakeDarkColor);
            gc.setLineWidth(1);
            gc.strokeRect(segment.getX() * cellSize, segment.getY() * cellSize, cellSize, cellSize);

            if (i % 2 == 0) {
                gc.setFill(snakeColor.brighter());
                gc.fillOval(
                        segment.getX() * cellSize + 4,
                        segment.getY() * cellSize + 4,
                        cellSize - 8, cellSize - 8
                );
                gc.setFill(snakeColor);
            }
        }

        Coordinate head = body.get(0);
        Color headColor = snakeColor.brighter().brighter();
        gc.setFill(headColor);
        gc.fillRect(head.getX() * cellSize, head.getY() * cellSize, cellSize, cellSize);
        gc.setStroke(snakeDarkColor);
        gc.setLineWidth(2);
        gc.strokeRect(head.getX() * cellSize, head.getY() * cellSize, cellSize, cellSize);
        gc.setFill(Color.BLACK);
        int eyeSize = 4;
        int eyeOffset = 4;
        int eyeSpacing = 8;

        switch (snake.getHeadDirection()) {
            case RIGHT:
                gc.fillOval(head.getX() * cellSize + cellSize - eyeOffset - eyeSize,
                        head.getY() * cellSize + eyeOffset, eyeSize, eyeSize);
                gc.fillOval(head.getX() * cellSize + cellSize - eyeOffset - eyeSize,
                        head.getY() * cellSize + cellSize - eyeOffset - eyeSize, eyeSize, eyeSize);
                break;
            case LEFT:
                gc.fillOval(head.getX() * cellSize + eyeOffset,
                        head.getY() * cellSize + eyeOffset, eyeSize, eyeSize);
                gc.fillOval(head.getX() * cellSize + eyeOffset,
                        head.getY() * cellSize + cellSize - eyeOffset - eyeSize, eyeSize, eyeSize);
                break;
            case UP:
                gc.fillOval(head.getX() * cellSize + eyeOffset,
                        head.getY() * cellSize + eyeOffset, eyeSize, eyeSize);
                gc.fillOval(head.getX() * cellSize + cellSize - eyeOffset - eyeSize,
                        head.getY() * cellSize + eyeOffset, eyeSize, eyeSize);
                break;
            case DOWN:
                gc.fillOval(head.getX() * cellSize + eyeOffset,
                        head.getY() * cellSize + cellSize - eyeOffset - eyeSize, eyeSize, eyeSize);
                gc.fillOval(head.getX() * cellSize + cellSize - eyeOffset - eyeSize,
                        head.getY() * cellSize + cellSize - eyeOffset - eyeSize, eyeSize, eyeSize);
                break;
        }

        gc.setFill(Color.web("#ff4444"));
        switch (snake.getHeadDirection()) {
            case RIGHT:
                gc.fillRect(head.getX() * cellSize + cellSize,
                        head.getY() * cellSize + cellSize/2 - 1, 3, 2);
                break;
            case LEFT:
                gc.fillRect(head.getX() * cellSize - 3,
                        head.getY() * cellSize + cellSize/2 - 1, 3, 2);
                break;
            case UP:
                gc.fillRect(head.getX() * cellSize + cellSize/2 - 1,
                        head.getY() * cellSize - 3, 2, 3);
                break;
            case DOWN:
                gc.fillRect(head.getX() * cellSize + cellSize/2 - 1,
                        head.getY() * cellSize + cellSize, 2, 3);
                break;
        }
    }

    private void drawZombieSnake(GraphicsContext gc, Snake snake) {
        java.util.List<Coordinate> body = snake.getBody();
        if (body.isEmpty()) return;
        Color zombieColor = Color.web("#666666");
        Color zombieDarkColor = Color.web("#444444");

        gc.setFill(zombieColor);
        for (Coordinate segment : body) {
            gc.fillRect(segment.getX() * cellSize, segment.getY() * cellSize, cellSize, cellSize);
            gc.setStroke(zombieDarkColor);
            gc.setLineWidth(1);
            gc.strokeRect(segment.getX() * cellSize, segment.getY() * cellSize, cellSize, cellSize);
        }

        if (!body.isEmpty()) {
            Coordinate head = body.get(0);
            gc.setFill(Color.RED);
            gc.fillOval(head.getX() * cellSize + 4, head.getY() * cellSize + 4, 4, 4);
            gc.fillOval(head.getX() * cellSize + 12, head.getY() * cellSize + 4, 4, 4);
            gc.setStroke(Color.web("#ff0000"));
            gc.setLineWidth(1);
            gc.strokeRect(head.getX() * cellSize, head.getY() * cellSize, cellSize, cellSize);
        }
    }
}