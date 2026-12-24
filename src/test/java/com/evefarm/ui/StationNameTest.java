package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StationNameTest {

    @Test
    void aStationIsNamedWithoutItsSystemAndItsPlace() {
        assertEquals(new StationName("IV - Moon 4", "Caldari Navy Assembly Plant"),
                StationName.of("Jita IV - Moon 4 - Caldari Navy Assembly Plant", "Jita"));
        assertEquals(new StationName("X - Moon 1", "Sanctuary"),
                StationName.of("New Caldari X - Moon 1 - Sanctuary", "New Caldari"));
    }

    @Test
    void aPlanetAloneIsCalledAPlanet() {
        assertEquals(new StationName("Planet II", "Trade Embassy"), StationName.of("Jita II - Trade Embassy", "Jita"));
        assertEquals(new StationName("Planet VIII (Oris)", "Emperor Family Academy"),
                StationName.of("Amarr VIII (Oris) - Emperor Family Academy", "Amarr"));
    }

    @Test
    void theFewNamesWithoutAPlanetAreReadToo() {
        assertEquals(new StationName("Deathless Custodians", "The Fulcrum"),
                StationName.of("Zarzakh - Deathless Custodians - The Fulcrum", "Zarzakh"));
        assertEquals(new StationName("", "Starkmanir Council Hall of Restoration"),
                StationName.of("Starkman Prime - Starkmanir Council Hall of Restoration", "Starkman Prime"));
        assertEquals(new StationName("", "Outpost"), StationName.of("Outpost", "Jita"));
    }

    @Test
    void stationsAreInTheOrderOfTheirPlanetsAndMoons() {
        List<String> ordered = List.of("Jita - Wreck", "Jita II - Embassy", "Jita IV - Center", "Jita IV - Moon 4 - A",
                "Jita IV - Moon 4 - B", "Jita IV - Moon 11 - Support", "Jita V - Moon 2 - Refinery",
                "Jita IX (Old) - Moon 1 - Depot", "Jita XIV - Office");

        assertEquals(ordered.stream().map(name -> StationName.of(name, "Jita")).toList(),
                Stream.of(7, 3, 8, 0, 5, 2, 6, 1, 4).map(ordered::get).map(name -> StationName.of(name, "Jita"))
                        .sorted(StationName.BY_ORBIT).toList());
    }
}
