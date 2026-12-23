package com.evefarm.ui;

import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.Corporation;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.ValueSummary;
import com.evefarm.service.CharacterService;
import com.evefarm.service.CorporationService;
import com.evefarm.service.ValueSummaryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.stubbing.Answer;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ValuesPanelTest {

    private final AtomicBoolean windowHeldUp = new AtomicBoolean();
    private ValuesPanel panel;

    @BeforeEach
    void setUp() throws Exception {
        CharacterService characters = mock(CharacterService.class);
        when(characters.listCharactersMainFirst()).thenReturn(List.of(
                new EveCharacter(1, "Alpha", List.of(), Instant.EPOCH),
                new EveCharacter(2, "Beta", List.of(), Instant.EPOCH)));
        ValueSummaryService summaries = mock(ValueSummaryService.class);
        when(summaries.summarizeGrandTotal()).thenAnswer(inBackground(summary(5_000)));
        when(summaries.summarizeCharacter(anyLong())).thenAnswer(call ->
                inBackground(summary(call.<Long>getArgument(0) * 1_000)).answer(call));
        CorporationService corporations = mock(CorporationService.class);
        when(corporations.cards()).thenAnswer(inBackground(List.of(new CorporationService.Card(
                new Corporation(98, "Deep Core", "DCMF"), summary(70_000)))));
        SettingsDao settings = mock(SettingsDao.class);
        when(settings.getOrDefault(any(), any())).thenAnswer(call -> call.getArgument(1));
        SwingUtilities.invokeAndWait(() -> panel = new ValuesPanel(characters, corporations, summaries, settings));
    }

    private <T> Answer<T> inBackground(T value) {
        return call -> {
            if (SwingUtilities.isEventDispatchThread()) {
                windowHeldUp.set(true);
            }
            return value;
        };
    }

    private static ValueSummary summary(double wallet) {
        return new ValueSummary(wallet, wallet, 0, 0, null, null, 0, null, 0, null, 0);
    }

    private <T extends Component> List<T> all(Class<T> type) {
        List<T> found = new ArrayList<>();
        collect(panel, type, found);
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

    private void waitForText(String part) throws Exception {
        Instant deadline = Instant.now().plusSeconds(5);
        AtomicBoolean shown = new AtomicBoolean();
        do {
            Thread.sleep(5);
            SwingUtilities.invokeAndWait(() -> shown.set(all(JLabel.class).stream()
                    .anyMatch(label -> label.getText() != null && label.getText().contains(part))));
        } while (!shown.get() && Instant.now().isBefore(deadline));
        assertTrue(shown.get(), part);
    }

    @Test
    void theValuesAreWorkedOutWithoutHoldingUpTheWindow() throws Exception {
        waitForText("5,000");
        waitForText("1,000");
        waitForText("70,000");

        SwingUtilities.invokeAndWait(() -> all(JComboBox.class).getFirst().setSelectedItem("Beta"));
        waitForText("2,000");
        SwingUtilities.invokeAndWait(() -> all(JCheckBox.class).getFirst().doClick());
        waitForText("75,000");
        SwingUtilities.invokeAndWait(panel::onShown);
        waitForText("75,000");

        assertFalse(windowHeldUp.get());
    }
}
