package com.evefarm.service;

import com.evefarm.esi.ScoutApi;
import com.evefarm.model.Wormhole;
import com.evefarm.model.Wormhole.Size;
import com.evefarm.service.WormholeService.Found;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WormholeServiceTest {

    private static final Instant START = Instant.parse("2026-12-24T20:00:00Z");

    private final ScoutApi api = mock(ScoutApi.class);
    private final Clock clock = mock(Clock.class);
    private final WormholeService service = new WormholeService(api, clock);

    private static Wormhole closingAfter(int minutes) {
        return new Wormhole(1, "Thera", "THE-001", 2, "JIT-001", Size.LARGE, START.plus(Duration.ofMinutes(minutes)));
    }

    private Found readAfter(int minutes) {
        when(clock.instant()).thenReturn(START.plus(Duration.ofMinutes(minutes)));
        return service.read();
    }

    @Test
    void theyAreReadEveryFiveMinutesAndClosedOnesDisappearInBetween() {
        when(api.wormholes()).thenReturn(List.of(closingAfter(3), closingAfter(60)));

        assertEquals(new Found(List.of(closingAfter(3), closingAfter(60)), false), readAfter(0));
        assertEquals(new Found(List.of(closingAfter(60)), false), readAfter(4));
        verify(api, times(1)).wormholes();
        readAfter(5);
        verify(api, times(2)).wormholes();
    }

    @Test
    void afterAFailureTheKnownOnesStayAndItTriesAgainInAMinute() {
        when(api.wormholes()).thenReturn(List.of(closingAfter(60))).thenThrow(new IllegalStateException("closed"))
                .thenReturn(List.of());

        readAfter(0);
        assertEquals(new Found(List.of(closingAfter(60)), true), readAfter(5));
        assertEquals(new Found(List.of(), false), readAfter(6));
    }
}
