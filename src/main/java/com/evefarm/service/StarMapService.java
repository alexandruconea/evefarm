package com.evefarm.service;

import com.evefarm.db.dao.SettingsDao;
import com.evefarm.db.dao.StarMapDao;
import com.evefarm.esi.FuzzworkApi;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.model.StationService;
import com.evefarm.util.CsvTable;
import com.evefarm.util.DateUtil;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class StarMapService {

    private static final Logger LOG = Logger.getLogger(StarMapService.class.getName());
    private static final Duration MAX_AGE = Duration.ofDays(30);
    static final Duration RETRY_AFTER = Duration.ofHours(1);
    private static final long FIRST_WORMHOLE_REGION = 11_000_000L;
    private static final Set<Long> JOVE_REGIONS = Set.of(10_000_004L, 10_000_017L, 10_000_019L);
    private static final int PARALLEL_DOWNLOADS = 5;
    private static final Pattern PLANET_NUMBER = Pattern.compile("^(?:(?! - ).)+ (\\d{1,2})(?= - |$)");
    private static final List<String> ROMAN = List.of("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX");
    private static final String SYSTEMS = "mapSolarSystems.csv";
    private static final String CONSTELLATIONS = "mapConstellations.csv";
    private static final String REGIONS = "mapRegions.csv";
    private static final String GATES = "mapSolarSystemJumps.csv";
    private static final String STATIONS = "staStations.csv";
    private static final String SERVICES = "staOperationServices.csv";
    private static final String CORPORATIONS = "crpNPCCorporations.csv";
    private static final String FACTIONS = "chrFactions.csv";

    public record MyData(Map<Long, Double> assets, Map<Long, Double> stationAssets, Map<Long, Integer> npcKills) {

        public static final MyData NONE = new MyData(Map.of(), Map.of(), Map.of());
    }

    private final FuzzworkApi fuzzworkApi;
    private final StarMapDao starMapDao;
    private final SettingsDao settingsDao;
    private final Clock clock;
    private final Object refreshing = new Object();
    private StarMap map;
    private Instant downloadFailedAt = Instant.MIN;

    public StarMapService(FuzzworkApi fuzzworkApi, StarMapDao starMapDao, SettingsDao settingsDao) {
        this(fuzzworkApi, starMapDao, settingsDao, Clock.systemUTC());
    }

    StarMapService(FuzzworkApi fuzzworkApi, StarMapDao starMapDao, SettingsDao settingsDao, Clock clock) {
        this.fuzzworkApi = fuzzworkApi;
        this.starMapDao = starMapDao;
        this.settingsDao = settingsDao;
        this.clock = clock;
    }

    public synchronized StarMap saved() {
        if (map == null) {
            map = starMapDao.load();
        }
        return map;
    }

    private synchronized void use(StarMap downloaded) {
        map = downloaded;
    }

    public Optional<StarMap> refreshIfStale() {
        synchronized (refreshing) {
            return refresh();
        }
    }

    private Optional<StarMap> refresh() {
        boolean usable = !saved().isEmpty();
        Instant now = clock.instant();
        boolean recent = settingsDao.get(SettingsDao.STAR_MAP_IMPORTED_AT).flatMap(DateUtil::parseInstant)
                .map(at -> at.plus(MAX_AGE).isAfter(now)).orElse(false);
        if (usable && (recent || downloadFailedAt.isAfter(now.minus(RETRY_AFTER)))) {
            return Optional.empty();
        }
        try {
            StarMap downloaded = download();
            starMapDao.replaceAll(downloaded.systems(), downloaded.links().stream()
                    .map(link -> new StarMap.Gate(downloaded.system(link.from()).id(),
                            downloaded.system(link.to()).id())).toList(), downloaded.stations());
            settingsDao.set(SettingsDao.STAR_MAP_IMPORTED_AT, now.toString());
            use(downloaded);
            LOG.info("Imported a star map of " + downloaded.size() + " systems");
            return Optional.of(downloaded);
        } catch (RuntimeException e) {
            if (!usable) {
                throw e;
            }
            downloadFailedAt = now;
            LOG.log(Level.WARNING, "Couldn't download the star map - using the one downloaded before", e);
            return Optional.empty();
        }
    }

    public MyData myData() {
        StarMap current = saved();
        Map<Long, Integer> kills = new HashMap<>();
        starMapDao.npcKillsBySystem().forEach((name, count) -> current.find(name)
                .ifPresent(system -> kills.merge(system.id(), count, Integer::sum)));
        Map<Long, Double> bySystem = new HashMap<>();
        Map<Long, Double> byStation = new HashMap<>();
        starMapDao.assetValues().forEach(owned -> {
            bySystem.merge(owned.systemId(), owned.value(), Double::sum);
            byStation.put(owned.locationId(), owned.value());
        });
        return new MyData(bySystem, byStation, kills);
    }

    private StarMap download() {
        Map<String, Future<String>> downloads = new HashMap<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(PARALLEL_DOWNLOADS)) {
            for (String file : List.of(SYSTEMS, CONSTELLATIONS, REGIONS, GATES, STATIONS, SERVICES, CORPORATIONS,
                    FACTIONS)) {
                downloads.put(file, executor.submit(() -> fuzzworkApi.fetchStaticDataCsv(file)));
            }
        }
        Map<String, String> files = new HashMap<>();
        downloads.forEach((file, content) -> files.put(file, read(content)));
        StarMap parsed = parse(files);
        if (parsed.isEmpty() || parsed.links().isEmpty()) {
            throw new IllegalStateException("No systems or stargates found in the static data - has its format "
                    + "changed?");
        }
        return parsed;
    }

    private static String read(Future<String> file) {
        try {
            return file.get();
        } catch (ExecutionException e) {
            throw new IllegalStateException("Couldn't download the star map", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The download of the star map was interrupted", e);
        }
    }

    static StarMap parse(Map<String, String> files) {
        List<StarSystem> systems = systems(CsvTable.parse(files.get(SYSTEMS)),
                names(files.get(CONSTELLATIONS), "constellationID", "constellationName"),
                names(files.get(REGIONS), "regionID", "regionName"));
        Set<Long> shown = new HashSet<>();
        systems.forEach(system -> shown.add(system.id()));

        List<StarMap.Gate> gates = new ArrayList<>();
        CsvTable gateTable = CsvTable.parse(files.get(GATES));
        for (List<String> row : gateTable.rows()) {
            Long from = gateTable.number(row, "fromSolarSystemID");
            Long to = gateTable.number(row, "toSolarSystemID");
            if (from != null && to != null && shown.contains(from) && shown.contains(to)) {
                gates.add(new StarMap.Gate(from, to));
            }
        }
        return new StarMap(systems, gates, stations(CsvTable.parse(files.get(STATIONS)), shown,
                owners(CsvTable.parse(files.get(CORPORATIONS)), names(files.get(FACTIONS), "factionID", "factionName")),
                services(CsvTable.parse(files.get(SERVICES)))));
    }

    private static List<StarMap.Station> stations(CsvTable table, Set<Long> shown, Map<Long, StarMap.Owner> owners,
                                                  Map<Long, Set<StationService>> services) {
        List<StarMap.Station> stations = new ArrayList<>();
        for (List<String> row : table.rows()) {
            Long id = table.number(row, "stationID");
            Long system = table.number(row, "solarSystemID");
            String name = table.text(row, "stationName");
            if (id != null && name != null && system != null && shown.contains(system)) {
                stations.add(new StarMap.Station(id, system, asInEve(name), table.number(row, "stationTypeID"),
                        owners.get(table.number(row, "corporationID")),
                        services.getOrDefault(table.number(row, "operationID"), Set.of())));
            }
        }
        return stations;
    }

    private static Map<Long, StarMap.Owner> owners(CsvTable table, Map<Long, String> factions) {
        Map<Long, StarMap.Owner> owners = new HashMap<>();
        for (List<String> row : table.rows()) {
            Long id = table.number(row, "corporationID");
            String name = table.text(row, "corporationName");
            Long faction = table.number(row, "factionID");
            if (id != null && name != null) {
                owners.put(id, new StarMap.Owner(id, name, faction, factions.get(faction)));
            }
        }
        return owners;
    }

    private static Map<Long, Set<StationService>> services(CsvTable table) {
        Map<Long, Set<StationService>> services = new HashMap<>();
        for (List<String> row : table.rows()) {
            Long operation = table.number(row, "operationID");
            Long id = table.number(row, "serviceID");
            Arrays.stream(StationService.values()).filter(service -> id != null && service.id() == id)
                    .forEach(service -> services.computeIfAbsent(operation, key -> EnumSet.noneOf(StationService.class))
                            .add(service));
        }
        return services;
    }

    static String asInEve(String stationName) {
        Matcher planet = PLANET_NUMBER.matcher(stationName);
        if (!planet.find()) {
            return stationName;
        }
        int number = Integer.parseInt(planet.group(1));
        return stationName.substring(0, planet.start(1)) + "X".repeat(number / 10) + ROMAN.get(number % 10)
                + stationName.substring(planet.end(1));
    }

    private static List<StarSystem> systems(CsvTable table, Map<Long, String> constellations,
                                            Map<Long, String> regions) {
        List<StarSystem> systems = new ArrayList<>();
        for (List<String> row : table.rows()) {
            Long id = table.number(row, "solarSystemID");
            String name = table.text(row, "solarSystemName");
            Double security = table.decimal(row, "security");
            Long constellation = table.number(row, "constellationID");
            Long region = table.number(row, "regionID");
            Double x = table.decimal(row, "x");
            Double y = table.decimal(row, "y");
            Double z = table.decimal(row, "z");
            if (id == null || name == null || security == null || constellation == null || region == null
                    || x == null || y == null || z == null || region >= FIRST_WORMHOLE_REGION
                    || JOVE_REGIONS.contains(region)) {
                continue;
            }
            Double mapX = table.decimal(row, "position2Dx");
            Double mapY = table.decimal(row, "position2Dy");
            boolean placed = mapX != null && mapY != null;
            systems.add(new StarSystem(id, name, security, constellation,
                    constellations.getOrDefault(constellation, "#" + constellation), region,
                    regions.getOrDefault(region, "#" + region), placed ? mapX : x, placed ? mapY : z, x, y, z));
        }
        return systems;
    }

    private static Map<Long, String> names(String csv, String idColumn, String nameColumn) {
        CsvTable table = CsvTable.parse(csv);
        Map<Long, String> names = new HashMap<>();
        for (List<String> row : table.rows()) {
            Long id = table.number(row, idColumn);
            String name = table.text(row, nameColumn);
            if (id != null && name != null) {
                names.put(id, name);
            }
        }
        return names;
    }
}
