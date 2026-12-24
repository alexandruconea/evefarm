package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.service.RoutePlanner.Preference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.evefarm.model.StarMapFixture.AHBAZON;
import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.ASHAB;
import static com.evefarm.model.StarMapFixture.HOME_IN_DELVE;
import static com.evefarm.model.StarMapFixture.JITA;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StarMapRouteTest {

    private final StarMap map = StarMapFixture.newEden();
    private final StarMapRoute route = new StarMapRoute();

    @BeforeEach
    void setUp() {
        route.leaveFrom(map.find(JITA).orElseThrow());
    }

    private String summaryTo(long system) {
        route.goTo(map.find(system).orElseThrow());
        route.plan(map);
        return route.summary(map);
    }

    @Test
    void theSummaryCountsTheJumpsByTheSecurityOfTheSystemsYouEnter() {
        assertEquals("3 jumps  ·  2 high, 1 low security", summaryTo(AMARR));
        route.prefer(Preference.SAFER);
        assertEquals("4 jumps  ·  4 high security", summaryTo(AMARR));
        assertEquals("1 jump  ·  1 high security", summaryTo(StarMapFixture.PERIMETER));
        assertEquals("0 jumps", summaryTo(JITA));
    }

    @Test
    void withoutAWayThereTheSummarySaysWhy() {
        assertEquals("There is no way there through stargates.", summaryTo(HOME_IN_DELVE));
        route.avoid(AHBAZON);
        route.avoid(ASHAB);
        assertEquals("There is no way there through stargates around the systems you avoid.", summaryTo(AMARR));
        route.stopAvoiding(ASHAB);
        assertEquals("4 jumps  ·  4 high security", summaryTo(AMARR));
    }

    @Test
    void aRouteNeedsBothEnds() {
        route.plan(map);
        assertEquals(List.of(), route.systems());
        assertEquals(" ", route.summary(map));
    }

    @Test
    void theEndsCanBeSwapped() {
        summaryTo(AMARR);

        route.swap();
        route.plan(map);

        assertEquals(map.indexOf(AMARR), route.systems().getFirst());
        assertEquals(map.indexOf(JITA), route.systems().getLast());
    }
}
