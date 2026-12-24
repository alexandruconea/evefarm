package com.evefarm.service;

import com.evefarm.auth.AuthService;
import com.evefarm.auth.LoginExpiredException;
import com.evefarm.db.dao.UpdateCooldownDao;
import com.evefarm.esi.EsiException;
import com.evefarm.model.EveCharacter;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class SchedulerService {

    private static final Logger LOG = Logger.getLogger(SchedulerService.class.getName());
    private static final Duration MIN_PRICE_REFRESH_INTERVAL = Duration.ofHours(1);
    private static final int LOYALTY_POINT_CHECK_MINUTES = 5;
    static final Duration LOYALTY_POINT_RETRY = Duration.ofMinutes(30);
    private static final int GAMELOG_SCAN_SECONDS = 600;
    private static final int NOTIFICATION_CHECK_MINUTES = 15;
    private static final int SNAPSHOT_RETRY_MINUTES = 5;
    private static final int SNAPSHOT_RETRIES = 12;

    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "evefarm-scheduler");
        t.setDaemon(true);
        return t;
    });
    private final ScheduledExecutorService backupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "evefarm-backup");
        t.setDaemon(true);
        return t;
    });
    private final ScheduledExecutorService gamelogExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "evefarm-gamelogs");
        t.setDaemon(true);
        return t;
    });
    private final ScheduledExecutorService notificationExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "evefarm-notifications");
        t.setDaemon(true);
        return t;
    });

    private final AuthService authService;
    private final CharacterService characterService;
    private final PriceService priceService;
    private final AssetService assetService;
    private final TrackerSnapshotService trackerSnapshotService;
    private final UpdateCooldownDao updateCooldownDao;
    private final BackupRestoreService backupRestoreService;
    private final KillService killService;
    private final SkillService skillService;
    private final NotificationService notificationService;
    private final LoyaltyPointService loyaltyPointService;
    private final CorporationService corporationService;
    private final CorporationTracker corporationTracker;
    private final PlaceNameService placeNameService;
    private final List<Runnable> snapshotListeners = new CopyOnWriteArrayList<>();
    private final Map<Long, Instant> loyaltyPointRetries = new HashMap<>();

    public SchedulerService(AuthService authService, CharacterService characterService, PriceService priceService,
                             AssetService assetService, TrackerSnapshotService trackerSnapshotService,
                             UpdateCooldownDao updateCooldownDao, BackupRestoreService backupRestoreService,
                             KillService killService, SkillService skillService,
                             NotificationService notificationService, LoyaltyPointService loyaltyPointService,
                             CorporationService corporationService, CorporationTracker corporationTracker,
                             PlaceNameService placeNameService) {
        this.placeNameService = placeNameService;
        this.corporationTracker = corporationTracker;
        this.corporationService = corporationService;
        this.authService = authService;
        this.characterService = characterService;
        this.priceService = priceService;
        this.assetService = assetService;
        this.trackerSnapshotService = trackerSnapshotService;
        this.updateCooldownDao = updateCooldownDao;
        this.backupRestoreService = backupRestoreService;
        this.killService = killService;
        this.skillService = skillService;
        this.notificationService = notificationService;
        this.loyaltyPointService = loyaltyPointService;
    }

    public void start() {
        executor.scheduleWithFixedDelay(logged("refresh the logins", this::refreshTokens), 0, 5, TimeUnit.MINUTES);
        executor.scheduleWithFixedDelay(logged("refresh market prices", this::refreshPrices), 0, 24, TimeUnit.HOURS);
        backupExecutor.scheduleWithFixedDelay(logged("back up", backupRestoreService::autoBackupIfDue), 10,
                6 * 60 * 60, TimeUnit.SECONDS);
        executor.schedule(logged("capture snapshots", this::captureAllSnapshots), 0, TimeUnit.SECONDS);
        executor.scheduleWithFixedDelay(logged("read loyalty points", this::refreshLoyaltyPoints), 0,
                LOYALTY_POINT_CHECK_MINUTES, TimeUnit.MINUTES);
        gamelogExecutor.scheduleWithFixedDelay(logged("scan Gamelogs", this::scanGamelogs), 15, GAMELOG_SCAN_SECONDS,
                TimeUnit.SECONDS);
        notificationExecutor.scheduleWithFixedDelay(logged("check notifications", this::checkNotifications), 1,
                NOTIFICATION_CHECK_MINUTES, TimeUnit.MINUTES);
    }

    static Runnable logged(String task, Runnable work) {
        return () -> {
            try {
                work.run();
            } catch (RuntimeException | Error e) {
                LOG.log(Level.SEVERE, "Couldn't " + task + "; trying again next time", e);
            }
        };
    }

    public void addSnapshotListener(Runnable listener) {
        snapshotListeners.add(listener);
    }

    public void stop() {
        executor.shutdownNow();
        backupExecutor.shutdownNow();
        gamelogExecutor.shutdownNow();
        notificationExecutor.shutdownNow();
        try {
            if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                LOG.warning("Scheduler did not stop within 2s of shutdown - proceeding anyway");
            }
            if (!backupExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                LOG.warning("Backup did not finish within 2s of shutdown - proceeding anyway");
            }
            if (!gamelogExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                LOG.warning("Gamelog scan did not finish within 2s of shutdown - proceeding anyway");
            }
            if (!notificationExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                LOG.warning("Notification check did not finish within 2s of shutdown - proceeding anyway");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    void scanGamelogs() {
        if (!killService.hasGameLogDirectory()) {
            return;
        }
        try {
            killService.refreshKillsFromLogs();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Automatic Gamelog scan failed", e);
        }
    }

    void checkNotifications() {
        try {
            notificationService.check();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Notification check failed", e);
        }
    }

    private void refreshTokens() {
        forCharacters(Batch.of(characterIds()), "refresh token", id -> {
            authService.getValidAccessToken(id);
            return null;
        });
    }

    void refreshPrices() {
        boolean recent = updateCooldownDao.findLastRefreshed(UpdateCategories.MARKET_PRICES)
                .map(last -> last.plus(MIN_PRICE_REFRESH_INTERVAL).isAfter(Instant.now()))
                .orElse(false);
        if (recent) {
            return;
        }
        try {
            priceService.refreshPrices();
            updateCooldownDao.markRefreshed(UpdateCategories.MARKET_PRICES);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to refresh market prices", e);
        }
    }

    void refreshLoyaltyPoints() {
        Instant now = Instant.now();
        boolean read = false;
        boolean allCurrent = true;
        for (EveCharacter character : characterService.listCharacters()) {
            long characterId = character.characterId();
            Instant retry = loyaltyPointRetries.get(characterId);
            if (retry != null && retry.isAfter(now)) {
                allCurrent = false;
                continue;
            }
            try {
                read |= loyaltyPointService.refreshLoyaltyPointsForCharacter(characterId);
                loyaltyPointRetries.remove(characterId);
            } catch (Exception e) {
                allCurrent = false;
                loyaltyPointRetries.put(characterId, now.plus(LOYALTY_POINT_RETRY));
                LOG.log(Level.WARNING, "Failed to read the loyalty points of character " + characterId, e);
            }
        }
        if (read && allCurrent) {
            updateCooldownDao.markRefreshed(UpdateCategories.LOYALTY_POINTS);
        }
    }

    void captureAllSnapshots() {
        tryAgainLater(captureSnapshots(SnapshotRound.everyone(characterIds())), 1);
    }

    SnapshotRound captureSnapshots(SnapshotRound round) {
        List<Long> present = characterIds();
        Batch snapshots = forCharacters(round.snapshots().stillIn(present), "capture snapshot", id -> {
            assetService.refreshAssetsForCharacter(id);
            trackerSnapshotService.captureSnapshot(id);
            return null;
        });
        if (snapshots.complete() && !round.snapshots().pending().isEmpty()) {
            updateCooldownDao.markRefreshed(UpdateCategories.ASSETS);
            updateCooldownDao.markRefreshed(UpdateCategories.TRACKER);
        }
        Batch skills = forCharacters(round.skills().stillIn(present), "refresh skills", id -> {
            skillService.refreshSkillsForCharacter(id);
            return null;
        });
        if (skills.complete() && !round.skills().pending().isEmpty()) {
            updateCooldownDao.markRefreshed(UpdateCategories.SKILLS);
        }
        boolean corporations = round.corporations() && !refreshCorporations();
        placeNameService.findNames(present);
        for (Runnable listener : snapshotListeners) {
            listener.run();
        }
        return new SnapshotRound(snapshots, skills, corporations);
    }

    private void tryAgainLater(SnapshotRound left, int attempt) {
        if (left.done()) {
            return;
        }
        if (attempt > SNAPSHOT_RETRIES) {
            LOG.warning("Gave up reading the snapshots ESI couldn't be reached for; Update > Update... reads them");
            return;
        }
        LOG.info("ESI couldn't be reached for some snapshots; trying them again in " + SNAPSHOT_RETRY_MINUTES
                + " minutes");
        executor.schedule(logged("capture snapshots", () -> tryAgainLater(captureSnapshots(left), attempt + 1)),
                SNAPSHOT_RETRY_MINUTES, TimeUnit.MINUTES);
    }

    record Batch(List<Long> pending, boolean leftOut) {

        static Batch of(List<Long> characterIds) {
            return new Batch(List.copyOf(characterIds), false);
        }

        Batch stillIn(List<Long> characterIds) {
            return new Batch(pending.stream().filter(characterIds::contains).toList(), leftOut);
        }

        boolean complete() {
            return pending.isEmpty() && !leftOut;
        }
    }

    record SnapshotRound(Batch snapshots, Batch skills, boolean corporations) {

        static SnapshotRound everyone(List<Long> characterIds) {
            return new SnapshotRound(Batch.of(characterIds), Batch.of(characterIds), true);
        }

        boolean done() {
            return snapshots.pending().isEmpty() && skills.pending().isEmpty() && !corporations;
        }
    }

    static boolean worthTryingAgain(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof JsonProcessingException) {
                return false;
            }
            if (cause instanceof IOException) {
                return true;
            }
            if (cause instanceof EsiException esi) {
                int status = esi.statusCode();
                return status >= 500 || status == 420 || status == 429;
            }
        }
        return false;
    }

    private List<Long> characterIds() {
        return characterService.listCharacters().stream().map(EveCharacter::characterId).toList();
    }

    private boolean refreshCorporations() {
        List<String> failures = new ArrayList<>();
        try {
            corporationService.refresh(characterService.listCharacters(), failures);
        } catch (Exception e) {
            failures.add(e.getMessage());
            LOG.log(Level.WARNING, "Failed to read the corporations", e);
        }
        if (failures.isEmpty()) {
            updateCooldownDao.markRefreshed(UpdateCategories.CORPORATION);
        } else {
            LOG.warning("Couldn't read everything of the corporations: " + failures);
        }
        try {
            corporationTracker.capture();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Failed to capture the corporation snapshots", e);
        }
        return failures.isEmpty();
    }

    private Batch forCharacters(Batch batch, String action, Function<Long, Void> work) {
        List<Long> again = new ArrayList<>();
        boolean leftOut = batch.leftOut();
        for (long characterId : batch.pending()) {
            try {
                work.apply(characterId);
            } catch (LoginExpiredException e) {
                leftOut = true;
                LOG.warning("Couldn't " + action + " for character " + characterId + ": " + e.getMessage());
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Failed to " + action + " for character " + characterId, e);
                if (worthTryingAgain(e)) {
                    again.add(characterId);
                } else {
                    leftOut = true;
                }
            }
        }
        return new Batch(List.copyOf(again), leftOut);
    }
}
