package com.evefarm.ui;

import com.evefarm.ui.ChainTableModel.Job;
import com.evefarm.ui.ChainTableModel.Line;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.TableCellRenderer;
import java.awt.Color;
import java.awt.Component;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

final class ChainTable extends JTable {

    private static final int INDENT = 22;

    private final ChainTableModel chain;

    ChainTable(ChainTableModel chain) {
        super(chain);
        this.chain = chain;
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                int row = rowAtPoint(e.getPoint());
                int column = columnAtPoint(e.getPoint());
                if (row < 0 || column < 0 || !SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                boolean onArrow = "step".equals(key(column)) && line(row).isJob() && e.getClickCount() == 1;
                if (onArrow || e.getClickCount() == 2) {
                    toggle(row, column);
                }
            }
        });
    }

    void setAllExpanded(boolean open) {
        chain.setAllExpanded(open);
    }

    private void toggle(int row, int column) {
        Job job = line(row).job();
        chain.setExpanded(job, !chain.isExpanded(job));
        int jobRow = convertRowIndexToView(chain.rowOf(job));
        if (jobRow >= 0) {
            changeSelection(jobRow, column, false, false);
        }
    }

    private Line line(int viewRow) {
        return chain.rowAt(convertRowIndexToModel(viewRow));
    }

    private String key(int viewColumn) {
        return chain.columns().get(convertColumnIndexToModel(viewColumn)).key();
    }

    @Override
    public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
        Component cell = super.prepareRenderer(renderer, row, column);
        if (!(cell instanceof JLabel label)) {
            return cell;
        }
        Line line = line(row);
        String key = key(column);
        label.setIcon("step".equals(key) && line.isJob()
                ? (chain.isExpanded(line.job()) ? Icons.DROPDOWN : Icons.EXPAND) : null);
        if (!line.isJob() && "item".equals(key)) {
            label.setBorder(BorderFactory.createCompoundBorder(label.getBorder(),
                    BorderFactory.createEmptyBorder(0, INDENT, 0, 0)));
        }
        if (!isCellSelected(row, column)) {
            label.setForeground(line.isJob() ? getForeground() : halfway(getForeground(), UiColors.muted()));
        }
        return cell;
    }

    private static Color halfway(Color from, Color to) {
        return new Color((from.getRed() + to.getRed()) / 2, (from.getGreen() + to.getGreen()) / 2,
                (from.getBlue() + to.getBlue()) / 2);
    }
}
