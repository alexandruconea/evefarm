package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatLineBorder;

import javax.swing.JPanel;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Insets;
import java.awt.LayoutManager;

final class CardPanel extends JPanel {

    CardPanel(LayoutManager layout) {
        super(layout);
        style();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        style();
    }

    private void style() {
        setBackground(UIManager.getColor("Table.background"));
        Insets insets = new Insets(4, 14, 4, 14);
        setBorder(Shapes.cutCorners() ? new NewEdenCardBorder(insets) : new FlatLineBorder(insets,
                UiColors.themed("Component.borderColor", Color.LIGHT_GRAY), 1, 12));
    }
}
