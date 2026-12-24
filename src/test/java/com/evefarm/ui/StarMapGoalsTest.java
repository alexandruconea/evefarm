package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StarMapGoalsTest {

    private static final long HAULER = 1;
    private static final long SCOUT = 2;

    private final StarMapGoals goals = new StarMapGoals();

    @Test
    void thePlannedRouteIsForEverybodyAndWhatIsSentForOne() {
        goals.planned(10L);
        goals.sent(SCOUT, List.of(20L), true);

        assertEquals(List.of(10L), goals.of(HAULER));
        assertEquals(List.of(20L), goals.of(SCOUT));
    }

    @Test
    void theLastThingYouAskedForCounts() {
        goals.sent(SCOUT, List.of(20L), true);
        goals.planned(null);
        assertEquals(List.of(20L), goals.of(SCOUT));

        goals.planned(10L);
        assertEquals(List.of(10L), goals.of(SCOUT));

        goals.planned(null);
        assertEquals(List.of(), goals.of(SCOUT));
    }

    @Test
    void waypointsComeAfterTheDestination() {
        goals.planned(10L);
        goals.sent(SCOUT, List.of(20L), false);
        goals.sent(SCOUT, List.of(30L), false);
        assertEquals(List.of(10L, 20L, 30L), goals.of(SCOUT));

        goals.sent(SCOUT, List.of(40L), true);
        assertEquals(List.of(40L), goals.of(SCOUT));
    }

    @Test
    void aReachedStopIsLeftBehindTogetherWithTheOnesBeforeIt() {
        goals.sent(SCOUT, List.of(10L, 20L, 30L), true);

        goals.reached(SCOUT, 99);
        assertEquals(List.of(10L, 20L, 30L), goals.of(SCOUT));

        goals.reached(SCOUT, 20);
        assertEquals(List.of(30L), goals.of(SCOUT));
        goals.sent(SCOUT, List.of(40L), false);
        assertEquals(List.of(30L, 40L), goals.of(SCOUT));

        goals.reached(SCOUT, 40);
        assertEquals(List.of(), goals.of(SCOUT));
    }

    @Test
    void everythingCanBeForgotten() {
        goals.planned(10L);
        goals.sent(SCOUT, List.of(20L), true);

        goals.forget();

        assertEquals(List.of(), goals.of(HAULER));
        assertEquals(List.of(), goals.of(SCOUT));
        goals.planned(30L);
        assertEquals(List.of(30L), goals.of(SCOUT));
    }

    @Test
    void whoArrivesDoesNotEndTheRouteOfTheOthers() {
        goals.planned(10L);

        goals.reached(SCOUT, 10);

        assertEquals(List.of(), goals.of(SCOUT));
        assertEquals(List.of(10L), goals.of(HAULER));
    }
}
