package com.evefarm.ui.filter;

import com.evefarm.util.Completions;

import javax.swing.JTable;
import javax.swing.RowSorter;
import javax.swing.table.TableModel;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

final class CellCompletion {

    private static final int MOST_CELLS = 50_000;
    private static final int ENOUGH = 1_000;
    private static final int LONGEST = 80;

    private interface Cells {
        Object at(int row, int column);
    }

    static String ofSearch(String typed, RowSorter<? extends TableModel> rows, JTable table) {
        return complete(typed, true, rows.getViewRowCount(),
                IntStream.range(0, table.getColumnCount()).map(table::convertColumnIndexToModel).toArray(),
                (row, column) -> rows.getModel().getValueAt(rows.convertRowIndexToModel(row), column));
    }

    static String ofFilter(FilterCondition condition, List<String> columnNames, TableModel model) {
        int column = columnNames.indexOf(condition.getColumn());
        int[] columns = column < 0 ? IntStream.range(0, model.getColumnCount()).toArray() : new int[]{column};
        return switch (condition.getOperator()) {
            case CONTAINS -> complete(condition.getValue(), true, model.getRowCount(), columns, model::getValueAt);
            case STARTS_WITH, EQUALS, NOT_EQUALS ->
                    complete(condition.getValue(), false, model.getRowCount(), columns, model::getValueAt);
            case ENDS_WITH, GREATER_THAN, LESS_THAN -> null;
        };
    }

    private static String complete(String typed, boolean insideToo, int rows, int[] columns, Cells cells) {
        if (typed.isBlank() || columns.length == 0) {
            return null;
        }
        Map<String, Integer> starting = new HashMap<>();
        Map<String, Integer> inside = new HashMap<>();
        int found = 0;
        for (int row = 0; row < Math.min(rows, MOST_CELLS / columns.length) && found < ENOUGH; row++) {
            for (int column : columns) {
                String name = ConditionMatcher.name(cells.at(row, column));
                if (name.length() > LONGEST) {
                    continue;
                }
                if (name.equalsIgnoreCase(typed)) {
                    return name;
                }
                boolean starts = Completions.startsWith(name, typed);
                String rest = starts ? name : insideToo ? Completions.fromWord(name, typed) : null;
                if (rest != null) {
                    (starts ? starting : inside).merge(rest, 1, Integer::sum);
                    found++;
                }
            }
        }
        return Completions.mostFrequent(starting.isEmpty() ? inside : starting);
    }

    private CellCompletion() {
    }
}
