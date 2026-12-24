package com.evefarm.service;

import com.evefarm.esi.ScoutApi;
import com.evefarm.model.Wormhole;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class WormholeService {

    private static final Logger LOG = Logger.getLogger(WormholeService.class.getName());
    private static final Duration PAUSE = Duration.ofMinutes(5);
    private static final Duration PAUSE_AFTER_FAILURE = Duration.ofSeconds(50);

    public record Found(List<Wormhole> open, boolean failed) {

        public static final Found NOTHING = new Found(List.of(), false);
    }

    private final ScoutApi api;
    private final Clock clock;
    private List<Wormhole> known = List.of();
    private Instant nextRead = Instant.MIN;
    private boolean failed;

    public WormholeService(ScoutApi api) {
        this(api, Clock.systemUTC());
    }

    WormholeService(ScoutApi api, Clock clock) {
        this.api = api;
        this.clock = clock;
    }

    public synchronized Found read() {
        if (!nextRead.isAfter(clock.instant())) {
            try {
                known = api.wormholes();
                failed = false;
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Couldn't read the wormholes of Thera and Turnur", e);
                failed = true;
            }
            nextRead = clock.instant().plus(failed ? PAUSE_AFTER_FAILURE : PAUSE);
        }
        return new Found(known.stream().filter(hole -> hole.closesAt().isAfter(clock.instant())).toList(), failed);
    }
}
