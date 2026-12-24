package com.evefarm.ui;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Cursor;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.function.Consumer;
import java.util.function.Function;

final class Clicks<T> extends MouseAdapter {

    private enum Wanted { EACH, FIRST, SECOND, ODD }

    private final Wanted wanted;
    private final Function<Point, T> thingAt;
    private final Consumer<T> action;
    private T clickedBefore;
    private T pressed;

    private Clicks(Wanted wanted, Function<Point, T> thingAt, Consumer<T> action) {
        this.wanted = wanted;
        this.thingAt = thingAt;
        this.action = action;
    }

    static <T> void each(JComponent component, Function<Point, T> thingAt, Consumer<T> action) {
        component.addMouseListener(new Clicks<>(Wanted.EACH, thingAt, action));
    }

    static <T> void twice(JComponent component, Function<Point, T> thingAt, Consumer<T> action) {
        component.addMouseListener(new Clicks<>(Wanted.SECOND, thingAt, action));
    }

    static <T> void onCards(JComponent component, Function<Point, T> cardAt, Consumer<T> toggle) {
        component.addMouseListener(new Clicks<>(Wanted.ODD, cardAt, toggle));
    }

    static <T> void onLinks(JComponent component, Function<Point, T> linkAt, Function<T, String> toolTip,
                            Consumer<T> open) {
        component.addMouseListener(new Clicks<>(Wanted.FIRST, linkAt, open));
        component.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                T link = linkAt.apply(e.getPoint());
                component.setCursor(link == null ? null : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                component.setToolTipText(link == null ? null : toolTip.apply(link));
            }
        });
    }

    @Override
    public void mousePressed(MouseEvent e) {
        if (!SwingUtilities.isLeftMouseButton(e)) {
            return;
        }
        T thing = thingAt.apply(e.getPoint());
        boolean isWanted = switch (wanted) {
            case EACH -> true;
            case FIRST -> e.getClickCount() == 1;
            case SECOND -> e.getClickCount() == 2 && thing != null && thing.equals(clickedBefore);
            case ODD -> e.getClickCount() % 2 == 1 && !e.isShiftDown() && !e.isControlDown() && !e.isMetaDown();
        };
        clickedBefore = e.getClickCount() == 1 ? thing : null;
        pressed = isWanted ? thing : null;
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (!SwingUtilities.isLeftMouseButton(e)) {
            return;
        }
        T thing = pressed;
        pressed = null;
        if (thing != null && thing.equals(thingAt.apply(e.getPoint()))) {
            action.accept(thing);
        }
    }
}
