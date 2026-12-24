package com.evefarm.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

final class Sidebar extends JPanel {

    private static final int COLUMNS = 2;
    private static final int FIELD_WIDTH = 170;
    private static final int LIST_HEIGHT = 100;
    private static final int SCROLL_STEP = 16;
    private static final int GAP = 6;
    private static final int NAME_GAP = 10;
    private static final int SECTION_GAP = 16;

    private int rows;

    Sidebar() {
        super(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(8, 12, 12, 12));
    }

    JLabel section(String title) {
        JLabel label = Titles.section(title);
        add(label, across(rows == 0 ? 0 : SECTION_GAP, 0));
        return label;
    }

    void field(String name, JComponent input) {
        JLabel label = UiColors.mutedLabel(name);
        label.setLabelFor(input);
        ComboSizing.fix(input, FIELD_WIDTH);
        add(label, place(0, 1, new Insets(GAP, 0, 0, 0), 0));
        add(input, place(1, 1, new Insets(GAP, NAME_GAP, 0, 0), 0));
        rows++;
    }

    void row(JComponent part) {
        add(part, across(GAP, 0));
    }

    JScrollPane list(JComponent list, double shareOfTheRest) {
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(FIELD_WIDTH, LIST_HEIGHT));
        scroll.getVerticalScrollBar().setUnitIncrement(SCROLL_STEP);
        add(scroll, across(GAP, shareOfTheRest));
        return scroll;
    }

    private GridBagConstraints across(int gap, double shareOfTheRest) {
        GridBagConstraints place = place(0, COLUMNS, new Insets(gap, 0, 0, 0), shareOfTheRest);
        rows++;
        return place;
    }

    private GridBagConstraints place(int column, int width, Insets insets, double shareOfTheRest) {
        return new GridBagConstraints(column, rows, width, 1, column + width == COLUMNS ? 1 : 0, shareOfTheRest,
                GridBagConstraints.WEST,
                shareOfTheRest > 0 ? GridBagConstraints.BOTH : GridBagConstraints.HORIZONTAL, insets, 0, 0);
    }
}
