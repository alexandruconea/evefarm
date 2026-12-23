package com.evefarm.esi;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IdLookupTest {

    private static Function<List<Long>, List<Long>> rejecting(List<Long> invalid, List<List<Long>> calls) {
        return ids -> {
            calls.add(List.copyOf(ids));
            if (ids.stream().anyMatch(invalid::contains)) {
                throw new EsiException(404, "{\"error\":\"Ensure all IDs are valid before resolving\"}");
            }
            return ids;
        };
    }

    @Test
    void anInvalidIdIsLeftOutAndEveryOtherIdIsLookedUp() {
        List<Long> ids = LongStream.rangeClosed(1, 100).boxed().toList();
        List<List<Long>> calls = new ArrayList<>();

        IdLookup.Answer<Long> answer = IdLookup.skippingInvalidIds(ids, rejecting(List.of(42L), calls));

        assertEquals(ids.stream().filter(id -> id != 42L).toList(), answer.found());
        assertEquals(Set.of(), answer.notAsked());
        assertEquals(15, calls.size(), "the batch is halved down to the invalid ID only");
    }

    @Test
    void aLookupWithoutInvalidIdsIsOneCall() {
        List<List<Long>> calls = new ArrayList<>();

        assertEquals(new IdLookup.Answer<>(List.of(1L, 2L, 3L), Set.of()),
                IdLookup.skippingInvalidIds(List.of(1L, 2L, 3L), rejecting(List.of(), calls)));
        assertEquals(1, calls.size());
    }

    @Test
    void otherErrorsAreNotRetried() {
        List<List<Long>> calls = new ArrayList<>();

        assertThrows(EsiException.class, () -> IdLookup.skippingInvalidIds(List.of(1L, 2L), ids -> {
            calls.add(ids);
            throw new EsiException(504, "{\"error\":\"Timeout contacting tranquility\"}");
        }));
        assertEquals(1, calls.size());
    }

    @Test
    void itStopsAskingBeforeSpendingTooMuchOfTheErrorLimit() {
        List<Long> ids = LongStream.rangeClosed(1, 64).boxed().toList();
        List<List<Long>> calls = new ArrayList<>();

        IdLookup.Answer<Long> answer = IdLookup.skippingInvalidIds(ids, rejecting(ids, calls));

        assertEquals(IdLookup.MAX_REJECTED_LOOKUPS, calls.size());
        assertEquals(List.of(), answer.found());
        List<Long> settled = calls.stream().filter(call -> call.size() == 1).map(List::getFirst).toList();
        assertEquals(Set.copyOf(ids.subList(settled.size(), ids.size())), answer.notAsked(),
                "the IDs that weren't settled can be asked about next time");
    }

    @Test
    void theErrorLimitIsSharedByAllTheBatches() {
        List<Long> ids = LongStream.rangeClosed(1, 3L * IdLookup.BATCH_SIZE).boxed().toList();
        List<List<Long>> calls = new ArrayList<>();

        IdLookup.Answer<Long> answer = IdLookup.skippingInvalidIds(ids, rejecting(List.of(1500L), calls));

        assertEquals(ids.stream().filter(id -> id != 1500L).toList(), answer.found());
        assertTrue(calls.stream().allMatch(call -> call.size() <= IdLookup.BATCH_SIZE));

        calls.clear();
        IdLookup.skippingInvalidIds(ids, rejecting(ids, calls));
        assertEquals(IdLookup.MAX_REJECTED_LOOKUPS, calls.size());
    }
}
