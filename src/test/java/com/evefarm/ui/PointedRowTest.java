package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ComponentEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PointedRowTest {

    @Test
    void theRowUnderThePointerIsTintedAlsoAfterTheTableScrolls() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTable table = new JTable(100, 2);
            TableStyler.style(table);
            JViewport viewport = new JViewport();
            viewport.setSize(200, 260);
            viewport.setView(table);
            table.setSize(200, 100 * table.getRowHeight());

            Mouse.move(table, table.getCellRect(3, 0, true));
            assertEquals(3, PointedRow.of(table));
            assertNotEquals(TableStyler.rowBackground(table, 5), TableStyler.rowBackground(table, 3));

            viewport.setViewPosition(new Point(0, 10 * table.getRowHeight()));
            table.dispatchEvent(new ComponentEvent(table, ComponentEvent.COMPONENT_MOVED));
            assertEquals(13, PointedRow.of(table), "the pointer stayed, the rows moved under it");

            Mouse.leave(table);
            assertEquals(-1, PointedRow.of(table));
        });
    }

    @Test
    void theEmptySpaceUnderAListIsNoRow() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JList<String> list = new JList<>(new String[]{"Main plan", "Mining"});
            list.setSize(200, 300);
            PointedRow.install(list);

            Mouse.move(list, list.getCellBounds(1, 1));
            assertEquals(1, PointedRow.of(list));
            assertEquals("Mining", PointedRow.thingAt(list, list.getCellBounds(1, 1).getLocation()));

            Mouse.move(list, new Rectangle(10, 250, 20, 20));
            assertEquals(-1, PointedRow.of(list));
            assertNull(PointedRow.thingAt(list, new Point(10, 250)));
        });
    }
}
