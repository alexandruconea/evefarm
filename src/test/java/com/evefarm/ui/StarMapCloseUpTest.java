package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import org.junit.jupiter.api.Test;

import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import static com.evefarm.model.StarMapFixture.system;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapCloseUpTest {

    private static StarSystem at(long id, double column, double row) {
        return system(id, "S" + id, 0.5, "Home", "Home", column, row);
    }

    private static StarMapCloseUp of(List<StarSystem> systems, long... gates) {
        List<StarMap.Gate> all = new ArrayList<>();
        for (int i = 0; i < gates.length; i += 2) {
            all.add(new StarMap.Gate(gates[i], gates[i + 1]));
        }
        return new StarMapCloseUp(new StarMap(systems, all, List.of()));
    }

    private static final StarMapCloseUp TWO_PARTS = of(List.of(at(1, 0, 0), at(2, 1, 0), at(3, 30, 0), at(4, 31, 0),
            at(5, 31, 1)), 1, 2, 2, 3, 3, 4, 4, 5);

    @Test
    void whatIsFarAwayComesNextToItsGate() {
        Map<Integer, Point2D> places = TWO_PARTS.places(0, Set.of(0, 1, 2, 3, 4), List.of());

        assertEquals(Set.of(0, 1, 2, 3, 4), places.keySet());
        assertEquals(1, places.get(0).distance(places.get(1)), 0.001);
        assertEquals(1.3, places.get(1).distance(places.get(2)), 0.001);
        assertEquals(1, places.get(3).getX() - places.get(2).getX(), 0.001);
        assertEquals(1, places.get(4).getY() - places.get(3).getY(), 0.001);
    }

    @Test
    void theGateLooksTheSameFromBothSides() {
        Map<Integer, Point2D> before = TWO_PARTS.places(1, Set.of(1, 2), List.of());
        Map<Integer, Point2D> after = TWO_PARTS.places(2, Set.of(1, 2), List.of());

        assertEquals(before.get(2).getX() - before.get(1).getX(), after.get(2).getX() - after.get(1).getX(), 0.001);
        assertEquals(before.get(2).getY() - before.get(1).getY(), after.get(2).getY() - after.get(1).getY(), 0.001);
        assertEquals(TWO_PARTS.step(1, 2).getX(), -TWO_PARTS.step(2, 1).getX(), 0.001);
    }

    @Test
    void itGoesWhereThereIsRoomAndCrossesNoOtherGate() {
        StarMapCloseUp closeUp = of(List.of(at(1, 0, 0), at(2, 1, -1), at(3, 1, 1), at(4, 40, 0)), 1, 2, 1, 3, 2, 3,
                1, 4);

        Point2D step = closeUp.step(0, 3);

        assertTrue(step.distance(0, 0) < 2.6);
        assertFalse(new Line2D.Double(0, 0, step.getX(), step.getY()).intersectsLine(1, -1, 1, 1));
    }

    @Test
    void itKeepsOffTheOtherSystems() {
        StarMapCloseUp closeUp = of(List.of(at(1, 0, 0), at(2, 0, 2), at(3, 1.9, 2), at(4, 1.9, 0), at(5, 40, 0)),
                1, 2, 2, 3, 3, 4, 1, 5);

        Map<Integer, Point2D> places = closeUp.places(0, Set.of(0, 1, 2, 3, 4), List.of());

        assertTrue(places.get(4).distance(places.get(3)) >= 0.85, "too close");
    }

    @Test
    void whatHasNoRoomIsLeftOut() {
        List<StarSystem> systems = new ArrayList<>();
        List<Long> gates = new ArrayList<>();
        for (int i = 0; i < 81; i++) {
            systems.add(at(i + 1, i % 9, i / 9));
            if (i % 9 > 0) {
                gates.addAll(List.of((long) i, i + 1L));
            }
            if (i >= 9) {
                gates.addAll(List.of(i - 8L, i + 1L));
            }
        }
        systems.add(at(82, 60, 4));
        gates.addAll(List.of(41L, 82L));
        StarMapCloseUp closeUp = of(systems, gates.stream().mapToLong(Long::longValue).toArray());
        Set<Integer> all = new HashSet<>(IntStream.range(0, 82).boxed().toList());

        assertFalse(closeUp.places(40, all, List.of()).containsKey(81));
        assertTrue(closeUp.places(40, Set.of(40, 81), List.of()).containsKey(81));
    }

    @Test
    void theWayHasTheFirstChoice() {
        StarMapCloseUp closeUp = of(List.of(at(1, 0, 0), at(2, 30, 0), at(3, 30.0, 40)), 1, 2, 1, 3);

        assertEquals(List.of(0, 2, 1), List.copyOf(closeUp.places(0, Set.of(0, 1, 2), List.of(0, 2)).keySet()));
        assertEquals(List.of(0, 1, 2), List.copyOf(closeUp.places(0, Set.of(0, 1, 2), List.of()).keySet()));
    }
}
