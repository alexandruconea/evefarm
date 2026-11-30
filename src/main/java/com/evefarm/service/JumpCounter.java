package com.evefarm.service;

import com.evefarm.esi.UniverseApi;

import java.util.Collection;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public final class JumpCounter {

    private static final Logger LOG = Logger.getLogger(JumpCounter.class.getName());
    private static final int PARALLEL_REQUESTS = 8;
    private static final int NO_ROUTE = Integer.MAX_VALUE;

    private record Route(long from, long to) {
    }

    private final UniverseApi universeApi;
    private final Map<Route, Integer> known = new ConcurrentHashMap<>();

    public JumpCounter(UniverseApi universeApi) {
        this.universeApi = universeApi;
    }

    public Map<Long, Integer> toSystem(Collection<Long> systems, long to, String purpose) {
        try (ExecutorService executor = Executors.newFixedThreadPool(PARALLEL_REQUESTS)) {
            systems.stream().filter(from -> !known.containsKey(new Route(from, to)))
                    .forEach(from -> executor.submit(() -> {
                        try {
                            read(from, to);
                        } catch (RuntimeException e) {
                            LOG.warning("Couldn't read how many jumps system " + from + " is from system " + to
                                    + ", so " + purpose + ": " + e.getMessage());
                        }
                    }));
        }
        return systems.stream().filter(from -> known.containsKey(new Route(from, to)))
                .collect(Collectors.toMap(from -> from, from -> known.get(new Route(from, to))));
    }

    public OptionalInt between(long from, long to) {
        if (from == to) {
            return OptionalInt.of(0);
        }
        Integer jumps = known.get(new Route(from, to));
        if (jumps == null) {
            jumps = read(from, to);
        }
        return jumps == NO_ROUTE ? OptionalInt.empty() : OptionalInt.of(jumps);
    }

    private int read(long from, long to) {
        int jumps = universeApi.jumps(from, to).orElse(NO_ROUTE);
        known.put(new Route(from, to), jumps);
        return jumps;
    }
}
