package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatRootPaneUI;
import com.formdev.flatlaf.ui.FlatTitlePane;

import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.plaf.ComponentUI;
import java.awt.Graphics;

public final class NewEdenRootPaneUI extends FlatRootPaneUI {

    private static final int EDGE = 12;

    public static ComponentUI createUI(JComponent rootPane) {
        return new NewEdenRootPaneUI();
    }

    static int topOf(JRootPane root) {
        int top = root.getInsets().top;
        return root.getUI() instanceof NewEdenRootPaneUI ui && ui.titlePane != null
                ? top + ui.titlePane.getInsets().top : top;
    }

    @Override
    protected FlatTitlePane createTitlePane() {
        return new FlatTitlePane(rootPane) {
            @Override
            protected void paintComponent(Graphics g) {
                WindowGround.paint(g, this);
                if (rootPane.getJMenuBar() != null) {
                    BarLine.paintAlong(this, g);
                }
            }

            @Override
            protected void activeChanged(boolean active) {
                super.activeChanged(active);
                rootPane.repaint(0, 0, rootPane.getWidth(), EDGE);
            }
        };
    }
}
