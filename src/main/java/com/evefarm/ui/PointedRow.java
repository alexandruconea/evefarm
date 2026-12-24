package com.evefarm.ui;

import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JTable;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;

final class PointedRow {

    private static final String KEY = "PointedRow";
    private static final int NONE = -1;

    private final JComponent component;
    private final ToIntFunction<Point> rowAt;
    private final IntFunction<Rectangle> place;
    private Point pointer;

    private PointedRow(JComponent component, ToIntFunction<Point> rowAt, IntFunction<Rectangle> place) {
        this.component = component;
        this.rowAt = rowAt;
        this.place = place;
    }

    static void install(JTable table) {
        new PointedRow(table, table::rowAtPoint, row -> {
            Rectangle cell = table.getCellRect(row, 0, true);
            return new Rectangle(0, cell.y, table.getWidth(), cell.height);
        }).listen();
    }

    static void install(JList<?> list) {
        new PointedRow(list, point -> at(list, point), row -> list.getCellBounds(row, row)).listen();
    }

    static int of(JComponent component) {
        return component.getClientProperty(KEY) instanceof Integer row ? row : NONE;
    }

    static int at(JList<?> list, Point point) {
        int row = list.locationToIndex(point);
        Rectangle cell = row < 0 ? null : list.getCellBounds(row, row);
        return cell != null && cell.contains(point) ? row : NONE;
    }

    static <T> T thingAt(JList<T> list, Point point) {
        int row = at(list, point);
        return row == NONE ? null : list.getModel().getElementAt(row);
    }

    private void listen() {
        if (component.getClientProperty(KEY) != null) {
            return;
        }
        component.putClientProperty(KEY, NONE);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                moveTo(e.getPoint());
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                moveTo(e.getPoint());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                moveTo(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                moveTo(null);
            }
        };
        component.addMouseListener(mouse);
        component.addMouseMotionListener(mouse);
        component.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentMoved(ComponentEvent e) {
                update();
            }
        });
    }

    private void moveTo(Point point) {
        pointer = point == null ? null : new Point(point.x + component.getX(), point.y + component.getY());
        update();
    }

    private void update() {
        int before = of(component);
        int now = pointer == null ? NONE
                : rowAt.applyAsInt(new Point(pointer.x - component.getX(), pointer.y - component.getY()));
        if (now != before) {
            component.putClientProperty(KEY, now);
            repaint(before);
            repaint(now);
        }
    }

    private void repaint(int row) {
        Rectangle area = row == NONE ? null : place.apply(row);
        if (area != null) {
            component.repaint(area);
        }
    }
}
