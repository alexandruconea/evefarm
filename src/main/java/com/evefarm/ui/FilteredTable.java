package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.ui.column.ColumnCopySupport;
import com.evefarm.ui.column.ColumnTableModel;
import com.evefarm.ui.filter.FilterBarPanel;

import javax.swing.GroupLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.LayoutStyle;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

final class FilteredTable<R> {

    static final String NOTHING_MATCHES = "Nothing here matches the search and the filters.";

    private final JTable table;
    private final ColumnTableModel<R> tableModel;
    private final TableRowSorter<ColumnTableModel<R>> sorter;
    private final FilterBarPanel filterBarPanel;
    private final Runnable onFiltered;
    private final EmptyHint hint;
    private String emptyText = "";

    FilteredTable(AppContext appContext, String panelKey, ColumnTableModel<R> tableModel, JTable table,
                  JPanel filterBarContainer) {
        this(appContext, panelKey, tableModel, table, filterBarContainer, () -> {
        });
    }

    FilteredTable(AppContext appContext, String panelKey, ColumnTableModel<R> tableModel, JTable table,
                  JPanel filterBarContainer, Runnable onFiltered) {
        this(appContext, panelKey, tableModel, SortableTables.install(table, tableModel), table, filterBarContainer,
                onFiltered);
    }

    FilteredTable(AppContext appContext, String panelKey, ColumnTableModel<R> tableModel,
                  TableRowSorter<ColumnTableModel<R>> sorter, JTable table, JPanel filterBarContainer,
                  Runnable onFiltered) {
        this.table = table;
        this.tableModel = tableModel;
        this.sorter = sorter;
        this.onFiltered = onFiltered;
        ColumnTableModel<?> shown = (ColumnTableModel<?>) table.getModel();
        SortableTables.chooseColumns(table, shown, panelKey, appContext.tableColumnStateDao);
        EveEntityCells.install(table, appContext.itemIconService);
        ColumnCopySupport.install(table, shown);
        hint = EmptyHint.in(table);

        filterBarPanel = new FilterBarPanel(panelKey, tableModel.columnNames(), table, sorter,
                appContext.savedFilterDao);
        filterBarPanel.setOnFilterChanged(() -> {
            applyFilter();
            table.scrollRectToVisible(new Rectangle(0, 0, 1, 1));
        });
        filterBarContainer.setLayout(new BorderLayout());
        filterBarContainer.add(filterBarPanel, BorderLayout.CENTER);
    }

    static void layOut(JPanel panel, JPanel filterBarContainer, JComponent table, JComponent bottom) {
        GroupLayout layout = new GroupLayout(panel);
        panel.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING)
                    .addComponent(filterBarContainer, GroupLayout.DEFAULT_SIZE, 880, Short.MAX_VALUE)
                    .addComponent(table, GroupLayout.DEFAULT_SIZE, 880, Short.MAX_VALUE)
                    .addComponent(bottom, GroupLayout.DEFAULT_SIZE, 880, Short.MAX_VALUE))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(filterBarContainer, GroupLayout.PREFERRED_SIZE, GroupLayout.DEFAULT_SIZE, GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(table, GroupLayout.DEFAULT_SIZE, 380, Short.MAX_VALUE)
                .addPreferredGap(LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(bottom, GroupLayout.PREFERRED_SIZE, GroupLayout.DEFAULT_SIZE, GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
    }

    void setEmptyText(String text) {
        emptyText = text;
    }

    void showRows(List<R> rows) {
        boolean showsAll = sorter.getRowFilter() == null || tableModel.getRowCount() == 0;
        tableModel.setRows(rows);
        if (showsAll) {
            TableStyler.packColumns(table);
        }
        applyFilter();
    }

    List<R> visibleRows() {
        List<R> visible = new ArrayList<>(sorter.getViewRowCount());
        for (int row = 0; row < sorter.getViewRowCount(); row++) {
            visible.add(tableModel.rowAt(sorter.convertRowIndexToModel(row)));
        }
        return visible;
    }

    boolean reveal(Predicate<R> wanted) {
        List<R> rows = tableModel.rows();
        int index = IntStream.range(0, rows.size()).filter(i -> wanted.test(rows.get(i))).findFirst().orElse(-1);
        if (index < 0) {
            return false;
        }
        if (table.convertRowIndexToView(index) < 0) {
            filterBarPanel.clearAll();
        }
        int row = table.convertRowIndexToView(index);
        table.setRowSelectionInterval(row, row);
        if (table.getColumnCount() > 0) {
            table.setColumnSelectionInterval(0, table.getColumnCount() - 1);
        }
        Rectangle middle = table.getCellRect(row, 0, true);
        middle.grow(0, Math.max(0, (table.getVisibleRect().height - middle.height) / 2));
        table.scrollRectToVisible(middle);
        return true;
    }

    private void applyFilter() {
        sorter.setRowFilter(filterBarPanel.buildRowFilter());
        filterBarPanel.setRowCounts(sorter.getViewRowCount(), tableModel.getRowCount());
        hint.say(tableModel.getRowCount() == 0 ? emptyText : NOTHING_MATCHES);
        onFiltered.run();
    }
}
