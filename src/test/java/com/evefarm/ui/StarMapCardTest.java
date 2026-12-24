package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Rectangle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapCardTest {

    private static final Dimension CARD = new Dimension(200, 150);
    private static final Dimension MAP = new Dimension(1_000, 600);
    private static final Rectangle BUTTONS = new Rectangle(958, 500, 32, 90);

    private static Rectangle place(double x, double y) {
        return StarMapCard.place(CARD, MAP, BUTTONS, x, y, 20);
    }

    @Test
    void theCardStandsNextToTheSystemOnTheSideWithRoom() {
        assertEquals(new Rectangle(320, 225, 200, 150), place(300, 300));
        assertEquals(new Rectangle(680, 225, 200, 150), place(900, 300));
    }

    @Test
    void theCardStaysInsideTheMap() {
        assertEquals(8, place(300, 10).y);
        assertEquals(600 - 150 - 8, place(300, 595).y);
        assertEquals(8, StarMapCard.place(CARD, new Dimension(150, 100), new Rectangle(), 75, 50, 20).x);
    }

    @Test
    void theCardNeverCoversTheZoomButtons() {
        Rectangle card = place(770, 560);

        assertFalse(card.intersects(BUTTONS));
        assertEquals(500 - 8 - 150, card.y);
    }

    @Test
    void aLongValueIsShortened() {
        FontMetrics metrics = new JLabel().getFontMetrics(new JLabel().getFont());
        String text = "The Alliance With A Name So Long That It Would Make The Card Wider Than The Map";

        String shown = StarMapCard.shortened(text, metrics);

        assertTrue(shown.endsWith("…") && metrics.stringWidth(shown) <= 220, shown);
        assertEquals("Brave Collective", StarMapCard.shortened("Brave Collective", metrics));
    }
}
