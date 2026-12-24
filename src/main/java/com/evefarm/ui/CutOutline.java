package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatUIUtils;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.Line2D;

final class CutOutline {

    static final int CORNER = 8;

    private static final int HALO = 70;

    static void paint(Graphics graphics, int x, int y, int width, int height, float edge, Paint line, Color corner,
                      Color halo) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        double left = x + edge + 0.5;
        double top = y + edge + 0.5;
        double wide = width - 2 * edge - 1;
        double tall = height - 2 * edge - 1;
        if (halo != null) {
            g.setStroke(new BasicStroke(3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
            g.setColor(UiColors.withAlpha(halo, HALO));
            g.draw(Shapes.cutBox(left, top, wide, tall, CORNER));
        }
        g.setStroke(new BasicStroke(1f));
        g.setPaint(line);
        g.draw(Shapes.cutBox(left, top, wide, tall, CORNER));
        if (corner != null) {
            g.setColor(corner);
            g.draw(new Line2D.Double(left + wide, top + tall - CORNER, left + wide - CORNER, top + tall));
        }
        g.dispose();
    }

    private CutOutline() {
    }
}
