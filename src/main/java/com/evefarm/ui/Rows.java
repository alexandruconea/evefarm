package com.evefarm.ui;

import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

final class Rows {

    static JPanel of(int gap, JComponent... parts) {
        JPanel row = new JPanel(new GridBagLayout());
        row.setOpaque(false);
        GridBagConstraints place = new GridBagConstraints();
        for (JComponent part : parts) {
            row.add(part, place);
            place.insets = new Insets(0, gap, 0, 0);
        }
        place.weightx = 1;
        row.add(Box.createHorizontalGlue(), place);
        return row;
    }

    private Rows() {
    }
}
