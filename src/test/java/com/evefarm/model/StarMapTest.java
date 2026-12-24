package com.evefarm.model;

import com.evefarm.model.StarMap.Gate;
import com.evefarm.model.StarMap.Place;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.ASHAB;
import static com.evefarm.model.StarMapFixture.HOME_IN_DELVE;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static com.evefarm.model.StarMapFixture.system;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapTest {

    private final StarMap map = StarMapFixture.newEden();

    @Test
    void aSystemIsFoundHoweverItsNameIsTyped() {
        assertEquals(JITA, map.find("  jITA ").orElseThrow().id());
        assertTrue(map.find("Jit").isEmpty());
        assertTrue(map.find((String) null).isEmpty());
        assertEquals("Amarr", map.find(AMARR).orElseThrow().name());
        assertEquals(-1, map.indexOf(1));
    }

    @Test
    void aStargateListedFromBothEndsIsOneLinkAndOneToNowhereIsLeftOut() {
        StarMap twice = new StarMap(map.systems(), List.of(new Gate(JITA, PERIMETER), new Gate(PERIMETER, JITA),
                new Gate(JITA, 1)), List.of());

        assertEquals(List.of(new StarMap.Link(twice.indexOf(JITA), twice.indexOf(PERIMETER), true, true)),
                twice.links());
        assertArrayEquals(new int[]{twice.indexOf(PERIMETER)}, twice.neighbors(twice.indexOf(JITA)));
        assertEquals(0, twice.neighbors(twice.indexOf(HOME_IN_DELVE)).length);
    }

    @Test
    void theMapIsCenteredWithNorthUp() {
        StarMap two = new StarMap(List.of(system(1, "South West", 1, "A", "A", 0, 4),
                system(2, "North East", 1, "A", "A", 6, 0)), List.of(), List.of());

        assertEquals(6, two.width(), 1e-9);
        assertEquals(4, two.height(), 1e-9);
        assertEquals(-3, two.x(0), 1e-9);
        assertEquals(2, two.y(0), 1e-9);
        assertEquals(3, two.x(1), 1e-9);
        assertEquals(-2, two.y(1), 1e-9);
    }

    @Test
    void namesThatBeginWithTheTypedTextAreSuggestedFirst() {
        assertEquals(List.of("Amarr", "Antem", "Ashab", "Ahbazon", "Ashab's", "Jita"),
                names(map.suggest("A", 6)));
        assertEquals(List.of("Amarr", "Antem"), names(map.suggest("a", 2)));
        assertEquals(List.of(), map.suggest("  ", 5));
        assertEquals(List.of(), map.suggest(null, 5));
    }

    @Test
    void aConstellationOrARegionGivesAllItsSystems() {
        Place domain = map.suggest("domain", 1).getFirst();
        Place kimotoro = map.suggest("kimotoro", 1).getFirst();

        assertEquals(StarMap.Kind.REGION, domain.kind());
        assertArrayEquals(new int[]{map.indexOf(ASHAB), map.indexOf(AMARR)}, map.systemsOf(domain));
        assertEquals("Constellation  ·  The Forge", kimotoro.detail());
        assertEquals(List.of("Jita", "Perimeter", "Niyabainen", "Urlen"),
                Arrays.stream(map.systemsOf(kimotoro)).mapToObj(i -> map.system(i).name()).toList());
        assertEquals(List.of(), map.suggestSystems("kimotoro", 5));
        assertEquals(List.of("Jita"), names(map.suggestSystems("jita", 5)));
    }

    @Test
    void securityIsRoundedTheWayEveShowsIt() {
        assertEquals("0.5", system(1, "A", 0.45, "A", "A", 0, 0).securityText());
        assertEquals("0.1", system(1, "A", 0.01, "A", "A", 0, 0).securityText());
        assertEquals("-0.4", system(1, "A", -0.386, "A", "A", 0, 0).securityText());
        assertTrue(system(1, "A", 0.45, "A", "A", 0, 0).isHighSecurity());
        assertTrue(system(1, "A", 0, "A", "A", 0, 0).isNullSecurity());
        assertEquals(5, system(1, "A", 0, "A", "A", 0, 0).lightYearsTo(system(2, "B", 0, "A", "A", 3, 4)), 1e-9);
    }

    private static List<String> names(List<Place> places) {
        return places.stream().map(Place::name).toList();
    }
}
