package com.evefarm.service;

import com.evefarm.auth.AuthService;
import com.evefarm.db.dao.LocationCacheDao;
import com.evefarm.db.dao.LocationCacheDao.FoundPlace;
import com.evefarm.db.dao.LocationCacheDao.UsedPlace;
import com.evefarm.db.dao.WalletJournalDao;
import com.evefarm.esi.Adam4EveApi;
import com.evefarm.esi.IdLookup;
import com.evefarm.esi.UniverseApi;
import com.evefarm.util.CsvTable;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class PlaceNameService {

    private static final Logger LOG = Logger.getLogger(PlaceNameService.class.getName());
    private static final int MOST_QUESTIONS = 20;
    private static final Duration ASK_AGAIN = Duration.ofDays(7);
    private static final Duration LOOK_UP_AGAIN = Duration.ofDays(30);
    private static final Duration BETWEEN_DOWNLOADS = Duration.ofDays(1);
    private static final Duration RETRY_AFTER = Duration.ofHours(1);
    private static final Pattern TAXED_PLANET =
            Pattern.compile(".*\\b(?:for|from|to) (.+?) [IVX]+(?: \\(.+\\))?");

    private final AuthService authService;
    private final LocationNameCacheService locationNameCacheService;
    private final LocationCacheDao locationCacheDao;
    private final WalletJournalDao walletJournalDao;
    private final UniverseApi universeApi;
    private final Adam4EveApi adam4EveApi;
    private final Clock clock;
    private Instant downloadFailedAt = Instant.MIN;

    public PlaceNameService(AuthService authService, LocationNameCacheService locationNameCacheService,
                            LocationCacheDao locationCacheDao, WalletJournalDao walletJournalDao,
                            UniverseApi universeApi, Adam4EveApi adam4EveApi) {
        this(authService, locationNameCacheService, locationCacheDao, walletJournalDao, universeApi, adam4EveApi,
                Clock.systemUTC());
    }

    PlaceNameService(AuthService authService, LocationNameCacheService locationNameCacheService,
                     LocationCacheDao locationCacheDao, WalletJournalDao walletJournalDao, UniverseApi universeApi,
                     Adam4EveApi adam4EveApi, Clock clock) {
        this.authService = authService;
        this.locationNameCacheService = locationNameCacheService;
        this.locationCacheDao = locationCacheDao;
        this.walletJournalDao = walletJournalDao;
        this.universeApi = universeApi;
        this.adam4EveApi = adam4EveApi;
        this.clock = clock;
    }

    public synchronized void findNames(Collection<Long> characterIds) {
        askEveryone(characterIds);
        attempt("look for structures in the corporations' assets",
                () -> save(locationCacheDao.placesInCorporationAssets()));
        attempt("look for structures in Adam4EVE's list", this::lookInPublicList);
        attempt("tell where planetary goods are", this::followPlanetaryTaxes);
    }

    private static void attempt(String what, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Couldn't " + what, e);
        }
    }

    private void askEveryone(Collection<Long> characterIds) {
        int left = MOST_QUESTIONS;
        for (long characterId : characterIds) {
            try {
                List<Long> places = locationCacheDao.placesToAskAbout(characterId, clock.instant().minus(ASK_AGAIN),
                        left);
                if (!places.isEmpty()) {
                    locationNameCacheService.resolveLocations(places, characterId,
                            authService.getValidAccessToken(characterId));
                    left -= places.size();
                }
            } catch (RuntimeException e) {
                LOG.warning("Couldn't ask for the names of places with character " + characterId + ": "
                        + e.getMessage());
            }
        }
    }

    private void lookInPublicList() {
        Instant now = clock.instant();
        if (downloadFailedAt.isAfter(now.minus(RETRY_AFTER))) {
            return;
        }
        Set<Long> places = locationCacheDao.placesToLookUp(now.minus(LOOK_UP_AGAIN), now.minus(BETWEEN_DOWNLOADS));
        if (places.isEmpty()) {
            return;
        }
        try {
            save(publicPlaces(CsvTable.parse(adam4EveApi.fetchStructures(), ';'), places));
            locationCacheDao.saveLookedUp(places, now);
        } catch (RuntimeException e) {
            downloadFailedAt = now;
            throw e;
        }
    }

    private static List<FoundPlace> publicPlaces(CsvTable list, Set<Long> wanted) {
        List<FoundPlace> found = new ArrayList<>();
        int structures = 0;
        for (List<String> row : list.rows()) {
            Long id = list.number(row, "structureID");
            Long system = list.number(row, "solarSystemID");
            if (id == null || system == null) {
                continue;
            }
            structures++;
            if (wanted.contains(id)) {
                Long type = list.number(row, "typeID");
                found.add(new FoundPlace(id, list.text(row, "name"), system, type == null || type <= 0 ? null : type));
            }
        }
        if (structures == 0) {
            throw new IllegalStateException("No structures found in Adam4EVE's list - has its format changed?");
        }
        return found;
    }

    private void followPlanetaryTaxes() {
        Map<Long, Set<Long>> owners = locationCacheDao.placesWithOnlyPlanetaryGoods().stream()
                .collect(Collectors.groupingBy(UsedPlace::locationId,
                        Collectors.mapping(UsedPlace::characterId, Collectors.toSet())));
        Map<String, Optional<Long>> systemIds = new HashMap<>();
        List<FoundPlace> found = new ArrayList<>();
        owners.forEach((place, characterIds) -> onlySystemTaxedIn(characterIds)
                .flatMap(system -> systemIds.computeIfAbsent(system, universeApi::resolveSolarSystemId))
                .ifPresent(systemId -> found.add(new FoundPlace(place, null, systemId, null))));
        save(found);
    }

    private Optional<String> onlySystemTaxedIn(Set<Long> characterIds) {
        Set<String> systems = null;
        for (long characterId : characterIds) {
            Set<String> taxed = walletJournalDao.planetaryTaxes(characterId).stream()
                    .map(TAXED_PLANET::matcher)
                    .filter(Matcher::matches)
                    .map(planet -> planet.group(1))
                    .collect(Collectors.toCollection(HashSet::new));
            if (systems == null) {
                systems = taxed;
            } else {
                systems.retainAll(taxed);
            }
        }
        return systems != null && systems.size() == 1 ? Optional.of(systems.iterator().next()) : Optional.empty();
    }

    private void save(List<FoundPlace> found) {
        if (found.isEmpty()) {
            return;
        }
        Map<Long, String> systems = new HashMap<>();
        IdLookup.skippingInvalidIds(found.stream().map(FoundPlace::systemId).distinct().toList(),
                universeApi::resolveNames).found().stream()
                .filter(system -> "solar_system".equals(system.category()))
                .forEach(system -> systems.put(system.id(), system.name()));
        locationCacheDao.saveFound(found.stream()
                .filter(place -> systems.containsKey(place.systemId()))
                .map(place -> new FoundPlace(place.locationId(), label(systems.get(place.systemId()), place.name()),
                        place.systemId(), place.typeId()))
                .toList());
    }

    private static String label(String system, String name) {
        return name != null && name.startsWith(system + " - ") ? name : system + " - Private Structure";
    }
}
