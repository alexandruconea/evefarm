package com.evefarm.service;

import com.evefarm.esi.StarMapApi;
import com.evefarm.model.Incursion;
import com.evefarm.model.SystemHolder;
import com.evefarm.model.SystemKills;
import com.evefarm.model.WarfareSystem;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

public final class StarMapLiveService {

    private static final Logger LOG = Logger.getLogger(StarMapLiveService.class.getName());
    private static final Duration SHORTEST_PAUSE = Duration.ofSeconds(50);
    private static final Duration DEFAULT_PAUSE = Duration.ofMinutes(5);

    public record Live(Map<Long, SystemKills> kills, Map<Long, Integer> jumps, Map<Long, SystemHolder> holders,
                       List<Incursion> incursions, Map<Long, WarfareSystem> warfare, Map<Long, String> names,
                       Instant countedAt, List<String> missing) {

        public static final Live NONE = new Live(Map.of(), Map.of(), Map.of(), List.of(), Map.of(), Map.of(),
                null, List.of());

        public String name(long id) {
            return names.getOrDefault(id, "#" + id);
        }
    }

    private final class Part<T> {

        private final String what;
        private final Supplier<StarMapApi.Reading<T>> source;
        private volatile T value;
        private volatile Instant asOf;
        private volatile Instant nextRead = Instant.MIN;
        private volatile boolean failed;

        Part(String what, T nothing, Supplier<StarMapApi.Reading<T>> source) {
            this.what = what;
            this.value = nothing;
            this.source = source;
        }

        boolean isDue() {
            return !nextRead.isAfter(clock.instant());
        }

        void read() {
            try {
                StarMapApi.Reading<T> reading = source.get();
                Instant now = clock.instant();
                Duration freshFor = reading.freshFor() == null ? DEFAULT_PAUSE : reading.freshFor();
                value = reading.value();
                asOf = now.minus(reading.age());
                nextRead = now.plus(freshFor.compareTo(SHORTEST_PAUSE) < 0 ? SHORTEST_PAUSE : freshFor);
                failed = false;
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Couldn't read " + what + " for the map", e);
                nextRead = clock.instant().plus(SHORTEST_PAUSE);
                failed = true;
            }
        }
    }

    private final Function<Collection<Long>, Map<Long, String>> entityNames;
    private final Clock clock;
    private final Part<Map<Long, SystemKills>> kills;
    private final Part<Map<Long, Integer>> jumps;
    private final Part<Map<Long, SystemHolder>> holders;
    private final Part<List<Incursion>> incursions;
    private final Part<Map<Long, WarfareSystem>> warfare;
    private final List<Part<?>> parts;

    public StarMapLiveService(StarMapApi api, EntityNameCacheService entityNameCacheService) {
        this(api, entityNameCacheService::resolveEntityNames, Clock.systemUTC());
    }

    StarMapLiveService(StarMapApi api, Function<Collection<Long>, Map<Long, String>> entityNames, Clock clock) {
        this.entityNames = entityNames;
        this.clock = clock;
        kills = new Part<>("the kills", Map.of(), api::kills);
        jumps = new Part<>("the jumps", Map.of(), api::jumps);
        holders = new Part<>("the sovereignty", Map.of(), api::holders);
        incursions = new Part<>("the incursions", List.of(), api::incursions);
        warfare = new Part<>("the faction warfare", Map.of(), api::warfare);
        parts = List.of(kills, jumps, holders, incursions, warfare);
    }

    public boolean isDue() {
        return parts.stream().anyMatch(Part::isDue);
    }

    public synchronized Live read() {
        List<Part<?>> due = parts.stream().filter(Part::isDue).toList();
        if (!due.isEmpty()) {
            try (ExecutorService executor = Executors.newFixedThreadPool(due.size())) {
                due.forEach(part -> executor.submit(part::read));
            }
        }
        Set<Long> ids = new HashSet<>();
        holders.value.values().forEach(holder -> ids.add(holder.ownerId()));
        warfare.value.values().forEach(system -> ids.add(system.occupierId()));
        Instant countedAt = Stream.of(kills.asOf, jumps.asOf).filter(at -> at != null).min(Instant::compareTo)
                .orElse(null);
        return new Live(kills.value, jumps.value, holders.value, incursions.value, warfare.value,
                ids.isEmpty() ? Map.of() : entityNames.apply(ids), countedAt,
                parts.stream().filter(part -> part.failed).map(part -> part.what).toList());
    }
}
