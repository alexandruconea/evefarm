package com.evefarm.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.Collection;

final class CheckRows extends JPanel {

    CheckRows() {
        super(new GridBagLayout());
        setBackground(UIManager.getColor("List.background"));
    }

    void show(Collection<JCheckBox> boxes) {
        removeAll();
        GridBagConstraints place = new GridBagConstraints();
        place.gridx = 0;
        place.weightx = 1;
        place.fill = GridBagConstraints.HORIZONTAL;
        for (JCheckBox box : boxes) {
            Tile row = new Tile(new BorderLayout());
            row.setBorder(BorderFactory.createEmptyBorder(1, 8, 1, 8));
            row.add(box);
            row.fill(null, Tile.pointed(this), box);
            box.setOpaque(false);
            add(row, place);
        }
        place.weighty = 1;
        add(Box.createGlue(), place);
        revalidate();
        repaint();
    }
}
