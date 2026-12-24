package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.Locale;

final class ShareBar extends JComponent {

    private static final int THICKNESS = 6;
    private static final int SHORTEST = 60;
    private static final int TRACK_ALPHA = 24;
    private static final double SMALLEST_NAMED = 0.0005;

    private final double share;

    ShareBar(double share) {
        this.share = share;
        setPreferredSize(new Dimension(SHORTEST, THICKNESS));
        setMinimumSize(getPreferredSize());
    }

    static String text(double share) {
        if (share <= 0) {
            return "";
        }
        return share < SMALLEST_NAMED ? "<0.1%" : String.format(Locale.US, "%.1f%%", share * 100);
    }

    static double filled(double share, double width) {
        return share <= 0 ? 0 : Math.min(width, Math.max(THICKNESS, share * width));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        double y = (getHeight() - THICKNESS) / 2.0;
        double width = filled(share, getWidth());
        paint(g, UiColors.withAlpha(getForeground(), TRACK_ALPHA), y, getWidth());
        if (Shapes.cutCorners()) {
            Glow.bar(g, Icons.accent(), y, width, THICKNESS);
        } else {
            paint(g, Icons.accent(), y, width);
        }
        g.dispose();
    }

    private static void paint(Graphics2D g, Color color, double y, double width) {
        g.setColor(color);
        g.fill(Shapes.cell(0, y, width, THICKNESS, THICKNESS));
    }
}
