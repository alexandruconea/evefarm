package com.evefarm.ui;

import com.formdev.flatlaf.util.HiDPIUtils;

import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

final class WindowGround {

    private static final String GROUND = "Panel.background";
    private static final int DOTS_APART = 24;
    private static final int TILE = 10 * DOTS_APART;
    private static final int[] DOT = {11, 8, 8, 5};
    private static final double[] AT_MOST = {0.29, 0.72, 0.93, 0.988};
    private static final int SEED = 30000142;

    private static final Map<Integer, BufferedImage> TILES = new ConcurrentHashMap<>();

    static boolean isShown() {
        return Shapes.cutCorners();
    }

    static boolean matches(JComponent component) {
        return UiColors.themed(GROUND, Color.BLACK).equals(component.getBackground());
    }

    static Point placeOf(JComponent component) {
        JRootPane root = SwingUtilities.getRootPane(component);
        return root == null ? new Point() : SwingUtilities.convertPoint(component, 0, 0, root);
    }

    static void paint(Graphics graphics, JComponent component) {
        Point place = placeOf(component);
        paintTiles(graphics, component, place);
        JRootPane root = SwingUtilities.getRootPane(component);
        if (root != null && isActive(root)) {
            Glow.edge((Graphics2D) graphics, Icons.accent(), NewEdenRootPaneUI.topOf(root) - place.y,
                    component.getWidth());
        }
    }

    static void paintUnderRows(Graphics graphics, JComponent component) {
        paintTiles(graphics, component, new Point());
    }

    static void paintWithCard(Graphics graphics, JComponent component) {
        paint(graphics, component);
        if (SwingUtilities.getAncestorOfClass(CardPanel.class, component) instanceof CardPanel card) {
            Point place = SwingUtilities.convertPoint(component, 0, 0, card);
            Graphics g = graphics.create(0, 0, component.getWidth(), component.getHeight());
            g.translate(-place.x, -place.y);
            card.getBorder().paintBorder(card, g, 0, 0, card.getWidth(), card.getHeight());
            g.dispose();
        }
    }

    private static boolean isActive(JRootPane root) {
        Window window = SwingUtilities.getWindowAncestor(root);
        return window != null && window.isActive();
    }

    private static void paintTiles(Graphics graphics, JComponent component, Point place) {
        Graphics2D shown = (Graphics2D) graphics.create(0, 0, component.getWidth(), component.getHeight());
        HiDPIUtils.paintAtScale1x(shown, 0, 0, component.getWidth(), component.getHeight(),
                (g, x, y, width, height, scale) -> {
                    BufferedImage tile = TILES.computeIfAbsent((int) Math.round(TILE * scale), WindowGround::tile);
                    int size = tile.getWidth();
                    Rectangle clip = g.getClipBounds();
                    int left = firstTile(clip.x, (int) Math.round(place.x * scale), size);
                    for (int top = firstTile(clip.y, (int) Math.round(place.y * scale), size);
                            top < clip.y + clip.height; top += size) {
                        for (int at = left; at < clip.x + clip.width; at += size) {
                            g.drawImage(tile, at, top, null);
                        }
                    }
                });
        shown.dispose();
    }

    private static int firstTile(int shownFrom, int place, int size) {
        return shownFrom - Math.floorMod(shownFrom + place, size);
    }

    static BufferedImage tile(int size) {
        Color ground = UiColors.themed(GROUND, Color.BLACK);
        float[] grain = grain(size);
        float[] sorted = grain.clone();
        Arrays.sort(sorted);
        BufferedImage tile = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int light = -1;
                for (double share : AT_MOST) {
                    light += grain[y * size + x] > sorted[(int) (share * (sorted.length - 1))] ? 1 : 0;
                }
                tile.setRGB(x, y, lighter(ground, light));
            }
        }
        int dots = TILE / DOTS_APART;
        for (int row = 0; row < dots; row++) {
            for (int column = 0; column < dots; column++) {
                int x = (2 * column + 1) * size / (2 * dots);
                int y = (2 * row + 1) * size / (2 * dots);
                for (int i = 0; i < DOT.length; i++) {
                    tile.setRGB(x + i % 2, y + i / 2, lighter(ground, DOT[i]));
                }
            }
        }
        return tile;
    }

    private static float[] grain(int size) {
        Random random = new Random(SEED);
        float[] specks = new float[size * size];
        for (int i = 0; i < specks.length; i++) {
            specks[i] = random.nextFloat();
        }
        float[] grain = new float[specks.length];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int right = (x + 1) % size;
                int below = (y + 1) % size;
                grain[y * size + x] = specks[y * size + x] + specks[y * size + right] + specks[below * size + x]
                        + specks[below * size + right];
            }
        }
        return grain;
    }

    private static int lighter(Color color, int by) {
        return Math.clamp(color.getRed() + by, 0, 255) << 16 | Math.clamp(color.getGreen() + by, 0, 255) << 8
                | Math.clamp(color.getBlue() + by, 0, 255);
    }

    private WindowGround() {
    }
}
