package com.evefarm.ui.column;

import org.junit.jupiter.api.Test;

import javax.swing.JTable;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ColumnTableModelTest {

    @Test
    void theRowShownIsKnownAlsoAfterSorting() {
        ColumnTableModel<String> model = new ColumnTableModel<>(List.of(
                new ColumnDef<>("system", "System", String.class, system -> system, "")));
        model.setRows(List.of("Jita", "Amarr"));
        JTable table = new JTable(model);
        table.setAutoCreateRowSorter(true);
        assertEquals("Jita", model.shownAt(table, 0));

        table.getRowSorter().toggleSortOrder(0);

        assertEquals("Amarr", model.shownAt(table, 0));
        assertEquals("Jita", model.shownAt(table, 1));
        assertNull(model.shownAt(table, -1));
    }
}
