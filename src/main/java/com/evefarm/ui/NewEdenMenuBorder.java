package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatPopupMenuBorder;
import com.formdev.flatlaf.ui.FlatUIUtils;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;

public final class NewEdenMenuBorder extends FlatPopupMenuBorder {

    private static final int CORNER = 8;

    @Override
    public void paintBorder(Component menu, Graphics graphics, int x, int y, int width, int height) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        Path2D beyond = new Path2D.Double();
        beyond.moveTo(x + width, y + height - CORNER);
        beyond.lineTo(x + width, y + height);
        beyond.lineTo(x + width - CORNER, y + height);
        beyond.closePath();
        g.setColor(UiColors.themed("Panel.background", Color.BLACK));
        g.fill(beyond);
        g.setColor(getLineColor());
        g.draw(Shapes.cutBox(x + 0.5, y + 0.5, width - 1, height - 1, CORNER));
        g.dispose();
    }
}
