package com.evefarm.service;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarMap.Gate;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.StarSystem;
import com.evefarm.service.JumpPlanner.Choice;
import com.evefarm.service.JumpPlanner.Stops;
import com.evefarm.service.JumpPlanner.Way;
import com.evefarm.service.JumpPlanner.Wish;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static com.evefarm.model.StarMapFixture.system;
import static com.evefarm.service.JumpPlanner.NONE;
import static com.evefarm.service.RoutePlanner.ZARZAKH;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JumpPlannerTest {

    private static final int START = 0;
    private static final int NEAR = 1;
    private static final int MIDDLE = 2;
    private static final int ASIDE = 3;
    private static final int END = 4;
    private static final int HARBOR = 5;
    private static final int GATEWAY = 6;
    private static final int SUBURB = 7;
    private static final int CAPITAL = 8;
    private static final int BACK_DOOR = 9;

    private static final StarMap MAP = StarMapFixture.jumpLane();

    private static Wish wish(int from, int to) {
        return new Wish(from, List.of(), to, NONE, 7, Stops.ANYWHERE, Set.of(), Set.of());
    }

    private static Wish through(Wish wish, Integer... stops) {
        return new Wish(wish.from(), List.of(stops), wish.to(), wish.entry(), wish.range(), wish.stops(),
                wish.avoided(), wish.jammed());
    }

    private static Wish stoppingIn(Wish wish, Stops stops) {
        return new Wish(wish.from(), wish.through(), wish.to(), wish.entry(), wish.range(), stops, wish.avoided(),
                wish.jammed());
    }

    private static Wish without(Wish wish, Set<Integer> avoided, Set<Integer> jammed) {
        return new Wish(wish.from(), wish.through(), wish.to(), wish.entry(), wish.range(), wish.stops(), avoided,
                jammed);
    }

    private static List<Integer> stops(Wish wish) {
        return JumpPlanner.plan(MAP, wish).stops();
    }

    private static List<Integer> systems(List<Choice> choices) {
        return choices.stream().map(Choice::system).toList();
    }

    @Test
    void theFewestJumpsComeFirstAndThenTheShortestWay() {
        assertEquals(List.of(START, MIDDLE, END), stops(wish(START, END)));
        assertEquals(List.of(START, NEAR), stops(wish(START, NEAR)));
        assertEquals(List.of(START), stops(wish(START, START)));
    }

    @Test
    void stationsArePreferredOnlyWhileTheNumberOfJumpsStaysTheSame() {
        assertEquals(List.of(START, ASIDE, END), stops(stoppingIn(wish(START, END), Stops.PREFER_STATIONS)));
        assertEquals(List.of(START, MIDDLE, END), stops(stoppingIn(without(wish(START, END), Set.of(ASIDE),
                Set.of()), Stops.PREFER_STATIONS)));
        assertEquals(List.of(START, ASIDE, END), stops(stoppingIn(wish(START, END), Stops.ONLY_STATIONS)));
        assertEquals(List.of(), stops(stoppingIn(without(wish(START, END), Set.of(ASIDE), Set.of()),
                Stops.ONLY_STATIONS)));
    }

    @Test
    void avoidedAndJammedSystemsAreGoneAroundButCanBeChosen() {
        assertEquals(List.of(START, ASIDE, END), stops(without(wish(START, END), Set.of(MIDDLE), Set.of())));
        assertEquals(List.of(START, ASIDE, END), stops(without(wish(START, END), Set.of(), Set.of(MIDDLE))));
        assertEquals(List.of(START, MIDDLE), stops(without(wish(START, MIDDLE), Set.of(MIDDLE), Set.of(MIDDLE))));
        assertEquals(List.of(START, MIDDLE, END),
                stops(through(without(wish(START, END), Set.of(MIDDLE), Set.of()), MIDDLE)));
    }

    @Test
    void theWayGoesThroughTheStopsThatWereChosen() {
        assertEquals(List.of(START, ASIDE, END), stops(through(wish(START, END), ASIDE)));
        assertEquals(List.of(START, NEAR, MIDDLE, END, HARBOR), stops(through(wish(START, HARBOR), NEAR, MIDDLE)));
    }

    @Test
    void anotherStopIsAddedWhereTheWayStaysShortest() {
        Wish wish = through(wish(START, HARBOR), END);

        assertEquals(List.of(MIDDLE, END), JumpPlanner.throughAlso(MAP, wish, MIDDLE));
        assertEquals(List.of(END, GATEWAY), JumpPlanner.throughAlso(MAP, wish, GATEWAY));
    }

    @Test
    void aStopThatCantBeReachedIsAddedAtTheEnd() {
        Wish wish = new Wish(START, List.of(NEAR), MIDDLE, NONE, 4, Stops.ANYWHERE, Set.of(), Set.of());

        assertEquals(List.of(NEAR, HARBOR), JumpPlanner.throughAlso(MAP, wish, HARBOR));
    }

    @Test
    void theCapitalInHighSecurityIsReachedThroughTheStargatesOfItsNearestNeighbor() {
        Way way = JumpPlanner.plan(MAP, wish(START, CAPITAL));

        assertEquals(List.of(START, MIDDLE, END, HARBOR, GATEWAY), way.stops());
        assertEquals(List.of(GATEWAY, SUBURB, CAPITAL), way.gates());
        assertTrue(way.endsThroughGates());
        assertFalse(JumpPlanner.plan(MAP, wish(START, END)).endsThroughGates());
    }

    @Test
    void aWayIntoHighSecurityThatWasChosenIsKept() {
        StarMap map = twoWaysIn(5);
        assertEquals(List.of(0, 1), JumpPlanner.plan(map, wish(0, 3)).stops());
        Wish chosen = new Wish(0, List.of(), 3, 2, 7, Stops.ANYWHERE, Set.of(), Set.of());
        assertEquals(List.of(0, 2), JumpPlanner.plan(map, chosen).stops());
        assertEquals(List.of(2, 4, 5, 3), JumpPlanner.plan(map, chosen).gates());
    }

    @Test
    void oneMoreJumpIsWorthItOnlyWhenItSavesMoreThanFourStargates() {
        assertEquals(List.of(0, 1), JumpPlanner.plan(farGates(4), wish(0, 2)).stops());
        assertEquals(List.of(0, 1, 3), JumpPlanner.plan(farGates(5), wish(0, 2)).stops());
    }

    @Test
    void theStargatesGoAroundTheSystemsYouAvoidToo() {
        Wish wish = without(wish(0, 3), Set.of(5), Set.of());

        assertEquals(List.of(1), systems(JumpPlanner.choices(twoWaysIn(5), wish, 0, NONE)));
    }

    private static StarMap twoWaysIn(double column) {
        return new StarMap(List.of(system(1, "Start", -0.3, "A", "A", 0, 0),
                system(2, "One Gate", 0.4, "A", "A", column, 0), system(3, "Three Gates", 0.4, "A", "A", 4, 0),
                system(4, "Capital", 0.9, "A", "A", 6, 0), system(5, "First", 0.9, "A", "A", 5, 1),
                system(6, "Second", 0.9, "A", "A", 6, 1)),
                List.of(new Gate(2, 4), new Gate(3, 5), new Gate(5, 6), new Gate(6, 4)), List.of());
    }

    private static StarMap farGates(int more) {
        List<StarSystem> systems = new ArrayList<>(List.of(system(1, "Start", -0.3, "A", "A", 0, 0),
                system(2, "First Way In", 0.4, "A", "A", 6, 0), system(3, "Capital", 0.9, "A", "A", 14, 0),
                system(4, "Next Way In", 0.4, "A", "A", 12, 0)));
        List<Gate> gates = new ArrayList<>(List.of(new Gate(4, 3)));
        long before = 2;
        for (int i = 0; i < more; i++) {
            long id = 10 + i;
            systems.add(system(id, "High " + i, 0.7, "A", "A", 7 + i, 0));
            gates.add(new Gate(before, id));
            before = id;
        }
        gates.add(new Gate(before, 3));
        return new StarMap(systems, gates, List.of());
    }

    @Test
    void whoIsAlreadyInHighSecurityNeedsNoJumpToGetThere() {
        Way way = JumpPlanner.plan(MAP, wish(SUBURB, CAPITAL));
        assertEquals(List.of(SUBURB), way.stops());
        assertEquals(List.of(SUBURB, CAPITAL), way.gates());
        assertEquals(List.of(SUBURB, GATEWAY), stops(wish(SUBURB, GATEWAY)));
    }

    @Test
    void nobodyJumpsIntoHighSecurityPochvenOrZarzakhButAJumpCanStartThere() {
        StarMap map = new StarMap(List.of(system(1, "Here", -0.3, "A", "A", 0, 0),
                system(2, "Low", 0.4, "A", "A", 5, 0), system(3, "High", 0.5, "A", "A", 0, 5),
                system(4, "Edge", -0.1, "A", "A", 7, 0), system(5, "Too Far", -0.1, "A", "A", 7.001, 0),
                system(6, "Otela", -1, "Pochven", "Pochven", 2, 0),
                system(ZARZAKH, "Zarzakh", -1, "Yasna Zakh", "Yasna Zakh", 1, 1)), List.of(), List.of());

        assertEquals(List.of(1, 3), JumpPlanner.inRange(map, 0, 7).stream().boxed().toList());
        assertEquals(Way.NONE, JumpPlanner.plan(map, wish(0, 5)));
        assertEquals(Way.NONE, JumpPlanner.plan(map, wish(0, 6)));
        assertEquals(List.of(5, 1), JumpPlanner.plan(map, wish(5, 1)).stops());
    }

    @Test
    void theOtherStopsBetweenTwoJumpsAreInRangeOfBoth() {
        List<Choice> choices = JumpPlanner.choices(MAP, wish(START, END), START, END);
        assertEquals(List.of(MIDDLE, ASIDE), systems(choices));
        assertEquals(12, choices.getFirst().lightYears(), 1e-9);
        assertEquals(List.of(ASIDE, MIDDLE), systems(JumpPlanner.choices(MAP,
                stoppingIn(wish(START, END), Stops.PREFER_STATIONS), START, END)));
        assertEquals(List.of(ASIDE), systems(JumpPlanner.choices(MAP,
                without(wish(START, END), Set.of(MIDDLE), Set.of()), START, END)));
    }

    @Test
    void theOtherWaysIntoHighSecurityStartWithTheFewestStargates() {
        List<Choice> choices = JumpPlanner.choices(MAP, wish(START, CAPITAL), HARBOR, NONE);
        assertEquals(List.of(GATEWAY), systems(choices));
        assertEquals(2, choices.getFirst().gates());

        assertEquals(List.of(1, 2), systems(JumpPlanner.choices(twoWaysIn(5), wish(0, 3), 0, NONE)));
    }

    @Test
    void aLongWayPastThousandsOfSystemsHasTheFewestJumps() {
        List<StarSystem> systems = IntStream.range(0, 5_000).mapToObj(i -> system(i + 1, "S" + i, -0.5, "A", "A",
                i % 100, i / 100 * 0.9)).toList();
        StarMap map = new StarMap(systems, List.of(), List.of());

        assertEquals(16, JumpPlanner.plan(map, wish(0, 4_999)).stops().size() - 1);
    }
}
