package com.evefarm.service;

import com.evefarm.esi.StarMapApi;
import com.evefarm.esi.StarMapApi.Reading;
import com.evefarm.model.SystemHolder;
import com.evefarm.model.SystemKills;
import com.evefarm.model.WarfareSystem;
import com.evefarm.service.StarMapLiveService.Live;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.evefarm.model.StarMapFixture.HOME_IN_DELVE;
import static com.evefarm.model.StarMapFixture.JITA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StarMapLiveServiceTest {

    private static final Instant START = Instant.parse("2026-12-23T12:00:00Z");
    private static final long ALLIANCE = 99_003_581L;
    private static final long CALDARI = 500_001L;
    private static final Map<Long, SystemKills> KILLS = Map.of(JITA, new SystemKills(17, 7, 62));

    private final StarMapApi api = mock(StarMapApi.class);
    private final Clock clock = mock(Clock.class);
    private final StarMapLiveService service = new StarMapLiveService(api, ids -> ids.stream()
            .collect(Collectors.toMap(id -> id, id -> "Name of " + id)), clock);

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(START);
        doReturn(reading(KILLS, 10, 50)).when(api).kills();
        doReturn(reading(Map.of(JITA, 2_547), 2, 58)).when(api).jumps();
        doReturn(reading(Map.of(HOME_IN_DELVE, new SystemHolder(ALLIANCE, 6.0, null, null)), 0, 5)).when(api)
                .holders();
        doReturn(reading(List.of(), 0, 5)).when(api).incursions();
        doReturn(reading(Map.of(1L, new WarfareSystem(CALDARI, 0.4)), 0, 30)).when(api).warfare();
    }

    private static <T> Reading<T> reading(T value, int age, int freshFor) {
        return new Reading<>(value, Duration.ofMinutes(age), Duration.ofMinutes(freshFor));
    }

    private void minutesLater(int minutes) {
        when(clock.instant()).thenReturn(START.plus(Duration.ofMinutes(minutes)));
    }

    @Test
    void everythingIsReadTogetherWithTheNamesOfWhoHoldsTheSystems() {
        Live live = service.read();

        assertEquals(KILLS, live.kills());
        assertEquals(Map.of(JITA, 2_547), live.jumps());
        assertEquals("Name of " + ALLIANCE, live.name(ALLIANCE));
        assertEquals("Name of " + CALDARI, live.name(CALDARI));
        assertEquals("#7", live.name(7));
        assertEquals(List.of(), live.missing());
        assertEquals(START.minus(Duration.ofMinutes(10)), live.countedAt());
    }

    @Test
    void onlyWhatEveHasRefreshedSinceIsReadAgain() {
        assertTrue(service.isDue());
        service.read();
        assertFalse(service.isDue());

        minutesLater(6);
        assertTrue(service.isDue());
        service.read();

        verify(api, times(2)).holders();
        verify(api, times(2)).incursions();
        verify(api, times(1)).kills();
        verify(api, times(1)).jumps();
        verify(api, times(1)).warfare();
    }

    @Test
    void onePartThatCantBeReadDoesNotHideTheOthersAndIsTriedAgainAMinuteLater() {
        doThrow(new IllegalStateException("EVE is down")).when(api).kills();

        Live live = service.read();

        assertEquals(List.of("the kills"), live.missing());
        assertEquals(Map.of(), live.kills());
        assertEquals(1, live.holders().size());
        assertFalse(service.isDue());

        doReturn(reading(KILLS, 0, 50)).when(api).kills();
        minutesLater(1);
        assertTrue(service.isDue());
        Live again = service.read();
        assertEquals(List.of(), again.missing());
        assertEquals(KILLS, again.kills());
        verify(api, times(1)).jumps();
    }

    @Test
    void whatWasReadBeforeStaysWhileItCantBeReadAgain() {
        service.read();
        doThrow(new IllegalStateException("EVE is down")).when(api).kills();
        minutesLater(51);

        Live live = service.read();

        assertEquals(KILLS, live.kills());
        assertEquals(List.of("the kills"), live.missing());
    }
}
