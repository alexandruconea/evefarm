package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.StarSystem;
import com.evefarm.model.SystemKills;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.JumpService;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.ui.StarMapFacts.Fact;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.time.Instant;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

import static com.evefarm.model.JumpShipFixture.ARCHON;
import static com.evefarm.model.JumpShipFixture.NITROGEN;
import static com.evefarm.model.JumpShipFixture.RHEA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StarMapJumpPaneTest {

    private static final StarMap MAP = StarMapFixture.jumpLane();

    private final JumpService service = mock(JumpService.class);
    private final ItemIconService icons = mock(ItemIconService.class);
    private final List<String> asked = new ArrayList<>();
    private Live live = Live.NONE;
    private StarMapJumpPane pane;

    @BeforeEach
    void setUp() throws Exception {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        when(icons.liveImage(any(), anyInt())).thenReturn(Swatch.dot(Color.RED));
        when(service.savedShips()).thenReturn(List.of(RHEA, ARCHON));
        when(service.refreshIfStale()).thenReturn(Optional.empty());
        when(service.fuelPrices()).thenReturn(Map.of(NITROGEN.typeId(), 600.0));
        SwingUtilities.invokeAndWait(() -> {
            pane = new StarMapJumpPane(service, icons, new SettingsDao(database),
                    system -> List.of(new Fact("Jumps", "12")), system -> List.of(), new Planner());
            pane.jumps().surroundings(MAP, Set.of(), Set.of());
        });
    }

    private final class Planner implements StarMapJumpPane.Actions {

        @Override
        public List<StarMap.Place> suggest(String text) {
            return MAP.suggestSystems(text, 5);
        }

        @Override
        public Optional<StarSystem> find(String name) {
            return MAP.find(name);
        }

        @Override
        public void travel(Runnable change) {
            asked.add("travel");
            change.run();
            refresh();
        }

        @Override
        public void change(Runnable change) {
            change.run();
            refresh();
        }

        @Override
        public void arrived(Runnable change) {
            asked.add("arrived");
            change.run();
            refresh();
        }

        @Override
        public void avoid(int system) {
            pane.jumps().surroundings(MAP, Set.of(system), Set.of());
        }

        @Override
        public void choose(int system) {
            asked.add("show " + MAP.system(system).name());
        }
    }

    private void refresh() {
        pane.show(live, StarMapColors.ofTheme());
    }

    private static <T extends Component> List<T> all(Container parent, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component child : parent.getComponents()) {
            if (child.isVisible()) {
                if (type.isInstance(child)) {
                    found.add(type.cast(child));
                }
                if (child instanceof Container container) {
                    found.addAll(all(container, type));
                }
            }
        }
        return found;
    }

    private boolean shows(String text) {
        return all(pane, JLabel.class).stream().anyMatch(label -> text.equals(label.getText()));
    }

    private String message() {
        return all(pane, JTextArea.class).stream().map(JTextArea::getText).findFirst().orElse("");
    }

    private JTextField field(String hint) {
        return all(pane, JTextField.class).stream()
                .filter(field -> hint.equals(field.getClientProperty("JTextField.placeholderText"))).findFirst()
                .orElseThrow();
    }

    private void type(String hint, String text) {
        field(hint).setText(text);
        field(hint).postActionEvent();
    }

    private void press(String button) {
        all(pane, AbstractButton.class).stream().filter(found -> button.equals(found.getText())).findFirst()
                .orElseThrow().doClick();
    }

    private StarMapJumpSteps steps() {
        return all(pane, StarMapJumpSteps.class).getFirst();
    }

    private List<String> stops() {
        return pane.jumps().way().stops().stream().map(stop -> MAP.system(stop).name()).toList();
    }

    private static int system(String name) {
        return MAP.indexOf(MAP.find(name).orElseThrow().id());
    }

    private void toggle(String stop) {
        TileLine header = all(steps(), TileLine.class).stream().filter(line -> stop.equals(line.name().getText()))
                .findFirst().orElseThrow();
        header.setSize(280, 40);
        Mouse.click(header, Mouse.at(30, 10), 1);
    }

    private static List<String> rows(StarMapList list) {
        return IntStream.range(0, list.getModel().getSize()).mapToObj(row -> list.getModel().getElementAt(row))
                .map(entry -> (entry.name() + " " + entry.detail() + " " + entry.value()).replace("  ", " "))
                .toList();
    }

    private static void clickRow(StarMapList list, boolean onCross) {
        list.setSize(300, 200);
        Mouse.click(list, Mouse.at(onCross ? 290 : 40, list.getCellBounds(0, 0).y + 5), 1);
    }

    private static List<String> names(BitSet systems) {
        return systems.stream().mapToObj(system -> MAP.system(system).name()).toList();
    }

    private static List<String> names(int[] systems) {
        return IntStream.of(systems).mapToObj(system -> MAP.system(system).name()).toList();
    }

    private void until(BooleanSupplier condition) throws Exception {
        Instant deadline = Instant.now().plusSeconds(10);
        boolean[] met = new boolean[1];
        do {
            Thread.sleep(5);
            SwingUtilities.invokeAndWait(() -> met[0] = condition.getAsBoolean());
        } while (!met[0] && Instant.now().isBefore(deadline));
        assertTrue(met[0]);
    }

    private void load() throws Exception {
        SwingUtilities.invokeAndWait(pane::load);
        until(() -> pane.jumps().ship() != null);
    }

    private void onScreen(Runnable test) throws Exception {
        load();
        SwingUtilities.invokeAndWait(test);
    }

    @Test
    void theWayIsPlannedFromTheNamesTyped() throws Exception {
        onScreen(() -> {
            assertEquals("Choose the start and the destination, or right-click a system on the map.", message());
            type("Start system", "start");
            assertEquals("3 systems are in range. Click a ring on the map, or type the destination.", message());

            type("Destination", "end");

            assertEquals(List.of("Start", "Aside", "End"), stops());
            assertEquals("End", field("Destination").getText());
            for (String text : List.of("2 jumps", "12.17 ly", "30,414 Nitrogen Isotopes", "2 min between the jumps",
                    "6.08 ly  ·  15,207 isotopes", "Wait 2 min  ·  1 station", "No NPC station")) {
                assertTrue(shows(text), text);
            }
            assertEquals("", message());
            assertEquals("Start > Aside (6.08 ly) > End (6.08 ly)", pane.asText());
        });
        until(() -> shows("912 m³  ·  18.2M ISK"));
    }

    @Test
    void aStartWithNothingInRangeSaysSo() throws Exception {
        onScreen(() -> {
            pane.jumps().surroundings(new StarMap(MAP.systems().stream().filter(system -> system.id() != 6
                    && system.id() != 7 && system.id() != 10).toList(), List.of(), List.of()), Set.of(), Set.of());
            pane.jumps().travel(pane.jumps().map().find("Capital").orElseThrow(), null);
            refresh();
            assertEquals("No system is in range of Capital.", message());
        });
    }

    @Test
    void aNameThatIsNoSystemIsPointedOut() throws Exception {
        onScreen(() -> {
            type("Start system", "nowhere");
            assertEquals("error", field("Start system").getClientProperty("JComponent.outline"));

            type("Start system", "start");
            type("Destination", "end");
            type("Add a stop", "suburb");
            assertEquals("error", field("Add a stop").getClientProperty("JComponent.outline"));
            assertEquals("suburb", field("Add a stop").getText());
            assertEquals(List.of("Start", "Aside", "End"), stops());
        });
    }

    @Test
    void aStopIsAddedAndTakenOffAgain() throws Exception {
        onScreen(() -> {
            type("Start system", "start");
            type("Destination", "end");
            type("Add a stop", "near");
            assertEquals("", field("Add a stop").getText());
            assertEquals(List.of("Start", "Near", "End"), stops());
            StarMapList chosen = all(pane, StarMapList.class).getFirst();
            assertEquals(List.of("Near -0.2"), rows(chosen));

            clickRow(chosen, false);
            assertEquals("show Near", asked.getLast());
            clickRow(chosen, true);
            assertEquals(List.of("Start", "Aside", "End"), stops());
        });
    }

    @Test
    void aStopOpensToShowItsFactsAndTheOtherPlacesToStop() throws Exception {
        onScreen(() -> {
            type("Start system", "start");
            type("Destination", "end");
            toggle("Aside");
            assertTrue(shows("Region") && shows("12"));
            StarMapList others = all(steps(), StarMapList.class).getFirst();
            assertEquals(List.of("Near No NPC station −0.17 ly", "Middle No NPC station −0.17 ly"), rows(others));
            assertEquals(List.of("Near", "Middle"), names(pane.jumps().rings()));
            assertEquals(List.of("Start", "Aside", "End"), names(pane.jumps().focus()));

            clickRow(others, false);
            assertEquals(List.of("Start", "Near", "End"), stops());
            assertTrue(shows("Stop somewhere else"));

            press("Unpin");
            assertEquals(List.of("Start", "Aside", "End"), stops());
            press("Avoid");
            assertNotEquals("Aside", stops().get(1));
            press("Show");
            assertEquals("show " + stops().get(1), asked.getLast());

            toggle(stops().get(1));
            assertFalse(shows("Stop somewhere else"));
            assertNull(pane.jumps().rings());
        });
    }

    @Test
    void aClickOnTheMapPicksWhatHasARingAndOpensTheStops() throws Exception {
        onScreen(() -> {
            assertFalse(pane.clicked(system("Aside")));
            type("Start system", "start");
            assertFalse(pane.clicked(system("Start")));
            assertFalse(pane.clicked(system("Harbor")));
            assertEquals(List.of("Start", "Near", "Middle", "Aside"), names(pane.jumps().focus()));
            assertTrue(pane.clicked(system("Aside")));
            assertEquals(List.of("Start", "Aside"), stops());
            assertEquals("travel", asked.getLast());

            type("Destination", "harbor");
            assertFalse(pane.clicked(system("Capital")));
            assertTrue(pane.clicked(system(stops().get(1))));
            assertTrue(shows("Stop somewhere else"));
            String other = names(pane.jumps().rings()).getFirst();
            assertTrue(pane.clicked(system(other)));
            assertEquals(other, stops().get(1));
        });
    }

    @Test
    void theDistancesUnderThePointerAreFromTheStart() throws Exception {
        onScreen(() -> {
            assertEquals(List.of(), pane.jumps().distances(system("Harbor")));
            type("Start system", "start");
            assertEquals(List.of(new Fact("From Start", "18.00 ly")), pane.jumps().distances(system("Harbor")));
            assertEquals(List.of(), pane.jumps().distances(system("Start")));

            type("Destination", "end");
            toggle("Aside");
            assertEquals(List.of(new Fact("From Start", "4.00 ly"), new Fact("To End", "8.00 ly")),
                    pane.jumps().distances(system("Near")));
            assertEquals(List.of(new Fact("From Start", "12.00 ly")), pane.jumps().distances(system("End")));
        });
    }

    @Test
    void theWayIntoHighSecurityEndsWithItsStargates() throws Exception {
        onScreen(() -> {
            type("Start system", "end");
            type("Destination", "capital");
            assertTrue(shows("2 jumps, 2 stargates"));
            assertTrue(shows("Then through 2 stargates:"));
            assertEquals(List.of("Suburb 0.6", "Capital 0.9"), rows(all(steps(), StarMapList.class).getFirst()));
            assertTrue(pane.asText().endsWith(" ly) > Suburb > Capital"), pane.asText());

            live = new Live(Map.of(9L, new SystemKills(3, 0, 0), 7L, new SystemKills(1, 0, 0)), Map.of(), Map.of(),
                    List.of(), Map.of(), Map.of(), Instant.EPOCH, List.of());
            refresh();
            assertEquals(List.of("Suburb 0.6", "Capital 3 ships lost"),
                    rows(all(steps(), StarMapList.class).getFirst()));
            assertTrue(shows("1 ship lost"));
        });
    }

    @Test
    void theStepsAreLeftAloneWhileNothingChanges() throws Exception {
        onScreen(() -> {
            type("Start system", "start");
            type("Destination", "end");
            Component first = steps().getComponent(0);
            refresh();
            assertSame(first, steps().getComponent(0));

            live = new Live(Map.of(1L, new SystemKills(3, 0, 0)), Map.of(), Map.of(), List.of(), Map.of(), Map.of(),
                    Instant.EPOCH, List.of());
            refresh();
            assertNotSame(first, steps().getComponent(0));
        });
    }

    @Test
    void whatYouAreTypingStaysWhenNewDataArrives() throws Exception {
        onScreen(() -> {
            type("Start system", "start");
            field("Destination").setText("Har");
            refresh();
            assertEquals("Har", field("Destination").getText());

            press("Clear");
            assertEquals("", field("Start system").getText());
            assertEquals("", field("Destination").getText());
        });
    }

    @Test
    void theShipsThatArriveLaterPlanTheWayYouAskedFor() throws Exception {
        when(service.savedShips()).thenReturn(List.of());
        when(service.refreshIfStale()).thenReturn(Optional.of(List.of(RHEA)));
        SwingUtilities.invokeAndWait(() -> {
            refresh();
            assertEquals("Reading the ships with a jump drive...", message());
            type("Start system", "start");
            type("Destination", "end");
            assertEquals(List.of(), stops());
        });

        load();

        assertEquals(List.of("Start", "Aside", "End"), stops());
        assertEquals("arrived", asked.getLast());
    }

    @Test
    void shipsThatCouldNotBeDownloadedAreSaidAndTriedAgain() throws Exception {
        when(service.savedShips()).thenReturn(List.of());
        when(service.refreshIfStale()).thenThrow(new IllegalStateException("offline"))
                .thenReturn(Optional.of(List.of(RHEA)));
        SwingUtilities.invokeAndWait(pane::load);
        until(() -> message().startsWith("The list of ships couldn't be downloaded."));
        until(() -> shows("Skills set by hand"));

        load();

        assertEquals(RHEA, pane.jumps().ship());
    }
}
