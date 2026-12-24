package com.evefarm.ui;

import com.evefarm.ui.column.ColumnDef;
import com.evefarm.ui.column.ColumnTableModel;

import java.util.List;

abstract class CardTableModel<L> extends ColumnTableModel<L> {

    private List<L> lines = List.of();

    CardTableModel(List<ColumnDef<L>> columns) {
        super(columns);
    }

    abstract boolean isHead(L line);

    abstract boolean isOpen(L line);

    abstract void setOpen(L line, boolean open);

    final void setLines(List<L> all) {
        lines = all;
        showOpened();
    }

    final List<L> lines() {
        return lines;
    }

    final boolean isHead(int row) {
        return isHead(rowAt(row));
    }

    final boolean isOpen(int row) {
        return isOpen(rowAt(row));
    }

    final void toggle(int row) {
        L line = rowAt(row);
        setOpen(line, !isOpen(line));
        showOpened();
    }

    final void setAllOpen(boolean open) {
        lines.stream().filter(this::isHead).forEach(line -> setOpen(line, open));
        showOpened();
    }

    private void showOpened() {
        setRows(lines.stream().filter(line -> isHead(line) || isOpen(line)).toList());
    }
}
