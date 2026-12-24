package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.AgentDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.AgentRow;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.Incursion;
import com.evefarm.model.JumpPilot;
import com.evefarm.model.JumpShip;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.SystemKills;
import com.evefarm.model.WormholeFixture;
import com.evefarm.service.AgentImportService;
import com.evefarm.service.AutopilotService;
import com.evefarm.service.CharacterLocationService;
import com.evefarm.service.CharacterLocationService.Located;
import com.evefarm.service.CharacterService;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.JumpPlanner.Way;
import com.evefarm.service.JumpService;
import com.evefarm.service.RoutePlanner.Preference;
import com.evefarm.service.StarMapLiveService;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.service.WormholeService;
import com.evefarm.ui.StarMapCamera.Spot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListModel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.evefarm.model.JumpShipFixture.PANTHER;
import static com.evefarm.model.JumpShipFixture.RHEA;
import static com.evefarm.model.StarMapFixture.AHBAZON;
import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.AMARR_STATION;
import static com.evefarm.model.StarMapFixture.ASHAB;
import static com.evefarm.model.StarMapFixture.HOME_IN_DELVE;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.JITA_WAREHOUSE;
import static com.evefarm.model.StarMapFixture.NIYABAINEN;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static com.evefarm.model.StarMapFixture.URLEN;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StarMapPanelTest {

    private static final StarMap MAP = StarMapFixture.newEden();
    private static final StarMap ROADS = StarMapFixture.twoRoads();
    private static final StarMap NOTHING = new StarMap(List.of(), List.of(), List.of());
    private static final long SCOUT = 3_008_416L;
    private static final long HERMIT = 3_014_399L;

    private final StarMapService mapService = mock(StarMapService.class);
    private final StarMapLiveService liveService = mock(StarMapLiveService.class);
    private final WormholeService wormholeService = mock(WormholeService.class);
    private final CharacterLocationService locationService = mock(CharacterLocationService.class);
    private final ItemIconService icons = mock(ItemIconService.class);
    private final AgentImportService agentImport = mock(AgentImportService.class);
    private final JumpService jumpService = mock(JumpService.class);
    private final AutopilotService autopilotService = mock(AutopilotService.class);
    private final CharacterService characterService = mock(CharacterService.class);
    private volatile Callable<List<JumpShip>> ships = List::of;
    private volatile List<JumpPilot> pilots = List.of();
    private AgentDao agents;
    private SettingsDao settings;

    @BeforeEach
    void setUp() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        settings = new SettingsDao(database);
        agents = new AgentDao(database);
        agents.replaceAll(List.of(agent(SCOUT, "Aakari Ebiahi", JITA_WAREHOUSE, "Jita"),
                agent(HERMIT, "Abail Pohla", 60_013_000L, "G1VU-H")));
        when(mapService.saved()).thenReturn(MAP);
        when(mapService.refreshIfStale()).thenReturn(Optional.empty());
        when(mapService.myData()).thenReturn(MyData.NONE);
        when(liveService.isDue()).thenReturn(true);
        when(liveService.read()).thenReturn(liveAt("2026-12-23T18:24:10Z"));
        when(jumpService.savedShips()).thenAnswer(call -> ships.call());
        when(jumpService.pilots()).thenAnswer(call -> pilots);
        when(icons.liveImage(any(), anyInt())).thenReturn(Swatch.dot(Color.RED));
        when(autopilotService.send(anyLong(), any(), anyBoolean()))
                .thenAnswer(call -> call.<List<Long>>getArgument(1).size());
    }

    private static AgentRow agent(long id, String name, long station, String system) {
        return new AgentRow(id, name, 1_000_035L, "Caldari Navy", 500_001L, "Caldari State", "Security", "BasicAgent",
                4, false, station, "Station " + station, system, 0.9, null, null, null, null, null);
    }

    private static Live liveAt(String time) {
        return new Live(Map.of(AHBAZON, new SystemKills(4, 1, 10)), Map.of(JITA, 2_547), Map.of(), List.of(),
                Map.of(), Map.of(), Instant.parse(time), List.of());
    }

    private StarMapPanel page() throws Exception {
        StarMapPanel[] page = new StarMapPanel[1];
        SwingUtilities.invokeAndWait(() -> page[0] = new StarMapPanel(mapService, liveService, wormholeService,
                locationService, agents, agentImport, jumpService, autopilotService, characterService, icons, settings,
                agent -> {
                }));
        return page[0];
    }

    private StarMapPanel openPage() throws Exception {
        StarMapPanel page = page();
        SwingUtilities.invokeAndWait(page::onShown);
        until(() -> shows(page, "Kills and jumps of the hour until 18:24 EVE"));
        return page;
    }

    private static void until(BooleanSupplier condition) throws Exception {
        Instant deadline = Instant.now().plusSeconds(10);
        boolean[] met = new boolean[1];
        do {
            Thread.sleep(5);
            SwingUtilities.invokeAndWait(() -> met[0] = condition.getAsBoolean());
        } while (!met[0] && Instant.now().isBefore(deadline));
        assertTrue(met[0]);
    }

    private static <T extends Component> List<T> all(Container parent, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) {
                found.add(type.cast(child));
            }
            if (child instanceof Container container) {
                found.addAll(all(container, type));
            }
        }
        return found;
    }

    private static boolean shows(StarMapPanel page, String text) {
        return all(page, JLabel.class).stream().map(JLabel::getText)
                .anyMatch(shown -> shown != null && shown.contains(text));
    }

    private static JTextField field(StarMapPanel page, String hint) {
        return all(page, JTextField.class).stream()
                .filter(field -> hint.equals(field.getClientProperty("JTextField.placeholderText")))
                .findFirst().orElseThrow();
    }

    private static JLabel nameOf(StarMapPanel page, String system) {
        return all(page, JLabel.class).stream().filter(label -> system.equals(label.getText())).findFirst()
                .orElseThrow();
    }

    private static void settle(StarMapPanel page) throws Exception {
        for (int pass = 0; pass < 4; pass++) {
            SwingUtilities.invokeAndWait(() -> layOut(page));
        }
    }

    private static void layOut(Container parent) {
        parent.invalidate();
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) {
                layOut(container);
            }
        }
    }

    private static void type(StarMapPanel page, String hint, String text) {
        field(page, hint).setText(text);
        field(page, hint).postActionEvent();
    }

    private static void click(StarMapPanel page, String button) {
        all(page, JButton.class).stream().filter(found -> button.equals(found.getText())).findFirst().orElseThrow()
                .doClick();
    }

    private static void resize(StarMapPanel page, int width) throws Exception {
        SwingUtilities.invokeAndWait(() -> page.setSize(width, 700));
        settle(page);
    }

    private static void dragTheEdge(StarMapPanel page, int pixels) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel edge = all(page, JPanel.class).stream()
                    .filter(panel -> panel.getCursor().getType() == Cursor.E_RESIZE_CURSOR).findFirst().orElseThrow();
            for (int event : List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_DRAGGED, MouseEvent.MOUSE_RELEASED)) {
                int moved = event == MouseEvent.MOUSE_PRESSED ? 0 : pixels;
                edge.dispatchEvent(new MouseEvent(edge, event, 0, InputEvent.BUTTON1_DOWN_MASK, 4, 100, 900 + moved,
                        100, 1, false, MouseEvent.BUTTON1));
            }
        });
        settle(page);
    }

    private static int sideWidth(StarMapPanel page) {
        return all(page, JTabbedPane.class).getFirst().getWidth();
    }

    private static int mapWidth(StarMapPanel page) {
        return all(page, StarMapView.class).getFirst().getWidth();
    }

    private static String openTab(StarMapPanel page) {
        JTabbedPane tabs = all(page, JTabbedPane.class).getFirst();
        return tabs.getTitleAt(tabs.getSelectedIndex());
    }

    @Test
    void searchingForASystemOpensIt() throws Exception {
        StarMapPanel page = openPage();
        assertEquals("Ranking", openTab(page));

        SwingUtilities.invokeAndWait(() -> type(page, "Find a system, constellation or region", "jit"));

        assertEquals("System", openTab(page));
        assertTrue(shows(page, "Jita"));
        assertTrue(shows(page, "Kimotoro  ·  The Forge"));
        assertTrue(shows(page, "2,547"));
    }

    @Test
    void eachSystemIsReadFromTheTop() throws Exception {
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> {
            page.setSize(980, 420);
            type(page, "Find a system, constellation or region", "jita");
        });
        JScrollBar bar = all(page, JScrollPane.class).stream().map(JScrollPane::getVerticalScrollBar)
                .filter(found -> SwingUtilities.isDescendingFrom(nameOf(page, "Jita"), found.getParent()))
                .findFirst().orElseThrow();
        settle(page);
        assertEquals(0, bar.getValue());
        assertTrue(bar.getMaximum() > bar.getVisibleAmount());

        SwingUtilities.invokeAndWait(() -> {
            bar.setValue(60);
            type(page, "Find a system, constellation or region", "amarr");
        });
        settle(page);
        assertEquals(0, bar.getValue());
    }

    @Test
    void aRouteIsPlannedFromTheNamesTyped() throws Exception {
        StarMapPanel page = openPage();

        SwingUtilities.invokeAndWait(() -> {
            field(page, "Start system").setText("jita");
            type(page, "Destination", "amarr");
        });

        assertEquals("Route", openTab(page));
        assertTrue(shows(page, "3 jumps  ·  2 high, 1 low security"));
        assertEquals("Jita", field(page, "Start system").getText());
        assertEquals("Amarr", field(page, "Destination").getText());

        SwingUtilities.invokeAndWait(() -> click(page, "Clear"));
        assertEquals("", field(page, "Start system").getText());
    }

    @Test
    void whatYouAreTypingStaysWhenNewDataArrives() throws Exception {
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> field(page, "Start system").setText("Peri"));
        when(liveService.read()).thenReturn(liveAt("2026-12-23T19:24:10Z"));

        SwingUtilities.invokeAndWait(page::onShown);

        until(() -> shows(page, "Kills and jumps of the hour until 19:24 EVE"));
        assertEquals("Peri", field(page, "Start system").getText());
    }

    private static JButton avoidButton(StarMapPanel page) {
        return all(page, JButton.class).stream()
                .filter(button -> button.getText() != null && button.getText().matches("Avoid( \\(\\d+\\))?"))
                .findFirst().orElseThrow();
    }

    private static Popover openAvoidMenu(StarMapPanel page, JRootPane window) {
        window.getContentPane().add(page);
        avoidButton(page).doClick();
        return all(window.getLayeredPane(), Popover.class).getFirst();
    }

    private static List<String> avoided(Popover menu) {
        ListModel<StarMapList.Entry> rows = all(menu, StarMapList.class).getFirst().getModel();
        return IntStream.range(0, rows.getSize()).mapToObj(row -> rows.getElementAt(row).name()).toList();
    }

    private static void clickRow(Popover menu, int row, boolean onCross) {
        StarMapList list = all(menu, StarMapList.class).getFirst();
        list.setSize(300, 200);
        Mouse.click(list, Mouse.at(onCross ? 290 : 40, list.getCellBounds(row, row).y + 5), 1);
    }

    @Test
    void theAvoidMenuShowsTheSystemsYourRoutesAvoidAndChangesThem() throws Exception {
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> {
            JRootPane window = new JRootPane();
            Popover menu = openAvoidMenu(page, window);
            JTextField field = all(menu, JTextField.class).getFirst();
            assertEquals("Avoid", avoidButton(page).getText());
            for (String system : List.of("ahbazon", "Ashab", "amarr", "nowhere")) {
                field.setText(system);
                field.postActionEvent();
            }
            assertEquals("nowhere", field.getText());
            assertEquals("error", field.getClientProperty("JComponent.outline"));
            assertEquals("Avoid (3)", avoidButton(page).getText());
            assertEquals(List.of("Ahbazon", "Ashab", "Amarr"), avoided(menu));

            clickRow(menu, 1, true);
            assertEquals(List.of("Ahbazon", "Amarr"), avoided(menu));
            assertEquals(AHBAZON + "," + AMARR, settings.getOrDefault(SettingsDao.STAR_MAP_AVOIDED, "?"));

            clickRow(menu, 1, false);
            assertFalse(menu.isOpen());
            assertEquals("Throne Worlds  ·  Domain", opened(page));

            openAvoidMenu(page, window);
            all(menu, JButton.class).stream().filter(button -> "Avoid Nothing".equals(button.getText())).findFirst()
                    .orElseThrow().doClick();
            assertEquals("Avoid", avoidButton(page).getText());
            assertEquals(List.of(), avoided(menu));
        });
    }

    private static boolean pointsOut(StarMapPanel page, String system, String agent) {
        return opened(page).equals(system) && shows(page, agent);
    }

    @Test
    void anAgentIsShownAtItsStation() throws Exception {
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> page.showAgent(SCOUT));

        until(() -> pointsOut(page, "Kimotoro  ·  The Forge", "Aakari Ebiahi"));

        SwingUtilities.invokeAndWait(() -> assertEquals(closeUp(JITA), spot(page)));
    }

    @Test
    void anAgentAskedForBeforeTheMapIsThereIsShownWhenItComes() throws Exception {
        StarMapPanel page = page();
        SwingUtilities.invokeAndWait(() -> {
            page.showAgent(SCOUT);
            assertEquals("Ranking", openTab(page));
            page.onShown();
        });

        until(() -> pointsOut(page, "Kimotoro  ·  The Forge", "Aakari Ebiahi"));
    }

    @Test
    void anAgentWhereNoStargateLeadsIsSaidToBeOffTheMap() throws Exception {
        StarMapPanel page = openPage();
        List<Object> said = new CopyOnWriteArrayList<>();
        List<MockedStatic<JOptionPane>> dialogs = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            MockedStatic<JOptionPane> dialog = mockStatic(JOptionPane.class);
            dialog.when(() -> JOptionPane.showMessageDialog(any(), any(), any(), anyInt()))
                    .thenAnswer(call -> said.add(call.getArgument(1)));
            dialogs.add(dialog);
            page.showAgent(HERMIT);
        });
        try {
            until(() -> !said.isEmpty());
        } finally {
            SwingUtilities.invokeAndWait(() -> dialogs.getFirst().close());
        }

        assertEquals(List.of("Abail Pohla isn't on the map, because no stargate leads to G1VU-H."), said);
        SwingUtilities.invokeAndWait(() -> assertEquals("Ranking", openTab(page)));
    }

    @Test
    void theListOfAgentsIsDownloadedWhenAStationNeedsIt() throws Exception {
        agents.replaceAll(List.of());
        StarMapPanel page = openPage();
        verify(agentImport, never()).importInBackgroundIfMissing();
        SwingUtilities.invokeAndWait(() -> find(page, "amarr"));
        until(() -> shows(page, "The list of agents isn't here yet"));
        verify(agentImport, atLeastOnce()).importInBackgroundIfMissing();

        agents.replaceAll(List.of(agent(SCOUT, "Aakari Ebiahi", AMARR_STATION, "Amarr")));
        ArgumentCaptor<Runnable> imported = ArgumentCaptor.forClass(Runnable.class);
        verify(agentImport).addImportListener(imported.capture());
        imported.getValue().run();

        until(() -> shows(page, "Aakari Ebiahi"));
    }

    @Test
    void whatYouChooseIsRememberedForNextTime() throws Exception {
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> {
            all(page, JComboBox.class).getFirst().setSelectedItem(StarMapLayer.SHIP_KILLS);
            assertTrue(shows(page, "The most dangerous systems"));
            type(page, "Find a system, constellation or region", "ahbazon");
            click(page, "Avoid on Routes");
            assertTrue(shows(page, "Avoiding Ahbazon"));
        });

        StarMapPanel later = openPage();

        assertEquals(StarMapLayer.SHIP_KILLS, all(later, JComboBox.class).getFirst().getSelectedItem());
        assertTrue(shows(later, "Avoiding Ahbazon"));
        SwingUtilities.invokeAndWait(() -> click(later, "Avoid Nothing"));
        assertEquals("", settings.getOrDefault(SettingsDao.STAR_MAP_AVOIDED, "?"));
    }

    @Test
    void theJumpRangeIsNamedAboveTheMapUntilYouTurnItOff() throws Exception {
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> {
            JButton notice = all(page, JButton.class).stream()
                    .filter(button -> "roundRect".equals(button.getClientProperty("JButton.buttonType"))).findFirst()
                    .orElseThrow();
            JComboBox<?> layers = all(page, JComboBox.class).getFirst();
            JComboBox<?> ranges = all(page, JComboBox.class).stream()
                    .filter(combo -> combo.getSelectedItem() == JumpRange.OFF).findFirst().orElseThrow();
            assertFalse(notice.isVisible());

            type(page, "Find a system, constellation or region", "perimeter");
            assertFalse(notice.isVisible());
            ranges.setSelectedItem(JumpRange.CAPITALS);
            layers.setSelectedItem(StarMapLayer.SHIP_KILLS);
            assertTrue(notice.isVisible());
            assertEquals("Jump range: 7 ly from Perimeter", notice.getText());

            all(page, StarMapView.class).getFirst().getActionMap().get("ESCAPE").actionPerformed(null);
            assertFalse(notice.isVisible());
            type(page, "Find a system, constellation or region", "ahbazon");
            assertTrue(notice.isVisible());
            assertEquals("Jump range: 7 ly from Ahbazon", notice.getText());

            notice.doClick();
            assertFalse(notice.isVisible());
            assertEquals(JumpRange.OFF, ranges.getSelectedItem());
        });
    }

    private static JButton way(StarMapPanel page, String name) {
        return all(page, JButton.class).stream()
                .filter(button -> button.getToolTipText() != null && button.getToolTipText().startsWith(name))
                .findFirst().orElseThrow();
    }

    private static String opened(StarMapPanel page) {
        return all(page, JLabel.class).stream()
                .filter(label -> label.getText() != null && label.getText().contains("  ·  "))
                .filter(label -> openTab(page).equals("System") && label.getParent().getParent() != null
                        && isInSight(label, page))
                .map(JLabel::getText).findFirst().orElse("nothing");
    }

    private static boolean isInSight(Component component, Component page) {
        return component == page || component.isVisible() && isInSight(component.getParent(), page);
    }

    private static Spot spot(StarMapPanel page) {
        return all(page, StarMapView.class).getFirst().destination();
    }

    private static Spot closeUp(long system) {
        int index = MAP.indexOf(system);
        return new Spot(MAP.x(index), MAP.y(index), StarMapView.CLOSE_UP);
    }

    private static void find(StarMapPanel page, String system) {
        type(page, "Find a system, constellation or region", system);
    }

    private static Point at(StarMapPanel page, long system) {
        return at(page, MAP, system);
    }

    private static Point at(StarMapPanel page, StarMap map, long system) {
        StarMapCamera camera = all(page, StarMapView.class).getFirst().camera();
        int index = map.indexOf(system);
        return new Point((int) Math.round(camera.screenX(map.x(index))),
                (int) Math.round(camera.screenY(map.y(index))));
    }

    private static void clickOnTheMap(StarMapPanel page, Point at) {
        StarMapView view = all(page, StarMapView.class).getFirst();
        for (int event : List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED)) {
            view.dispatchEvent(new MouseEvent(view, event, 0, 0, at.x, at.y, at.x, at.y, 1, false,
                    MouseEvent.BUTTON1));
        }
    }

    @Test
    void backAndForwardGoThroughTheSystemsYouOpened() throws Exception {
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> {
            JButton back = way(page, "Back");
            JButton forward = way(page, "Forward");
            assertFalse(back.isEnabled() || forward.isEnabled());

            find(page, "jita");
            find(page, "amarr");
            assertEquals("Back to Jita (Alt+Left)", back.getToolTipText());
            assertFalse(forward.isEnabled());

            back.doClick();
            assertEquals("Kimotoro  ·  The Forge", opened(page));
            assertEquals(closeUp(JITA), spot(page));
            assertEquals("Forward to Amarr (Alt+Right)", forward.getToolTipText());
            assertEquals("Back (Alt+Left)", back.getToolTipText());

            back.doClick();
            assertEquals("Ranking", openTab(page));
            assertEquals(Spot.WHOLE_MAP, spot(page));
            assertFalse(back.isEnabled());

            forward.doClick();
            forward.doClick();
            assertEquals("Throne Worlds  ·  Domain", opened(page));
            assertEquals(closeUp(AMARR), spot(page));
            assertFalse(forward.isEnabled());
        });
    }

    @Test
    void theKeysGoBackAndForwardToo() throws Exception {
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> {
            find(page, "jita");
            find(page, "amarr");
            press(page, "alt LEFT");
            assertEquals("Kimotoro  ·  The Forge", opened(page));
            press(page, "alt RIGHT");
            press(page, "alt RIGHT");
            assertEquals("Throne Worlds  ·  Domain", opened(page));
        });
    }

    private static void press(StarMapPanel page, String keys) {
        Object action = page.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(keys));
        page.getActionMap().get(action).actionPerformed(null);
    }

    @Test
    void aSystemYouClickIsSeenFromCloseAndComesBackAsYouLeftIt() throws Exception {
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> {
            StarMapView view = all(page, StarMapView.class).getFirst();
            assertTrue(spot(page).equals(Spot.WHOLE_MAP));
            clickOnTheMap(page, at(page, JITA));
            assertEquals("Kimotoro  ·  The Forge", opened(page));
            assertEquals(closeUp(JITA), spot(page));

            view.camera().zoomAt(300, 300, 2);
            view.camera().finish();
            clickOnTheMap(page, at(page, NIYABAINEN));
            Spot niyabainen = closeUp(NIYABAINEN);
            assertEquals(new Spot(niyabainen.x(), niyabainen.y(), 2 * niyabainen.scale()), spot(page));

            way(page, "Back").doClick();

            assertEquals("Kimotoro  ·  The Forge", opened(page));
            assertEquals(2 * closeUp(JITA).scale(), spot(page).scale(), 1e-9);
        });
    }

    @Test
    void theMapComesBackAsYouLeftItWhileTheSystemIsInSight() throws Exception {
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> {
            StarMapView view = all(page, StarMapView.class).getFirst();
            find(page, "jita");
            view.camera().pan(60, -40);
            Spot left = spot(page);
            all(page, JTabbedPane.class).getFirst().setSelectedIndex(2);
            find(page, "amarr");

            way(page, "Back").doClick();

            assertEquals(left, spot(page));
            assertEquals("Route", openTab(page));
        });
    }

    @Test
    void backOpensTheSystemYouClosedByMistake() throws Exception {
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> {
            find(page, "jita");
            clickOnTheMap(page, new Point(3, 3));
            assertEquals("nothing", opened(page));

            way(page, "Back").doClick();
            assertEquals("Kimotoro  ·  The Forge", opened(page));

            clickOnTheMap(page, new Point(3, 3));
            find(page, "amarr");
            assertEquals("Back to Jita (Alt+Left)", way(page, "Back").getToolTipText());
        });
    }

    @Test
    void aRegionAndARouteAreOnTheWayBackToo() throws Exception {
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> {
            find(page, "jita");
            find(page, "domain");
            Spot domain = spot(page);
            field(page, "Start system").setText("jita");
            type(page, "Destination", "amarr");
            assertEquals("Route", openTab(page));
            Spot route = spot(page);

            way(page, "Back").doClick();
            assertEquals("System", openTab(page));
            assertEquals(domain, spot(page));
            assertEquals("Amarr", field(page, "Destination").getText());

            way(page, "Back").doClick();
            assertEquals(closeUp(JITA), spot(page));
            way(page, "Forward").doClick();
            way(page, "Forward").doClick();
            assertEquals("Route", openTab(page));
            assertEquals(route, spot(page));
        });
    }

    @Test
    void anotherKindOfRouteIsNotAnotherPlace() throws Exception {
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> {
            find(page, "jita");
            field(page, "Start system").setText("perimeter");
            type(page, "Destination", "ashab");
            Spot shorter = spot(page);
            all(page, JComboBox.class).stream().filter(combo -> combo.getSelectedItem() instanceof Preference)
                    .findFirst().orElseThrow().setSelectedItem(Preference.SAFER);
            assertNotEquals(shorter, spot(page));

            way(page, "Back").doClick();

            assertEquals(closeUp(JITA), spot(page));
        });
    }

    @Test
    void theWholeMapIsAPlaceYouCanComeBackFrom() throws Exception {
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> {
            StarMapView view = all(page, StarMapView.class).getFirst();
            find(page, "jita");
            view.getActionMap().get("HOME").actionPerformed(null);
            view.getActionMap().get("HOME").actionPerformed(null);
            assertEquals(Spot.WHOLE_MAP, spot(page));

            way(page, "Back").doClick();

            assertEquals(closeUp(JITA), spot(page));
        });
    }

    private Runnable downloading(StarMap newMap) {
        CountDownLatch arrived = new CountDownLatch(1);
        when(mapService.refreshIfStale()).thenAnswer(call -> {
            assertTrue(arrived.await(10, TimeUnit.SECONDS));
            return Optional.of(newMap);
        });
        return arrived::countDown;
    }

    @Test
    void aRouteIsPlannedAgainOnANewMap() throws Exception {
        Set<Long> kept = Set.of(JITA, PERIMETER, AHBAZON, AMARR);
        Runnable download = downloading(new StarMap(
                MAP.systems().stream().filter(system -> kept.contains(system.id())).toList(),
                List.of(new StarMap.Gate(JITA, PERIMETER), new StarMap.Gate(PERIMETER, AHBAZON),
                        new StarMap.Gate(AHBAZON, AMARR)), List.of()));
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> {
            field(page, "Start system").setText("jita");
            type(page, "Destination", "amarr");
            assertTrue(way(page, "Back").isEnabled());
        });

        download.run();
        until(() -> !way(page, "Back").isEnabled());

        SwingUtilities.invokeAndWait(() -> {
            assertTrue(shows(page, "3 jumps  ·  2 high, 1 low security"));
            assertEquals("Route", openTab(page));
        });
    }

    @Test
    void aNewMapStartsWithoutAWayBack() throws Exception {
        Runnable download = downloading(StarMapFixture.newEden());
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> {
            find(page, "amarr");
            find(page, "jita");
            assertTrue(way(page, "Back").isEnabled());
        });

        download.run();
        until(() -> !way(page, "Back").isEnabled());

        SwingUtilities.invokeAndWait(() -> assertEquals("Kimotoro  ·  The Forge", opened(page)));
    }

    @Test
    void aNewMapLeavesTheTabYouAreReadingOpen() throws Exception {
        Runnable download = downloading(StarMapFixture.newEden());
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> {
            find(page, "amarr");
            find(page, "jita");
            all(page, JTabbedPane.class).getFirst().setSelectedIndex(0);
        });

        download.run();
        until(() -> !way(page, "Back").isEnabled());

        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Ranking", openTab(page));
            assertEquals(closeUp(JITA), spot(page));
        });
    }

    @Test
    void theSideIsAsWideAsYouMakeItButNeverNarrowerThanAtFirst() throws Exception {
        StarMapPanel page = openPage();
        resize(page, 1_400);
        int narrowest = sideWidth(page);
        dragTheEdge(page, 150);
        assertEquals(narrowest, sideWidth(page));
        dragTheEdge(page, -200);
        assertEquals(narrowest + 200, sideWidth(page));

        StarMapPanel later = openPage();
        resize(later, 1_400);
        assertEquals(narrowest + 200, sideWidth(later));
        resize(later, 850);
        assertTrue(sideWidth(later) > narrowest && sideWidth(later) < narrowest + 200);
        resize(later, 1_900);
        assertEquals(narrowest + 200, sideWidth(later));
    }

    @Test
    void theMapKeepsItsRoomHoweverWideYouMakeTheSide() throws Exception {
        StarMapPanel page = openPage();
        resize(page, 1_400);
        dragTheEdge(page, -5_000);
        assertEquals(400, mapWidth(page));

        resize(page, 980);
        assertEquals(400, mapWidth(page));
        resize(page, 600);
        assertTrue(mapWidth(page) > 200 && mapWidth(page) < 400);
    }

    @Test
    void charactersAreLookedForOnlyWhenYouAskForThem() throws Exception {
        when(locationService.locate()).thenReturn(List.of(
                new Located(new EveCharacter(1, "Trader", List.of(), Instant.EPOCH), JITA, true),
                new Located(new EveCharacter(2, "Scout", List.of(), Instant.EPOCH), null, false)));
        StarMapPanel page = openPage();
        verify(locationService, never()).locate();

        SwingUtilities.invokeAndWait(() -> all(page, JCheckBox.class).getFirst().doClick());

        until(() -> shows(page, "To see Scout here, log in again from File > Characters"));
        SwingUtilities.invokeAndWait(() -> type(page, "Find a system, constellation or region", "jita"));
        assertTrue(shows(page, "Trader"));
    }

    private static JMenuItem entry(JPopupMenu menu, String text) {
        return Arrays.stream(menu.getComponents()).filter(item -> item instanceof JMenuItem entry
                && text.equals(entry.getText())).map(JMenuItem.class::cast).findFirst().orElseThrow();
    }

    private static EveCharacter pilot(long id, String name) {
        return new EveCharacter(id, name, List.of(), Instant.EPOCH);
    }

    private void added(EveCharacter... characters) {
        when(characterService.listCharactersMainFirst()).thenReturn(List.of(characters));
    }

    @Test
    void theCharacterWhoGetsTheDestinationIsPickedInTheMenuOfTheSystem() throws Exception {
        added(pilot(1, "Trader"), pilot(2, "Scout"));
        StarMapPanel page = openPage();

        SwingUtilities.invokeAndWait(() -> {
            entry(((JMenu) entry(page.menu(MAP.indexOf(JITA)), "Set Destination")).getPopupMenu(), "Scout").doClick();
            entry(((JMenu) entry(page.menu(MAP.indexOf(AMARR)), "Add Waypoint")).getPopupMenu(), "Trader").doClick();
        });

        verify(autopilotService, timeout(10_000)).send(2, List.of(JITA), true);
        verify(autopilotService, timeout(10_000)).send(1, List.of(AMARR), false);
    }

    @Test
    void theButtonsSendASystemAndARouteToTheOnlyCharacter() throws Exception {
        added(pilot(2, "Scout"));
        StarMapPanel page = openPage();

        SwingUtilities.invokeAndWait(() -> {
            find(page, "Perimeter");
            click(page, "Set Destination");
            click(page, "Add Waypoint");
            field(page, "Start system").setText("jita");
            type(page, "Destination", "amarr");
            click(page, "Set in Game");
        });

        verify(autopilotService, timeout(10_000)).send(2, List.of(PERIMETER), true);
        verify(autopilotService, timeout(10_000)).send(2, List.of(PERIMETER), false);
        verify(autopilotService, timeout(10_000)).send(2, List.of(PERIMETER, AHBAZON, AMARR), true);
    }

    @Test
    void aCharacterYouAddCanBeFollowedAndGetADestinationAtOnce() throws Exception {
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> {
            find(page, "Jita");
            CharacterCombo combo = all(page, CharacterCombo.class).getFirst();
            assertFalse(combo.getParent().isVisible());
            added(pilot(1, "Trader"), pilot(2, "Scout"));
            page.refreshCharacterFilter();
            assertTrue(combo.getParent().isVisible());
            assertEquals(3, combo.getItemCount());
            assertTrue(all(page, TileLine.class).stream().map(TileLine::getComponentPopupMenu)
                    .anyMatch(menu -> menu != null && entry(menu, "Set Destination") instanceof JMenu));
        });
    }

    private StarMapPanel following(EveCharacter pilot, Long system) throws Exception {
        added(pilot);
        isIn(pilot, system);
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> all(page, CharacterCombo.class).getFirst()
                .setSelectedItem(pilot.characterName()));
        return page;
    }

    private void isIn(EveCharacter pilot, Long system) {
        doReturn(new Located(pilot, system, true)).when(locationService).locate(pilot);
    }

    private static boolean isInTheMiddle(StarMapPanel page, long system) {
        return Math.abs(spot(page).x() - MAP.x(MAP.indexOf(system))) < 1e-6
                && Math.abs(spot(page).y() - MAP.y(MAP.indexOf(system))) < 1e-6;
    }

    @Test
    void theMapMovesAlongWithTheCharacterYouFollow() throws Exception {
        EveCharacter scout = pilot(2, "Scout");
        StarMapPanel page = following(scout, JITA);
        until(() -> openTab(page).equals("System") && isInTheMiddle(page, JITA));
        assertTrue(shows(page, "Scout"), "who is there, although My characters isn't ticked");
        verify(locationService, never()).locate();

        SwingUtilities.invokeAndWait(() -> openTab(page, "Route"));
        isIn(scout, PERIMETER);
        SwingUtilities.invokeAndWait(page::onShown);
        until(() -> isInTheMiddle(page, PERIMETER));
        assertEquals("Route", openTab(page));
        assertTrue(shows(page, "Perimeter"), "the system that was open goes along");

        SwingUtilities.invokeAndWait(() -> find(page, "Amarr"));
        isIn(scout, JITA);
        SwingUtilities.invokeAndWait(page::onShown);
        until(() -> isInTheMiddle(page, JITA));
        assertTrue(shows(page, "Amarr"), "a system you opened yourself stays open");
    }

    @Test
    void aMapYouMovedStaysThereUntilTheCharacterJumps() throws Exception {
        EveCharacter scout = pilot(2, "Scout");
        StarMapPanel page = following(scout, JITA);
        until(() -> isInTheMiddle(page, JITA));

        SwingUtilities.invokeAndWait(() -> all(page, StarMapView.class).getFirst().flyTo(Spot.WHOLE_MAP));
        Spot moved = spot(page);
        SwingUtilities.invokeAndWait(page::onShown);
        verify(locationService, timeout(10_000).times(2)).locate(scout);
        Thread.sleep(50);
        SwingUtilities.invokeAndWait(() -> assertEquals(moved, spot(page)));
    }

    @Test
    void theFollowedCharacterIsRememberedAndFoundWithoutOpeningATab() throws Exception {
        EveCharacter scout = pilot(2, "Scout");
        following(scout, JITA);

        StarMapPanel later = openPage();
        until(() -> isInTheMiddle(later, JITA));
        assertEquals("Ranking", openTab(later));
        SwingUtilities.invokeAndWait(() -> all(later, CharacterCombo.class).getFirst()
                .setSelectedItem(StarMapFollower.NOBODY));
        assertEquals("", settings.getOrDefault(SettingsDao.STAR_MAP_FOLLOWED, "-"));
    }

    @Test
    void youAreToldWhenTheFollowedCharacterIsNotOnTheMap() throws Exception {
        EveCharacter scout = pilot(2, "Scout");
        StarMapPanel page = following(scout, JITA);
        until(() -> isInTheMiddle(page, JITA));

        isIn(scout, 31_000_005L);
        SwingUtilities.invokeAndWait(page::onShown);
        until(() -> shows(page, "Scout is in a system no stargate leads to, so it isn't on the map"));
        assertTrue(isInTheMiddle(page, JITA));

        isIn(scout, null);
        SwingUtilities.invokeAndWait(page::onShown);
        until(() -> shows(page, "Couldn't read where Scout is - trying again"));
        SwingUtilities.invokeAndWait(() -> isIn(scout, PERIMETER));
        SwingUtilities.invokeAndWait(page::onShown);
        until(() -> isInTheMiddle(page, PERIMETER));
        isIn(scout, null);
        SwingUtilities.invokeAndWait(page::onShown);
        until(() -> shows(page, "Couldn't read where Scout is - trying again"));
        SwingUtilities.invokeAndWait(() -> find(page, "Perimeter"));
        assertTrue(all(page, JLabel.class).stream().anyMatch(label -> "Scout".equals(label.getText())),
                "still where they were last seen");

        isIn(scout, JITA);
        SwingUtilities.invokeAndWait(page::onShown);
        until(() -> !shows(page, "Scout is"));
    }

    @Test
    void theFollowedCharacterIsShownOnceAmongTheOthers() throws Exception {
        EveCharacter scout = pilot(2, "Scout");
        when(locationService.locate()).thenReturn(List.of(new Located(pilot(1, "Trader"), JITA, true),
                new Located(scout, AMARR, true)));
        StarMapPanel page = following(scout, JITA);
        until(() -> isInTheMiddle(page, JITA));
        SwingUtilities.invokeAndWait(() -> all(page, JCheckBox.class).getFirst().doClick());

        until(() -> shows(page, "Trader, Scout"));
        SwingUtilities.invokeAndWait(() -> find(page, "Amarr"));
        assertFalse(shows(page, "Scout"));
    }

    @Test
    void theOverlayKnowsTheOthersWithoutMyCharactersTicked() throws Exception {
        settings.set(SettingsDao.STAR_MAP_OVERLAY, "ON=true");
        when(locationService.locate()).thenReturn(List.of(new Located(pilot(1, "Trader"), JITA, true)));
        StarMapPanel page = following(pilot(2, "Scout"), JITA);

        until(() -> isInTheMiddle(page, JITA) && page.surroundings().everyone().size() == 1);

        assertTrue(shows(page, "Scout"));
        assertFalse(shows(page, "Trader"));
    }

    private static List<String> firstList(StarMapPanel page, Class<? extends Container> pane) {
        ListModel<StarMapList.Entry> steps = all(all(page, pane).getFirst(), StarMapList.class).getFirst().getModel();
        return IntStream.range(0, steps.getSize()).mapToObj(steps::getElementAt)
                .map(step -> step.name() + "|" + step.detail() + "|" + step.value()).toList();
    }

    private static JCheckBox box(StarMapPanel page, String name) {
        return all(page, JCheckBox.class).stream().filter(box -> box.getText().equals(name)).findFirst().orElseThrow();
    }

    private static void tick(StarMapPanel page, String name) throws Exception {
        SwingUtilities.invokeAndWait(() -> box(page, name).doClick());
    }

    private static boolean hasRings(StarMapPanel page) {
        int violet = StarMapColors.ofTheme().hue(StarMapColors.VIOLET).getRGB();
        return IntStream.of(paint(page)).anyMatch(pixel -> pixel == violet);
    }

    private void openTheraBetweenJitaAndDelve() {
        when(wormholeService.read()).thenReturn(new WormholeService.Found(List.of(
                WormholeFixture.fromThera(JITA, "THE-001", "JIT-001"),
                WormholeFixture.fromThera(HOME_IN_DELVE, "THE-002", "DEL-001")), false));
    }

    private static void routeToDelve(StarMapPanel page) throws Exception {
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> {
            entry(page.menu(MAP.indexOf(JITA)), "Route From Here").doClick();
            entry(page.menu(MAP.indexOf(HOME_IN_DELVE)), "Route To Here").doClick();
        });
        until(() -> shows(page, "There is no way there through stargates."));
    }

    @Test
    void theWormholesOnTheMapLeaveTheRouteAsItIs() throws Exception {
        openTheraBetweenJitaAndDelve();
        StarMapPanel page = openPage();
        routeToDelve(page);
        until(() -> !hasRings(page));
        verify(wormholeService, never()).read();

        tick(page, "Thera and Turnur");
        until(() -> hasRings(page));
        assertTrue(shows(page, "There is no way there through stargates."));
        assertEquals("true", settings.getOrDefault(SettingsDao.STAR_MAP_WORMHOLES, ""));
        SwingUtilities.invokeAndWait(() -> find(page, "Jita"));
        until(() -> shows(page, "JIT-001  ·  battleships  ·  "));
        assertEquals(List.of("1DQ1-A|through Thera|-0.4"), firstList(page, StarMapSystemPane.class));

        tick(page, "Thera and Turnur");
        until(() -> !hasRings(page));
        assertFalse(shows(page, "JIT-001"));
        assertEquals("false", settings.getOrDefault(SettingsDao.STAR_MAP_WORMHOLES, ""));
    }

    @Test
    void theRouteGoesThroughTheWormholesYouTickWithoutRingsOnTheMap() throws Exception {
        openTheraBetweenJitaAndDelve();
        StarMapPanel page = openPage();
        routeToDelve(page);

        tick(page, "Turnur");
        until(() -> !mockingDetails(wormholeService).getInvocations().isEmpty());
        until(() -> shows(page, "There is no way there through stargates."));
        tick(page, "Thera");
        until(() -> shows(page, "2 jumps via Thera") && shows(page, "No way there through stargates only"));
        assertEquals(List.of("Jita|JIT-001  ·  battleships|0.9", "Thera|THE-002  ·  battleships|",
                "1DQ1-A|Delve|-0.4"), firstList(page, StarMapRoutePane.class));
        SwingUtilities.invokeAndWait(() -> assertFalse(hasRings(page)));
        assertEquals("30002086,31000005", settings.getOrDefault(SettingsDao.STAR_MAP_ROUTE_HUBS, ""));

        tick(page, "Thera and Turnur");
        until(() -> hasRings(page));
        tick(page, "Thera and Turnur");
        until(() -> !hasRings(page));
        assertTrue(shows(page, "2 jumps via Thera"));

        tick(page, "Thera");
        until(() -> shows(page, "There is no way there through stargates."));
        assertFalse(shows(page, "through stargates only"));
        assertEquals("30002086", settings.getOrDefault(SettingsDao.STAR_MAP_ROUTE_HUBS, ""));
    }

    @Test
    void theOverlayGoesThroughTheWormholesYourRouteUses() throws Exception {
        openTheraBetweenJitaAndDelve();
        StarMapPanel page = following(pilot(2, "Scout"), JITA);
        until(() -> isInTheMiddle(page, JITA));
        SwingUtilities.invokeAndWait(() -> {
            entry(page.menu(MAP.indexOf(HOME_IN_DELVE)), "Route To Here").doClick();
            assertEquals(List.of(), wayFrom(page, JITA));
        });

        tick(page, "Thera and Turnur");
        until(() -> hasRings(page));
        SwingUtilities.invokeAndWait(() -> assertEquals(List.of(), wayFrom(page, JITA)));
        tick(page, "Thera");
        until(() -> wayFrom(page, JITA).equals(systems(JITA, HOME_IN_DELVE)));
        assertEquals(2, page.surroundings().shortcuts().jumps(systems(JITA, HOME_IN_DELVE)));
    }

    @Test
    void theSystemsOnARouteThroughAWormholeSayWhichSignatureToWarpTo() throws Exception {
        openTheraBetweenJitaAndDelve();
        settings.set(SettingsDao.STAR_MAP_ROUTE_HUBS, "31000005");
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> find(page, "Jita"));

        until(() -> shows(page, "JIT-001  ·  battleships  ·  "));
        assertTrue(box(page, "Thera").isSelected());
        assertFalse(box(page, "Turnur").isSelected() || box(page, "Thera and Turnur").isSelected());
    }

    @Test
    void theMapFliesToTheRouteOnlyWhenTheTickChangesIt() throws Exception {
        openTheraBetweenJitaAndDelve();
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> {
            entry(page.menu(MAP.indexOf(JITA)), "Route From Here").doClick();
            entry(page.menu(MAP.indexOf(AMARR)), "Route To Here").doClick();
            all(page, StarMapView.class).getFirst().flyTo(closeUp(NIYABAINEN));
        });

        tick(page, "Thera");
        until(() -> shows(page, "No wormhole makes this way better"));
        SwingUtilities.invokeAndWait(() -> assertEquals(closeUp(NIYABAINEN), spot(page)));

        when(wormholeService.read()).thenReturn(new WormholeService.Found(List.of(
                WormholeFixture.fromThera(JITA, "THE-001", "JIT-001"),
                WormholeFixture.fromThera(AMARR, "THE-002", "AMA-001")), false));
        tick(page, "Thera");
        tick(page, "Thera");
        until(() -> shows(page, "2 jumps via Thera") && !closeUp(NIYABAINEN).equals(spot(page)));
    }

    @ParameterizedTest
    @CsvSource({SettingsDao.STAR_MAP_WORMHOLES + ",true", SettingsDao.STAR_MAP_ROUTE_HUBS + ",31000005"})
    void aFailureToReadTheWormholesIsTold(String key, String saved) throws Exception {
        settings.set(key, saved);
        when(wormholeService.read()).thenReturn(new WormholeService.Found(List.of(), true));

        StarMapPanel page = openPage();

        until(() -> shows(page, "Couldn't read the wormholes from EvE-Scout"));
    }

    private static List<Integer> wayFrom(StarMapPanel page, long system) {
        return page.surroundings().way(MAP.indexOf(system));
    }

    private static List<Integer> systems(Long... systems) {
        return Stream.of(systems).map(MAP::indexOf).toList();
    }

    @Test
    void theOverlayGoesTheWayYouSentToTheGameUntilYouArrive() throws Exception {
        EveCharacter scout = pilot(2, "Scout");
        StarMapPanel page = following(scout, JITA);
        until(() -> isInTheMiddle(page, JITA));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(List.of(), wayFrom(page, JITA));
            entry(page.menu(MAP.indexOf(AHBAZON)), "Set Destination").doClick();
        });
        until(() -> wayFrom(page, JITA).equals(systems(JITA, PERIMETER, AHBAZON)));

        SwingUtilities.invokeAndWait(() -> {
            find(page, "Amarr");
            all(page, TileLine.class).stream().map(TileLine::getComponentPopupMenu).filter(Objects::nonNull)
                    .findFirst().map(menu -> entry(menu, "Add Waypoint")).orElseThrow().doClick();
        });
        until(() -> wayFrom(page, JITA).equals(systems(JITA, PERIMETER, AHBAZON, AMARR)));
        assertEquals(systems(NIYABAINEN, JITA, PERIMETER, AHBAZON, AMARR), wayFrom(page, NIYABAINEN));

        isIn(scout, AHBAZON);
        SwingUtilities.invokeAndWait(page::onShown);
        until(() -> isInTheMiddle(page, AHBAZON));
        assertEquals(systems(AHBAZON, AMARR), wayFrom(page, AHBAZON));

        isIn(scout, AMARR);
        SwingUtilities.invokeAndWait(page::onShown);
        until(() -> isInTheMiddle(page, AMARR));
        assertEquals(List.of(), wayFrom(page, AMARR));
    }

    @Test
    void theOverlayGoesToTheEndOfTheRouteYouPlannedFromWhereverYouAre() throws Exception {
        StarMapPanel page = following(pilot(2, "Scout"), JITA);
        until(() -> isInTheMiddle(page, JITA));

        SwingUtilities.invokeAndWait(() -> {
            entry(page.menu(MAP.indexOf(AMARR)), "Route To Here").doClick();
            assertEquals(systems(PERIMETER, AHBAZON, AMARR), wayFrom(page, PERIMETER));

            entry(page.menu(MAP.indexOf(AHBAZON)), "Avoid on Routes").doClick();
            assertEquals(systems(PERIMETER, JITA, NIYABAINEN, URLEN, ASHAB, AMARR), wayFrom(page, PERIMETER));
            assertEquals(Set.copyOf(systems(AHBAZON)), page.surroundings().avoided());

            click(page, "Clear");
            assertEquals(List.of(), wayFrom(page, PERIMETER));

            entry(page.menu(MAP.indexOf(AMARR)), "Route To Here").doClick();
            assertFalse(wayFrom(page, PERIMETER).isEmpty());
            page.surroundings().forgetWay();
            assertEquals(List.of(), wayFrom(page, PERIMETER));
        });
    }

    @Test
    void theOverlayKnowsWhatTheMapKnows() throws Exception {
        EveCharacter scout = pilot(2, "Scout");
        StarMapPanel page = following(scout, PERIMETER);
        StarMapOverlay.Surroundings around = page.surroundings();
        until(() -> isInTheMiddle(page, PERIMETER));

        assertEquals(scout, around.followed());
        assertEquals(new Located(scout, PERIMETER, true), around.place());
        assertFalse(around.notFound());
        assertEquals(MAP.indexOf(PERIMETER), around.example());
        assertEquals(StarMapLayer.SECURITY, around.layer());
        assertEquals(List.of(), around.everyone());
        assertEquals(2_547, around.live().jumps().get(JITA));

        isIn(scout, null);
        SwingUtilities.invokeAndWait(around::needed);
        until(around::notFound);
        assertEquals(new Located(scout, PERIMETER, true), around.place());
    }

    @Test
    void someoneWhoseWhereaboutsAreNoLongerAllowedLeavesTheMap() throws Exception {
        EveCharacter scout = pilot(2, "Scout");
        StarMapPanel page = following(scout, JITA);
        until(() -> isInTheMiddle(page, JITA));

        doReturn(new Located(scout, null, false)).when(locationService).locate(scout);
        SwingUtilities.invokeAndWait(page::onShown);

        until(() -> shows(page, "To see Scout here, log in again from File > Characters"));
        SwingUtilities.invokeAndWait(() -> assertEquals(new Located(scout, null, false),
                page.surroundings().place()));
    }

    @Test
    void theOverlayIsTriedOnJitaUntilYouOpenASystem() throws Exception {
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(MAP.indexOf(JITA), page.surroundings().example());
            find(page, "Amarr");
            assertEquals(MAP.indexOf(AMARR), page.surroundings().example());
        });
    }

    @Test
    void aRouteCanBeSetInTheGameOnlyWhenThereIsOne() throws Exception {
        StarMapPanel page = openPage();
        SwingUtilities.invokeAndWait(() -> {
            JButton button = all(page, JButton.class).stream()
                    .filter(found -> "Set in Game".equals(found.getText())).findFirst().orElseThrow();
            assertFalse(button.getParent().isVisible());
            field(page, "Start system").setText("jita");
            type(page, "Destination", "amarr");
            assertTrue(button.getParent().isVisible());
            type(page, "Destination", "jita");
            assertFalse(button.getParent().isVisible());
        });
    }

    private static void openTab(StarMapPanel page, String title) {
        JTabbedPane tabs = all(page, JTabbedPane.class).getFirst();
        tabs.setSelectedIndex(tabs.indexOfTab(title));
    }

    private StarMapPanel openJumps(JumpShip ship) throws Exception {
        ships = () -> List.of(ship);
        StarMapPanel page = openPage();
        resize(page, 1_400);
        SwingUtilities.invokeAndWait(() -> openTab(page, "Jump"));
        until(() -> shows(page, "with the " + ship.name()));
        return page;
    }

    private static void jump(StarMapPanel page, String from, String to) {
        find(page, from);
        click(page, "Jump From");
        find(page, to);
        click(page, "Jump To");
    }

    private static String saidAboutTheJumps(StarMapPanel page) {
        return all(page, JTextArea.class).getFirst().getText();
    }

    private static int[] paint(StarMapPanel page) {
        StarMapView view = all(page, StarMapView.class).getFirst();
        view.flyTo(Spot.WHOLE_MAP);
        view.camera().finish();
        BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        view.paint(g);
        g.dispose();
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    @Test
    void aJumpStartsAndEndsWithTheSystemsYouOpen() throws Exception {
        StarMapPanel page = openJumps(RHEA);
        SwingUtilities.invokeAndWait(() -> {
            jump(page, "jita", "ahbazon");
            assertEquals("Jump", openTab(page));
            assertTrue(shows(page, "1 jump"));
            assertNotEquals(closeUp(AHBAZON), spot(page));

            way(page, "Back").doClick();

            assertEquals("System", openTab(page));
            assertEquals(closeUp(AHBAZON), spot(page));
        });
    }

    @Test
    void aClickOnTheMapPicksASystemWithARingAndOpensAnyOther() throws Exception {
        StarMapPanel page = openJumps(RHEA);
        SwingUtilities.invokeAndWait(() -> {
            StarMapView view = all(page, StarMapView.class).getFirst();
            find(page, "jita");
            click(page, "Jump From");
            assertEquals("1 system is in range. Click a ring on the map, or type the destination.",
                    saidAboutTheJumps(page));

            view.camera().finish();
            clickOnTheMap(page, at(page, AHBAZON));
            assertEquals("Jump", openTab(page));
            assertTrue(shows(page, "1 jump"));
            StarMapJumpSteps steps = all(page, StarMapJumpSteps.class).getFirst();
            assertEquals(0, all(steps, FactRows.class).size());

            view.camera().finish();
            clickOnTheMap(page, at(page, AHBAZON));
            assertEquals(1, all(steps, FactRows.class).size());

            clickOnTheMap(page, at(page, PERIMETER));
            assertEquals("Kimotoro  ·  The Forge", opened(page));
        });
    }

    @Test
    void whatArrivesInTheBackgroundMovesNeitherTheMapNorTheTab() throws Exception {
        StarMapPanel page = openJumps(RHEA);
        CountDownLatch reading = new CountDownLatch(1);
        ships = () -> {
            assertTrue(reading.await(10, TimeUnit.SECONDS));
            return List.of(PANTHER);
        };
        SwingUtilities.invokeAndWait(() -> {
            jump(page, "jita", "ahbazon");
            page.onDataUpdated(true);
            find(page, "amarr");
        });

        reading.countDown();
        until(() -> shows(page, "with the Panther"));

        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Throne Worlds  ·  Domain", opened(page));
            assertEquals(closeUp(AMARR), spot(page));
        });
    }

    @Test
    void theMapYouMovedStaysThereWhileTheWayIsTheSame() throws Exception {
        StarMapPanel page = openJumps(RHEA);
        SwingUtilities.invokeAndWait(() -> {
            jump(page, "jita", "ahbazon");
            all(page, StarMapView.class).getFirst().flyTo(closeUp(AMARR));
            LevelPicker fuelConservation = all(page, LevelPicker.class).get(1);
            fuelConservation.getActionMap().get("LEFT").actionPerformed(null);
            assertEquals(4, fuelConservation.level());
            assertEquals(closeUp(AMARR), spot(page));
        });

        pilots = List.of(new JumpPilot(7, "New Hauler", Map.of()));
        SwingUtilities.invokeAndWait(() -> page.onDataUpdated(true));
        until(() -> shows(page, "New Hauler"));

        assertEquals(closeUp(AMARR), spot(page));
    }

    @Test
    void theMapShowsTheRouteOrTheJumpsYouLookedAtLast() throws Exception {
        StarMapPanel page = openJumps(RHEA);
        SwingUtilities.invokeAndWait(() -> {
            int[] nothing = paint(page);
            field(page, "Start system").setText("jita");
            type(page, "Destination", "amarr");
            int[] route = paint(page);
            assertFalse(Arrays.equals(nothing, route));
            openTab(page, "Jump");
            assertArrayEquals(nothing, paint(page));
            openTab(page, "Ranking");
            assertArrayEquals(route, paint(page));

            openTab(page, "Jump");
            List<JTextField> ends = all(page, JTextField.class).stream().filter(field -> List.of("Start system",
                    "Destination").contains(field.getClientProperty("JTextField.placeholderText"))).toList();
            ends.get(2).setText("jita");
            ends.get(3).setText("ahbazon");
            ends.get(3).postActionEvent();
            int[] jumps = paint(page);
            assertFalse(Arrays.equals(nothing, jumps) || Arrays.equals(route, jumps));
            openTab(page, "Ranking");
            assertArrayEquals(jumps, paint(page));
            openTab(page, "Route");
            assertArrayEquals(route, paint(page));
        });
    }

    @Test
    void theJumpsGoAroundWhatYouAvoid() throws Exception {
        StarMapPanel page = openJumps(RHEA);
        SwingUtilities.invokeAndWait(() -> {
            jump(page, "jita", "amarr");
            assertTrue(shows(page, "4 stargates"));
            find(page, "ashab");
            click(page, "Avoid on Routes");
            assertTrue(shows(page, "1 jump, 1 stargate"));
            find(page, "ahbazon");
            click(page, "Avoid on Routes");
            assertEquals("There is no way there in jumps of up to 10 ly around the systems you avoid.",
                    saidAboutTheJumps(page));
        });
    }

    private StarMapPanel jumpBetweenTheRoads() throws Exception {
        when(mapService.saved()).thenReturn(ROADS);
        StarMapPanel page = openJumps(RHEA);
        SwingUtilities.invokeAndWait(() -> {
            jump(page, "start", "end");
            assertTrue(shows(page, "2 ways"));
            all(page, StarMapView.class).getFirst().camera().finish();
        });
        return page;
    }

    private static StarMapJumps jumps(StarMapPanel page) {
        return all(page, StarMapJumpPane.class).getFirst().jumps();
    }

    @Test
    void anotherWayIsTakenOnTheMapWhichStaysWhereItIs() throws Exception {
        StarMapPanel page = jumpBetweenTheRoads();
        SwingUtilities.invokeAndWait(() -> {
            Spot before = spot(page);
            Way other = jumps(page).others().getFirst();
            StarMapCamera camera = all(page, StarMapView.class).getFirst().camera();

            clickOnTheMap(page, StarMapViewTest.onTheFirstArc(other, ROADS, camera));
            assertEquals(other, jumps(page).way());
            assertEquals("Jump", openTab(page));
            assertEquals(before, spot(page));

            clickOnTheMap(page, at(page, ROADS, ROADS.system(3).id()));
            assertEquals("North 2", ROADS.system(jumps(page).way().stops().get(2)).name());
            assertEquals(before, spot(page));
        });
    }

    @Test
    void theOtherWaysAreOnTheMapOnlyWhileYouPlanJumps() throws Exception {
        StarMapPanel page = jumpBetweenTheRoads();
        SwingUtilities.invokeAndWait(() -> {
            int[] all = paint(page);
            RadioTile other = all(page, RadioTile.class).stream()
                    .filter(row -> SwingUtilities.getAncestorOfClass(StarMapJumpWays.class, row) != null)
                    .toList().getLast();
            other.dispatchEvent(new MouseEvent(other, MouseEvent.MOUSE_ENTERED, 0, 0, 5, 5, 0, false));
            assertFalse(Arrays.equals(all, paint(page)));
            Mouse.leave(other);
            assertArrayEquals(all, paint(page));

            openTab(page, "Ranking");
            assertFalse(Arrays.equals(all, paint(page)));
            openTab(page, "Jump");
            assertArrayEquals(all, paint(page));
        });
    }

    @Test
    void anIncursionJamsTheJumpsExceptThoseOfBlackOps() throws Exception {
        Live live = liveAt("2026-12-23T18:24:10Z");
        when(liveService.read()).thenReturn(new Live(live.kills(), live.jumps(), live.holders(),
                List.of(new Incursion("mobilizing", 0.5, false, AHBAZON, List.of(AHBAZON))), live.warfare(),
                live.names(), live.countedAt(), live.missing()));
        settings.set(SettingsDao.STAR_MAP_AVOIDED, String.valueOf(ASHAB));
        StarMapPanel page = openJumps(RHEA);
        SwingUtilities.invokeAndWait(() -> {
            jump(page, "jita", "amarr");
            assertEquals("There is no way there in jumps of up to 10 ly around the systems you avoid.",
                    saidAboutTheJumps(page));
        });

        StarMapPanel covert = openJumps(PANTHER);
        SwingUtilities.invokeAndWait(() -> {
            jump(covert, "jita", "amarr");
            assertTrue(shows(covert, "1 jump, 1 stargate"));
        });
    }

    @Test
    void theShipsAreReadOnlyOnceTheJumpTabIsOpened() throws Exception {
        StarMapPanel page = openPage();
        verify(jumpService, never()).savedShips();

        SwingUtilities.invokeAndWait(() -> openTab(page, "Jump"));

        verify(jumpService, timeout(10_000)).savedShips();
    }

    @Test
    void aMapThatCouldNotBeDownloadedIsTriedAgain() throws Exception {
        when(mapService.saved()).thenReturn(NOTHING);
        when(mapService.refreshIfStale()).thenThrow(new IllegalStateException("offline"))
                .thenReturn(Optional.of(MAP));
        StarMapPanel page = page();

        until(() -> {
            page.onShown();
            return shows(page, "Kills and jumps of the hour until 18:24 EVE");
        });
    }

    @Test
    void whatCouldNotBeReadIsNamed() throws Exception {
        when(liveService.read()).thenReturn(new Live(Map.of(), Map.of(), Map.of(), List.of(), Map.of(), Map.of(),
                null, List.of("the kills", "the jumps")));
        StarMapPanel page = page();

        SwingUtilities.invokeAndWait(page::onShown);

        until(() -> shows(page, "Couldn't read the kills, the jumps - trying again in a minute"));
    }
}
