package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatMenuBarUI;

import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import java.awt.Graphics;

public final class NewEdenMenuBarUI extends FlatMenuBarUI {

    public static ComponentUI createUI(JComponent menuBar) {
        return new NewEdenMenuBarUI();
    }

    @Override
    public void update(Graphics g, JComponent menuBar) {
        WindowGround.paint(g, menuBar);
        BarLine.paintAlong(menuBar, g);
        paint(g, menuBar);
    }
}
