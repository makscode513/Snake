package network;

import game.*;
import config.MyConfig;
import me.ippolitov.fit.snakes.SnakesProto;

public class GameStateSync {
    private GameState localGameState;
    private int lastReceivedStateOrder = -1;
    private final MyConfig config;

    public GameStateSync(MyConfig config) {
        this.config = config;
        System.out.println("[GameStateSync] Created with config: " +
                config.getWidth() + "x" + config.getHeight());
    }

    public void updateFromNetwork(SnakesProto.GameState protoState) {
        System.out.println("[GameStateSync] ======= updateFromNetwork START =======");
        System.out.println("[GameStateSync] Received order: " + protoState.getStateOrder() +
                ", current order: " + lastReceivedStateOrder);

        if (protoState.getStateOrder() <= lastReceivedStateOrder) {
            System.out.println("[GameStateSync] Ignoring stale/duplicate state: " +
                    protoState.getStateOrder() + " <= " + lastReceivedStateOrder);
            System.out.println("[GameStateSync] ======= updateFromNetwork END (ignored) =======");
            return;
        }

        try {
            GameState newState = GameState.fromProto(protoState, config);

            this.localGameState = newState;
            this.lastReceivedStateOrder = protoState.getStateOrder();

            System.out.println("[GameStateSync] State updated successfully:");
            System.out.println("[GameStateSync]   Order: " + lastReceivedStateOrder);
            System.out.println("[GameStateSync]   Players: " + localGameState.getPlayers().size());
            System.out.println("[GameStateSync]   Snakes: " + localGameState.getGameField().getSnakes().size());

        } catch (Exception e) {
            System.err.println("[GameStateSync] Error updating state: " + e.getMessage());
            e.printStackTrace();
        }

        System.out.println("[GameStateSync] ======= updateFromNetwork END =======");
    }

    public SnakesProto.GameState getCurrentProtoState() {
        System.out.println("[GameStateSync] getCurrentProtoState called, local state: " +
                (localGameState != null ? "exists" : "null"));

        if (localGameState == null) {
            System.err.println("[GameStateSync] WARNING: No local game state available!");
            return createEmptyProtoState();
        }

        return localGameState.toProto();
    }

    public GameState getLocalGameState() {
        return localGameState;
    }

    public void setLocalGameState(GameState state) {
        System.out.println("[GameStateSync] setLocalGameState called, order: " +
                (state != null ? state.getStateOrder() : "null"));

        this.localGameState = state;
        if (state != null) {
            this.lastReceivedStateOrder = state.getStateOrder();
            System.out.println("[GameStateSync] Set new game state, order: " + lastReceivedStateOrder);
        }
    }

    private SnakesProto.GameState createEmptyProtoState() {
        System.out.println("[GameStateSync] Creating empty proto state");

        try {
            GameState emptyState = new GameState(config);
            return emptyState.toProto();
        } catch (Exception e) {
            System.err.println("[GameStateSync] Error creating empty state: " + e.getMessage());
            return SnakesProto.GameState.newBuilder()
                    .setStateOrder(0)
                    .setPlayers(SnakesProto.GamePlayers.newBuilder().build())
                    .build();
        }
    }
}