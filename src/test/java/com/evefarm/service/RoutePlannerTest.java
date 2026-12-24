package com.evefarm.service;

import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMap.Gate;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.Wormhole;
import com.evefarm.model.WormholeFixture;
import com.evefarm.service.RoutePlanner.Preference;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.evefarm.model.StarMapFixture.AHBAZON;
import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.HOME_IN_DELVE;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.system;
import static com.evefarm.service.RoutePlanner.ZARZAKH;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RoutePlannerTest {

    private static final StarMap NEW_EDEN = StarMapFixture.newEden();

    private static List<String> route(StarMap map, long from, long to, Preference preference, Long... avoided) {
        return RoutePlanner.route(map, from, to, preference, Set.of(avoided), Shortcuts.NONE).stream()
                .map(i -> map.system(i).name()).toList();
    }

    @Test
    void theShorterRouteHasTheFewestJumpsAndTheSaferOneStaysInHighSecurity() {
        assertEquals(List.of("Jita", "Perimeter", "Ahbazon", "Amarr"),
                route(NEW_EDEN, JITA, AMARR, Preference.SHORTER));
        assertEquals(List.of("Jita", "Niyabainen", "Urlen", "Ashab", "Amarr"),
                route(NEW_EDEN, JITA, AMARR, Preference.SAFER));
    }

    private static List<String> withWormholes(Preference preference, Wormhole... holes) {
        return RoutePlanner.route(NEW_EDEN, JITA, HOME_IN_DELVE, preference, Set.of(),
                Shortcuts.of(NEW_EDEN, List.of(holes))).stream().map(i -> NEW_EDEN.system(i).name()).toList();
    }

    @Test
    void wormholesLeadWhereNoStargateDoes() {
        assertEquals(List.of("Jita", "Perimeter", "1DQ1-A"), withWormholes(Preference.SHORTER,
                WormholeFixture.fromTurnur(StarMapFixture.PERIMETER, HOME_IN_DELVE)));
        assertEquals(List.of("Jita", "Perimeter", "1DQ1-A"), withWormholes(Preference.SHORTER,
                WormholeFixture.fromThera(StarMapFixture.PERIMETER, "A", "B"),
                WormholeFixture.fromThera(HOME_IN_DELVE, "C", "D")));
    }

    private static List<String> toAmarr(Preference preference, Wormhole... holes) {
        return RoutePlanner.route(NEW_EDEN, JITA, AMARR, preference, Set.of(), Shortcuts.of(NEW_EDEN,
                List.of(holes))).stream().map(i -> NEW_EDEN.system(i).name()).toList();
    }

    @Test
    void theWayThroughTheraCostsTwoJumps() {
        Wormhole jita = WormholeFixture.fromThera(JITA, "A", "B");

        assertEquals(List.of("Jita", "Amarr"), toAmarr(Preference.SHORTER, jita,
                WormholeFixture.fromThera(AMARR, "C", "D")));
        assertEquals(List.of("Jita", "Perimeter", "Ahbazon", "Amarr"), toAmarr(Preference.SHORTER, jita,
                WormholeFixture.fromThera(StarMapFixture.ASHAB, "C", "D")));
    }

    @Test
    void theSaferRouteAcceptsTheHubsYouChoseButNoOtherSystemWithLowSecurity() {
        assertEquals(List.of("Jita", "Amarr"), toAmarr(Preference.SAFER, WormholeFixture.fromThera(JITA, "A", "B"),
                WormholeFixture.fromThera(AMARR, "C", "D")));
        assertEquals(List.of("Jita", "1DQ1-A", "Amarr"), toAmarr(Preference.SAFER,
                WormholeFixture.fromTurnur(HOME_IN_DELVE, JITA), WormholeFixture.fromTurnur(HOME_IN_DELVE, AMARR)));
        assertEquals(List.of("Jita", "Niyabainen", "Urlen", "Ashab", "Amarr"), toAmarr(Preference.SAFER,
                WormholeFixture.fromThera(JITA, "A", "B"), WormholeFixture.fromThera(AHBAZON, "C", "D")));
    }

    @Test
    void theLessSecureRouteStaysInLowSecurity() {
        StarMap map = new StarMap(List.of(system(1, "Start", 0.9, "A", "A", 0, 0),
                system(2, "High", 0.9, "A", "A", 1, 0), system(3, "Low One", 0.4, "A", "A", 0, 1),
                system(4, "Low Two", 0.3, "A", "A", 1, 1), system(5, "Null", -0.2, "A", "A", 0, 2),
                system(6, "End", 0.9, "A", "A", 2, 0)),
                List.of(new Gate(1, 2), new Gate(2, 6), new Gate(1, 3), new Gate(3, 4), new Gate(4, 6),
                        new Gate(1, 5), new Gate(5, 6)), List.of());

        assertEquals(List.of("Start", "Low One", "Low Two", "End"), route(map, 1, 6, Preference.LESS_SECURE));
        assertEquals(List.of("Start", "High", "End"), route(map, 1, 6, Preference.SAFER));
    }

    @Test
    void anAvoidedSystemIsGoneAroundButCanStillBeTheDestination() {
        assertEquals(List.of("Jita", "Niyabainen", "Urlen", "Ashab", "Amarr"),
                route(NEW_EDEN, JITA, AMARR, Preference.SHORTER, AHBAZON));
        assertEquals(List.of("Jita", "Perimeter", "Ahbazon"),
                route(NEW_EDEN, JITA, AHBAZON, Preference.SHORTER, AHBAZON));
    }

    @Test
    void thereIsNoRouteToASystemWithoutStargatesOrOutsideTheMap() {
        assertEquals(List.of(), route(NEW_EDEN, JITA, HOME_IN_DELVE, Preference.SHORTER));
        assertEquals(List.of(), route(NEW_EDEN, JITA, 1, Preference.SHORTER));
        assertEquals(List.of("Jita"), route(NEW_EDEN, JITA, JITA, Preference.SHORTER));
    }

    @Test
    void aRouteStartsOrEndsInZarzakhButNeverGoesThroughIt() {
        StarMap map = new StarMap(List.of(system(1, "West", 0.3, "A", "A", 0, 0),
                system(ZARZAKH, "Zarzakh", -1, "Yasna Zakh", "Yasna Zakh", 1, 0),
                system(2, "East", 0.3, "A", "A", 2, 0), system(3, "South", 0.3, "A", "A", 0, 1),
                system(4, "South East", 0.3, "A", "A", 2, 1)),
                List.of(new Gate(1, ZARZAKH), new Gate(ZARZAKH, 2), new Gate(1, 3), new Gate(3, 4), new Gate(4, 2)),
                List.of());

        assertEquals(List.of("West", "South", "South East", "East"), route(map, 1, 2, Preference.SHORTER));
        assertEquals(List.of("West", "Zarzakh"), route(map, 1, ZARZAKH, Preference.SHORTER));
        assertEquals(List.of("Zarzakh", "East"), route(map, ZARZAKH, 2, Preference.SHORTER));
    }
}
