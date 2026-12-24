package com.evefarm.service;

import com.evefarm.db.dao.AssetDao;
import com.evefarm.db.dao.LoyaltyPointDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.db.dao.SnapshotDao;
import com.evefarm.db.dao.WalletJournalDao;
import com.evefarm.db.dao.WalletJournalDao.MissionIncomeEntry;
import com.evefarm.model.AssetRow;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.LpGain;
import com.evefarm.model.TrackerSnapshot;
import com.evefarm.model.ValueSummary;
import com.evefarm.model.ValueSummary.Item;
import com.evefarm.model.ValueSummary.Today;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class ValueSummaryService {

    private static final String CATEGORY_SHIP = "Ship";
    private static final String CATEGORY_MODULE = "Module";

    private final SnapshotDao snapshotDao;
    private final AssetDao assetDao;
    private final CharacterService characterService;
    private final WalletJournalDao walletJournalDao;
    private final LoyaltyPointDao loyaltyPointDao;
    private final NpcCatalogService npcCatalogService;
    private final SettingsDao settingsDao;
    private final Clock clock;

    public ValueSummaryService(SnapshotDao snapshotDao, AssetDao assetDao, CharacterService characterService,
                               WalletJournalDao walletJournalDao, LoyaltyPointDao loyaltyPointDao,
                               NpcCatalogService npcCatalogService, SettingsDao settingsDao, Clock clock) {
        this.snapshotDao = snapshotDao;
        this.assetDao = assetDao;
        this.characterService = characterService;
        this.walletJournalDao = walletJournalDao;
        this.loyaltyPointDao = loyaltyPointDao;
        this.npcCatalogService = npcCatalogService;
        this.settingsDao = settingsDao;
        this.clock = clock;
    }

    public ValueSummary summarizeCharacter(long characterId) {
        return summary(snapshotDao.findLatest(characterId).stream().toList(), today(characterId),
                Set.of(characterId));
    }

    public ValueSummary summarizeGrandTotal() {
        List<TrackerSnapshot> latest = characterService.listCharacters().stream()
                .map(EveCharacter::characterId)
                .map(snapshotDao::findLatest)
                .flatMap(Optional::stream)
                .toList();
        return summary(latest, today(null), null);
    }

    private Today today(Long characterId) {
        ZoneId zone = clock.getZone();
        LocalDate date = LocalDate.now(clock);
        Instant since = date.atStartOfDay(zone).toInstant().minus(MissionIncome.TURN_IN_BEFORE);
        List<MissionIncomeEntry> entries = walletJournalDao.findMissionIncome(since).stream()
                .filter(entry -> characterId == null || entry.characterId() == characterId)
                .toList();
        List<LpGain> gains = loyaltyPointDao.listGains().stream()
                .filter(gain -> characterId == null || gain.characterId() == characterId)
                .toList();
        MissionIncome.Totals totals = MissionIncome.report(
                MissionIncome.classify(entries, npcCatalogService.catalog()::isMissionNpc), gains, date, date, zone)
                .totals();
        return new Today(totals.isk(), totals.lp(), settingsDao.getDouble(SettingsDao.LP_STORE_TARGET_ISK_PER_LP,
                SettingsDao.DEFAULT_LP_STORE_TARGET_ISK_PER_LP));
    }

    private ValueSummary summary(List<TrackerSnapshot> snapshots, Today today, Set<Long> characterIds) {
        Map<String, Double> parts = new LinkedHashMap<>();
        TrackerSnapshot.VALUE_PARTS.forEach((name, value) ->
                parts.put(name, snapshots.stream().mapToDouble(value).sum()));
        return new ValueSummary(parts, today, best(characterIds, null), best(characterIds, CATEGORY_SHIP),
                best(characterIds, CATEGORY_MODULE));
    }

    private Item best(Set<Long> characterIds, String category) {
        return assetDao.mostValuable(characterIds, category).map(ValueSummaryService::item).orElse(null);
    }

    static Item item(AssetRow row) {
        return new Item(row.typeId(), row.typeName(), row.unitPrice());
    }
}
