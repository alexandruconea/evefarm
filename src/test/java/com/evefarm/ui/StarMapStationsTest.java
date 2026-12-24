package com.evefarm.ui;

import com.evefarm.model.AgentRow;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.AMARR_STATION;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.JITA_REFINERY;
import static com.evefarm.model.StarMapFixture.JITA_STATION;
import static com.evefarm.model.StarMapFixture.JITA_WAREHOUSE;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StarMapStationsTest {

    private static final StarMap MAP = StarMapFixture.newEden();
    private static final AgentRow SECURITY = agent(11, "Aakari Ebiahi", JITA_WAREHOUSE, 4, "Security", "BasicAgent",
            true);
    private static final AgentRow STORYLINE = agent(12, "Ichiro Saihara", JITA_WAREHOUSE, 2, "Distribution",
            "GenericStorylineMissionAgent", false);
    private static final AgentRow RESEARCH = agent(13, "Bakola Teima", AMARR_STATION, 1, null, "ResearchAgent", false);

    private final ItemIconService icons = mock(ItemIconService.class);
    private final List<Long> shownInAgents = new ArrayList<>();
    private final StarMapAutopilot autopilot = mock(StarMapAutopilot.class);
    private volatile Optional<List<AgentRow>> agents = Optional.of(List.of(SECURITY, STORYLINE, RESEARCH));
    private StarMapStations stations;

    private static AgentRow agent(long id, String name, long station, int level, String division, String type,
                                  boolean locator) {
        return new AgentRow(id, name, 1_000_035L, "Caldari Navy", 500_001L, "Caldari State", division, type, level,
                locator, station, null, null, null, null, null, null, null, null);
    }

    @BeforeEach
    void setUp() throws Exception {
        when(icons.liveImage(any(), anyInt())).thenReturn(Swatch.dot(Color.RED));
        when(autopilot.destinationItem(anyLong(), any())).thenAnswer(call -> new JMenuItem("Destination"));
        when(autopilot.waypointItem(anyLong(), any())).thenAnswer(call -> new JMenuItem("Waypoint"));
        onScreen(() -> stations = new StarMapStations(icons, ids -> agents.map(all -> all.stream()
                .filter(agent -> ids.contains(agent.stationId())).toList()), shownInAgents::add, autopilot));
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private void open(long system, Map<Long, Double> assets) throws Exception {
        onScreen(() -> stations.show(MAP.find(system).orElseThrow().name(), MAP.stationsIn(system), assets));
    }

    private void until(BooleanSupplier condition) throws Exception {
        Instant deadline = Instant.now().plusSeconds(10);
        boolean[] met = new boolean[1];
        while (!met[0] && Instant.now().isBefore(deadline)) {
            Thread.sleep(2);
            onScreen(() -> met[0] = condition.getAsBoolean());
        }
        assertTrue(met[0], () -> texts().toString());
    }

    private static List<JLabel> labels(Container parent) {
        List<JLabel> labels = new ArrayList<>();
        for (Component child : parent.getComponents()) {
            if (child instanceof JLabel label) {
                labels.add(label);
            } else if (child instanceof Container container) {
                labels.addAll(labels(container));
            }
        }
        return labels;
    }

    private List<String> texts() {
        return labels(stations).stream().map(JLabel::getText).filter(text -> text != null && !text.isBlank()).toList();
    }

    private JComponent underPointer(String text) {
        Component shown = labels(stations).stream().filter(label -> text.equals(label.getText())).findFirst()
                .orElseThrow();
        while (shown.getMouseListeners().length == 0) {
            shown = shown.getParent();
        }
        return (JComponent) shown;
    }

    private void press(String title) throws Exception {
        press(title, 1);
    }

    private void press(String title, int clicks) throws Exception {
        onScreen(() -> {
            JComponent pressed = underPointer(title);
            pressed.setSize(200, 40);
            Mouse.click(pressed, Mouse.at(20, 10), clicks);
        });
    }

    @Test
    void theStationsOfASystemAreListedWithTheirAgentsCounted() throws Exception {
        open(JITA, Map.of());

        until(() -> texts().contains("IV - Moon 11  ·  2 agents"));

        assertEquals(List.of("Caldari Navy Assembly Plant", "IV - Moon 4", "Caldari Navy Logistic Support",
                "IV - Moon 11  ·  2 agents", "Caldari Steel Refinery", "V - Moon 2"), texts());
    }

    @Test
    void aClickOpensAStationAndAnotherOneClosesIt() throws Exception {
        open(JITA, Map.of(JITA_WAREHOUSE, 2.5e9, JITA_REFINERY, 1e6));
        until(() -> texts().contains("IV - Moon 11  ·  2 agents"));

        press("Caldari Navy Logistic Support");

        assertEquals(List.of("Caldari Navy Assembly Plant", "IV - Moon 4", "Caldari Navy Logistic Support",
                "IV - Moon 11  ·  2 agents", "Caldari Navy", "Caldari State", "Your assets", "2.5B ISK",
                "Repair shop", "Market", "LP store", "Agents", "Aakari Ebiahi", "Security  ·  Locator", "L4",
                "Ichiro Saihara", "Distribution  ·  Storyline", "L2", "Caldari Steel Refinery", "V - Moon 2"), texts());

        press("Caldari Steel Refinery");
        assertTrue(texts().containsAll(List.of("Caldari Steel", "No agents")), () -> texts().toString());
        assertTrue(!texts().contains("Aakari Ebiahi"));

        press("Caldari Steel Refinery");
        assertEquals(6, texts().size());
    }

    @Test
    void aDoubleClickLeavesTheStationOpen() throws Exception {
        open(JITA, Map.of());
        until(() -> texts().contains("IV - Moon 11  ·  2 agents"));

        press("Caldari Navy Logistic Support");
        press("Caldari Navy Logistic Support", 2);

        assertTrue(texts().contains("Aakari Ebiahi"), () -> texts().toString());
    }

    @Test
    void theOnlyStationOfASystemIsOpenAtOnce() throws Exception {
        open(AMARR, Map.of());

        until(() -> texts().contains("Bakola Teima"));

        assertEquals(List.of("Emperor Family Academy", "Planet VIII (Oris)  ·  1 agent", "Emperor Family",
                "Amarr Empire", "Repair shop", "Market", "LP store", "Agents", "Bakola Teima", "Research", "L1"),
                texts());
    }

    @Test
    void whileThereIsNoListOfAgentsThatIsSaid() throws Exception {
        agents = Optional.empty();
        open(AMARR, Map.of());
        until(() -> texts().contains("The list of agents isn't here yet"));

        agents = Optional.of(List.of(RESEARCH));
        onScreen(stations::readAgents);

        until(() -> texts().contains("Bakola Teima"));
    }

    @Test
    void anAgentIsPointedOutInItsStation() throws Exception {
        open(JITA, Map.of());
        onScreen(() -> stations.open(JITA_WAREHOUSE, STORYLINE.agentId()));

        until(() -> texts().contains("Ichiro Saihara"));

        onScreen(() -> assertEquals(List.of(true, false), List.of(colored("Ichiro Saihara"),
                colored("Aakari Ebiahi"))));
        press("Caldari Navy Assembly Plant");
        press("Caldari Navy Logistic Support");
        onScreen(() -> assertEquals(false, colored("Ichiro Saihara")));
    }

    @Test
    void aDoubleClickOnAnAgentShowsItInTheListOfAgents() throws Exception {
        open(AMARR, Map.of());
        until(() -> texts().contains("Bakola Teima"));

        press("Bakola Teima");
        assertEquals(List.of(), shownInAgents);

        press("Bakola Teima", 2);
        press("L1");
        press("L1", 2);
        assertEquals(List.of(RESEARCH.agentId(), RESEARCH.agentId()), shownInAgents);
    }

    @Test
    void theAgentUnderThePointerIsLitAndOffersItsList() throws Exception {
        open(AMARR, Map.of());
        until(() -> texts().contains("Bakola Teima"));

        onScreen(() -> {
            JComponent line = underPointer("Bakola Teima");
            assertEquals(false, colored("Bakola Teima"));
            line.dispatchEvent(new MouseEvent(line, MouseEvent.MOUSE_ENTERED, 0, 0, 20, 10, 0, false));
            assertEquals(true, colored("Bakola Teima"));
            line.dispatchEvent(new MouseEvent(line, MouseEvent.MOUSE_EXITED, 0, 0, -1, 10, 0, false));
            assertEquals(false, colored("Bakola Teima"));

            JMenuItem show = (JMenuItem) line.getComponentPopupMenu().getComponent(0);
            assertEquals("Show in Agents", show.getText());
            show.doClick();
        });
        assertEquals(List.of(RESEARCH.agentId()), shownInAgents);
    }

    @Test
    void aStationCanBeTheDestinationInTheGame() throws Exception {
        open(AMARR, Map.of());
        until(() -> texts().contains("Bakola Teima"));
        String station = MAP.stationsIn(AMARR).getFirst().name();

        onScreen(() -> {
            JPopupMenu menu = underPointer("Emperor Family Academy").getComponentPopupMenu();
            assertEquals(List.of("Destination", "Waypoint", "Copy Name"), Arrays.stream(menu.getComponents())
                    .map(item -> ((JMenuItem) item).getText()).toList());
            verify(autopilot, atLeastOnce()).destinationItem(AMARR_STATION, station);
            verify(autopilot, atLeastOnce()).waypointItem(AMARR_STATION, station);
            JButton button = button(stations);
            button.doClick();
            verify(autopilot).setDestination(button, AMARR_STATION, station);
        });
    }

    private static JButton button(Container parent) {
        for (Component child : parent.getComponents()) {
            JButton found = child instanceof JButton button ? button
                    : child instanceof Container container ? button(container) : null;
            if (found != null) {
                assertEquals("Set Destination to This Station", found.getText());
                return found;
            }
        }
        return null;
    }

    private boolean colored(String agent) {
        JComponent line = labels(stations).stream().filter(label -> agent.equals(label.getText()))
                .map(label -> (JComponent) label.getParent().getParent()).findFirst().orElseThrow();
        line.setSize(200, 40);
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(200, 40,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = image.createGraphics();
        line.paint(g);
        g.dispose();
        return image.getRGB(150, 2) != 0;
    }

    @Test
    void allPicturesAreAsLargeAsInTheTables() throws Exception {
        open(AMARR, Map.of());
        until(() -> texts().contains("Bakola Teima"));

        for (EveImage image : List.of(EveImage.item(1_529), EveImage.logo(1_000_086), EveImage.portrait(13))) {
            verify(icons, atLeastOnce()).liveImage(image, ItemIconService.RENDER_SIZE);
        }
    }

    @Test
    void aSystemWithoutStationsShowsNothing() throws Exception {
        open(JITA, Map.of());
        open(PERIMETER, Map.of());

        onScreen(() -> assertEquals(List.of(), texts()));
        assertEquals(3, MAP.stationsIn(JITA).size());
        assertEquals(JITA_STATION, MAP.stationsIn(JITA).getFirst().id());
    }
}
