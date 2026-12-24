package com.evefarm.ui;

import javax.swing.JComponent;
import javax.swing.JMenuBar;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;

final class BarLine {

    static final int ABOVE = 36;
    static final int BELOW = 7;
    static final int ROOM = BELOW + 1;

    private static final int SIDE = 8;
    private static final int NARROWEST_LIGHT = 34;
    private static final int ROOM_OF_A_BUTTON = 2;
    private static final int BETWEEN_GROUPS = 16;
    private static final int STEPS = 8;

    static boolean carries(Component part) {
        return Shapes.cutCorners() && SwingUtilities.getAncestorOfClass(JMenuBar.class, part) != null;
    }

    static void paint(Graphics g, int y, int width) {
        g.setColor(color());
        g.fillRect(0, y, width, 1);
    }

    static void paintAlong(JComponent bar, Graphics g) {
        paint(g, bar.getHeight() - ROOM, bar.getWidth());
    }

    static void paintBetweenGroups(JComponent gap, Graphics g) {
        g.setColor(color());
        g.fillRect(gap.getWidth() / 2, (gap.getHeight() - ROOM - BETWEEN_GROUPS) / 2 + 1, 1, BETWEEN_GROUPS);
    }

    private static Color color() {
        return UiColors.themed("MenuBar.borderColor", Color.DARK_GRAY);
    }

    static void light(Graphics g, int x, int y, int width, float level) {
        Glow.rise((Graphics2D) g, Icons.accent(), x, y, width, level);
    }

    static void lightUnder(JComponent part, Graphics g, float level) {
        int line = part.getHeight() - (carries(part) ? ROOM : ROOM_OF_A_BUTTON);
        int side = Math.clamp((part.getWidth() - NARROWEST_LIGHT) / 2, 0, SIDE);
        light(g, side, line, part.getWidth() - 2 * side, level);
    }

    static void mark(Graphics g, int x, int y, int width) {
        Glow.line((Graphics2D) g, Icons.accent(), x, y - 1, width, 1);
    }

    static void markUnder(JComponent part, Graphics g) {
        mark(g, SIDE, part.getHeight() - ROOM, part.getWidth() - 2 * SIDE);
    }

    static Color nameAt(float level) {
        return lit(UIManager.getColor("TabbedPane.foreground"), level);
    }

    static Color lit(Color resting, float level) {
        return new ColorUIResource(UiColors.blend(UIManager.getColor("TabbedPane.selectedForeground"), resting,
                Math.round(level * STEPS) / (double) STEPS));
    }

    private BarLine() {
    }
}
