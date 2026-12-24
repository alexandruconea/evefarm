package com.evefarm.ui;

import com.evefarm.ui.StarMapFacts.Fact;

import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

final class FactRows extends JPanel {

    private static final int GAP = 5;
    private static final int COLUMN_GAP = 14;

    FactRows() {
        super(new GridBagLayout());
        setOpaque(false);
    }

    void show(List<Fact> facts) {
        removeAll();
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.NORTHWEST;
        c.gridy = 0;
        for (Fact fact : facts) {
            JLabel value = new JLabel(fact.value());
            value.putClientProperty("html.disable", Boolean.TRUE);
            value.setToolTipText(fact.value());
            c.gridx = 0;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            c.insets = new Insets(c.gridy == 0 ? 0 : GAP, 0, 0, COLUMN_GAP);
            add(UiColors.mutedLabel(fact.name()), c);
            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.insets = new Insets(c.gridy == 0 ? 0 : GAP, 0, 0, 0);
            add(value, c);
            c.gridy++;
        }
    }
}
