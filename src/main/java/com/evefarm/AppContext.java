package com.evefarm;

import com.evefarm.auth.AuthService;
import com.evefarm.db.Database;
import com.evefarm.db.dao.AbyssalRunDao;
import com.evefarm.db.dao.AcceleratorDao;
import com.evefarm.db.dao.AgentDao;
import com.evefarm.db.dao.AssetDao;
import com.evefarm.db.dao.BlueprintDao;
import com.evefarm.db.dao.CharacterDao;
import com.evefarm.db.dao.CharacterSkillDao;
import com.evefarm.db.dao.ContractDao;
import com.evefarm.db.dao.DailyVolumeDao;
import com.evefarm.db.dao.EncounterDao;
import com.evefarm.db.dao.EntityNameCacheDao;
import com.evefarm.db.dao.ImplantBonusDao;
import com.evefarm.db.dao.IndustryCatalogDao;
import com.evefarm.db.dao.IndustryJobDao;
import com.evefarm.db.dao.ItemTypeDao;
import com.evefarm.db.dao.JumpShipDao;
import com.evefarm.db.dao.KillDao;
import com.evefarm.db.dao.LocationCacheDao;
import com.evefarm.db.dao.LoyaltyPointDao;
import com.evefarm.db.dao.LpPurchaseDao;
import com.evefarm.db.dao.MarketOrderDao;
import com.evefarm.db.dao.MiningLedgerDao;
import com.evefarm.db.dao.NotificationDao;
import com.evefarm.db.dao.NpcTypeDao;
import com.evefarm.db.dao.OfficerDao;
import com.evefarm.db.dao.OrderCompetitionDao;
import com.evefarm.db.dao.OreDao;
import com.evefarm.db.dao.PriceCacheDao;
import com.evefarm.db.dao.SavedFilterDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.db.dao.SkillCatalogDao;
import com.evefarm.db.dao.SkillPlanDao;
import com.evefarm.db.dao.SkillPointFilterDao;
import com.evefarm.db.dao.SnapshotDao;
import com.evefarm.db.dao.StandingDao;
import com.evefarm.db.dao.StarMapDao;
import com.evefarm.db.dao.TableColumnStateDao;
import com.evefarm.db.dao.TokenDao;
import com.evefarm.db.dao.TypeCacheDao;
import com.evefarm.db.dao.UpdateCooldownDao;
import com.evefarm.db.dao.WalletJournalDao;
import com.evefarm.db.dao.WalletTransactionDao;
import com.evefarm.esi.Adam4EveApi;
import com.evefarm.esi.AssetsApi;
import com.evefarm.esi.AutopilotApi;
import com.evefarm.esi.ClonesApi;
import com.evefarm.esi.ContractsApi;
import com.evefarm.esi.EsiHttpClient;
import com.evefarm.esi.FuzzworkApi;
import com.evefarm.esi.IndustryApi;
import com.evefarm.esi.IndustryIndexApi;
import com.evefarm.esi.JaniceApi;
import com.evefarm.esi.LocationApi;
import com.evefarm.esi.LoyaltyApi;
import com.evefarm.esi.MarketsApi;
import com.evefarm.esi.ScoutApi;
import com.evefarm.esi.SkillCatalogApi;
import com.evefarm.esi.SkillsApi;
import com.evefarm.esi.StandingsApi;
import com.evefarm.esi.StarMapApi;
import com.evefarm.esi.UniverseApi;
import com.evefarm.esi.WalletApi;
import com.evefarm.service.AbyssLootService;
import com.evefarm.service.AbyssTrackerService;
import com.evefarm.service.AgentImportService;
import com.evefarm.service.AggroWatchService;
import com.evefarm.service.AssetService;
import com.evefarm.service.AutopilotService;
import com.evefarm.service.BackupRestoreService;
import com.evefarm.service.BeltKillMilestoneService;
import com.evefarm.service.BlueprintService;
import com.evefarm.service.BuildRankingService;
import com.evefarm.service.CharacterLocationService;
import com.evefarm.service.CharacterService;
import com.evefarm.service.ContractService;
import com.evefarm.service.EntityNameCacheService;
import com.evefarm.service.EveSettingsService;
import com.evefarm.service.IndustryCatalogService;
import com.evefarm.service.IndustryJobService;
import com.evefarm.service.IndustryMarketService;
import com.evefarm.service.IndustryService;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.JournalService;
import com.evefarm.service.JumpService;
import com.evefarm.service.KillService;
import com.evefarm.service.KillsReportService;
import com.evefarm.service.LocationNameCacheService;
import com.evefarm.service.LoyaltyPointService;
import com.evefarm.service.LpOfferDepthService;
import com.evefarm.service.LpOfferPricingService;
import com.evefarm.service.LpPurchaseService;
import com.evefarm.service.MarketHistoryService;
import com.evefarm.service.MarketOrderService;
import com.evefarm.service.MarketWatchService;
import com.evefarm.service.MiningService;
import com.evefarm.service.NotificationService;
import com.evefarm.service.NpcCatalogService;
import com.evefarm.service.OfficerService;
import com.evefarm.service.OreCatalogService;
import com.evefarm.service.PlaceNameService;
import com.evefarm.service.PriceService;
import com.evefarm.service.SchedulerService;
import com.evefarm.service.SellingFeesService;
import com.evefarm.service.SkillCatalogService;
import com.evefarm.service.SkillService;
import com.evefarm.service.StandingService;
import com.evefarm.service.StarMapLiveService;
import com.evefarm.service.StarMapService;
import com.evefarm.service.TrackerCombinationService;
import com.evefarm.service.CorporationService;
import com.evefarm.service.CorporationTracker;
import com.evefarm.esi.CorporationApi;
import com.evefarm.db.dao.CorporationDao;
import com.evefarm.db.dao.CorporationIndustryDao;
import com.evefarm.db.dao.CorporationMarketDao;
import com.evefarm.db.dao.CorporationSnapshotDao;
import com.evefarm.service.IncomeSources;
import com.evefarm.service.ForecastSettings;
import com.evefarm.service.TrackerSnapshotService;
import com.evefarm.service.TradeHubService;
import com.evefarm.service.TransactionService;
import com.evefarm.service.TypeNameCacheService;
import com.evefarm.service.ValueSummaryService;
import com.evefarm.service.VoiceService;
import com.evefarm.service.WormholeService;
import com.evefarm.update.UpdateInstaller;
import com.evefarm.update.UpdateService;
import com.evefarm.util.AppPaths;

import java.time.Clock;

public final class AppContext {

    public final SettingsDao settingsDao;
    public final CharacterDao characterDao;
    public final TokenDao tokenDao;
    public final AssetDao assetDao;
    public final SnapshotDao snapshotDao;
    public final SkillPointFilterDao skillPointFilterDao;
    public final WalletJournalDao walletJournalDao;
    public final MarketOrderDao marketOrderDao;
    public final SavedFilterDao savedFilterDao;
    public final UpdateCooldownDao updateCooldownDao;
    public final WalletTransactionDao walletTransactionDao;
    public final ContractDao contractDao;
    public final IndustryJobDao industryJobDao;
    public final TableColumnStateDao tableColumnStateDao;
    public final LoyaltyPointDao loyaltyPointDao;
    public final EntityNameCacheDao entityNameCacheDao;
    public final KillDao killDao;
    public final AgentDao agentDao;
    public final EncounterDao encounterDao;
    public final OfficerDao officerDao;
    public final AbyssalRunDao abyssalRunDao;

    public final AuthService authService;
    public final CharacterService characterService;
    public final PriceService priceService;
    public final TypeNameCacheService typeNameCacheService;
    public final LocationNameCacheService locationNameCacheService;
    public final PlaceNameService placeNameService;
    public final EntityNameCacheService entityNameCacheService;
    public final AssetService assetService;
    public final TrackerSnapshotService trackerSnapshotService;
    public final JournalService journalService;
    public final MarketOrderService marketOrderService;
    public final MarketWatchService marketWatchService;
    public final TransactionService transactionService;
    public final ContractService contractService;
    public final IndustryJobService industryJobService;
    public final BlueprintService blueprintService;
    public final MiningService miningService;
    public final StandingService standingService;
    public final SkillCatalogService skillCatalogService;
    public final SkillService skillService;
    public final SellingFeesService sellingFeesService;
    public final IndustryCatalogService industryCatalogService;
    public final IndustryService industryService;
    public final BuildRankingService buildRankingService;
    public final LoyaltyPointService loyaltyPointService;
    public final NpcCatalogService npcCatalogService;
    public final KillService killService;
    public final BeltKillMilestoneService beltKillMilestoneService;
    public final OfficerService officerService;
    public final KillsReportService killsReportService;
    public final AgentImportService agentImportService;
    public final AbyssLootService abyssLootService;
    public final AbyssTrackerService abyssTrackerService;
    public final AggroWatchService aggroWatchService;
    public final VoiceService voiceService;
    public final LpOfferPricingService lpOfferPricingService;
    public final LpOfferDepthService lpOfferDepthService;
    public final MarketHistoryService marketHistoryService;
    public final TradeHubService tradeHubService;
    public final LpPurchaseService lpPurchaseService;
    public final ItemIconService itemIconService;
    public final StarMapService starMapService;
    public final StarMapLiveService starMapLiveService;
    public final WormholeService wormholeService;
    public final JumpService jumpService;
    public final CharacterLocationService characterLocationService;
    public final AutopilotService autopilotService;
    public final ValueSummaryService valueSummaryService;
    public final TrackerCombinationService trackerCombinationService;
    public final CorporationService corporationService;
    public final CorporationTracker corporationTracker;
    public final ForecastSettings forecastSettings;
    public final NotificationService notificationService;
    public final SchedulerService schedulerService;
    public final BackupRestoreService backupRestoreService;
    public final EveSettingsService eveSettingsService;
    public final UpdateService updateService;
    public final UpdateInstaller updateInstaller;

    public AppContext(Database database) {
        this.settingsDao = new SettingsDao(database);
        this.characterDao = new CharacterDao(database);
        this.tokenDao = new TokenDao(database);
        TypeCacheDao typeCacheDao = new TypeCacheDao(database);
        LocationCacheDao locationCacheDao = new LocationCacheDao(database);
        PriceCacheDao priceCacheDao = new PriceCacheDao(database);
        this.assetDao = new AssetDao(database);
        this.snapshotDao = new SnapshotDao(database);
        this.skillPointFilterDao = new SkillPointFilterDao(database);
        this.walletJournalDao = new WalletJournalDao(database);
        this.marketOrderDao = new MarketOrderDao(database);
        this.savedFilterDao = new SavedFilterDao(database);
        this.updateCooldownDao = new UpdateCooldownDao(database);
        this.walletTransactionDao = new WalletTransactionDao(database);
        this.contractDao = new ContractDao(database);
        this.industryJobDao = new IndustryJobDao(database);
        this.tableColumnStateDao = new TableColumnStateDao(database);
        this.loyaltyPointDao = new LoyaltyPointDao(database);
        this.entityNameCacheDao = new EntityNameCacheDao(database);
        this.killDao = new KillDao(database);
        this.agentDao = new AgentDao(database);
        this.encounterDao = new EncounterDao(database);
        this.officerDao = new OfficerDao(database);
        this.abyssalRunDao = new AbyssalRunDao(database);

        this.authService = new AuthService(characterDao, tokenDao);
        this.characterService = new CharacterService(authService, characterDao, settingsDao);

        EsiHttpClient esiHttpClient = new EsiHttpClient();
        AssetsApi assetsApi = new AssetsApi(esiHttpClient);
        WalletApi walletApi = new WalletApi(esiHttpClient);
        ClonesApi clonesApi = new ClonesApi(esiHttpClient);
        MarketsApi marketsApi = new MarketsApi(esiHttpClient);
        ContractsApi contractsApi = new ContractsApi(esiHttpClient);
        IndustryApi industryApi = new IndustryApi(esiHttpClient);
        SkillsApi skillsApi = new SkillsApi(esiHttpClient);
        UniverseApi universeApi = new UniverseApi(esiHttpClient);
        LoyaltyApi loyaltyApi = new LoyaltyApi(esiHttpClient);
        FuzzworkApi fuzzworkApi = new FuzzworkApi();
        JaniceApi janiceApi = new JaniceApi();
        LocationApi locationApi = new LocationApi(esiHttpClient);

        this.priceService = new PriceService(marketsApi, fuzzworkApi, janiceApi, priceCacheDao, typeCacheDao,
                settingsDao);
        this.typeNameCacheService = new TypeNameCacheService(universeApi, typeCacheDao);
        this.locationNameCacheService = new LocationNameCacheService(universeApi, locationCacheDao);
        this.placeNameService = new PlaceNameService(authService, locationNameCacheService, locationCacheDao,
                walletJournalDao, universeApi, new Adam4EveApi());
        this.entityNameCacheService = new EntityNameCacheService(universeApi, entityNameCacheDao);
        this.assetService = new AssetService(authService, assetsApi, typeNameCacheService,
                locationNameCacheService, priceService, assetDao);
        this.loyaltyPointService = new LoyaltyPointService(authService, loyaltyApi, entityNameCacheService,
                entityNameCacheDao, loyaltyPointDao);
        ItemTypeDao itemTypeDao = new ItemTypeDao(database);
        this.npcCatalogService = new NpcCatalogService(fuzzworkApi, new NpcTypeDao(database), itemTypeDao,
                settingsDao, killDao);
        this.killService = new KillService(settingsDao, characterDao, killDao, encounterDao, npcCatalogService);
        this.beltKillMilestoneService = new BeltKillMilestoneService(killDao, settingsDao, npcCatalogService);
        this.officerService = new OfficerService(encounterDao, officerDao, walletJournalDao, itemTypeDao,
                npcCatalogService, priceService, universeApi);
        this.killsReportService = new KillsReportService();
        this.agentImportService = new AgentImportService(fuzzworkApi, agentDao, settingsDao);
        this.abyssLootService = new AbyssLootService(itemTypeDao, priceService, abyssalRunDao);
        this.abyssTrackerService = new AbyssTrackerService(authService, locationApi, typeNameCacheService,
                abyssLootService, abyssalRunDao);
        this.aggroWatchService = new AggroWatchService(killService, characterDao);
        this.voiceService = new VoiceService();
        this.marketHistoryService = new MarketHistoryService(marketsApi, new DailyVolumeDao(database));
        this.tradeHubService = new TradeHubService(marketsApi, marketHistoryService, universeApi);
        SkillCatalogApi skillCatalogApi = new SkillCatalogApi(esiHttpClient);
        this.industryCatalogService = new IndustryCatalogService(fuzzworkApi, skillCatalogApi,
                new IndustryCatalogDao(database), settingsDao);
        this.lpOfferPricingService = new LpOfferPricingService(loyaltyApi, fuzzworkApi, industryCatalogService,
                typeNameCacheService, priceService, marketHistoryService);
        this.lpOfferDepthService = new LpOfferDepthService(marketsApi, universeApi);
        this.itemIconService = new ItemIconService(AppPaths.iconCacheDir());
        this.starMapService = new StarMapService(fuzzworkApi, new StarMapDao(database), settingsDao);
        this.starMapLiveService = new StarMapLiveService(new StarMapApi(esiHttpClient), entityNameCacheService);
        this.wormholeService = new WormholeService(new ScoutApi());
        CharacterSkillDao characterSkillDao = new CharacterSkillDao(database);
        this.jumpService = new JumpService(skillCatalogApi, new JumpShipDao(database), settingsDao, characterService,
                characterSkillDao, priceService);
        this.characterLocationService = new CharacterLocationService(authService, characterService, locationApi);
        this.autopilotService = new AutopilotService(authService, characterDao, new AutopilotApi(esiHttpClient));
        this.trackerSnapshotService = new TrackerSnapshotService(authService, walletApi, clonesApi, marketsApi,
                contractsApi, industryApi, skillsApi, loyaltyPointService, priceService, assetDao,
                snapshotDao, skillPointFilterDao, settingsDao, industryCatalogService);
        this.journalService = new JournalService(authService, walletApi, entityNameCacheService, walletJournalDao);
        this.marketWatchService = new MarketWatchService(authService, marketsApi, new OrderCompetitionDao(database),
                marketOrderDao);
        this.marketOrderService = new MarketOrderService(authService, marketsApi, typeNameCacheService,
                locationNameCacheService, marketOrderDao, priceService, marketWatchService, walletJournalDao);
        this.transactionService = new TransactionService(authService, walletApi, typeNameCacheService,
                locationNameCacheService, entityNameCacheService, walletTransactionDao);
        this.contractService = new ContractService(authService, contractsApi, entityNameCacheService,
                locationNameCacheService, contractDao, typeNameCacheService, priceService);
        this.industryJobService = new IndustryJobService(authService, industryApi, typeNameCacheService,
                locationNameCacheService, industryJobDao);
        this.blueprintService = new BlueprintService(authService, characterDao, industryApi, typeNameCacheService,
                new BlueprintDao(database));
        this.miningService = new MiningService(authService, characterDao, industryApi, typeNameCacheService,
                locationNameCacheService, new MiningLedgerDao(database),
                new OreCatalogService(fuzzworkApi, new OreDao(database), settingsDao), priceService);
        this.standingService = new StandingService(authService, characterDao, new StandingsApi(esiHttpClient),
                entityNameCacheService, new StandingDao(database));
        AcceleratorDao acceleratorDao = new AcceleratorDao(database);
        this.skillCatalogService = new SkillCatalogService(skillCatalogApi,
                new SkillCatalogDao(database), new ImplantBonusDao(database), acceleratorDao, settingsDao);
        this.skillService = new SkillService(authService, characterDao, skillsApi, clonesApi, skillCatalogService,
                characterSkillDao, new SkillPlanDao(database), acceleratorDao);
        this.sellingFeesService = new SellingFeesService(characterService, skillService, standingService);
        this.industryService = new IndustryService(industryCatalogService,
                new IndustryMarketService(new IndustryIndexApi(esiHttpClient), marketsApi), priceService, skillService,
                assetService, sellingFeesService);
        this.valueSummaryService = new ValueSummaryService(snapshotDao, assetDao, characterService,
                walletJournalDao, loyaltyPointDao, npcCatalogService, settingsDao, Clock.systemDefaultZone());
        IncomeSources incomeSources = new IncomeSources(walletJournalDao, walletTransactionDao, industryJobDao,
                industryCatalogService, priceService, miningService, loyaltyPointService, abyssalRunDao,
                new LpPurchaseDao(database),
                npcCatalogService, settingsDao, Clock.systemDefaultZone());
        CorporationDao corporationDao = new CorporationDao(database);
        CorporationMarketDao corporationMarketDao = new CorporationMarketDao(database, Clock.systemUTC());
        CorporationIndustryDao corporationIndustryDao = new CorporationIndustryDao(database);
        this.corporationTracker = new CorporationTracker(corporationDao, corporationMarketDao, corporationIndustryDao,
                new CorporationSnapshotDao(database), industryCatalogService, priceService, Clock.systemDefaultZone());
        this.trackerCombinationService = new TrackerCombinationService(snapshotDao, walletJournalDao, incomeSources,
                settingsDao, corporationTracker, Clock.systemDefaultZone());
        this.forecastSettings = new ForecastSettings(settingsDao);
        this.backupRestoreService = new BackupRestoreService(database, settingsDao, killService::gameLogDirectory);
        this.eveSettingsService = new EveSettingsService(settingsDao);
        this.updateService = new UpdateService(settingsDao);
        this.updateInstaller = new UpdateInstaller(backupRestoreService);
        this.lpPurchaseService = new LpPurchaseService(new LpPurchaseDao(database), walletJournalDao,
                walletTransactionDao, marketOrderDao, assetDao, priceService, marketHistoryService,
                sellingFeesService, settingsDao, lpOfferPricingService, loyaltyPointService, characterService,
                typeNameCacheService);
        this.notificationService = new NotificationService(authService, characterService, industryJobService,
                marketWatchService, skillsApi, contractsApi, typeNameCacheService, new NotificationDao(database),
                settingsDao, lpPurchaseService);
        this.corporationService = new CorporationService(authService, new CorporationApi(esiHttpClient),
                corporationDao, corporationMarketDao,
                corporationIndustryDao, assetService, transactionService, entityNameCacheService,
                typeNameCacheService, locationNameCacheService, Clock.systemDefaultZone());
        this.buildRankingService = new BuildRankingService(industryService, industryCatalogService,
                blueprintService, corporationService, marketHistoryService, priceService);
        this.schedulerService = new SchedulerService(authService, characterService, priceService, assetService,
                trackerSnapshotService, updateCooldownDao, backupRestoreService, killService, skillService,
                notificationService, loyaltyPointService, corporationService, corporationTracker,
                placeNameService);
    }
}
