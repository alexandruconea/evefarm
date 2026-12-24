package com.evefarm.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.List;

final class StarMapLegend {

    private static final int PADDING = 8;
    private static final int DOT = 10;
    private static final int STEP = 14;
    private static final int GAP = 5;
    private static final int ENTRY_GAP = 14;
    private static final int ROOM_BESIDE = 62;

    static Dimension size(StarMapLook look, Component component) {
        FontMetrics metrics = component.getFontMetrics(component.getFont());
        StarMapLook.Scale scale = look.legendScale();
        List<StarMapLook.LegendEntry> entries = look.legend();
        if (scale == null && entries.isEmpty()) {
            return new Dimension();
        }
        int width = scale == null
                ? entries.stream().mapToInt(entry -> width(entry, metrics)).sum() - ENTRY_GAP
                : metrics.stringWidth(scale.from()) + metrics.stringWidth(scale.to()) + STEP * scale.steps().size()
                        + 2 * GAP;
        int rows = 1;
        if (scale == null && width + 2 * PADDING > component.getWidth() - ROOM_BESIDE) {
            rows = entries.size();
            width = entries.stream().mapToInt(entry -> width(entry, metrics)).max().orElse(0) - ENTRY_GAP;
        }
        return new Dimension(width + 2 * PADDING, rows * metrics.getHeight() + 10);
    }

    private static int width(StarMapLook.LegendEntry entry, FontMetrics metrics) {
        return DOT + GAP + metrics.stringWidth(entry.text()) + ENTRY_GAP;
    }

    static void paint(Graphics2D g, StarMapLook look, Component component, int left, int top) {
        Dimension size = size(look, component);
        if (size.width == 0) {
            return;
        }
        FontMetrics metrics = component.getFontMetrics(component.getFont());
        int baseline = top + 5 + metrics.getAscent();
        double dotTop = top + 5 + (metrics.getHeight() - DOT) / 2.0;
        int x = left + PADDING;
        g.setFont(component.getFont());
        g.setColor(look.colors().card());
        g.fill(Shapes.box(left, top, size.width, size.height, 10));
        if (look.legendScale() == null) {
            boolean oneBelowTheOther = size.height > metrics.getHeight() + 10;
            for (StarMapLook.LegendEntry entry : look.legend()) {
                g.setColor(entry.color());
                g.fill(new Ellipse2D.Double(x, dotTop, DOT, DOT));
                g.setColor(look.colors().foreground());
                g.drawString(entry.text(), x + DOT + GAP, baseline);
                if (oneBelowTheOther) {
                    baseline += metrics.getHeight();
                    dotTop += metrics.getHeight();
                } else {
                    x += width(entry, metrics);
                }
            }
            return;
        }
        g.setColor(look.colors().muted());
        g.drawString(look.legendScale().from(), x, baseline);
        x += metrics.stringWidth(look.legendScale().from()) + GAP;
        for (Color step : look.legendScale().steps()) {
            g.setColor(step);
            g.fill(Shapes.cell(x, dotTop, STEP - 2, DOT, 4));
            x += STEP;
        }
        g.setColor(look.colors().muted());
        g.drawString(look.legendScale().to(), x + GAP, baseline);
    }

    static Dimension ringsSize(List<StarMapLook.LegendEntry> rings, Component component) {
        FontMetrics metrics = component.getFontMetrics(component.getFont());
        return rings.isEmpty() ? new Dimension() : new Dimension(rings.stream()
                .mapToInt(ring -> width(ring, metrics)).sum() - ENTRY_GAP + 2 * PADDING, metrics.getHeight() + 10);
    }

    static void paintRings(Graphics2D g, StarMapColors colors, List<StarMapLook.LegendEntry> rings,
                           Component component, int left, int top) {
        if (rings.isEmpty()) {
            return;
        }
        Dimension size = ringsSize(rings, component);
        FontMetrics metrics = component.getFontMetrics(component.getFont());
        int x = left + PADDING;
        g.setFont(component.getFont());
        g.setColor(colors.card());
        g.fill(Shapes.box(left, top, size.width, size.height, 10));
        g.setStroke(new BasicStroke(2));
        for (StarMapLook.LegendEntry ring : rings) {
            g.setColor(ring.color());
            g.draw(new Ellipse2D.Double(x + 1, top + (size.height - DOT) / 2.0 + 1, DOT - 2, DOT - 2));
            g.setColor(colors.foreground());
            g.drawString(ring.text(), x + DOT + GAP, top + 5 + metrics.getAscent());
            x += width(ring, metrics);
        }
    }

    private StarMapLegend() {
    }
}
