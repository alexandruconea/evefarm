package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.TableColumnStateDao;
import com.evefarm.ui.column.ColumnDef;
import com.evefarm.ui.column.ColumnTableModel;
import com.evefarm.ui.column.Isk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JTable;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.table.TableColumn;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SortableTablesTest {

    private record Bounty(String officer, Double isk) {
    }

    private static final List<ColumnDef<Bounty>> COLUMNS = List.of(
            new ColumnDef<>("officer", "Officer", String.class, Bounty::officer, "The officer"),
            new ColumnDef<>("bounty", "Officer Bounty", Isk.class, r -> Isk.of(r.isk()), "The officer's bounty"));

    private final Database database = new Database(":memory:");

    @BeforeEach
    void setUp() {
        MigrationRunner.run(database);
    }

    private List<Object> shownColumns(String key) {
        ColumnTableModel<Bounty> model = new ColumnTableModel<>(COLUMNS);
        JTable table = new JTable(model);
        SortableTables.withColumnChooser(table, model, key, new TableColumnStateDao(database));
        return Collections.list(table.getColumnModel().getColumns()).stream()
                .map(TableColumn::getHeaderValue).toList();
    }

    @Test
    void aTableIsNeverLeftWithoutColumns() {
        TableColumnStateDao dao = new TableColumnStateDao(database);
        dao.save("chosen", List.of("bounty", "removedColumn"));
        dao.save("hidden", List.of());
        dao.save("renamed", List.of("removedColumn"));

        assertEquals(List.of("Officer Bounty"), shownColumns("chosen"));
        assertEquals(List.of("Officer", "Officer Bounty"), shownColumns("hidden"));
        assertEquals(List.of("Officer", "Officer Bounty"), shownColumns("renamed"));
    }

    @Test
    void amountsSortByTheirValueWithEmptyOnesFirst() {
        ColumnTableModel<Bounty> model = new ColumnTableModel<>(COLUMNS);
        model.setRows(List.of(new Bounty("Estamel", 900_000_000.0), new Bounty("Vepas", 1_200_000_000.0),
                new Bounty("Tobias", 95_000_000.0), new Bounty("Unknown", null)));
        JTable table = new JTable(model);

        SortableTables.withWidths(table, model, "officers", new TableColumnStateDao(database));
        table.getRowSorter().setSortKeys(List.of(new RowSorter.SortKey(1, SortOrder.ASCENDING)));

        assertEquals(List.of("Unknown", "Tobias", "Estamel", "Vepas"), List.of(table.getValueAt(0, 0),
                table.getValueAt(1, 0), table.getValueAt(2, 0), table.getValueAt(3, 0)));
    }
}
