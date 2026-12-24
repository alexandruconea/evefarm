package com.evefarm.ui;

import javax.swing.Icon;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

final class LinkCells {

    interface Link {

        boolean linked();

        String hint();
    }

    private static final String ACTIONS = "evefarm.linkActions";
    private static final int ICON_TEXT_GAP = 6;
    private static final int ICON_HIT_WIDTH = 1 + Icons.BLANK.getIconWidth() + ICON_TEXT_GAP / 2;

    private LinkCells() {
    }

    static <L extends Link> void install(JTable table, Class<L> type, Icon icon, Consumer<L> open) {
        table.setDefaultRenderer(type, renderer(icon));
        actions(table).put(type, link -> open.accept(type.cast(link)));
    }

    private static DefaultTableCellRenderer renderer(Icon icon) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column);
                setIcon(value instanceof Link link && link.linked() ? icon : null);
                setIconTextGap(ICON_TEXT_GAP);
                if (!isSelected) {
                    setBackground(TableStyler.rowBackground(t, row));
                }
                return this;
            }
        };
        renderer.putClientProperty("html.disable", Boolean.TRUE);
        return renderer;
    }

    @SuppressWarnings("unchecked")
    private static Map<Class<?>, Consumer<Link>> actions(JTable table) {
        if (table.getClientProperty(ACTIONS) instanceof Map<?, ?> installed) {
            return (Map<Class<?>, Consumer<Link>>) installed;
        }
        Map<Class<?>, Consumer<Link>> actions = new HashMap<>();
        table.putClientProperty(ACTIONS, actions);
        Clicks.onLinks(table, point -> underIcon(table, point), Link::hint,
                link -> actions.get(link.getClass()).accept(link));
        return actions;
    }

    static Link underIcon(JTable table, Point point) {
        int row = table.rowAtPoint(point);
        int column = table.columnAtPoint(point);
        if (row < 0 || column < 0 || !(table.getValueAt(row, column) instanceof Link link) || !link.linked()) {
            return null;
        }
        Rectangle cell = table.getCellRect(row, column, false);
        return point.x - cell.x <= ICON_HIT_WIDTH ? link : null;
    }
}
