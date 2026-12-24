package com.evefarm.ui;

import com.formdev.flatlaf.FlatLaf;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import javax.swing.JComponent;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.stream.IntStream;

final class NewEdenLook implements BeforeEachCallback, AfterEachCallback {

    static final Color BEHIND = Color.MAGENTA;

    private static final String THEMES = "com.evefarm.ui.theme";
    private static final String ANIMATION = "flatlaf.animation";

    private LookAndFeel ofTheOtherTests;

    @Override
    public void beforeEach(ExtensionContext context) throws Exception {
        ofTheOtherTests = UIManager.getLookAndFeel();
        System.setProperty(ANIMATION, "false");
        FlatLaf.registerCustomDefaultsSource(THEMES);
        install(new NewEdenLaf());
    }

    @Override
    public void afterEach(ExtensionContext context) throws Exception {
        FlatLaf.unregisterCustomDefaultsSource(THEMES);
        install(ofTheOtherTests);
        System.clearProperty(ANIMATION);
    }

    private static void install(LookAndFeel look) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                UIManager.setLookAndFeel(look);
            } catch (UnsupportedLookAndFeelException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    static BufferedImage picture(JComponent component, int width, int height) {
        component.setSize(width, height);
        layOut(component);
        return picture(component);
    }

    private static void layOut(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) {
                layOut(container);
            }
        }
    }

    static BufferedImage picture(JComponent component) {
        BufferedImage picture = new BufferedImage(component.getWidth(), component.getHeight(),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        g.setColor(BEHIND);
        g.fillRect(0, 0, picture.getWidth(), picture.getHeight());
        component.paint(g);
        g.dispose();
        return picture;
    }

    static boolean isPainted(BufferedImage picture, int x, int y) {
        return picture.getRGB(x, y) != BEHIND.getRGB();
    }

    static int light(BufferedImage picture, int x, int y) {
        return light(new Color(picture.getRGB(x, y)));
    }

    static int light(Color color) {
        return color.getRed() + color.getGreen() + color.getBlue();
    }

    static long greenIn(BufferedImage picture, Rectangle area) {
        return IntStream.of(picture.getRGB(area.x, area.y, area.width, area.height, null, 0, area.width))
                .mapToLong(pixel -> pixel >> 8 & 0xFF).sum();
    }
}
