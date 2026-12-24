package com.evefarm.service;

import com.evefarm.db.dao.CharacterSkillDao;
import com.evefarm.db.dao.JumpShipDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.esi.SkillCatalogApi;
import com.evefarm.esi.dto.TypeDetailsDto;
import com.evefarm.esi.dto.TypeGroupDto;
import com.evefarm.model.JumpPilot;
import com.evefarm.model.JumpShip;
import com.evefarm.util.DateUtil;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public final class JumpService {

    private static final Logger LOG = Logger.getLogger(JumpService.class.getName());
    private static final Duration MAX_AGE = Duration.ofDays(30);
    static final Duration RETRY_AFTER = Duration.ofHours(1);
    private static final int SHIP_CATEGORY_ID = 6;
    private static final int PARALLEL_DOWNLOADS = 8;
    private static final int LOW_SLOTS = 12;
    private static final int FUEL_TYPE = 866;
    private static final int RANGE = 867;
    private static final int FUEL_PER_LIGHT_YEAR = 868;
    private static final int FUEL_PERCENT_PER_LEVEL = 1312;
    private static final int FUEL_BAY = 1549;
    private static final int BANNED_IN_HIGH_SECURITY = 1970;
    private static final int FATIGUE_SHARE = 1971;

    private final SkillCatalogApi api;
    private final JumpShipDao jumpShipDao;
    private final SettingsDao settingsDao;
    private final CharacterService characterService;
    private final CharacterSkillDao characterSkillDao;
    private final PriceService priceService;
    private final Clock clock;
    private final Object refreshing = new Object();
    private volatile List<JumpShip> ships;
    private Instant downloadFailedAt = Instant.MIN;

    public JumpService(SkillCatalogApi api, JumpShipDao jumpShipDao, SettingsDao settingsDao,
                       CharacterService characterService, CharacterSkillDao characterSkillDao,
                       PriceService priceService) {
        this(api, jumpShipDao, settingsDao, characterService, characterSkillDao, priceService, Clock.systemUTC());
    }

    JumpService(SkillCatalogApi api, JumpShipDao jumpShipDao, SettingsDao settingsDao,
                CharacterService characterService, CharacterSkillDao characterSkillDao, PriceService priceService,
                Clock clock) {
        this.api = api;
        this.jumpShipDao = jumpShipDao;
        this.settingsDao = settingsDao;
        this.characterService = characterService;
        this.characterSkillDao = characterSkillDao;
        this.priceService = priceService;
        this.clock = clock;
    }

    public List<JumpShip> savedShips() {
        List<JumpShip> known = ships;
        if (known == null) {
            known = jumpShipDao.list();
            ships = known;
        }
        return known;
    }

    public Optional<List<JumpShip>> refreshIfStale() {
        synchronized (refreshing) {
            boolean usable = !savedShips().isEmpty();
            Instant now = clock.instant();
            boolean recent = settingsDao.get(SettingsDao.JUMP_SHIPS_IMPORTED_AT).flatMap(DateUtil::parseInstant)
                    .map(at -> at.plus(MAX_AGE).isAfter(now)).orElse(false);
            if (usable && (recent || downloadFailedAt.isAfter(now.minus(RETRY_AFTER)))) {
                return Optional.empty();
            }
            try {
                jumpShipDao.replaceAll(download());
                settingsDao.set(SettingsDao.JUMP_SHIPS_IMPORTED_AT, now.toString());
                ships = jumpShipDao.list();
                LOG.info("Imported " + ships.size() + " ships with a jump drive");
                return Optional.of(ships);
            } catch (RuntimeException e) {
                if (!usable) {
                    throw e;
                }
                downloadFailedAt = now;
                LOG.log(Level.WARNING, "Couldn't download the ships with a jump drive - using the ones downloaded "
                        + "before", e);
                return Optional.empty();
            }
        }
    }

    private List<JumpShip> download() {
        Map<Integer, JumpShip.Fuel> fuels = new ConcurrentHashMap<>();
        List<Future<List<JumpShip>>> classes = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(PARALLEL_DOWNLOADS)) {
            for (int groupId : api.listGroupIds(SHIP_CATEGORY_ID)) {
                classes.add(executor.submit(() -> shipsOf(groupId, fuels)));
            }
        }
        List<JumpShip> downloaded = classes.stream().flatMap(ships -> read(ships).stream()).toList();
        if (downloaded.isEmpty()) {
            throw new IllegalStateException("EVE returned no ships with a jump drive");
        }
        return downloaded;
    }

    private static List<JumpShip> read(Future<List<JumpShip>> ships) {
        try {
            return ships.get();
        } catch (ExecutionException e) {
            throw new IllegalStateException("Couldn't download the ships with a jump drive", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The download of the ships with a jump drive was interrupted", e);
        }
    }

    private List<JumpShip> shipsOf(int groupId, Map<Integer, JumpShip.Fuel> fuels) {
        TypeGroupDto group = api.getGroup(groupId);
        List<JumpShip> ships = new ArrayList<>();
        for (int typeId : group.types() == null ? List.<Integer>of() : group.types()) {
            TypeDetailsDto type = api.getType(typeId);
            if (!Boolean.TRUE.equals(type.published())) {
                continue;
            }
            Map<Integer, Double> attributes = type.attributes();
            if (attributes.getOrDefault(RANGE, 0.0) <= 0) {
                return List.of();
            }
            int fuelType = (int) Math.round(attributes.getOrDefault(FUEL_TYPE, 0.0));
            ships.add(ship(type, groupId, group.name(), fuels.computeIfAbsent(fuelType, this::fuel)));
        }
        return ships;
    }

    private JumpShip.Fuel fuel(int typeId) {
        TypeDetailsDto fuel = api.getType(typeId);
        return new JumpShip.Fuel(typeId, fuel.name(), fuel.volume() == null ? 0 : fuel.volume());
    }

    private static JumpShip ship(TypeDetailsDto type, int groupId, String group, JumpShip.Fuel fuel) {
        Map<Integer, Double> attributes = type.attributes();
        return new JumpShip(type.typeId(), type.name(), groupId, group, attributes.get(RANGE), fuel,
                attributes.getOrDefault(FUEL_PER_LIGHT_YEAR, 0.0),
                -attributes.getOrDefault(FUEL_PERCENT_PER_LEVEL, 0.0) / 100,
                attributes.getOrDefault(FUEL_BAY, 0.0), attributes.getOrDefault(FATIGUE_SHARE, 1.0),
                (int) Math.round(attributes.getOrDefault(LOW_SLOTS, 0.0)),
                attributes.getOrDefault(BANNED_IN_HIGH_SECURITY, 0.0) == 0,
                SkillCatalogService.requirementsOf(attributes));
    }

    public List<JumpPilot> pilots() {
        Map<Long, Map<Integer, Integer>> levels = characterSkillDao.activeLevels();
        return characterService.listCharactersMainFirst().stream().map(character -> new JumpPilot(
                character.characterId(), character.characterName(),
                levels.getOrDefault(character.characterId(), Map.of()))).toList();
    }

    public Map<Integer, Double> fuelPrices() {
        Set<Integer> fuels = savedShips().stream().map(ship -> ship.fuel().typeId()).collect(Collectors.toSet());
        priceService.ensureFreshPrices(fuels);
        Map<Integer, Double> prices = new HashMap<>();
        fuels.forEach(fuel -> priceService.getUnitPrice(fuel).ifPresent(price -> prices.put(fuel, price)));
        return prices;
    }
}
