package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlowTest {

    private static BufferedImage onBlack(Consumer<Graphics2D> paint) {
        BufferedImage picture = new BufferedImage(100, 40, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        paint.accept(g);
        g.dispose();
        return picture;
    }

    @Test
    void aPartThatIsNotOnTheScreenChangesAtOnce() {
        Glow glow = new Glow(new JPanel());
        assertEquals(0, glow.level());
        glow.light(true);
        assertEquals(1, glow.level());
        glow.light(true);
        assertEquals(1, glow.level());
        glow.light(false);
        assertEquals(0, glow.level());
    }

    @Test
    void whatChangesWithTheLightIsToldAtEveryStep() {
        List<Float> steps = new ArrayList<>();
        Glow[] glow = new Glow[1];
        glow[0] = new Glow(new JPanel(), () -> steps.add(glow[0].level()));

        glow[0].light(false);
        glow[0].light(true);
        glow[0].light(true);
        glow[0].light(false);
        assertEquals(List.of(1f, 0f), steps);
    }

    @Test
    void lightRisesFromALineAndGetsFainterUpwardsAndToTheSides() {
        BufferedImage picture = onBlack(g -> Glow.rise(g, Color.CYAN, 20, 34, 60, 1));

        int last = NewEdenLook.light(picture, 50, 34);
        for (int y = 33; y > 6; y--) {
            int light = NewEdenLook.light(picture, 50, y);
            assertTrue(light < last && light > 0, "at " + y);
            last = light;
        }
        assertEquals(0, NewEdenLook.light(picture, 50, 5));
        assertEquals(0, NewEdenLook.light(picture, 50, 35), "nothing below the line");
        assertTrue(NewEdenLook.light(picture, 30, 30) < NewEdenLook.light(picture, 50, 30));
        assertTrue(NewEdenLook.light(picture, 22, 34) < NewEdenLook.light(picture, 50, 34));
        assertEquals(0, NewEdenLook.light(picture, 19, 34));
        assertEquals(0, NewEdenLook.light(picture, 80, 34));
    }

    @Test
    void risingLightCanBeOffHalfOnOrBrighterThanUsual() {
        int last = -1;
        for (float level : new float[]{0, 0.5f, 1, 1.8f}) {
            BufferedImage picture = onBlack(g -> Glow.rise(g, Color.CYAN, 20, 34, 60, level));
            assertTrue(NewEdenLook.light(picture, 50, 34) > last);
            assertEquals(level > 0, NewEdenLook.light(picture, 50, 25) > 0);
            last = NewEdenLook.light(picture, 50, 34);
        }
        assertEquals(0, NewEdenLook.light(onBlack(g -> Glow.rise(g, Color.CYAN, 20, 34, -4, 1)), 20, 34));
    }

    @Test
    void aLineIsBrightestInTheMiddleAndFadesOutOnEverySide() {
        BufferedImage picture = onBlack(g -> Glow.line(g, Color.CYAN, 20, 20, 60, 1));

        int last = NewEdenLook.light(picture, 50, 20);
        assertEquals(last, NewEdenLook.light(picture, 50, 21));
        for (int far = 1; far <= 7; far++) {
            int light = NewEdenLook.light(picture, 50, 20 - far);
            assertEquals(light, NewEdenLook.light(picture, 50, 21 + far), "the same above and below");
            assertTrue(light < last && light > 0, "darker with every row");
            last = light;
        }
        assertEquals(0, NewEdenLook.light(picture, 50, 12));
        assertTrue(NewEdenLook.light(picture, 16, 18) < NewEdenLook.light(picture, 30, 18));
        assertEquals(0, NewEdenLook.light(picture, 12, 20));
    }

    @Test
    void aLineThatIsOffIsNotDrawnAndHalfALightIsDarker() {
        BufferedImage off = onBlack(g -> Glow.line(g, Color.CYAN, 20, 20, 60, 0));
        BufferedImage half = onBlack(g -> Glow.line(g, Color.CYAN, 20, 20, 60, 0.5f));
        BufferedImage on = onBlack(g -> Glow.line(g, Color.CYAN, 20, 20, 60, 1));

        assertEquals(0, NewEdenLook.light(off, 50, 20));
        assertEquals(0, NewEdenLook.light(onBlack(g -> Glow.line(g, Color.CYAN, 20, 20, -12, 1)), 20, 20));
        assertTrue(NewEdenLook.light(half, 50, 20) > 0);
        assertTrue(NewEdenLook.light(half, 50, 20) < NewEdenLook.light(on, 50, 20));
    }

    @Test
    void theEdgeOfAWindowGoesOnInThePartsBelowTheFirstRow() {
        BufferedImage whole = onBlack(g -> Glow.edge(g, Color.CYAN, 0, 100));
        BufferedImage lower = onBlack(g -> Glow.edge(g, Color.CYAN, -3, 100));
        BufferedImage farBelow = onBlack(g -> Glow.edge(g, Color.CYAN, -8, 100));

        assertEquals(Color.CYAN.getRGB(), whole.getRGB(50, 0));
        for (int y = 0; y < 20; y++) {
            assertEquals(whole.getRGB(50, y + 3), lower.getRGB(50, y));
            assertEquals(0, NewEdenLook.light(farBelow, 50, y));
        }
    }

    @Test
    void aBarEndsInABrightTip() {
        BufferedImage bar = onBlack(g -> Glow.bar(g, Color.CYAN, 10, 50, 5));
        BufferedImage nothing = onBlack(g -> Glow.bar(g, Color.CYAN, 10, 0, 5));

        assertTrue(new Color(bar.getRGB(49, 12)).getRed() > 0, "the tip is lighter than its color");
        assertTrue(NewEdenLook.light(bar, 40, 12) > NewEdenLook.light(bar, 5, 12));
        assertEquals(0, NewEdenLook.light(bar, 60, 12));
        assertEquals(0, NewEdenLook.light(nothing, 0, 12));
    }
}
