package com.evefarm.ui;

import com.evefarm.ui.StarMapFacts.Fact;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

record StarMapCard(String title, String badge, Color badgeColor, String detail, List<Fact> facts) {

    private static final int PADDING = 12;
    private static final int COLUMN_GAP = 20;
    private static final int LONGEST_VALUE = 220;
    private static final int EDGE = 8;

    void paint(Graphics2D g, Component component, StarMapColors colors, Rectangle buttons, double anchorX,
               double anchorY, double gap) {
        Font font = component.getFont();
        Font bold = font.deriveFont(Font.BOLD, font.getSize2D() + 1);
        FontMetrics metrics = component.getFontMetrics(font);
        FontMetrics large = component.getFontMetrics(bold);
        Dimension size = size(metrics, large);
        Rectangle area = place(size, component.getSize(), buttons, anchorX, anchorY, gap);
        paintBox(g, colors, area);

        int left = area.x + PADDING;
        int right = area.x + area.width - PADDING;
        int y = area.y + PADDING + large.getAscent();
        g.setFont(bold);
        g.setColor(colors.foreground());
        g.drawString(title, left, y);
        g.setColor(badgeColor);
        g.drawString(badge, right - large.stringWidth(badge), y);
        g.setFont(font);
        g.setColor(colors.muted());
        y += metrics.getHeight();
        g.drawString(detail, left, y);
        y += PADDING / 2;
        for (Fact fact : facts) {
            y += metrics.getHeight();
            g.setColor(colors.muted());
            g.drawString(fact.name(), left, y);
            String value = shortened(fact.value(), metrics);
            g.setColor(colors.foreground());
            g.drawString(value, right - metrics.stringWidth(value), y);
        }
    }

    static void paintBox(Graphics2D g, StarMapColors colors, Rectangle area) {
        RoundRectangle2D shape = new RoundRectangle2D.Double(area.x + 0.5, area.y + 0.5, area.width - 1,
                area.height - 1, 12, 12);
        g.setColor(colors.card());
        g.fill(shape);
        g.setColor(colors.border());
        g.setStroke(new BasicStroke(1));
        g.draw(shape);
    }

    private Dimension size(FontMetrics metrics, FontMetrics large) {
        int width = Math.max(large.stringWidth(title) + COLUMN_GAP + large.stringWidth(badge),
                metrics.stringWidth(detail));
        for (Fact fact : facts) {
            width = Math.max(width, metrics.stringWidth(fact.name()) + COLUMN_GAP
                    + metrics.stringWidth(shortened(fact.value(), metrics)));
        }
        int lines = 1 + facts.size();
        return new Dimension(width + 2 * PADDING, large.getAscent() + lines * metrics.getHeight()
                + metrics.getDescent() + (facts.isEmpty() ? 0 : PADDING / 2) + 2 * PADDING);
    }

    static String shortened(String text, FontMetrics metrics) {
        if (metrics.stringWidth(text) <= LONGEST_VALUE) {
            return text;
        }
        int length = text.length();
        while (length > 1 && metrics.stringWidth(text.substring(0, length) + "…") > LONGEST_VALUE) {
            length--;
        }
        return text.substring(0, length).stripTrailing() + "…";
    }

    static Rectangle place(Dimension size, Dimension room, Rectangle buttons, double anchorX, double anchorY,
                           double gap) {
        double right = anchorX + gap;
        double x = right + size.width + EDGE > room.width && anchorX - gap - size.width >= EDGE
                ? anchorX - gap - size.width : right;
        int lowest = Math.max(EDGE, room.height - size.height - EDGE);
        Rectangle area = new Rectangle((int) Math.clamp(x, EDGE, Math.max(EDGE, room.width - size.width - EDGE)),
                (int) Math.clamp(anchorY - size.height / 2.0, EDGE, lowest), size.width, size.height);
        if (area.intersects(buttons)) {
            area.y = Math.max(EDGE, buttons.y - EDGE - size.height);
        }
        return area;
    }
}
