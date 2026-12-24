package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PictureBandsTest {

    private static final int SIZE = 330;

    private static int[] painted(boolean inBands) {
        BufferedImage picture = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        if (inBands) {
            g.setRenderingHint(PictureBands.PICTURE, picture);
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(1.5, 1.5);
        g.clip(new Rectangle(10, 10, 190, 200));
        PictureBands.paint(g, band -> {
            band.setPaint(new GradientPaint(0, 10, new Color(40, 120, 220, 70), 0, 210, new Color(40, 120, 220, 0)));
            band.fill(new Ellipse2D.Double(-20, 30, 180, 260));
            band.setPaint(Color.ORANGE);
            band.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0,
                    new float[]{7, 5}, 0));
            band.draw(new Line2D.Double(3, 205, 215, 14));
        });
        g.dispose();
        return picture.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
    }

    @Test
    void thePictureLooksTheSameAsWhenItIsPaintedInOneGo() {
        int[] whole = painted(false);
        int[] bands = painted(true);
        int difference = 0;
        for (int i = 0; i < whole.length; i++) {
            for (int shift : new int[]{0, 8, 16}) {
                difference = Math.max(difference, Math.abs((whole[i] >> shift & 0xFF) - (bands[i] >> shift & 0xFF)));
            }
        }

        assertTrue(difference <= 3, "a pixel is off by " + difference + " of 255");
        assertTrue(IntStream.of(bands).distinct().count() > 100, "something was painted");
    }

    @Test
    void everyBandIsPaintedOnceEvenWhenThereAreMoreBandsThanLines() {
        BufferedImage picture = new BufferedImage(4, 5, BufferedImage.TYPE_INT_RGB);

        PictureBands.paint(picture, 16, (g, top, bottom) -> {
            g.setColor(new Color(0, 0, 40, 255));
            g.fillRect(0, top, 4, bottom - top);
        });

        for (int y = 0; y < 5; y++) {
            assertEquals(40, picture.getRGB(2, y) & 0xFFFFFF, "line " + y);
        }
    }
}
