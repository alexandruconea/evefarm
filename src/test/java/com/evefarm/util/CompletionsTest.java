package com.evefarm.util;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CompletionsTest {

    private static final List<String> SHIPS = List.of("Caracal Navy Issue", "Raven Navy Issue", "Caracal", "Cerberus");

    @Test
    void theFirstNameThatStartsWithTheTextIsOffered() {
        assertEquals("Caracal Navy Issue", Completions.ofName("caraca", SHIPS));
        assertEquals("Cerberus", Completions.ofName("CE", SHIPS));
        assertNull(Completions.ofName("navy", SHIPS));
        assertNull(Completions.ofName("rifter", SHIPS));
    }

    @Test
    void nothingIsOfferedForNoText() {
        assertNull(Completions.ofName("", SHIPS));
        assertNull(Completions.ofSearch("  ", SHIPS));
        assertEquals(List.of(), Completions.matching(" ", SHIPS, 5));
    }

    @Test
    void aWholeNameIsNotMadeLonger() {
        assertEquals("Caracal", Completions.ofName("caracal", SHIPS));
        assertEquals("Caracal", Completions.ofSearch("caracal", SHIPS));
        assertEquals("Caracal Navy Issue", Completions.ofName("caracal ", SHIPS));
    }

    @Test
    void aSearchAlsoFindsAWordInsideTheName() {
        assertEquals("Navy Issue", Completions.ofSearch("navy", SHIPS));
        assertEquals("Navy Issue", Completions.ofSearch("Navy I", SHIPS));
        assertNull(Completions.ofSearch("avy", SHIPS));
        assertNull(Completions.ofSearch("issue", SHIPS));
        assertEquals("Navy Cap Booster 400",
                Completions.ofSearch("navy", List.of("Raven Navy Issue", "Navy Cap Booster 400")));
    }

    @Test
    void shortNamesComeBeforeLongOnes() {
        assertEquals(List.of("Raven", "Caracal", "Raven Navy Issue", "Caracal Navy Issue"),
                Completions.shortestFirst(Stream.of("Caracal Navy Issue", "Raven Navy Issue", "Caracal", "Raven",
                        "Raven")));
    }

    @Test
    void theNameTypedIsListedFirstThenTheOnesThatStartWithIt() {
        List<String> flownMost = List.of("Raven Navy Issue", "Stormraven", "Raven", "Ravenous", "Gila");

        assertEquals(List.of("Raven", "Raven Navy Issue", "Ravenous", "Stormraven"),
                Completions.matching(" raven", flownMost, 10));
        assertEquals(List.of("Raven", "Raven Navy Issue"), Completions.matching("raven", flownMost, 2));
    }

    @Test
    void theNameFoundMostOftenWinsAndThenTheShortest() {
        assertEquals("Tritanium", Completions.mostFrequent(Map.of("Tritanium", 12, "Trigger", 3)));
        assertEquals("Trigger", Completions.mostFrequent(Map.of("Tritanium", 3, "Trigger", 3)));
        assertNull(Completions.mostFrequent(Map.of()));
    }
}
