package com.evefarm.ui;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JRadioButton;
import java.awt.BorderLayout;
import java.awt.Cursor;

final class RadioTile extends Tile {

    private static final int GAP = 6;

    private final JRadioButton radio = new JRadioButton() {
        @Override
        public boolean contains(int x, int y) {
            return false;
        }
    };

    RadioTile(ButtonGroup group, String name, JComponent content, Runnable onChosen) {
        super(new BorderLayout(GAP, 0));
        radio.setOpaque(false);
        radio.getAccessibleContext().setAccessibleName(name);
        radio.addActionListener(e -> onChosen.run());
        group.add(radio);
        setBorder(BorderFactory.createEmptyBorder(2, TileLine.PADDING, 2, 2 * TileLine.PADDING));
        add(radio, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);
        fill(null, pointedInOpened(this), this);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Clicks.each(this, point -> contains(point) ? radio : null, JRadioButton::doClick);
    }

    void choose() {
        radio.setSelected(true);
    }
}
