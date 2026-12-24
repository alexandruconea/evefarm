package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatListUI;

import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import java.awt.Graphics;

public final class NewEdenListUI extends FlatListUI {

    public static ComponentUI createUI(JComponent list) {
        return new NewEdenListUI();
    }

    @Override
    public void update(Graphics g, JComponent component) {
        if (component.isOpaque() && WindowGround.matches(component)) {
            WindowGround.paintUnderRows(g, component);
            paint(g, component);
        } else {
            super.update(g, component);
        }
    }
}
