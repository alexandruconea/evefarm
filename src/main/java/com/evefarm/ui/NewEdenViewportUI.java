package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatViewportUI;

import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.plaf.ComponentUI;
import java.awt.Graphics;

public final class NewEdenViewportUI extends FlatViewportUI {

    public static ComponentUI createUI(JComponent viewport) {
        return new NewEdenViewportUI();
    }

    @Override
    public void update(Graphics g, JComponent component) {
        if (component instanceof JViewport viewport && (viewport.getView() == null || !viewport.getView().isOpaque())) {
            WindowGround.paint(g, viewport);
            paint(g, viewport);
        } else {
            super.update(g, component);
        }
    }
}
