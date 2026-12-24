package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.Icon;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;

record Swatch(Color color, int size) implements Icon {

    private static final int DOT = 10;

    static Swatch dot(Color color) {
        return new Swatch(color, DOT);
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        g.setColor(color);
        g.fillOval(x, y, size, size);
        g.dispose();
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }
}
