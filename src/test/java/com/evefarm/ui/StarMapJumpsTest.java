package com.evefarm.ui;

import com.evefarm.model.Economizers;
import com.evefarm.model.JumpDrive;
import com.evefarm.model.JumpShip;
import com.evefarm.model.JumpSkills;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.StarSystem;
import com.evefarm.service.JumpPlanner.Choice;
import com.evefarm.service.JumpPlanner.Stops;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.evefarm.model.JumpShipFixture.ARCHON;
import static com.evefarm.model.JumpShipFixture.PANTHER;
import static com.evefarm.model.JumpShipFixture.RHEA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapJumpsTest {

    private static final StarMap MAP = StarMapFixture.jumpLane();

    private final StarMapJumps jumps = new StarMapJumps();

    StarMapJumpsTest() {
        jumps.surroundings(MAP, Set.of(), Set.of());
        fly(RHEA, 2);
    }

    private void fly(JumpShip ship, int calibration) {
        fly(ship, calibration, Stops.ANYWHERE, 0);
    }

    private void fly(JumpShip ship, int calibration, Stops stops, int fatigue) {
        jumps.fly(new JumpDrive(ship, new JumpSkills(calibration, 5, 5), Economizers.NONE), stops, fatigue);
    }

    private static StarSystem system(String name) {
        return MAP.find(name).orElseThrow();
    }

    private void travel(String from, String to) {
        jumps.travel(system(from), system(to));
    }

    private void through(String... stops) {
        Stream.of(stops).map(StarMapJumpsTest::system).forEach(jumps::goThrough);
    }

    private List<String> names(Stream<Integer> systems) {
        return systems.map(system -> jumps.map().system(system).name()).toList();
    }

    private List<String> stops() {
        return names(jumps.way().stops().stream());
    }

    private List<String> chosen() {
        return jumps.chosen().stream().map(StarSystem::name).toList();
    }

    @Test
    void theWayIsPlannedOnceTheShipAndBothEndsAreKnown() {
        StarMapJumps fresh = new StarMapJumps();
        fresh.surroundings(MAP, Set.of(), Set.of());
        fresh.travel(system("Start"), system("End"));
        assertTrue(fresh.way().isEmpty());
        assertNull(fresh.problem());

        travel("Start", "End");

        assertEquals(List.of("Start", "Middle", "End"), stops());
        assertEquals(12, jumps.trip().lightYears(), 1e-9);
        assertEquals(30_000, jumps.trip().fuel());
    }

    @Test
    void anotherStartOrDestinationForgetsTheStopsYouChose() {
        travel("Start", "Harbor");
        through("Aside");
        assertEquals(List.of("Start", "Aside", "End", "Harbor"), stops());

        travel("Start", "Harbor");
        assertEquals(List.of("Aside"), chosen());

        travel("Start", "End");
        assertEquals(List.of(), chosen());
        assertEquals(List.of("Start", "Middle", "End"), stops());
    }

    @Test
    void theWayBackGoesThroughTheSameStops() {
        travel("Start", "Harbor");
        through("Aside", "Near");
        assertEquals(List.of("Near", "Aside"), chosen());

        jumps.swap();

        assertEquals(List.of("Harbor", "End", "Aside", "Near", "Start"), stops());
        jumps.clear();
        assertEquals(List.of(), stops());
        assertEquals(List.of(), chosen());
        assertNull(jumps.from());
    }

    @Test
    void whatCantBeAStopSaysWhy() {
        assertEquals("Choose the start and the destination first", jumps.whyNotThrough(system("Aside")));
        travel("Start", "Harbor");
        through("End");

        assertEquals("No cynosural field can be lit in Suburb", jumps.whyNotThrough(system("Suburb")));
        assertEquals("Start is already on the way", jumps.whyNotThrough(system("Start")));
        assertEquals("End is already on the way", jumps.whyNotThrough(system("End")));
        assertFalse(jumps.canGoThrough(system("End")));
        assertTrue(jumps.canGoThrough(system("Middle")));
        through("Suburb");
        assertEquals(List.of("End"), chosen());
    }

    @Test
    void anotherStopLeavesTheOnesYouChoseWhereTheyAre() {
        travel("Start", "Harbor");
        jumps.toggle(2);
        jumps.pin();
        jumps.toggle(1);
        jumps.use(MAP.indexOf(system("Aside").id()));

        assertEquals(List.of("Aside", "End"), chosen());
        assertEquals(List.of("Start", "Aside", "End", "Harbor"), stops());

        jumps.leaveOut(system("Aside"));
        assertEquals(List.of("End"), chosen());
        assertEquals(List.of("Start", "Middle", "End", "Harbor"), stops());
    }

    @Test
    void theLastStopBeforeTheStargatesCanBeChosenToo() {
        travel("Start", "Capital");
        assertEquals(List.of("Gateway", "Suburb", "Capital"), names(jumps.way().gates().stream()));
        assertTrue(jumps.canChange(4));
        assertFalse(jumps.canChange(0));

        jumps.toggle(4);
        jumps.pin();
        jumps.toggle(1);
        jumps.pin();
        assertEquals(List.of("Middle", "Gateway"), chosen());

        jumps.leaveOut(system("Gateway"));
        assertEquals(List.of("Middle"), chosen());
        travel("Start", "End");
        assertFalse(jumps.canChange(2));
    }

    @Test
    void theOtherStopsAreInRangeOfTheOnesAroundThem() {
        travel("Start", "End");
        assertEquals(List.of(), jumps.choices());

        jumps.toggle(1);

        assertEquals(List.of("Middle", "Aside"), names(jumps.choices().stream().map(Choice::system)));
        assertEquals(List.of("Aside"), names(jumps.rings().stream().boxed()));
        jumps.toggle(0);
        assertEquals(List.of(), jumps.choices());
        assertNull(jumps.rings());
    }

    @Test
    void theStopYouOpenedStaysOpenUntilItIsGoneOrYouTravelElsewhere() {
        travel("Start", "Harbor");
        jumps.toggle(2);
        assertEquals(List.of("Middle", "End", "Harbor"), names(IntStream.of(jumps.focus()).boxed()));
        jumps.swap();
        assertEquals(1, jumps.opened());

        fly(PANTHER, 2);
        assertEquals(-1, jumps.opened());
        assertEquals(List.of(), stops());

        fly(RHEA, 2);
        jumps.toggle(1);
        travel("Start", "End");
        assertEquals(-1, jumps.opened());
        assertEquals(List.of("Start", "Middle", "End"), names(IntStream.of(jumps.focus()).boxed()));
    }

    @Test
    void theStopThatTakesThePlaceOfTheOpenedOneIsOpenedInstead() {
        travel("Start", "End");
        jumps.toggle(1);

        jumps.keepOpen(() -> jumps.surroundings(MAP, Set.of(MAP.indexOf(system("Middle").id())), Set.of()));

        assertEquals(List.of("Start", "Aside", "End"), stops());
        assertEquals(1, jumps.opened());
        jumps.surroundings(MAP, Set.of(MAP.indexOf(system("Aside").id())), Set.of());
        assertEquals(-1, jumps.opened());
    }

    @Test
    void anIncursionIsGoneAroundExceptByBlackOps() {
        int middle = MAP.indexOf(system("Middle").id());
        travel("Start", "End");
        jumps.surroundings(MAP, Set.of(), Set.of(middle));
        assertEquals(List.of("Start", "Aside", "End"), stops());
        assertTrue(jumps.isJammed(middle));

        fly(PANTHER, 4);
        assertEquals(List.of("Start", "Middle", "End"), stops());
        assertFalse(jumps.isJammed(middle));

        jumps.surroundings(MAP, Set.of(middle), Set.of());
        assertEquals(List.of("Start", "Aside", "End"), stops());
    }

    @Test
    void aNewMapKeepsTheSystemsItStillHas() {
        travel("Start", "Harbor");
        through("Aside");

        jumps.surroundings(new StarMap(MAP.systems().reversed(), List.of(), List.of()), Set.of(), Set.of());
        assertEquals(List.of("Start", "Aside", "End", "Harbor"), stops());

        jumps.surroundings(new StarMap(MAP.systems().stream().filter(system -> !system.name().equals("Aside"))
                .toList(), List.of(), List.of()), Set.of(), Set.of());
        assertEquals(List.of("Start", "Middle", "End", "Harbor"), stops());
        assertEquals(List.of(), chosen());
    }

    @Test
    void whatStandsInTheWayIsSaidInWords() {
        travel("End", "End");
        assertEquals("You are already in End.", jumps.problem());

        fly(RHEA, 0);
        travel("Start", "End");
        assertEquals("There is no way there in jumps of up to 5 ly.", jumps.problem());

        fly(RHEA, 2, Stops.ONLY_STATIONS, 0);
        assertNull(jumps.problem());
        jumps.surroundings(MAP, Set.of(MAP.indexOf(system("Aside").id())), Set.of());
        assertEquals("There is no way there in jumps of up to 7 ly with a station at every stop around the systems "
                + "you avoid.", jumps.problem());

        fly(RHEA, 0);
        jumps.surroundings(MAP, Set.of(), Set.of());
        travel("Start", "Near");
        through("End");
        assertEquals("There is no way there in jumps of up to 5 ly through the stops you chose.", jumps.problem());
    }

    @Test
    void aShipThatIsNotAllowedInHighSecurityCantLeaveFromThereOrGoThere() {
        fly(ARCHON, 5);
        travel("Suburb", "Gateway");
        assertEquals("The Archon isn't allowed in high security space, so it can't leave from Suburb.",
                jumps.problem());
        travel("Start", "Capital");
        assertEquals("The Archon isn't allowed in high security space, so it can't go to Capital.",
                jumps.problem());
        assertEquals(List.of(), stops());
    }

    @Test
    void nothingJumpsToPochven() {
        StarSystem otela = StarMapFixture.system(11, "Otela", -1, "Pochven", "Pochven", 2, 0);
        jumps.surroundings(new StarMap(List.of(system("Start"), otela), List.of(), List.of()), Set.of(), Set.of());
        jumps.travel(system("Start"), otela);

        assertEquals("Nothing can jump to Otela, because no cynosural field can be lit there.", jumps.problem());
    }

    @Test
    void theSystemsInRangeAreKnownWhileOnlyTheStartIsChosen() {
        assertNull(jumps.inRange());
        jumps.travel(system("Start"), null);
        assertEquals(List.of("Near", "Middle", "Aside"), names(jumps.inRange().stream().boxed()));
        assertEquals(List.of("Start"), names(jumps.places().stream()));

        travel("Start", "End");
        assertNull(jumps.inRange());
    }

    @Test
    void theStopsYouChoseAreMarkedEvenWhenThereIsNoWay() {
        fly(RHEA, 0);
        travel("Start", "Harbor");
        through("End");

        assertEquals(List.of(), stops());
        assertEquals(List.of("Start", "End", "Harbor"), names(jumps.places().stream()));
        fly(RHEA, 2);
        assertEquals(stops(), names(jumps.places().stream()));
    }

    @Test
    void theFatigueYouStartWithCounts() {
        travel("Start", "End");
        double rested = jumps.trip().fatigue();

        fly(RHEA, 2, Stops.ANYWHERE, 120);

        assertTrue(jumps.trip().fatigue() > rested);
        assertTrue(jumps.trip().waiting() > 10);
    }
}
