package com.evefarm.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JViewport;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(NewEdenLook.class)
class WindowGroundTest {

    private static final int WIDTH = 500;
    private static final int HEIGHT = 400;

    private static BufferedImage picture(Consumer<Graphics2D> paint) {
        BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        paint.accept(g);
        g.dispose();
        return picture;
    }

    private static void assertSame(BufferedImage expected, BufferedImage actual, Rectangle area) {
        for (int y = area.y; y < area.y + area.height; y++) {
            for (int x = area.x; x < area.x + area.width; x++) {
                assertEquals(expected.getRGB(x, y), actual.getRGB(x, y), "at " + x + ", " + y);
            }
        }
    }

    private static JComponent part(int x, int y, int width, int height) {
        JViewport part = new JViewport();
        part.setBounds(x, y, width, height);
        return part;
    }

    @Test
    void theGroundGoesOnWithoutASeamFromOnePartOfAWindowToTheNext() {
        JRootPane window = new JRootPane();
        window.setSize(WIDTH, HEIGHT);
        window.getLayeredPane().setSize(WIDTH, HEIGHT);
        JPanel content = (JPanel) window.getContentPane();
        content.setLayout(null);
        content.setSize(WIDTH, HEIGHT);
        BufferedImage whole = picture(g -> WindowGround.paint(g, content));

        for (JComponent part : new JComponent[]{part(13, 7, 120, 150), part(133, 41, 330, 290)}) {
            content.add(part);
            BufferedImage alone = picture(g -> {
                g.translate(part.getX(), part.getY());
                WindowGround.paint(g, part);
            });
            assertSame(whole, alone, part.getBounds());
            assertEquals(Color.BLACK.getRGB(), alone.getRGB(part.getX() - 1, part.getY()), "only its own place");
        }
    }

    @Test
    void theGroundUnderTheRowsIsTheSameWhenOnlySomeOfThemAreDrawnAgain() {
        JComponent rows = part(0, 0, WIDTH, HEIGHT);
        BufferedImage atOnce = picture(g -> WindowGround.paintUnderRows(g, rows));
        BufferedImage inPieces = picture(g -> {
            for (int y = 0; y < HEIGHT; y += 37) {
                Graphics2D piece = (Graphics2D) g.create(0, y, WIDTH, 37);
                piece.translate(0, -y);
                WindowGround.paintUnderRows(piece, rows);
                piece.dispose();
            }
        });

        assertSame(atOnce, inPieces, new Rectangle(0, 0, WIDTH, HEIGHT));
    }

    @Test
    void theGroundUnderTheRowsMovesWithThem() {
        JRootPane window = new JRootPane();
        JComponent rows = part(0, 0, WIDTH, HEIGHT);
        window.getContentPane().setLayout(null);
        window.getContentPane().add(rows);
        BufferedImage before = picture(g -> WindowGround.paintUnderRows(g, rows));
        rows.setLocation(5, -31);

        assertSame(before, picture(g -> WindowGround.paintUnderRows(g, rows)), new Rectangle(0, 0, WIDTH, HEIGHT));
    }

    @Test
    void thereIsADotEvery24PixelsAtEveryScale() {
        Color ground = UIManager.getColor("Panel.background");
        int dot = new Color(ground.getRed() + 11, ground.getGreen() + 11, ground.getBlue() + 11).getRGB();
        for (double scale : new double[]{1, 1.25, 1.5, 2}) {
            int size = (int) Math.round(240 * scale);
            BufferedImage tile = WindowGround.tile(size);
            int dots = 0;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    dots += tile.getRGB(x, y) == dot ? 1 : 0;
                }
            }
            assertEquals(100, dots);
            assertEquals(dot, tile.getRGB((int) (12 * scale), (int) (12 * scale)));
            assertEquals(dot, tile.getRGB((int) (36 * scale), (int) (228 * scale)));
        }
    }

    @Test
    void theGrainCanHardlyBeSeen() {
        Color ground = UIManager.getColor("Panel.background");
        BufferedImage tile = WindowGround.tile(240);
        double sum = 0;
        for (int y = 0; y < 240; y++) {
            for (int x = 0; x < 240; x++) {
                Color pixel = new Color(tile.getRGB(x, y));
                int lighter = pixel.getGreen() - ground.getGreen();
                assertTrue(lighter >= -1 && lighter <= 11);
                assertEquals(lighter, pixel.getRed() - ground.getRed(), "the grain has no color of its own");
                assertEquals(lighter, pixel.getBlue() - ground.getBlue());
                sum += lighter;
            }
        }
        assertEquals(0, sum / (240 * 240), 0.5);
    }

    @Test
    void onlyAPartInTheColorOfTheWindowHasItsGround() {
        JPanel panel = new JPanel();
        assertTrue(WindowGround.matches(panel));
        panel.setBackground(Color.BLUE);
        assertFalse(WindowGround.matches(panel));
    }
}
