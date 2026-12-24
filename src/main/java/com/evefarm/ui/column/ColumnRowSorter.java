package com.evefarm.ui.column;

import javax.swing.Icon;
import javax.swing.table.TableRowSorter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ColumnRowSorter<M extends ColumnTableModel<?>> extends TableRowSorter<M> {

    private final Map<Integer, Object[]> sortedCells = new HashMap<>();

    public ColumnRowSorter(M model) {
        super(model);
        setModelWrapper(new Cells(model));
        List<? extends ColumnDef<?>> columns = model.columns();
        for (int i = 0; i < columns.size(); i++) {
            Class<?> type = columns.get(i).type();
            if (type == String.class) {
                setComparator(i, NumericAwareComparator.INSTANCE);
            } else if (Icon.class.isAssignableFrom(type)) {
                setSortable(i, false);
            }
        }
    }

    @Override
    public void setSortKeys(List<? extends SortKey> keys) {
        readingCellsOnce(keys == null ? List.of() : keys, () -> super.setSortKeys(keys));
    }

    @Override
    public void sort() {
        readingCellsOnce(getSortKeys(), super::sort);
    }

    private void readingCellsOnce(List<? extends SortKey> keys, Runnable sort) {
        keys.forEach(key -> sortedCells.put(key.getColumn(), new Object[getModel().getRowCount()]));
        try {
            sort.run();
        } finally {
            sortedCells.clear();
        }
    }

    private final class Cells extends ModelWrapper<M, Integer> {

        private final M model;

        private Cells(M model) {
            this.model = model;
        }

        @Override
        public M getModel() {
            return model;
        }

        @Override
        public int getColumnCount() {
            return model.getColumnCount();
        }

        @Override
        public int getRowCount() {
            return model.getRowCount();
        }

        @Override
        public Object getValueAt(int row, int column) {
            Object[] cells = sortedCells.get(column);
            if (cells == null) {
                return model.getValueAt(row, column);
            }
            if (cells[row] == null) {
                Object value = model.getValueAt(row, column);
                cells[row] = model.getColumnClass(column) == String.class
                        ? NumericAwareComparator.Cell.of(value) : value;
            }
            return cells[row];
        }

        @Override
        public Integer getIdentifier(int row) {
            return row;
        }
    }
}
