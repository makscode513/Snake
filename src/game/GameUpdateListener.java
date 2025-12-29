package game;

public interface GameUpdateListener {

    void onDirectionChanged(Direction direction);

    void onGameStateUpdated(GameState gameState);

    void onGamePaused(boolean paused);

    void onGameEnded();

    void onJoinAcknowledged(int playerId, String playerName);
}