package com.evefarm.esi;

import com.evefarm.util.Chunks;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.logging.Logger;

public final class IdLookup {

    public record Answer<T>(List<T> found, Set<Long> notAsked) {
    }

    private static final Logger LOG = Logger.getLogger(IdLookup.class.getName());
    private static final int INVALID_IDS = 404;
    static final int BATCH_SIZE = 1000;
    static final int MAX_REJECTED_LOOKUPS = 30;

    public static <T> Answer<T> skippingInvalidIds(List<Long> ids, Function<List<Long>, List<T>> lookup) {
        List<T> found = new ArrayList<>();
        Set<Long> notAsked = new HashSet<>();
        Deque<List<Long>> pending = new ArrayDeque<>(Chunks.of(ids, BATCH_SIZE));
        int rejected = 0;
        while (!pending.isEmpty()) {
            List<Long> batch = pending.removeFirst();
            if (rejected == MAX_REJECTED_LOOKUPS) {
                notAsked.addAll(batch);
                continue;
            }
            try {
                found.addAll(lookup.apply(batch));
            } catch (EsiException e) {
                if (e.statusCode() != INVALID_IDS) {
                    throw e;
                }
                rejected++;
                if (batch.size() > 1) {
                    int middle = batch.size() / 2;
                    pending.addFirst(batch.subList(middle, batch.size()));
                    pending.addFirst(batch.subList(0, middle));
                }
            }
        }
        if (!notAsked.isEmpty()) {
            LOG.info("EVE refused " + rejected + " lookups because of invalid IDs - " + notAsked.size() + " of "
                    + ids.size() + " IDs wait for the next update");
        }
        return new Answer<>(found, notAsked);
    }

    private IdLookup() {
    }
}
