package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class ShareBarTest {

    @Test
    void aShareIsWrittenWithOneDecimal() {
        assertEquals("56.9%", ShareBar.text(0.5688));
        assertEquals("100.0%", ShareBar.text(1));
        assertEquals("0.1%", ShareBar.text(0.0006));
        assertEquals("<0.1%", ShareBar.text(0.0004), "something is there, although it would round to nothing");
        assertEquals("", ShareBar.text(0));
    }

    @Test
    void aSmallShareCanStillBeSeen() {
        assertEquals(120, ShareBar.filled(0.6, 200), 1e-9);
        assertEquals(6, ShareBar.filled(0.001, 200), 1e-9);
        assertEquals(200, ShareBar.filled(1, 200), 1e-9);
        assertEquals(0, ShareBar.filled(0, 200), 1e-9);
        assertEquals(4, ShareBar.filled(0.5, 4), 1e-9, "never more than the whole bar");
    }

    @Test
    void theFilledPartAndTheRestLookDifferent() {
        ShareBar bar = new ShareBar(0.5);
        bar.setForeground(Color.BLACK);
        bar.setSize(200, 20);
        BufferedImage picture = new BufferedImage(200, 20, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 200, 20);
        bar.paint(g);
        g.dispose();

        assertEquals(Icons.accent().getRGB(), picture.getRGB(50, 10));
        assertNotEquals(picture.getRGB(50, 10), picture.getRGB(150, 10));
        assertNotEquals(Color.WHITE.getRGB(), picture.getRGB(150, 10));
        assertEquals(Color.WHITE.getRGB(), picture.getRGB(50, 2), "the bar is thinner than its row");
    }
}
