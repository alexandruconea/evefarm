package com.evefarm.ui;

import javax.swing.Icon;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import java.awt.Dimension;
import java.awt.Graphics;

public final class FoldButton extends JToggleButton {

    private static final int GAP = 6;

    public FoldButton(String text) {
        super(text);
        setHorizontalAlignment(SwingConstants.LEADING);
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension size = super.getPreferredSize();
        return new Dimension(size.width + GAP + Icons.DROPDOWN.getIconWidth(), size.height);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Icon chevron = isSelected() ? Icons.DROPDOWN : Icons.EXPAND;
        chevron.paintIcon(this, graphics, getWidth() - getInsets().right - chevron.getIconWidth(),
                (getHeight() - chevron.getIconHeight()) / 2);
    }
}
