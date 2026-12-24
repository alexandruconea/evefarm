package com.evefarm.ui;

import com.evefarm.model.ValueSummary;
import com.evefarm.model.ValueSummary.Item;
import com.evefarm.model.ValueSummary.Today;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ValueCardTest {

    private static final String STRANGE = "<html><b>Rhea</b>";

    private final ItemIconService icons = mock(ItemIconService.class);
    private final ValueCard card = new ValueCard(icons);

    private static ValueSummary summary(Map<String, Double> parts) {
        return new ValueSummary(parts, null, null, null, null);
    }

    private List<JLabel> labels() {
        List<JLabel> found = new ArrayList<>();
        collect((Container) card.component(), found);
        return found;
    }

    private static void collect(Container parent, List<JLabel> found) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JLabel label) {
                found.add(label);
            } else if (child instanceof Container container) {
                collect(container, found);
            }
        }
    }

    private List<String> texts() {
        return labels().stream().map(JLabel::getText).filter(text -> text != null && !text.isEmpty()).toList();
    }

    @Test
    void aPartIsListedWhenAnyOfTheCardsHasIt() {
        assertEquals(List.of("Wallet Balance", "Assets", "Sell Orders"), ValueCard.parts((ValueSummary) null));
        assertEquals(List.of("Wallet Balance", "Assets", "Implants", "Sell Orders", "LP Value"),
                ValueCard.parts(summary(Map.of("LP Value", 1.0, "Escrows", 0.0)), null,
                        summary(Map.of("Implants", 2.0))), "in the order of the Tracker");
    }

    @Test
    void everyPartShowsItsValueAndItsShareOfTheTotal() {
        card.show(new ValueCard.Owner(null, "Alpha", "a note"),
                summary(Map.of("Wallet Balance", 750.0, "Assets", 250.0)), List.of("Wallet Balance", "Assets",
                        "Escrows"));

        assertEquals(List.of("Alpha", "a note", "1,000.00 ISK", "Wallet Balance", "75.0%", "750.00 ISK", "Assets",
                "25.0%", "250.00 ISK", "Escrows", "—"), texts().subList(0, 11));
        for (JLabel label : labels()) {
            if ("Escrows".equals(label.getText())) {
                assertNotNull(label.getToolTipText());
            }
        }
    }

    @Test
    void theBestItemsHaveTheirPictureNameAndValue() {
        Item ship = new Item(28844, STRANGE, 6_000);
        card.show(new ValueCard.Owner(null, "Alpha", null), new ValueSummary(Map.of(), new Today(2_000, 3, 1_000),
                ship, null, new Item(2048, "Damage Control II", 0)), List.of());

        assertEquals(List.of("Alpha", "—", "Earned Today", "2,000.00 ISK + 3 LP", "5,000.00 ISK", STRANGE,
                "Best Asset", "6,000.00 ISK", "—", "Best Ship", "—", "—", "Best Module", "—"), texts());
        verify(icons).liveImage(EveImage.item(28844), ItemIconService.RENDER_SIZE);
        assertTrue(labels().stream().filter(label -> STRANGE.equals(label.getText()))
                .allMatch(label -> Boolean.TRUE.equals(label.getClientProperty("html.disable"))));
    }

    @Test
    void whatWasEarnedTodayIsWrittenInShort() {
        assertEquals("From missions", ValueCard.earned(null));
        assertEquals("From missions", ValueCard.earned(new Today(5_000, 0, 1_000)));
        assertEquals("4,500 LP", ValueCard.earned(new Today(0, 4_500, 1_000)));
        assertEquals("5,000.00 ISK + 4,500 LP", ValueCard.earned(new Today(5_000, 4_500, 0)));
    }
}
