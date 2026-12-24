package com.evefarm.model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.HOME_IN_DELVE;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static com.evefarm.model.WormholeFixture.fromThera;
import static com.evefarm.model.WormholeFixture.fromTurnur;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShortcutsTest {

    private static final long IN_WORMHOLE_SPACE = 31_001_234L;
    private static final StarMap MAP = StarMapFixture.newEden();

    private static int at(long system) {
        return MAP.indexOf(system);
    }

    @Test
    void twoExitsOfTheraAreTwoJumpsApartInBothDirections() {
        Wormhole jita = fromThera(JITA, "THE-001", "JIT-001");
        Wormhole delve = fromThera(HOME_IN_DELVE, "THE-002", "DEL-001");
        Shortcuts shortcuts = Shortcuts.of(MAP, List.of(jita, delve,
                fromThera(IN_WORMHOLE_SPACE, "THE-003", "WHS-001")));

        assertEquals(Set.of(at(JITA), at(HOME_IN_DELVE)), shortcuts.systems());
        assertEquals(List.of(jita, delve), shortcuts.leg(at(JITA), at(HOME_IN_DELVE)).orElseThrow().holes());
        assertEquals(List.of(delve, jita), shortcuts.leg(at(HOME_IN_DELVE), at(JITA)).orElseThrow().holes());
        assertEquals(1, shortcuts.from(at(JITA)).size());
        assertEquals(3, shortcuts.jumps(List.of(at(PERIMETER), at(JITA), at(HOME_IN_DELVE))));
        assertEquals("JIT-001", jita.signatureIn(JITA));
    }

    @Test
    void anExitOfTurnurIsOneJumpAwayAndBeatsTheWayThroughThera() {
        Wormhole hole = fromTurnur(JITA, HOME_IN_DELVE);
        Shortcuts shortcuts = Shortcuts.of(MAP, List.of(fromThera(JITA, "THE-001", "JIT-001"),
                fromThera(HOME_IN_DELVE, "THE-002", "DEL-001"), hole));

        Shortcuts.Leg there = shortcuts.leg(at(JITA), at(HOME_IN_DELVE)).orElseThrow();
        assertEquals(List.of(hole), there.holes());
        assertFalse(there.isThroughHub());
        assertEquals(List.of(hole), shortcuts.leg(at(HOME_IN_DELVE), at(JITA)).orElseThrow().holes());
        assertEquals(1, shortcuts.jumps(List.of(at(JITA), at(HOME_IN_DELVE))));
        assertEquals(2, shortcuts.at(at(JITA)).size());
        assertEquals("TUR-001", hole.signatureIn(JITA));
    }

    @Test
    void aStargateIsUsedBeforeAWormholeToTheSameSystem() {
        Shortcuts shortcuts = Shortcuts.of(MAP, List.of(fromTurnur(JITA, PERIMETER)));

        assertTrue(shortcuts.leg(at(JITA), at(PERIMETER)).isEmpty());
        assertEquals(1, shortcuts.at(at(PERIMETER)).size());
        assertTrue(shortcuts.leg(at(JITA), at(AMARR)).isEmpty());
    }
}
