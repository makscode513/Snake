package network;

import config.MyConfig;
import game.GamePlayer;
import java.util.concurrent.*;

public class TimerManager {
    private NetworkManager networkManager;
    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?> announcementTask;
    private ScheduledFuture<?> gameTickTask;
    private ScheduledFuture<?> pingTask;
    private ScheduledFuture<?> masterCheckTask;

    public TimerManager(NetworkManager networkManager) {
        this.networkManager = networkManager;
        this.scheduler = Executors.newScheduledThreadPool(4); // ✅ Увеличили с 3 до 4
    }

    public void startAllTimers(MyConfig config) {
        System.out.println("[TimerManager] ===== STARTING ALL TIMERS =====");

        long ackTimeout = Math.max(100, config.getStateDelayMs());
        long resendInterval = Math.max(100, config.getStateDelayMs() / 2);
        scheduler.scheduleAtFixedRate(() ->
                        networkManager.resendPendingMessages(ackTimeout),
                0, resendInterval, TimeUnit.MILLISECONDS);
        long timeoutCheckInterval = config.getStateDelayMs();
        scheduler.scheduleAtFixedRate(() ->
                        networkManager.checkPlayerTimeouts(),
                timeoutCheckInterval, timeoutCheckInterval, TimeUnit.MILLISECONDS);

        long pingInterval = Math.max(100, config.getStateDelayMs() / 2);
        pingTask = scheduler.scheduleAtFixedRate(() ->
                        networkManager.sendPingIfNeeded(),
                0, pingInterval, TimeUnit.MILLISECONDS);

        long masterCheckInterval = config.getStateDelayMs();
        masterCheckTask = scheduler.scheduleAtFixedRate(() -> {
            try {
                networkManager.checkMasterConnection();
            } catch (Exception e) {
                System.err.println("[TimerManager] Error checking master: " + e.getMessage());
            }
        }, 1000, masterCheckInterval, TimeUnit.MILLISECONDS);
        System.out.println("[TimerManager] ===== ALL TIMERS STARTED =====");
    }

    public void startMasterTimers(MyConfig config) {
        System.out.println("[TimerManager] ===== STARTING MASTER TIMERS =====");

        if ((gameTickTask != null && !gameTickTask.isCancelled()) ||
                (announcementTask != null && !announcementTask.isCancelled())) {
            return;
        }
        System.out.println("[TimerManager] Called from: " + Thread.currentThread().getName());
        System.out.println("[TimerManager] announcementTask == null: " + (announcementTask == null));
        System.out.println("[TimerManager] gameTickTask == null: " + (gameTickTask == null));

        if (gameTickTask != null && !gameTickTask.isCancelled()) {
            gameTickTask.cancel(false);
        }

        if (announcementTask == null || announcementTask.isCancelled()) {
            announcementTask = scheduler.scheduleAtFixedRate(() ->
                            networkManager.sendGameAnnouncement(),
                    0, 1, TimeUnit.SECONDS);
        }

        long gameTickInterval = config.getStateDelayMs();
        System.out.println("[TimerManager] Game tick interval: " + gameTickInterval + "ms");

        gameTickTask = scheduler.scheduleAtFixedRate(() -> {
            try {
                networkManager.processGameTick();
            } catch (Exception e) {
                System.err.println("[TimerManager] Error in game tick: " + e.getMessage());
                e.printStackTrace();
            }
        }, gameTickInterval, gameTickInterval, TimeUnit.MILLISECONDS);
        System.out.println("[TimerManager] ===== MASTER TIMERS STARTED =====");
    }

    public void stopAllTimers() {
        System.out.println("[TimerManager] Stopping all timers...");

        if (announcementTask != null) {
            announcementTask.cancel(true);
            announcementTask = null;
            System.out.println("[TimerManager] Announcement timer stopped");
        }

        if (gameTickTask != null) {
            gameTickTask.cancel(true);
            gameTickTask = null;
            System.out.println("[TimerManager] Game tick timer stopped");
        }

        if (pingTask != null) {
            pingTask.cancel(true);
            pingTask = null;
            System.out.println("[TimerManager] Ping timer stopped");
        }

        if (masterCheckTask != null) {
            masterCheckTask.cancel(true);
            masterCheckTask = null;
            System.out.println("[TimerManager] Master check timer stopped");
        }

        if (scheduler != null) {
            scheduler.shutdownNow();
            try {
                if (!scheduler.awaitTermination(1, TimeUnit.SECONDS)) {
                    System.err.println("[TimerManager] Scheduler didn't terminate in time");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            scheduler = null;
            System.out.println("[TimerManager] Scheduler shutdown complete");
        }
    }
}