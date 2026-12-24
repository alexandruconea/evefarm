package com.evefarm.ui;

import com.evefarm.service.ItemIconService;

import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.function.Consumer;

final class EveEntityCells {

    private static final int ICON_TEXT_GAP = 6;

    private EveEntityCells() {
    }

    static void install(JTable table, ItemIconService icons) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column);
                setIcon(value instanceof EveEntity entity
                        ? icons.liveImage(entity.image(), ItemIconService.RENDER_SIZE) : null);
                setIconTextGap(ICON_TEXT_GAP);
                if (!isSelected) {
                    setBackground(TableStyler.rowBackground(t, row));
                }
                return this;
            }
        };
        renderer.putClientProperty("html.disable", Boolean.TRUE);
        table.setDefaultRenderer(EveEntity.class, renderer);
    }

    static void installStandingsLinks(JTable table, Consumer<EveEntity> open) {
        Clicks.onLinks(table, point -> linkAt(table, point), entity -> "Show " + entity.name() + " in Standings", open);
    }

    private static EveEntity linkAt(JTable table, Point point) {
        int row = table.rowAtPoint(point);
        int column = table.columnAtPoint(point);
        if (row < 0 || column < 0 || !(table.getValueAt(row, column) instanceof EveEntity entity)
                || !entity.linked()) {
            return null;
        }
        Rectangle cell = table.getCellRect(row, column, false);
        Component shown = table.prepareRenderer(table.getCellRenderer(row, column), row, column);
        return point.x - cell.x <= shown.getPreferredSize().width ? entity : null;
    }
}
