package com.evefarm.ui;

import com.evefarm.model.EveCharacter;
import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.service.CharacterLocationService.Located;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.ui.StarMapOverlaySettings.Action;
import com.evefarm.ui.StarMapOverlaySettings.Amount;
import com.evefarm.ui.StarMapOverlaySettings.Dial;
import com.evefarm.ui.StarMapOverlaySettings.Part;
import com.evefarm.ui.StarMapOverlaySettings.Size;
import com.evefarm.ui.StarMapOverlaySettings.When;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static com.evefarm.ui.StarMapOverlayFixture.MAP;
import static com.evefarm.ui.StarMapOverlayFixture.at;
import static com.evefarm.ui.StarMapOverlayFixture.settings;
import static com.evefarm.ui.StarMapOverlayFixture.texts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StarMapOverlayTest {

    private static final EveCharacter HAULER = new EveCharacter(1, "Hauler", List.of(), Instant.EPOCH);
    private static final EveCharacter SCOUT = new EveCharacter(2, "Scout", List.of(), Instant.EPOCH);
    private static final KeyStroke ALT_M = KeyStroke.getKeyStroke("alt pressed M");
    private static final KeyStroke ALT_SHIFT_M = KeyStroke.getKeyStroke("alt shift pressed M");
    private static final KeyStroke F9 = KeyStroke.getKeyStroke("pressed F9");

    private final StarMapOverlaySettings settings = settings();
    private final StarMapOverlayWindow window = mock(StarMapOverlayWindow.class);
    private final Around around = new Around();
    private final List<String> asked = new ArrayList<>();
    private List<KeyStroke> heard = List.of();
    private Consumer<KeyStroke> pressed;
    private Consumer<KeyStroke> refused;
    private volatile String front = "";
    private boolean shown;
    private StarMapOverlayScene scene;
    private StarMapOverlay overlay;

    private final class Around implements StarMapOverlay.Surroundings {

        @Override
        public Shortcuts shortcuts() {
            return Shortcuts.NONE;
        }

        private StarMap map = MAP;
        private StarMapLayer layer = StarMapLayer.SECURITY;
        private Live live = Live.NONE;
        private List<Integer> way = List.of();
        private EveCharacter followed = HAULER;
        private Located place = new Located(HAULER, JITA, true);
        private boolean notFound;
        private List<Located> everyone = List.of();

        @Override
        public StarMap map() {
            return map;
        }

        @Override
        public StarMapLayer layer() {
            return layer;
        }

        @Override
        public Live live() {
            return live;
        }

        @Override
        public MyData mine() {
            return MyData.NONE;
        }

        @Override
        public Set<Integer> avoided() {
            return Set.of();
        }

        @Override
        public List<Integer> way(int from) {
            return way;
        }

        @Override
        public void forgetWay() {
            way = List.of();
            overlay.refresh();
        }

        @Override
        public int example() {
            return at(AMARR);
        }

        @Override
        public EveCharacter followed() {
            return followed;
        }

        @Override
        public Located place() {
            return place;
        }

        @Override
        public boolean notFound() {
            return notFound;
        }

        @Override
        public List<Located> everyone() {
            return everyone;
        }

        @Override
        public void followSomebody() {
            asked.add("somebody to follow");
        }

        @Override
        public void needed() {
            asked.add(shown ? "more" : "everything");
        }

        @Override
        public void warn(String text) {
            asked.add(text);
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        when(window.isShown()).thenAnswer(call -> shown);
        when(window.show(any())).thenAnswer(call -> {
            scene = call.getArgument(0);
            shown = true;
            return true;
        });
        doAnswer(call -> shown = false).when(window).hide();
        when(window.spot(any())).thenReturn(new Point(500, 480));
        when(window.bounds()).thenReturn(new Rectangle(345, 108, 1229, 864));
        onScreen(() -> overlay = new StarMapOverlay(settings, window, around, (keys, onPressed, onRefused) -> {
            heard = keys;
            pressed = onPressed;
            refused = onRefused;
            return () -> heard = List.of();
        }, () -> front));
    }

    @AfterEach
    void stop() throws Exception {
        onScreen(() -> {
            settings.choose(When.ALWAYS);
            for (Window open : Window.getWindows()) {
                if (open instanceof JDialog) {
                    open.dispose();
                }
            }
        });
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private static void until(BooleanSupplier condition) throws Exception {
        Instant deadline = Instant.now().plusSeconds(10);
        boolean[] met = new boolean[1];
        do {
            Thread.sleep(5);
            onScreen(() -> met[0] = condition.getAsBoolean());
        } while (!met[0] && Instant.now().isBefore(deadline));
        assertTrue(met[0]);
    }

    private AbstractButton button() {
        return (AbstractButton) overlay.control().getComponent(0);
    }

    private void click() throws Exception {
        onScreen(() -> button().doClick(0));
    }

    private void press(KeyStroke keys) throws Exception {
        pressed.accept(keys);
        onScreen(() -> {
        });
    }

    @Test
    void theButtonTurnsItOnAndOff() throws Exception {
        assertFalse(button().isSelected());

        click();
        assertTrue(shown);
        assertTrue(button().isSelected());
        assertTrue(settings.isOn());
        assertEquals(List.of(ALT_M, ALT_SHIFT_M), heard);
        assertEquals(List.of("somebody to follow", "everything"), asked);
        assertTrue(button().getToolTipText().endsWith("Alt+M hides it and shows it again."));

        click();
        assertFalse(shown);
        assertFalse(button().isSelected());
        assertFalse(settings.isOn());
        assertEquals(List.of(), heard);
    }

    @Test
    void theShortcutHidesItAndTheButtonBringsItBack() throws Exception {
        click();

        press(ALT_M);
        assertFalse(shown);
        assertTrue(button().isSelected());
        assertTrue(button().getToolTipText().endsWith("It is hidden now: click to see it again."));

        press(ALT_M);
        assertTrue(shown);
        press(ALT_M);
        click();
        assertTrue(shown);
        assertTrue(settings.isOn());
    }

    @Test
    void theOtherShortcutsChangeTheSizeAndTheZoom() throws Exception {
        settings.keys(Action.ZOOM_IN, F9);
        settings.keys(Action.ZOOM_OUT, KeyStroke.getKeyStroke("pressed F10"));
        click();

        press(ALT_SHIFT_M);
        assertEquals(Size.SMALL, settings.size());
        press(F9);
        assertEquals(84, settings.get(Size.SMALL, Dial.ZOOM));
        press(KeyStroke.getKeyStroke("pressed F10"));
        press(KeyStroke.getKeyStroke("pressed F10"));
        assertEquals(58, settings.get(Size.SMALL, Dial.ZOOM));
        press(ALT_SHIFT_M);
        assertEquals(Size.LARGE, settings.size());
        assertEquals(100, settings.get(Size.LARGE, Dial.ZOOM));
    }

    @Test
    void keysChangedMeanwhileNoLongerCount() throws Exception {
        click();
        Consumer<KeyStroke> before = pressed;

        onScreen(() -> settings.keys(Action.SHOW, F9));
        assertEquals(List.of(F9, ALT_SHIFT_M), heard);
        before.accept(ALT_M);
        onScreen(() -> assertTrue(shown));

        press(F9);
        assertFalse(shown);
    }

    @Test
    void itIsNeverLeftInTheWayOfTheGame() throws Exception {
        when(window.show(any())).thenReturn(false);
        click();

        until(() -> asked.contains("The overlay can't be used on this computer, because clicks wouldn't pass through "
                + "it to the game."));
        assertFalse(settings.isOn());
        assertFalse(button().isSelected());
        assertEquals(List.of(), heard);
        verify(window).show(any());

        click();
        verify(window, times(2)).show(any());
    }

    @ParameterizedTest
    @CsvSource({"345, 108, 1229, 864, 1196, 172", "20, 300, 480, 430, 598, 172", "700, 0, 500, 1040, 1196, 172",
            "1400, 300, 480, 430, 598, 172", "1000, 0, 900, 1040, 276, 172"})
    void theSettingsStandBesideTheOverlay(int x, int y, int width, int height, int dialogX, int dialogY) {
        assertEquals(new Point(dialogX, dialogY), StarMapOverlay.beside(new Rectangle(x, y, width, height),
                new Rectangle(598, 172, 724, 736), new Rectangle(0, 0, 1920, 1040)));
    }

    @Test
    void theSettingsStayOnTheScreen() {
        assertEquals(new Point(1920, 40), StarMapOverlay.beside(new Rectangle(0, 0, 900, 700),
                new Rectangle(1800, 0, 724, 800), new Rectangle(1920, 40, 1280, 700)));
        assertEquals(new Point(2476, 104), StarMapOverlay.beside(new Rectangle(2000, 100, 1000, 600),
                new Rectangle(2200, 300, 724, 636), new Rectangle(1920, 40, 1280, 700)));
    }

    @Test
    void keysPressedTooLateDoNotHideItNextTime() throws Exception {
        settings.choose(When.OVER_EVE);
        click();
        front = "EVE - Hauler";
        until(() -> shown);
        Consumer<KeyStroke> before = pressed;

        front = "Something else";
        until(() -> !shown);
        before.accept(ALT_M);

        front = "EVE - Hauler";
        until(() -> shown);
    }

    @Test
    void keysAnotherProgramUsesAreNamed() throws Exception {
        click();

        refused.accept(ALT_M);

        until(() -> button().getToolTipText().contains("Alt+M can't hide it, because another program uses it"));
    }

    @Test
    void itCanWaitForEveToBeInFront() throws Exception {
        settings.choose(When.OVER_EVE);
        click();
        assertFalse(shown);
        assertEquals(List.of(), heard);

        front = "EVE - Hauler";
        until(() -> shown);
        assertEquals(List.of(ALT_M, ALT_SHIFT_M), heard);
        press(ALT_M);
        assertFalse(shown);
        press(ALT_M);
        assertTrue(shown);

        front = "Something else";
        until(() -> !shown);
        assertEquals(List.of(), heard);
    }

    @ParameterizedTest
    @CsvSource({"EVE, true", "EVE - Hauler, true", "EVE Launcher, false", "'', false", "eve wiki, false"})
    void onlyTheGameItselfIsEve(String title, boolean eve) {
        assertEquals(eve, StarMapOverlay.isEve(title));
    }

    @Test
    void itOpensAgainAtTheStartUnlessYouDoNotWantItTo() throws Exception {
        onScreen(overlay::start);
        assertFalse(shown);

        settings.turn(true);
        shown = false;
        onScreen(overlay::start);
        assertTrue(shown);

        settings.show(Part.AT_START, false);
        onScreen(overlay::start);
        assertFalse(shown);
        assertFalse(settings.isOn());
    }

    @Test
    void itShowsTheOneYouFollowTheWayAndTheOthers() throws Exception {
        around.way = List.of(at(JITA), at(PERIMETER));
        around.everyone = List.of(new Located(HAULER, JITA, true), new Located(SCOUT, PERIMETER, true),
                new Located(SCOUT, null, false), new Located(SCOUT, 31_000_005L, true));

        click();

        assertEquals(at(JITA), scene.here());
        assertEquals(new StarMapOverlayScene.Crew(1, Map.of(at(PERIMETER), List.of(2L))), scene.crew());
        assertEquals("1 jump to Perimeter", texts(scene).getLast());
    }

    @Test
    void itIsColoredAsTheMapOrByItsOwnChoice() throws Exception {
        click();
        StarMapLook security = scene.look();
        onScreen(overlay::refresh);
        assertSame(security, scene.look());

        around.layer = StarMapLayer.JUMPS;
        onScreen(overlay::refresh);
        StarMapLook jumps = scene.look();
        assertNotSame(security, jumps);

        settings.color(StarMapLayer.NPC_KILLS);
        StarMapLook own = scene.look();
        around.layer = StarMapLayer.SECURITY;
        onScreen(overlay::refresh);
        assertSame(own, scene.look());
    }

    @Test
    void whatIsNotVisibleIsNotDrawn() throws Exception {
        onScreen(overlay::refresh);
        verify(window, never()).show(any());
        verify(window, never()).raise();

        click();
        onScreen(overlay::refresh);
        verify(window).raise();
    }

    @Test
    void theOthersAreAskedForOnlyWhenYouWantToSeeThem() throws Exception {
        settings.show(Part.OTHERS, false);
        onScreen(() -> assertFalse(overlay.showsOthers()));
        click();
        onScreen(() -> assertFalse(overlay.showsOthers()));
        asked.clear();

        settings.show(Part.OTHERS, true);
        onScreen(() -> assertTrue(overlay.showsOthers()));
        settings.show(Part.FRAME, true);
        assertEquals(List.of("more"), asked);
    }

    @Test
    void withoutAPlaceItSaysWhy() throws Exception {
        around.map = new StarMap(List.of(), List.of(), List.of());
        click();
        assertEquals("Opening the map...", scene.message());

        around.map = MAP;
        around.followed = null;
        around.place = null;
        onScreen(overlay::refresh);
        assertEquals("Choose who to follow, above the map in Isolated Tech", scene.message());

        around.followed = HAULER;
        onScreen(overlay::refresh);
        assertEquals("Reading where Hauler is...", scene.message());

        around.notFound = true;
        onScreen(overlay::refresh);
        assertEquals("Couldn't read where Hauler is. Trying again...", scene.message());

        around.place = new Located(HAULER, null, false);
        onScreen(overlay::refresh);
        assertEquals("To see where Hauler is, add them again: File > Characters... > Add Character...",
                scene.message());

        around.place = new Located(HAULER, 31_000_005L, true);
        onScreen(overlay::refresh);
        assertEquals("Hauler is in a system no stargate leads to", scene.message());
    }

    private static <T extends Component> Stream<T> all(Container parent, Class<T> type) {
        return Stream.of(parent.getComponents()).flatMap(child -> Stream.concat(
                type.isInstance(child) ? Stream.of(type.cast(child)) : Stream.empty(),
                child instanceof Container container ? all(container, type) : Stream.empty()));
    }

    private static JDialog dialog() {
        return Stream.of(Window.getWindows()).filter(open -> open instanceof JDialog && open.isDisplayable())
                .map(JDialog.class::cast).findFirst().orElse(null);
    }

    private static AbstractButton button(JDialog dialog, String text) {
        return all(dialog.getContentPane(), AbstractButton.class).filter(found -> text.equals(found.getText()))
                .findFirst().orElseThrow();
    }

    @Test
    void whileItsSettingsAreOpenItIsVisibleEvenWhenItIsOff() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        around.followed = null;
        around.place = null;

        onScreen(() -> ((AbstractButton) overlay.control().getComponent(1)).doClick(0));
        assertTrue(shown);
        assertEquals(at(AMARR), scene.here());
        assertEquals(List.of(), heard);

        onScreen(() -> all(dialog().getContentPane(), JCheckBox.class).findFirst().orElseThrow().doClick(0));
        assertTrue(settings.isOn());
        assertEquals(List.of(ALT_M, ALT_SHIFT_M), heard);
        press(ALT_M);
        assertTrue(shown);

        onScreen(() -> button(dialog(), "Close").doClick(0));
        until(() -> dialog() == null);
        until(() -> !shown);
        press(ALT_M);
        assertTrue(shown);
    }

    @Test
    void whatWouldBeInTheWayIsNotTriedAgainWhileItsSettingsAreOpen() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        when(window.show(any())).thenReturn(false);

        onScreen(() -> ((AbstractButton) overlay.control().getComponent(1)).doClick(0));
        settings.set(Amount.JUMPS, 5);
        settings.set(Amount.JUMPS, 6);

        verify(window).show(any());
        onScreen(() -> assertEquals(1, asked.stream().filter(text -> text.startsWith("The overlay can't be used"))
                .count()));
    }

    @Test
    void theWayCanBeClearedInItsSettings() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        onScreen(() -> ((AbstractButton) overlay.control().getComponent(1)).doClick(0));
        assertFalse(button(dialog(), "Clear").isEnabled());

        around.way = List.of(at(JITA), at(PERIMETER));
        onScreen(overlay::refresh);
        assertTrue(button(dialog(), "Clear").isEnabled());
        assertEquals(around.way, scene.way());

        onScreen(() -> button(dialog(), "Clear").doClick(0));
        assertEquals(List.of(), scene.way());
        assertFalse(button(dialog(), "Clear").isEnabled());
    }

    @Test
    void theOverlayMakesRoomForItsSettingsWhereverTheyAre() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        List<Point> free = new ArrayList<>();
        doAnswer(call -> free.add(call.getArgument(0) instanceof Window above ? above.getLocation() : null))
                .when(window).leaveFree(any());
        onScreen(() -> ((AbstractButton) overlay.control().getComponent(1)).doClick(0));
        JDialog dialog = dialog();

        for (Point place : List.of(new Point(60, 50), new Point(90, 70))) {
            onScreen(() -> dialog.setLocation(place));
            until(() -> free.getLast().equals(dialog.getLocation()));
        }

        onScreen(() -> button(dialog, "Close").doClick(0));
        until(() -> free.getLast() == null);
    }

    @Test
    void theSettingsMakeRoomWhileYouMoveItByHand() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        Runnable[] done = new Runnable[1];
        doAnswer(call -> done[0] = call.getArgument(0)).when(window).onDone(any());
        onScreen(() -> overlay = new StarMapOverlay(settings, window, around,
                (keys, onPressed, onRefused) -> () -> {
                }, () -> front));
        onScreen(() -> ((AbstractButton) overlay.control().getComponent(1)).doClick(0));
        JDialog dialog = dialog();
        assertTrue(dialog.isVisible());

        onScreen(() -> button(dialog, "Move by Hand").doClick(0));
        verify(window).move(true);
        assertFalse(dialog.isVisible());

        onScreen(done[0]);
        verify(window).move(false);
        assertTrue(dialog.isVisible());
        assertNull(scene.message());
    }
}
