package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.esi.EsiException;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.service.AutopilotService;
import com.evefarm.service.CharacterService;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.net.ConnectException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.JITA_STATION;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StarMapAutopilotTest {

    private static final StarMap MAP = StarMapFixture.newEden();
    private static final EveCharacter HAULER = new EveCharacter(1, "Hauler", List.of(), Instant.EPOCH);
    private static final EveCharacter SCOUT = new EveCharacter(2, "Scout", List.of(), Instant.EPOCH);

    private final AutopilotService service = mock(AutopilotService.class);
    private final CharacterService characters = mock(CharacterService.class);
    private final ItemIconService icons = mock(ItemIconService.class);
    private final List<Object> warnings = new CopyOnWriteArrayList<>();
    private SettingsDao settings;
    private StarMapView view;
    private StarMapAutopilot autopilot;
    private MockedStatic<JOptionPane> dialogs;

    @BeforeEach
    void setUp() throws Exception {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        settings = new SettingsDao(database);
        when(characters.listCharactersMainFirst()).thenReturn(List.of(HAULER, SCOUT));
        when(icons.liveImage(any(), anyInt())).thenReturn(Swatch.dot(Color.RED));
        when(service.send(anyLong(), any(), anyBoolean())).thenAnswer(call -> call.<List<Long>>getArgument(1).size());
        onScreen(() -> {
            dialogs = mockStatic(JOptionPane.class);
            dialogs.when(() -> JOptionPane.showMessageDialog(any(), any(), any(), anyInt()))
                    .thenAnswer(call -> warnings.add(call.getArgument(1)));
            view = new StarMapView(system -> List.of(), way -> null, mock(StarMapView.Listener.class));
            autopilot = autopilot();
            autopilot.reload();
        });
    }

    @AfterEach
    void closeDialogs() throws Exception {
        onScreen(() -> dialogs.close());
    }

    private StarMapAutopilot autopilot() {
        return new StarMapAutopilot(service, characters, settings, icons, view);
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private static void until(BooleanSupplier condition) throws Exception {
        Instant deadline = Instant.now().plusSeconds(10);
        boolean[] met = new boolean[1];
        do {
            Thread.sleep(2);
            onScreen(() -> met[0] = condition.getAsBoolean());
        } while (!met[0] && Instant.now().isBefore(deadline));
        assertTrue(met[0]);
    }

    private static CharacterCombo combo(StarMapAutopilot of) {
        return Stream.of(of.chooser().getComponents()).filter(CharacterCombo.class::isInstance)
                .map(CharacterCombo.class::cast).findFirst().orElseThrow();
    }

    private static void collect(Container parent, List<String> texts) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JLabel label && label.getText() != null) {
                texts.add(label.getText());
            } else if (child instanceof Container container) {
                collect(container, texts);
            }
        }
    }

    private List<String> said() {
        List<String> texts = new ArrayList<>();
        if (view.notice().isVisible()) {
            collect(view.notice(), texts);
        }
        return texts.stream().filter(text -> !text.isBlank()).toList();
    }

    private void untilSaid(String... texts) throws Exception {
        until(() -> said().equals(List.of(texts)));
    }

    @Test
    void theDestinationGoesToTheChosenCharacterWhoIsRemembered() throws Exception {
        onScreen(() -> {
            assertEquals("Hauler", combo(autopilot).selectedName(), "the main character comes first");
            combo(autopilot).setSelectedItem("Scout");
            autopilot.setDestination(JITA, "Jita");
        });

        untilSaid("Sent to the game: destination Jita", "Scout has to be in the game to get it");
        verify(service).send(2, List.of(JITA), true);
        verify(icons).liveImage(EveImage.portrait(2), ItemIconService.RENDER_SIZE);
        onScreen(() -> {
            StarMapAutopilot later = autopilot();
            later.reload();
            assertEquals("Scout", combo(later).selectedName());
            later.reload();
            assertEquals("Scout", combo(later).selectedName());
        });
    }

    @Test
    void aWaypointIsAddedAfterTheOthers() throws Exception {
        onScreen(() -> autopilot.addWaypoint(JITA_STATION, "Jita IV - Moon 4"));

        untilSaid("Sent to the game: waypoint Jita IV - Moon 4", "Hauler has to be in the game to get it");
        verify(service).send(1, List.of(JITA_STATION), false);
    }

    @Test
    void aRouteIsSentWithoutTheSystemItStartsIn() throws Exception {
        onScreen(() -> autopilot.setRoute(Stream.of(JITA, PERIMETER, AMARR)
                .map(system -> MAP.find(system).orElseThrow()).toList()));

        untilSaid("Sent to the game: route to Amarr, 2 systems", "Hauler has to be in the game to get it");
        verify(service).send(1, List.of(PERIMETER, AMARR), true);
    }

    @Test
    void whileEveAnswersYouSeeWhatIsBeingSent() throws Exception {
        CountDownLatch answer = new CountDownLatch(1);
        doAnswer(call -> {
            answer.await();
            return 1;
        }).when(service).send(anyLong(), any(), anyBoolean());

        onScreen(() -> autopilot.setDestination(JITA, "Jita"));

        untilSaid("Sending to the game: destination Jita", "For Hauler");
        answer.countDown();
        untilSaid("Sent to the game: destination Jita", "Hauler has to be in the game to get it");
    }

    @Test
    void aFailureIsToldInAWindowAndNothingIsSaidToBeSent() throws Exception {
        doThrow(new IllegalStateException("Add Hauler again so Isolated Tech may set its destination."))
                .when(service).send(anyLong(), any(), anyBoolean());

        onScreen(() -> autopilot.setDestination(JITA, "Jita"));

        until(() -> !warnings.isEmpty());
        assertEquals(List.of("Add Hauler again so Isolated Tech may set its destination."), warnings);
        onScreen(() -> assertEquals(List.of(), said()));
    }

    @Test
    void aRouteCutShortIsNotSaidToBeSent() throws Exception {
        doReturn(1).when(service).send(anyLong(), any(), anyBoolean());

        onScreen(() -> autopilot.setRoute(Stream.of(JITA, PERIMETER, AMARR)
                .map(system -> MAP.find(system).orElseThrow()).toList()));

        until(() -> !warnings.isEmpty());
        assertEquals(List.of("Only 1 of the 2 systems of the route reached the game. Try again in a minute."),
                warnings);
        onScreen(() -> assertEquals(List.of(), said()));
    }

    @Test
    void aFailureIsExplainedInPlainWords() {
        assertEquals("EVE doesn't let Isolated Tech set the destination of Scout. Add Scout again (File > "
                + "Characters... > Add Character...).", StarMapAutopilot.reason(new EsiException(403, "{}"), "Scout"));
        assertTrue(StarMapAutopilot.reason(new EsiException(503, ""), "Scout").contains("daily downtime"));
        assertTrue(StarMapAutopilot.reason(new IllegalStateException("Failed to reach ESI at https://...",
                new ConnectException()), "Scout").startsWith("couldn't connect"));
    }

    @Test
    void withoutACharacterThereIsNobodyToSendTo() throws Exception {
        when(characters.listCharactersMainFirst()).thenReturn(List.of());

        onScreen(() -> {
            autopilot.reload();
            assertFalse(autopilot.chooser().isVisible());
            autopilot.setDestination(JITA, "Jita");
        });

        assertEquals(List.of("Add a character first (File > Characters... > Add Character...)."), warnings);
        verifyNoInteractions(service);
    }

    @Test
    void theNoticeIsAtTheTopOfTheMapAndNeverWiderThanIt() throws Exception {
        onScreen(() -> {
            view.setSize(900, 600);
            view.notice().say(Swatch.dot(Color.RED), "Sent to the game: destination Jita", "Hauler has to be there");
            view.doLayout();
            assertEquals(450, view.notice().getBounds().getCenterX(), 1);
            assertEquals(10, view.notice().getY());

            view.notice().say(Swatch.dot(Color.RED), "Sent to the game: " + "a long name ".repeat(30), "Hauler");
            view.doLayout();
            assertEquals(10, view.notice().getX());
            assertEquals(880, view.notice().getWidth());

            view.notice().leave();
            assertFalse(view.notice().isVisible());
        });
    }
}
