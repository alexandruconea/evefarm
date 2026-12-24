package com.evefarm.ui;

import com.evefarm.db.dao.TableColumnStateDao;
import com.evefarm.ui.column.ColumnRowSorter;
import com.evefarm.ui.column.ColumnTableModel;
import com.evefarm.ui.column.ColumnVisibilitySupport;
import com.evefarm.ui.column.ColumnWidthMemory;

import javax.swing.JTable;
import javax.swing.table.TableRowSorter;

final class SortableTables {

    static <M extends ColumnTableModel<?>> TableRowSorter<M> sorterOf(M model) {
        return new ColumnRowSorter<>(model);
    }

    static <M extends ColumnTableModel<?>> TableRowSorter<M> install(JTable table, M model) {
        TableRowSorter<M> sorter = sorterOf(model);
        table.setModel(model);
        table.setRowSorter(sorter);
        return sorter;
    }

    static <M extends ColumnTableModel<?>> TableRowSorter<M> withWidths(JTable table, M model, String key,
                                                                        TableColumnStateDao dao) {
        TableRowSorter<M> sorter = install(table, model);
        TableStyler.style(table);
        ColumnWidthMemory.install(table, key, dao);
        return sorter;
    }

    static <M extends ColumnTableModel<?>> TableRowSorter<M> withColumnChooser(JTable table, M model, String key,
                                                                               TableColumnStateDao dao) {
        TableRowSorter<M> sorter = install(table, model);
        chooseColumns(table, model, key, dao);
        return sorter;
    }

    static void chooseColumns(JTable table, ColumnTableModel<?> model, String key, TableColumnStateDao dao) {
        TableStyler.style(table);
        ColumnVisibilitySupport.install(table, model, key, dao);
    }

    private SortableTables() {
    }
}
