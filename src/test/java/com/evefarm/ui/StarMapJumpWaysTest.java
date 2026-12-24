package com.evefarm.ui;

import com.evefarm.model.Economizers;
import com.evefarm.model.JumpDrive;
import com.evefarm.model.JumpSkills;
import com.evefarm.model.JumpTrip;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMap.Gate;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.StarSystem;
import com.evefarm.model.SystemKills;
import com.evefarm.service.JumpPlanner.Stops;
import com.evefarm.service.JumpPlanner.Way;
import com.evefarm.service.StarMapLiveService.Live;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.JRadioButton;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static com.evefarm.model.JumpShipFixture.RHEA;
import static com.evefarm.model.StarMapFixture.system;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapJumpWaysTest {

    private static final StarMap ROADS = StarMapFixture.twoRoads();
    private static final Function<JumpTrip, String> NO_PRICES = trip -> "";

    private final StarMapJumps jumps = new StarMapJumps();
    private final List<String> heard = new ArrayList<>();
    private final StarMapJumpWays list = new StarMapJumpWays(way -> heard.add("take " + firstStop(way)),
            way -> heard.add("point at " + firstStop(way)));

    private String firstStop(Way way) {
        return way.isEmpty() ? "nothing" : jumps.between(way).getFirst().name();
    }

    private void travel(StarMap map, String from, String to) {
        jumps.surroundings(map, Set.of(), Set.of());
        jumps.fly(new JumpDrive(RHEA, JumpSkills.ALL_AT_FIVE, Economizers.NONE), Stops.ANYWHERE, 0);
        jumps.travel(map.find(from).orElseThrow(), map.find(to).orElseThrow());
        list.show(jumps, NO_PRICES, Live.NONE);
    }

    private List<RadioTile> tiles() {
        return Arrays.stream(list.getComponents()).map(RadioTile.class::cast).toList();
    }

    private static Stream<Component> inside(Container parent) {
        return Arrays.stream(parent.getComponents()).flatMap(child -> Stream.concat(Stream.of(child),
                child instanceof Container container ? inside(container) : Stream.empty()));
    }

    private static List<JLabel> labels(RadioTile tile) {
        return inside(tile).filter(JLabel.class::isInstance).map(JLabel.class::cast).toList();
    }

    private static JRadioButton radio(RadioTile tile) {
        return inside(tile).filter(JRadioButton.class::isInstance).map(JRadioButton.class::cast).findFirst()
                .orElseThrow();
    }

    private List<String> rows() {
        return tiles().stream().map(tile -> (radio(tile).isSelected() ? "* " : "") + String.join(" | ",
                labels(tile).stream().map(JLabel::getText).toList())).toList();
    }

    private static Live losing(long system, int ships) {
        return new Live(Map.of(system, new SystemKills(ships, 0, 0)), Map.of(), Map.of(), List.of(), Map.of(),
                Map.of(), Instant.EPOCH, List.of());
    }

    @Test
    void eachWaySaysHowLongItTakesHowFarItGoesAndThroughWhichRegions() {
        travel(ROADS, "Start", "End");

        assertTrue(list.isVisible());
        assertEquals(List.of("* 4 jumps  ·  7 min | 33.89 ly | via North | ",
                "4 jumps  ·  7 min | 34.87 ly | via South, Far South | "), rows());
        assertEquals("Start > South 1 > South 2 > South 3 > End", tiles().getLast().getToolTipText());
        assertEquals("4 jumps  ·  7 min, via South, Far South",
                radio(tiles().getLast()).getAccessibleContext().getAccessibleName());
    }

    @Test
    void thePriceTakesThePlaceOfTheDistanceOnceItIsKnown() {
        travel(ROADS, "Start", "End");

        list.show(jumps, trip -> Math.round(trip.lightYears()) + "M ISK", Live.NONE);

        assertEquals(List.of("* 4 jumps  ·  7 min | 34M ISK | via North | ",
                "4 jumps  ·  7 min | 35M ISK | via South, Far South | "), rows());
    }

    @Test
    void theStopsAreNamedWhenTheyAreFew() {
        travel(ROADS, "Start", "North 3");

        assertEquals(List.of("* 3 jumps  ·  4 min | 24.94 ly | via North 1, North 2 | ",
                "4 jumps  ·  7 min | 34.43 ly | via South 1, South 2, South 3 | "), rows());
    }

    private List<String> throughWhenIn(UnaryOperator<String> regionOf) {
        travel(new StarMap(ROADS.systems().stream().map(system -> system(system.id(), system.name(),
                system.security(), "A", regionOf.apply(system.name()),
                system.x() / StarSystem.METERS_PER_LIGHT_YEAR, system.z() / StarSystem.METERS_PER_LIGHT_YEAR))
                .toList(), List.of(), List.of()), "Start", "End");
        return jumps.ways().stream().map(way -> StarMapJumpWays.through(jumps, way)).toList();
    }

    @Test
    void theStopsAreNamedWhenTheRegionsDoNotTellTheWaysApart() {
        List<String> names = List.of("via North 1, North 2, North 3", "via South 1, South 2, South 3");

        assertEquals(names, throughWhenIn(name -> name.equals("South 1") ? "Edge" : "Middle"));
        assertEquals(names, throughWhenIn(name -> name.equals("Start") || name.equals("End") ? "Edge" : "Middle"));
        assertEquals(List.of("via North", "via South"), throughWhenIn(name -> name.split(" ")[0]));
    }

    @Test
    void theShipsLostBetweenTheEndsStandOut() {
        travel(ROADS, "Start", "End");

        list.show(jumps, NO_PRICES, losing(ROADS.system(6).id(), 1));
        JLabel losses = labels(tiles().getLast()).getLast();
        assertEquals("1 ship lost", losses.getText());
        assertEquals(UiColors.danger(), losses.getForeground());
        assertEquals("", labels(tiles().getFirst()).getLast().getText());

        list.show(jumps, NO_PRICES, losing(ROADS.system(6).id(), 1_234));
        assertEquals("1,234 ships lost", labels(tiles().getLast()).getLast().getText());
        list.show(jumps, NO_PRICES, losing(ROADS.system(0).id(), 5));
        assertEquals("", labels(tiles().getLast()).getLast().getText());
    }

    @Test
    void waysIntoHighSecurityCountTheirStargatesInsteadOfTheTime() {
        StarMap map = new StarMap(List.of(system(1, "Home", 0.9, "A", "A", 0, 0),
                system(2, "Between", 0.9, "A", "A", 1, 0), system(3, "Hub", 0.9, "A", "A", 2, 0),
                system(4, "Above", 0.3, "A", "A", 4, 4), system(5, "Below", 0.3, "A", "A", 4, -4.5)),
                List.of(new Gate(1, 2), new Gate(2, 3), new Gate(4, 3), new Gate(5, 3)), List.of());
        travel(map, "Home", "Hub");
        assertFalse(list.isVisible());

        jumps.surroundings(map, Set.of(1), Set.of());
        jumps.take(jumps.ways().getLast());
        jumps.surroundings(map, Set.of(), Set.of());
        list.show(jumps, trip -> "7M ISK", losing(2, 3));

        assertEquals(List.of("2 stargates |  | via Between | 3 ships lost",
                "* 1 jump, 1 stargate | 7M ISK | via Below | "), rows());
        assertEquals("Home > Between > Hub", tiles().getFirst().getToolTipText());
    }

    @Test
    void aRowIsPointedAtOnTheMapAndTakenWithAClick() {
        travel(ROADS, "Start", "End");
        RadioTile south = tiles().getLast();
        south.setSize(300, 40);

        south.dispatchEvent(new MouseEvent(south, MouseEvent.MOUSE_ENTERED, 0, 0, 100, 10, 0, false));
        Mouse.click(south, Mouse.at(100, 10), 1);
        Mouse.leave(south);

        assertEquals(List.of("point at South 1", "take South 1", "point at nothing"), heard);
    }

    @Test
    void theRowsAreLeftAloneWhileOnlyTheChosenOneChanges() {
        travel(ROADS, "Start", "End");
        RadioTile first = tiles().getFirst();

        jumps.take(jumps.ways().getLast());
        list.show(jumps, NO_PRICES, Live.NONE);

        assertSame(first, tiles().getFirst());
        assertEquals(List.of(false, true), tiles().stream().map(tile -> radio(tile).isSelected()).toList());
        list.show(jumps, trip -> "1M ISK", Live.NONE);
        assertNotSame(first, tiles().getFirst());
    }

    @Test
    void aSingleWayNeedsNoList() {
        travel(ROADS, "Start", "End");
        jumps.travel(ROADS.system(0), ROADS.system(2));

        list.show(jumps, NO_PRICES, Live.NONE);

        assertFalse(list.isVisible());
        assertEquals(List.of(), tiles());
    }
}
