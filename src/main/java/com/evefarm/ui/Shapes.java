package com.evefarm.ui;

import javax.swing.UIManager;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

final class Shapes {

    static final String CUT_CORNERS = "Component.cutCorners";

    static boolean cutCorners() {
        return UIManager.getBoolean(CUT_CORNERS);
    }

    static Shape box(double x, double y, double width, double height, double arc) {
        return cutCorners() ? cutBox(x, y, width, height, arc)
                : new RoundRectangle2D.Double(x, y, width, height, arc, arc);
    }

    static Shape cell(double x, double y, double width, double height, double arc) {
        return cutCorners() ? new Rectangle2D.Double(x, y, width, height)
                : new RoundRectangle2D.Double(x, y, width, height, arc, arc);
    }

    static Path2D cutBox(double x, double y, double width, double height, double corner) {
        double cut = Math.max(0, Math.min(corner, Math.min(width, height) / 2));
        Path2D box = new Path2D.Double();
        box.moveTo(x, y);
        box.lineTo(x + width, y);
        box.lineTo(x + width, y + height - cut);
        box.lineTo(x + width - cut, y + height);
        box.lineTo(x, y + height);
        box.closePath();
        return box;
    }

    private Shapes() {
    }
}
