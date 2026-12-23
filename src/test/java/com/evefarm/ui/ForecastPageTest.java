package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.CorporationDao;
import com.evefarm.db.dao.CorporationIndustryDao;
import com.evefarm.db.dao.CorporationMarketDao;
import com.evefarm.db.dao.CorporationSnapshotDao;
import com.evefarm.db.dao.LpPurchaseDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.db.dao.SnapshotDao;
import com.evefarm.db.dao.WalletJournalDao;
import com.evefarm.db.dao.WalletTransactionDao;
import com.evefarm.model.EveCharacter;
import com.evefarm.service.CharacterService;
import com.evefarm.service.CorporationTracker;
import com.evefarm.service.ForecastSettings;
import com.evefarm.service.ForecastSettings.Horizon;
import com.evefarm.service.ForecastSettings.View;
import com.evefarm.service.IncomeSources;
import com.evefarm.service.TrackerCombinationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ForecastPageTest {

    private static final Instant NOW = Instant.parse("2026-12-23T12:00:00Z");
    private static final View MAIN = View.standard("Main").withGoal(1_234_567_890.0);
    private static final View ALTS = View.standard("Alts").withGoal(5e9).withWindow(60);

    private final CharacterService characterService = mock(CharacterService.class);
    private ForecastSettings settings;
    private ForecastPage page;

    @BeforeEach
    void setUp() throws Exception {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        SettingsDao settingsDao = new SettingsDao(database);
        settings = new ForecastSettings(settingsDao);
        settings.saveViews(List.of(MAIN, ALTS));
        when(characterService.listCharactersMainFirst()).thenReturn(List.of(
                new EveCharacter(1, "Alpha", List.of(), NOW)));
        CorporationTracker corporations = new CorporationTracker(new CorporationDao(database),
                new CorporationMarketDao(database, clock), new CorporationIndustryDao(database),
                new CorporationSnapshotDao(database), null, null, clock);
        WalletJournalDao journalDao = new WalletJournalDao(database);
        TrackerCombinationService combinations = new TrackerCombinationService(new SnapshotDao(database), journalDao,
                new IncomeSources(journalDao, new WalletTransactionDao(database), null, null, null, null, null, null,
                        new LpPurchaseDao(database), null, settingsDao, clock), settingsDao, corporations, clock);
        SwingUtilities.invokeAndWait(() -> {
            page = new ForecastPage(characterService, corporations, combinations, settings);
            page.onOpenedAtStart();
        });
    }

    private void waitForGoal(String goal) throws Exception {
        Instant deadline = Instant.now().plusSeconds(5);
        AtomicReference<String> shown = new AtomicReference<>();
        do {
            Thread.sleep(5);
            SwingUtilities.invokeAndWait(() -> shown.set(goalField().getText()));
        } while (!goal.equals(shown.get()) && Instant.now().isBefore(deadline));
        assertEquals(goal, shown.get());
    }

    private <T extends Component> List<T> all(Class<T> type) {
        List<T> found = new ArrayList<>();
        collect(page, type, found);
        return found;
    }

    private static <T extends Component> void collect(Container parent, Class<T> type, List<T> found) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) {
                found.add(type.cast(child));
            } else if (child instanceof Container container) {
                collect(container, type, found);
            }
        }
    }

    private static void layOut(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) {
                layOut(container);
            }
        }
    }

    private JTextField goalField() {
        return all(JTextField.class).getLast();
    }

    private void leaveGoalField() {
        for (FocusListener listener : goalField().getFocusListeners()) {
            listener.focusLost(new FocusEvent(goalField(), FocusEvent.FOCUS_LOST));
        }
    }

    @Test
    void theGoalStaysAsItWasTyped() throws Exception {
        waitForGoal("1,234,567,890");

        SwingUtilities.invokeAndWait(this::leaveGoalField);

        assertEquals(List.of(MAIN, ALTS), settings.views(), "leaving the field doesn't round the goal");
    }

    @Test
    void aChangeMadeRightAfterChoosingAnotherViewStaysInThatView() throws Exception {
        waitForGoal("1,234,567,890");
        CountDownLatch readable = new CountDownLatch(1);
        when(characterService.listCharactersMainFirst()).thenAnswer(call -> {
            readable.await();
            return List.of(new EveCharacter(1, "Alpha", List.of(), NOW));
        });

        SwingUtilities.invokeAndWait(() -> {
            all(JComboBox.class).getFirst().setSelectedItem("Alts");
            leaveGoalField();
            all(JComboBox.class).get(3).setSelectedItem(Horizon.DAYS_90);
        });

        View changed = ALTS.withHorizon(Horizon.DAYS_90, null);
        assertEquals(List.of(MAIN, changed), settings.views());
        assertEquals(changed, settings.currentView());
        readable.countDown();
        waitForGoal("5b");
    }

    @Test
    void everythingYouCanChooseIsInSightInTheSmallestWindow() throws Exception {
        settings.saveViews(List.of(MAIN, ALTS.withHorizon(Horizon.DATE, "2027-03-31")));
        settings.select("Alts");
        SwingUtilities.invokeAndWait(page::onShown);
        waitForGoal("5b");

        SwingUtilities.invokeAndWait(() -> {
            page.setSize(980, 600);
            layOut(page);
            layOut(page);
        });

        List<? extends JComponent> choices = Stream.of(JComboBox.class, JTextField.class, JButton.class)
                .flatMap(type -> all(type).stream())
                .filter(choice -> !(choice.getParent() instanceof JComboBox)).toList();
        assertEquals(12, choices.size());
        for (JComponent choice : choices) {
            assertEquals(choice.getPreferredSize(), choice.getVisibleRect().getSize(), choice::getToolTipText);
        }
    }

    @Test
    void goalsCanBeTypedShortOrInFull() {
        assertEquals(100e9, ForecastPage.IskInput.parse("100b"));
        assertEquals(2.5e12, ForecastPage.IskInput.parse("2.5T"));
        assertEquals(750e6, ForecastPage.IskInput.parse("750,000,000 ISK"));
        assertEquals(1.2e6, ForecastPage.IskInput.parse("1.2m"));
        assertNull(ForecastPage.IskInput.parse("lots"));
        assertNull(ForecastPage.IskInput.parse("-5b"));
        assertNull(ForecastPage.IskInput.parse(""));
    }

    @Test
    void aCommaMayStandForTheDecimalPoint() {
        assertEquals(1.5e9, ForecastPage.IskInput.parse("1,5b"));
        assertEquals(2.25e12, ForecastPage.IskInput.parse("2,25 t"));
        assertEquals(750e6, ForecastPage.IskInput.parse("750.000.000"));
        assertNull(ForecastPage.IskInput.parse("0,0b"));
    }

    @Test
    void aGoalIsShownTheShortWay() {
        assertEquals("100b", ForecastPage.IskInput.format(100e9));
        assertEquals("1.234b", ForecastPage.IskInput.format(1.234e9));
        assertEquals("1,234,567,890", ForecastPage.IskInput.format(1_234_567_890));
        assertEquals("1234.5", ForecastPage.IskInput.format(1_234.5));
        for (double goal : new double[]{1, 999, 1_234, 100e9, 2.5e12, 1.2345e9, 987_654_321_012.0, 0.25, 1_234.5}) {
            assertEquals(goal, ForecastPage.IskInput.parse(ForecastPage.IskInput.format(goal)));
        }
    }
}
