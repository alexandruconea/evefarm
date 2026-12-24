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
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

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

    private static Way plan(StarMap map, Wish wish) {
        return JumpPlanner.ways(map, wish, List.of()).stream().findFirst().orElse(Way.NONE);
    }

    private static List<Integer> stops(Wish wish) {
        return plan(MAP, wish).stops();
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
        Way way = plan(MAP, wish(START, CAPITAL));

        assertEquals(List.of(START, MIDDLE, END, HARBOR, GATEWAY), way.stops());
        assertEquals(List.of(GATEWAY, SUBURB, CAPITAL), way.gates());
        assertTrue(way.endsThroughGates());
        assertFalse(plan(MAP, wish(START, END)).endsThroughGates());
    }

    @Test
    void aWayIntoHighSecurityThatWasChosenIsKept() {
        StarMap map = twoWaysIn(5);
        assertEquals(List.of(0, 1), plan(map, wish(0, 3)).stops());
        Wish chosen = new Wish(0, List.of(), 3, 2, 7, Stops.ANYWHERE, Set.of(), Set.of());
        assertEquals(List.of(0, 2), plan(map, chosen).stops());
        assertEquals(List.of(2, 4, 5, 3), plan(map, chosen).gates());
    }

    @Test
    void oneMoreJumpIsWorthItOnlyWhenItSavesMoreThanFourStargates() {
        assertEquals(List.of(0, 1), plan(farGates(4), wish(0, 2)).stops());
        assertEquals(List.of(0, 1, 3), plan(farGates(5), wish(0, 2)).stops());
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
        Way way = plan(MAP, wish(SUBURB, CAPITAL));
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
        assertEquals(List.of(), JumpPlanner.ways(map, wish(0, 5), List.of()));
        assertEquals(List.of(), JumpPlanner.ways(map, wish(0, 6), List.of()));
        assertEquals(List.of(5, 1), plan(map, wish(5, 1)).stops());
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

    private static StarMap middles(double... rows) {
        return new StarMap(Stream.concat(Stream.of(system(1, "Start", -0.3, "A", "A", 0, 0),
                system(2, "End", -0.3, "A", "A", 12, 0), system(3, "Beyond", -0.3, "A", "A", 18, 0)),
                IntStream.range(0, rows.length).mapToObj(i -> system(4 + i, "Middle " + i, -0.3, "A", "A", 6, rows[i])))
                .toList(), List.of(), List.of());
    }

    private static List<List<Integer>> ways(StarMap map, Wish wish, Integer... preferred) {
        return JumpPlanner.ways(map, wish, List.of(preferred)).stream().map(Way::stops).toList();
    }

    @Test
    void theOtherWaysStopSomewhereElseAndNotRightNextToTheFirst() {
        assertEquals(List.of(List.of(0, 3, 1), List.of(0, 5, 1), List.of(0, 6, 1)),
                ways(middles(0, 1, 3, -3.2), wish(0, 1)));
        assertEquals(List.of(List.of(0, 3, 1), List.of(0, 4, 1)), ways(middles(0, 2), wish(0, 1)));
        assertEquals(List.of(List.of(0, 3, 1)), ways(middles(0, 1.7), wish(0, 1)));
    }

    @Test
    void noMoreThanThreeWaysAreOffered() {
        Wish wish = new Wish(0, List.of(), 1, NONE, 10, Stops.ANYWHERE, Set.of(), Set.of());

        assertEquals(List.of(List.of(0, 3, 1), List.of(0, 4, 1), List.of(0, 5, 1)),
                ways(middles(0, 4.1, -4.2, 8, -8), wish));
    }

    @Test
    void anotherWayNeedsAtMostOneMoreJump() {
        List<StarSystem> direct = List.of(system(1, "Start", -0.3, "A", "A", 0, 0),
                system(2, "End", -0.3, "A", "A", 12, 0), system(3, "Middle", -0.3, "A", "A", 6, 0));
        List<StarSystem> oneMore = List.of(system(4, "First", -0.3, "A", "A", 4, 3),
                system(5, "Second", -0.3, "A", "A", 8, 3));
        List<StarSystem> twoMore = List.of(system(4, "First", -0.3, "A", "A", 0, 6),
                system(5, "Second", -0.3, "A", "A", 6, 6), system(6, "Third", -0.3, "A", "A", 12, 6));

        assertEquals(List.of(List.of(0, 2, 1), List.of(0, 3, 4, 1)), ways(mapOf(direct, oneMore), wish(0, 1)));
        assertEquals(List.of(List.of(0, 2, 1)), ways(mapOf(direct, twoMore), wish(0, 1)));
        assertEquals(List.of(List.of(0, 3, 4, 5, 1)),
                ways(mapOf(direct, twoMore), without(wish(0, 1), Set.of(2), Set.of())));
    }

    private static StarMap mapOf(List<StarSystem> some, List<StarSystem> more) {
        return new StarMap(Stream.concat(some.stream(), more.stream()).toList(), List.of(), List.of());
    }

    @Test
    void anotherWayIntoHighSecurityNeedsAtMostFourMoreStargates() {
        assertEquals(List.of(List.of(0, 1), List.of(0, 3)), ways(otherGates(5), wish(0, 2)));
        assertEquals(List.of(5, 1), JumpPlanner.ways(otherGates(5), wish(0, 2), List.of()).stream()
                .map(way -> way.gates().size() - 1).sorted(Comparator.reverseOrder()).toList());
        assertEquals(List.of(List.of(0, 1)), ways(otherGates(6), wish(0, 2)));
    }

    private static StarMap otherGates(int count) {
        List<StarSystem> systems = new ArrayList<>(List.of(system(1, "Start", -0.3, "A", "A", 0, 0),
                system(2, "One Gate", 0.4, "A", "A", 6, 0), system(3, "Capital", 0.9, "A", "A", 7, 0),
                system(4, "Far", 0.4, "A", "A", 0, 6)));
        List<Gate> gates = new ArrayList<>(List.of(new Gate(2, 3)));
        long before = 4;
        for (int i = 1; i < count; i++) {
            systems.add(system(10 + i, "High " + i, 0.7, "A", "A", i, 6));
            gates.add(new Gate(before, 10 + i));
            before = 10 + i;
        }
        gates.add(new Gate(before, 3));
        return new StarMap(systems, gates, List.of());
    }

    @Test
    void thereIsOnlyOneWayWhenNothingBetweenTheEndsCanChange() {
        assertEquals(List.of(List.of(START, NEAR)), ways(MAP, wish(START, NEAR)));
        assertEquals(List.of(List.of(SUBURB)), ways(MAP, wish(SUBURB, CAPITAL)));
        assertEquals(List.of(List.of(0, 5, 1)), ways(middles(0, 1, 3, -3.2), through(wish(0, 1), 5)));
    }

    @Test
    void everyWayKeepsTheStopsThatWereChosen() {
        assertEquals(List.of(List.of(0, 3, 1, 2), List.of(0, 4, 1, 2)),
                ways(middles(0, 3), through(wish(0, 2), 1)));
        Wish chosen = new Wish(0, List.of(), 3, 2, 7, Stops.ANYWHERE, Set.of(), Set.of());
        assertEquals(List.of(List.of(0, 2)), ways(twoWaysIn(6.5), chosen));
        assertEquals(List.of(List.of(0, 1), List.of(0, 2)), ways(twoWaysIn(6.5), wish(0, 3)));
    }

    @Test
    void theWayYouPreferredStaysAmongThemInItsPlace() {
        assertEquals(List.of(List.of(0, 3, 1), List.of(0, 4, 1), List.of(0, 6, 1)),
                ways(middles(0, 1, 3, -3.2), wish(0, 1), 4));
        assertEquals(List.of(List.of(0, 3, 1), List.of(0, 5, 1), List.of(0, 6, 1)),
                ways(middles(0, 1, 3, -3.2), wish(0, 1), 6));
        assertEquals(List.of(List.of(0, 3, 1), List.of(0, 5, 1), List.of(0, 6, 1)),
                ways(middles(0, 1, 3, -3.2), wish(0, 1), 3));
    }

    @Test
    void aPreferredWayThatIsNoLongerPossibleIsRepairedOrLeftOut() {
        StarMap map = middles(0, 1);
        assertEquals(List.of(List.of(0, 3, 1)), ways(map, without(wish(0, 1), Set.of(4), Set.of()), 4));
        assertEquals(List.of(List.of(0, 3, 1, 2), List.of(0, 4, 1, 2)),
                ways(map, through(wish(0, 2), 1), 4, 1));
        assertEquals(List.of(List.of(0, 3, 1, 2)), ways(map, through(wish(0, 2), 1), 4));
        assertEquals(List.of(List.of(0, 3, 1)), ways(middles(0, 9), wish(0, 1), 4));
    }

    @Test
    void theOtherWaysAreSortedByJumpsAndThenByDistance() {
        assertEquals(List.of(List.of(0, 3, 1), List.of(0, 5, 1), List.of(0, 4, 1)),
                ways(middles(0, -3.3, 3), wish(0, 1), 4));

        List<StarSystem> shortButOneMore = List.of(system(10, "First", -0.3, "A", "A", 3.2, -0.5),
                system(11, "Second", -0.3, "A", "A", 8.8, -0.5));
        assertEquals(List.of(List.of(0, 3, 1), List.of(0, 4, 1), List.of(0, 5, 6, 1)),
                ways(mapOf(middles(0, 3.5).systems(), shortButOneMore), wish(0, 1)));
    }

    @Test
    void anotherWayMayStopNearAPlaceWhereEveryWayGoes() {
        StarMap map = new StarMap(List.of(system(1, "Start", -0.3, "A", "A", 0, 0),
                system(2, "Fixed", 0.4, "A", "A", 8, 0), system(3, "Middle", -0.3, "A", "A", 4, 0),
                system(4, "Near Fixed", -0.3, "A", "A", 6.8, 1.2), system(5, "Beyond", -0.3, "A", "A", 14, 0),
                system(6, "Capital", 0.9, "A", "A", 9, 0)), List.of(new Gate(2, 6)), List.of());

        assertEquals(List.of(List.of(0, 2, 1), List.of(0, 3, 1)), ways(map, wish(0, 1)));
        assertEquals(List.of(List.of(0, 2, 1, 4), List.of(0, 3, 1, 4)), ways(map, through(wish(0, 4), 1)));
        assertEquals(List.of(List.of(0, 2, 1), List.of(0, 3, 1)),
                ways(map, new Wish(0, List.of(), 5, 1, 7, Stops.ANYWHERE, Set.of(), Set.of())));
    }

    @Test
    void aLongWayPastThousandsOfSystemsHasTheFewestJumps() {
        List<StarSystem> systems = IntStream.range(0, 5_000).mapToObj(i -> system(i + 1, "S" + i, -0.5, "A", "A",
                i % 100, i / 100 * 0.9)).toList();
        StarMap map = new StarMap(systems, List.of(), List.of());

        assertEquals(16, plan(map, wish(0, 4_999)).stops().size() - 1);
    }
}
