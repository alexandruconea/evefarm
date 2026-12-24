package com.evefarm.service;

import com.evefarm.auth.AuthService;
import com.evefarm.auth.LoginExpiredException;
import com.evefarm.db.dao.UpdateCooldownDao;
import com.evefarm.esi.EsiException;
import com.evefarm.model.EveCharacter;
import com.evefarm.service.SchedulerService.Batch;
import com.evefarm.service.SchedulerService.SnapshotRound;
import com.fasterxml.jackson.core.JsonParseException;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.net.ConnectException;
import java.net.http.HttpTimeoutException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SchedulerServiceTest {

    @Test
    void aTaskThatFailsKeepsRunningOnItsSchedule() throws Exception {
        AtomicInteger runs = new AtomicInteger();
        Runnable failing = SchedulerService.logged("read loyalty points", () -> {
            runs.incrementAndGet();
            throw new IllegalStateException("database is busy");
        });
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        try {
            executor.scheduleWithFixedDelay(failing, 0, 10, TimeUnit.MILLISECONDS);
            Thread.sleep(200);
        } finally {
            executor.shutdownNow();
        }

        assertTrue(runs.get() > 1, "a task that throws would run only once");
    }

    @Test
    void failedPriceRefreshDoesNotAdvanceTheCooldown() {
        PriceService prices = mock(PriceService.class);
        UpdateCooldownDao cooldowns = mock(UpdateCooldownDao.class);
        when(cooldowns.findLastRefreshed(UpdateCategories.MARKET_PRICES)).thenReturn(Optional.empty());
        doThrow(new IllegalStateException("network down")).when(prices).refreshPrices();
        SchedulerService scheduler = scheduler(prices, mock(CharacterService.class), mock(AssetService.class),
                mock(TrackerSnapshotService.class), cooldowns);

        scheduler.refreshPrices();

        verify(cooldowns, never()).markRefreshed(UpdateCategories.MARKET_PRICES);
    }

    @Test
    void successfulPriceRefreshAdvancesTheCooldown() {
        PriceService prices = mock(PriceService.class);
        UpdateCooldownDao cooldowns = mock(UpdateCooldownDao.class);
        when(cooldowns.findLastRefreshed(UpdateCategories.MARKET_PRICES)).thenReturn(Optional.empty());
        SchedulerService scheduler = scheduler(prices, mock(CharacterService.class), mock(AssetService.class),
                mock(TrackerSnapshotService.class), cooldowns);

        scheduler.refreshPrices();

        verify(cooldowns).markRefreshed(UpdateCategories.MARKET_PRICES);
    }

    @Test
    void failedCharacterSnapshotDoesNotAdvanceEitherCooldown() {
        CharacterService characters = mock(CharacterService.class);
        AssetService assets = mock(AssetService.class);
        TrackerSnapshotService snapshots = mock(TrackerSnapshotService.class);
        UpdateCooldownDao cooldowns = mock(UpdateCooldownDao.class);
        when(characters.listCharacters()).thenReturn(List.of(character(42L)));
        doThrow(new IllegalStateException("ESI down")).when(assets).refreshAssetsForCharacter(42L);
        SchedulerService scheduler = scheduler(mock(PriceService.class), characters, assets, snapshots, cooldowns);

        scheduler.captureAllSnapshots();

        verify(cooldowns, never()).markRefreshed(UpdateCategories.ASSETS);
        verify(cooldowns, never()).markRefreshed(UpdateCategories.TRACKER);
        verify(snapshots, never()).captureSnapshot(42L);
    }

    @Test
    void allSuccessfulSnapshotsAdvanceBothCooldowns() {
        CharacterService characters = mock(CharacterService.class);
        UpdateCooldownDao cooldowns = mock(UpdateCooldownDao.class);
        when(characters.listCharacters()).thenReturn(List.of(character(42L)));
        SchedulerService scheduler = scheduler(mock(PriceService.class), characters, mock(AssetService.class),
                mock(TrackerSnapshotService.class), cooldowns);

        scheduler.captureAllSnapshots();

        verify(cooldowns).markRefreshed(UpdateCategories.ASSETS);
        verify(cooldowns).markRefreshed(UpdateCategories.TRACKER);
    }

    @Test
    void thePlacesOfTheAssetsAreNamedBeforeThePagesAreRead() {
        CharacterService characters = mock(CharacterService.class);
        AssetService assets = mock(AssetService.class);
        PlaceNameService places = mock(PlaceNameService.class);
        Runnable pages = mock(Runnable.class);
        when(characters.listCharacters()).thenReturn(List.of(character(42L)));
        SchedulerService scheduler = new SchedulerService(mock(AuthService.class), characters,
                mock(PriceService.class), assets, mock(TrackerSnapshotService.class), mock(UpdateCooldownDao.class),
                mock(BackupRestoreService.class), mock(KillService.class), mock(SkillService.class),
                mock(NotificationService.class), mock(LoyaltyPointService.class), mock(CorporationService.class),
                mock(CorporationTracker.class), places);
        scheduler.addSnapshotListener(pages);

        scheduler.captureAllSnapshots();

        InOrder order = inOrder(assets, places, pages);
        order.verify(assets).refreshAssetsForCharacter(42L);
        order.verify(places).findNames(List.of(42L));
        order.verify(pages).run();
    }

    @Test
    void onlyTheCharactersEsiCouldntBeReachedForAreTriedAgain() {
        CharacterService characters = mock(CharacterService.class);
        AssetService assets = mock(AssetService.class);
        TrackerSnapshotService snapshots = mock(TrackerSnapshotService.class);
        UpdateCooldownDao cooldowns = mock(UpdateCooldownDao.class);
        when(characters.listCharacters()).thenReturn(List.of(character(42L), character(43L)));
        when(assets.refreshAssetsForCharacter(42L)).thenThrow(unreachable()).thenReturn(0.0);
        SchedulerService scheduler = scheduler(mock(PriceService.class), characters, assets, snapshots, cooldowns);

        SnapshotRound left = scheduler.captureSnapshots(SnapshotRound.everyone(List.of(42L, 43L)));

        assertEquals(List.of(42L), left.snapshots().pending());
        assertTrue(left.skills().pending().isEmpty());
        verify(cooldowns, never()).markRefreshed(UpdateCategories.TRACKER);

        assertTrue(scheduler.captureSnapshots(left).done());
        verify(snapshots, times(1)).captureSnapshot(42L);
        verify(snapshots, times(1)).captureSnapshot(43L);
        verify(cooldowns, times(1)).markRefreshed(UpdateCategories.TRACKER);
        verify(cooldowns, times(1)).markRefreshed(UpdateCategories.SKILLS);
    }

    @Test
    void aCharacterWhoseLoginExpiredIsNotTriedAgain() {
        CharacterService characters = mock(CharacterService.class);
        AssetService assets = mock(AssetService.class);
        UpdateCooldownDao cooldowns = mock(UpdateCooldownDao.class);
        when(characters.listCharacters()).thenReturn(List.of(character(42L)));
        doThrow(new LoginExpiredException("Pilot")).when(assets).refreshAssetsForCharacter(42L);
        SchedulerService scheduler = scheduler(mock(PriceService.class), characters, assets,
                mock(TrackerSnapshotService.class), cooldowns);

        assertTrue(scheduler.captureSnapshots(SnapshotRound.everyone(List.of(42L))).done());
        verify(cooldowns, never()).markRefreshed(UpdateCategories.TRACKER);
    }

    @Test
    void aCharacterRemovedBeforeTheNextTryIsNotRead() {
        CharacterService characters = mock(CharacterService.class);
        AssetService assets = mock(AssetService.class);
        when(characters.listCharacters()).thenReturn(List.of(character(43L)));
        SchedulerService scheduler = scheduler(mock(PriceService.class), characters, assets,
                mock(TrackerSnapshotService.class), mock(UpdateCooldownDao.class));

        SnapshotRound left = new SnapshotRound(new Batch(List.of(42L), false), Batch.of(List.of()), false);

        assertTrue(scheduler.captureSnapshots(left).done());
        verify(assets, never()).refreshAssetsForCharacter(42L);
    }

    @Test
    void corporationsThatCouldntBeReadAreTriedAgain() {
        CharacterService characters = mock(CharacterService.class);
        CorporationService corporations = mock(CorporationService.class);
        doAnswer(call -> {
            List<String> failures = call.getArgument(1);
            failures.add("Corporations: Failed to reach ESI");
            return null;
        }).doNothing().when(corporations).refresh(anyList(), anyList());
        SchedulerService scheduler = new SchedulerService(mock(AuthService.class), characters,
                mock(PriceService.class), mock(AssetService.class), mock(TrackerSnapshotService.class),
                mock(UpdateCooldownDao.class), mock(BackupRestoreService.class), mock(KillService.class),
                mock(SkillService.class), mock(NotificationService.class), mock(LoyaltyPointService.class),
                corporations, mock(CorporationTracker.class), mock(PlaceNameService.class));

        SnapshotRound left = scheduler.captureSnapshots(SnapshotRound.everyone(List.of()));

        assertTrue(left.corporations());
        assertTrue(scheduler.captureSnapshots(left).done());
        verify(corporations, times(2)).refresh(anyList(), anyList());
    }

    @Test
    void onlyAnUnreachableOrOverloadedEsiIsWorthTryingAgain() {
        assertTrue(SchedulerService.worthTryingAgain(unreachable()));
        assertTrue(SchedulerService.worthTryingAgain(new IllegalStateException("Failed to reach ESI",
                new ConnectException())));
        assertTrue(SchedulerService.worthTryingAgain(new EsiException(502, "Bad Gateway")));
        assertTrue(SchedulerService.worthTryingAgain(new EsiException(420, "Error limited")));
        assertFalse(SchedulerService.worthTryingAgain(new EsiException(403, "Forbidden")));
        assertFalse(SchedulerService.worthTryingAgain(new IllegalStateException("Failed to parse clones",
                new JsonParseException(null, "Unexpected character"))));
        assertFalse(SchedulerService.worthTryingAgain(new IllegalStateException("database is busy")));
    }

    private static IllegalStateException unreachable() {
        return new IllegalStateException("Failed to reach ESI at https://esi.evetech.net/characters/42/clones/",
                new HttpTimeoutException("request timed out"));
    }

    @Test
    void aSnapshotIsTakenRightAwayWhenTheAppStarts() {
        CharacterService characters = mock(CharacterService.class);
        TrackerSnapshotService snapshots = mock(TrackerSnapshotService.class);
        UpdateCooldownDao cooldowns = mock(UpdateCooldownDao.class);
        when(characters.listCharacters()).thenReturn(List.of(character(42L)));
        when(cooldowns.findLastRefreshed(UpdateCategories.MARKET_PRICES)).thenReturn(Optional.of(Instant.now()));
        SchedulerService scheduler = scheduler(mock(PriceService.class), characters, mock(AssetService.class),
                snapshots, cooldowns);

        scheduler.start();
        try {
            verify(snapshots, timeout(5_000)).captureSnapshot(42L);
        } finally {
            scheduler.stop();
        }
    }

    @Test
    void theTabsAreRefreshedOnceTheSnapshotIsTaken() {
        CharacterService characters = mock(CharacterService.class);
        when(characters.listCharacters()).thenReturn(List.of(character(42L), character(43L)));
        SchedulerService scheduler = scheduler(mock(PriceService.class), characters, mock(AssetService.class),
                mock(TrackerSnapshotService.class), mock(UpdateCooldownDao.class));
        AtomicInteger refreshes = new AtomicInteger();
        scheduler.addSnapshotListener(refreshes::incrementAndGet);

        scheduler.captureAllSnapshots();

        assertEquals(1, refreshes.get(), "one refresh after all characters, not one per character");
    }

    @Test
    void gamelogsAreScannedAutomaticallyWhenTheFolderExists() {
        KillService kills = mock(KillService.class);
        when(kills.hasGameLogDirectory()).thenReturn(true);

        scheduler(kills).scanGamelogs();

        verify(kills).refreshKillsFromLogs();
    }

    @Test
    void theAutomaticScanStaysQuietWithoutAGamelogFolder() {
        KillService kills = mock(KillService.class);
        when(kills.hasGameLogDirectory()).thenReturn(false);

        scheduler(kills).scanGamelogs();

        verify(kills, never()).refreshKillsFromLogs();
    }

    @Test
    void everyCharacterWhoseLpEveHasRenewedIsRead() {
        CharacterService characters = mock(CharacterService.class);
        LoyaltyPointService loyalty = mock(LoyaltyPointService.class);
        UpdateCooldownDao cooldowns = mock(UpdateCooldownDao.class);
        when(characters.listCharacters()).thenReturn(List.of(character(42L), character(43L)));
        when(loyalty.refreshLoyaltyPointsForCharacter(42L)).thenReturn(true);
        when(loyalty.refreshLoyaltyPointsForCharacter(43L)).thenReturn(false);

        scheduler(characters, loyalty, cooldowns).refreshLoyaltyPoints();

        verify(loyalty).refreshLoyaltyPointsForCharacter(42L);
        verify(loyalty).refreshLoyaltyPointsForCharacter(43L);
        verify(cooldowns).markRefreshed(UpdateCategories.LOYALTY_POINTS);
    }

    @Test
    void nothingCountsAsUpdatedWhileEveHasNoNewLp() {
        CharacterService characters = mock(CharacterService.class);
        LoyaltyPointService loyalty = mock(LoyaltyPointService.class);
        UpdateCooldownDao cooldowns = mock(UpdateCooldownDao.class);
        when(characters.listCharacters()).thenReturn(List.of(character(42L)));
        when(loyalty.refreshLoyaltyPointsForCharacter(42L)).thenReturn(false);

        scheduler(characters, loyalty, cooldowns).refreshLoyaltyPoints();

        verify(cooldowns, never()).markRefreshed(UpdateCategories.LOYALTY_POINTS);
    }

    @Test
    void aCharacterWhoseLpCantBeReadIsTriedAgainHalfAnHourLater() {
        CharacterService characters = mock(CharacterService.class);
        LoyaltyPointService loyalty = mock(LoyaltyPointService.class);
        UpdateCooldownDao cooldowns = mock(UpdateCooldownDao.class);
        when(characters.listCharacters()).thenReturn(List.of(character(42L), character(43L)));
        when(loyalty.refreshLoyaltyPointsForCharacter(42L)).thenThrow(new IllegalStateException("ESI down"));
        when(loyalty.refreshLoyaltyPointsForCharacter(43L)).thenReturn(true);
        SchedulerService scheduler = scheduler(characters, loyalty, cooldowns);

        scheduler.refreshLoyaltyPoints();
        scheduler.refreshLoyaltyPoints();

        verify(loyalty, times(1)).refreshLoyaltyPointsForCharacter(42L);
        verify(loyalty, times(2)).refreshLoyaltyPointsForCharacter(43L);
        verify(cooldowns, never()).markRefreshed(UpdateCategories.LOYALTY_POINTS);
    }

    private static SchedulerService scheduler(KillService kills) {
        return new SchedulerService(mock(AuthService.class), mock(CharacterService.class), mock(PriceService.class),
                mock(AssetService.class), mock(TrackerSnapshotService.class), mock(UpdateCooldownDao.class),
                mock(BackupRestoreService.class), kills, mock(SkillService.class), mock(NotificationService.class),
                mock(LoyaltyPointService.class), mock(CorporationService.class), mock(CorporationTracker.class),
                mock(PlaceNameService.class));
    }

    private static SchedulerService scheduler(CharacterService characters, LoyaltyPointService loyalty,
                                               UpdateCooldownDao cooldowns) {
        return new SchedulerService(mock(AuthService.class), characters, mock(PriceService.class),
                mock(AssetService.class), mock(TrackerSnapshotService.class), cooldowns,
                mock(BackupRestoreService.class), mock(KillService.class), mock(SkillService.class),
                mock(NotificationService.class), loyalty, mock(CorporationService.class),
                mock(CorporationTracker.class), mock(PlaceNameService.class));
    }

    private static SchedulerService scheduler(PriceService prices, CharacterService characters,
                                               AssetService assets, TrackerSnapshotService snapshots,
                                               UpdateCooldownDao cooldowns) {
        return new SchedulerService(mock(AuthService.class), characters, prices, assets, snapshots,
                cooldowns, mock(BackupRestoreService.class), mock(KillService.class), mock(SkillService.class),
                mock(NotificationService.class), mock(LoyaltyPointService.class), mock(CorporationService.class),
                mock(CorporationTracker.class), mock(PlaceNameService.class));
    }

    private static EveCharacter character(long id) {
        return new EveCharacter(id, "Pilot", List.of(), Instant.EPOCH);
    }
}
