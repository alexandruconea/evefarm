package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.Rectangle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmptyHintTest {

    private static Rectangle placeOf(EmptyHint hint, JComponent in, int width) {
        in.setSize(width, 200);
        in.doLayout();
        return hint.getBounds();
    }

    @Test
    void theHintIsInTheMiddleOfTheTableOnlyWhileThereAreNoRows() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DefaultTableModel rows = new DefaultTableModel(new Object[]{"Item", "Qty"}, 0);
            JTable table = new JTable(rows);
            EmptyHint hint = EmptyHint.in(table, "Nothing here yet.");

            Rectangle empty = placeOf(hint, table, 600);
            assertFalse(empty.isEmpty());
            assertEquals(300, empty.getCenterX(), 1);
            assertEquals(100, empty.getCenterY(), 1);

            rows.addRow(new Object[]{"Tritanium", 5});
            assertTrue(placeOf(hint, table, 600).isEmpty());

            rows.setRowCount(0);
            assertFalse(placeOf(hint, table, 600).isEmpty());
        });
    }

    @Test
    void theHintOfAListGoesAwayWithTheFirstLine() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DefaultListModel<String> lines = new DefaultListModel<>();
            JList<String> list = new JList<>(lines);
            EmptyHint hint = EmptyHint.in(list, "No groups yet.");
            assertFalse(placeOf(hint, list, 300).isEmpty());

            lines.addElement("Mining");
            assertTrue(placeOf(hint, list, 300).isEmpty());
        });
    }

    @Test
    void aLongHintIsWrappedWhereThereIsLittleRoom() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTable table = new JTable(0, 2);
            EmptyHint hint = EmptyHint.in(table, "Update downloads the contracts of all the characters added.");
            Rectangle wide = placeOf(hint, table, 1000);
            Rectangle narrow = placeOf(hint, table, 160);

            assertTrue(narrow.width <= 160 && narrow.x >= 0);
            assertTrue(narrow.height > wide.height);
        });
    }

    @Test
    void aNameWithSignsInItIsShownAsItIs() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            EmptyHint hint = EmptyHint.in(new JTable(0, 1), "No agents of <b>Fish & Chips</b>.\nTry another one.");

            assertTrue(hint.getText().contains("&lt;b&gt;Fish &amp; Chips&lt;/b&gt;.<br>Try"), hint.getText());
        });
    }
}
