package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.Wormhole;
import com.evefarm.model.Wormhole.Size;
import com.evefarm.model.WormholeFixture;
import com.evefarm.service.RoutePlanner.Preference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.evefarm.model.StarMapFixture.AHBAZON;
import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.ASHAB;
import static com.evefarm.model.StarMapFixture.HOME_IN_DELVE;
import static com.evefarm.model.StarMapFixture.JITA;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StarMapRouteTest {

    private static final List<Wormhole> THROUGH_THERA = List.of(WormholeFixture.fromThera(JITA, "A", "B"),
            WormholeFixture.fromThera(HOME_IN_DELVE, "C", "D"));

    private final StarMap map = StarMapFixture.newEden();
    private final StarMapRoute route = new StarMapRoute();

    @BeforeEach
    void setUp() {
        route.leaveFrom(map.find(JITA).orElseThrow());
    }

    private String summaryTo(long system) {
        route.goTo(map.find(system).orElseThrow());
        route.plan(map, List.of());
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
    void theSummaryCountsTheraAsAJumpAndNamesIt() {
        route.goTo(map.find(HOME_IN_DELVE).orElseThrow());
        route.use(Wormhole.THERA, true);
        route.plan(map, THROUGH_THERA);
        assertEquals("2 jumps via Thera  ·  1 null", route.summary(map));
    }

    @Test
    void onlyTheWormholesYouChoseAreUsed() {
        route.goTo(map.find(HOME_IN_DELVE).orElseThrow());
        List<Wormhole> open = Stream.concat(THROUGH_THERA.stream(), Stream.of(new Wormhole(Wormhole.TURNUR, "Turnur",
                "E", AMARR, "F", Size.LARGE, WormholeFixture.CLOSES))).toList();

        route.plan(map, open);
        assertEquals(List.of(), route.systems());
        route.use(Wormhole.TURNUR, true);
        route.plan(map, open);
        assertEquals(List.of(), route.systems());
        route.use(Wormhole.THERA, true);
        route.plan(map, open);
        assertEquals(List.of(map.indexOf(JITA), map.indexOf(HOME_IN_DELVE)), route.systems());
        route.use(Wormhole.THERA, false);
        route.plan(map, open);
        assertEquals(List.of(), route.systems());
        assertEquals(Set.of(Wormhole.TURNUR), route.hubs());
    }

    private String comparedWithTheStargates(long destination, List<Wormhole> open) {
        route.goTo(map.find(destination).orElseThrow());
        route.plan(map, open);
        return route.comparison();
    }

    @Test
    void theWayThroughAWormholeIsComparedWithTheStargates() {
        List<Wormhole> toAmarr = List.of(WormholeFixture.fromThera(JITA, "A", "B"),
                WormholeFixture.fromThera(AMARR, "C", "D"));
        assertEquals("", comparedWithTheStargates(AMARR, toAmarr));
        route.use(Wormhole.THERA, true);

        assertEquals("3 jumps through stargates only", comparedWithTheStargates(AMARR, toAmarr));
        route.prefer(Preference.SAFER);
        assertEquals("4 jumps through stargates only", comparedWithTheStargates(AMARR, toAmarr));
        assertEquals("No wormhole makes this way better", comparedWithTheStargates(ASHAB, THROUGH_THERA));
        assertEquals("No way there through stargates only", comparedWithTheStargates(HOME_IN_DELVE, THROUGH_THERA));
        assertEquals("", comparedWithTheStargates(HOME_IN_DELVE, List.of()));
        assertEquals("", comparedWithTheStargates(JITA, THROUGH_THERA));
        route.clear();
        route.plan(map, THROUGH_THERA);
        assertEquals("", route.comparison());
    }

    @Test
    void aRouteNeedsBothEnds() {
        route.plan(map, List.of());
        assertEquals(List.of(), route.systems());
        assertEquals(" ", route.summary(map));
    }

    @Test
    void theEndsCanBeSwapped() {
        summaryTo(AMARR);

        route.swap();
        route.plan(map, List.of());

        assertEquals(map.indexOf(AMARR), route.systems().getFirst());
        assertEquals(map.indexOf(JITA), route.systems().getLast());
    }
}
