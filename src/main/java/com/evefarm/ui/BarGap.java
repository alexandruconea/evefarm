package com.evefarm.ui;

import javax.swing.JComponent;
import java.awt.Dimension;
import java.awt.Graphics;

final class BarGap extends JComponent {

    private static final int WIDTH = 12;

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(WIDTH, 0);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(WIDTH, Short.MAX_VALUE);
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (Shapes.cutCorners()) {
            BarLine.paintBetweenGroups(this, g);
        }
    }
}
