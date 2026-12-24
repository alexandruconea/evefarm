package com.evefarm.ui;

import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.Corporation;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.TrackerSnapshot;
import com.evefarm.model.ValueSummary;
import com.evefarm.model.ValueSummary.Item;
import com.evefarm.model.ValueSummary.Today;
import com.evefarm.service.CharacterService;
import com.evefarm.service.CorporationService;
import com.evefarm.service.ItemIconService;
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
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        when(summaries.summarizeGrandTotal()).thenAnswer(inBackground(
                summary(Map.of("Wallet Balance", 4_000.0, "Skill Points", 1_000.0))));
        when(summaries.summarizeCharacter(anyLong())).thenAnswer(call -> inBackground(
                summary(Map.of("Wallet Balance", call.<Long>getArgument(0) * 1_000.0))).answer(call));
        CorporationService corporations = mock(CorporationService.class);
        when(corporations.cards()).thenAnswer(inBackground(List.of(new CorporationService.Card(
                new Corporation(98, "Deep Core", "DCMF"), new ValueSummary(Map.of("Assets", 70_000.0), null,
                new Item(23911, "Thanatos", 60_000), null, null)))));
        SettingsDao settings = mock(SettingsDao.class);
        when(settings.getOrDefault(any(), any())).thenAnswer(call -> call.getArgument(1));
        SwingUtilities.invokeAndWait(() -> panel = new ValuesPanel(characters, corporations, summaries, settings,
                mock(ItemIconService.class)));
    }

    private <T> Answer<T> inBackground(T value) {
        return call -> {
            if (SwingUtilities.isEventDispatchThread()) {
                windowHeldUp.set(true);
            }
            return value;
        };
    }

    private static ValueSummary summary(Map<String, Double> parts) {
        return new ValueSummary(parts, new Today(0, 0, 0), null, null, null);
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
        waitForText("Your characters and corporations");
        SwingUtilities.invokeAndWait(panel::onShown);
        waitForText("75,000");

        assertFalse(windowHeldUp.get());
    }

    @Test
    void theCardsListTheSamePartsAndAreEquallyTall() throws Exception {
        waitForText("5,000");
        waitForText("1,000.00 ISK");
        waitForText("70,000");
        SwingUtilities.invokeAndWait(() -> {
            panel.setSize(1_700, 900);
            for (int i = 0; i < 4; i++) {
                layOut(panel);
            }
            List<CardPanel> cards = all(CardPanel.class);
            assertEquals(3, cards.size());
            for (CardPanel card : cards) {
                List<String> texts = new ArrayList<>();
                List<JLabel> labels = new ArrayList<>();
                collect(card, JLabel.class, labels);
                labels.forEach(label -> texts.add(label.getText()));
                texts.retainAll(TrackerSnapshot.VALUE_PARTS.keySet());
                assertEquals(List.of("Wallet Balance", "Assets", "Sell Orders", "Skill Points"), texts);
                assertEquals(cards.getFirst().getSize(), card.getSize());
                assertEquals(cards.getFirst().getY(), card.getY());
            }
        });
    }

    private static void layOut(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) {
                layOut(container);
            }
        }
    }
}
