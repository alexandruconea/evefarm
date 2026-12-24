package com.evefarm.ui;

import com.evefarm.ui.ChainTableModel.Line;

import java.awt.Color;

final class ChainTable extends CardTable {

    private final ChainTableModel chain;

    ChainTable(ChainTableModel chain) {
        super(chain);
        this.chain = chain;
    }

    private Line line(int row) {
        return chain.rowAt(convertRowIndexToModel(row));
    }

    @Override
    int indent(boolean head, int column) {
        return !head && "item".equals(key(column)) ? INDENT : 0;
    }

    @Override
    Color textColor(int row, int column) {
        if (!isHead(row)) {
            return UiColors.blend(getForeground(), UiColors.muted(), 0.5);
        }
        return "step".equals(key(column)) && isStepRepeated(row) ? UiColors.muted() : getForeground();
    }

    private boolean isStepRepeated(int row) {
        return row > 0 && line(row - 1).job().step().equals(line(row).job().step());
    }
}
