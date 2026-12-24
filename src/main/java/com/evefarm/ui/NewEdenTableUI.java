package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatTableUI;

import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;

public final class NewEdenTableUI extends FlatTableUI {

    private static final int MARK = 2;

    public static ComponentUI createUI(JComponent table) {
        return new NewEdenTableUI();
    }

    @Override
    public void update(Graphics g, JComponent component) {
        if (component.isOpaque() && WindowGround.matches(component)) {
            WindowGround.paintUnderRows(g, component);
            paint(g, component);
        } else {
            super.update(g, component);
        }
    }

    @Override
    public void paint(Graphics g, JComponent component) {
        super.paint(g, component);
        Rectangle shown = g.getClipBounds();
        int first = shown == null || shown.x >= MARK ? -1 : table.rowAtPoint(new Point(0, Math.max(0, shown.y)));
        if (first < 0) {
            return;
        }
        g.setColor(Icons.accent());
        for (int row = first; row < table.getRowCount(); row++) {
            Rectangle place = table.getCellRect(row, 0, true);
            if (place.y >= shown.y + shown.height) {
                return;
            }
            if (table.isRowSelected(row)) {
                g.fillRect(0, place.y, MARK, place.height);
            }
        }
    }
}
