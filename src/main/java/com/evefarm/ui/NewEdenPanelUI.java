package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatPanelUI;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.LookAndFeel;
import javax.swing.plaf.ComponentUI;
import java.awt.Graphics;

public final class NewEdenPanelUI extends FlatPanelUI {

    private NewEdenPanelUI() {
        super(false);
    }

    public static ComponentUI createUI(JComponent panel) {
        return new NewEdenPanelUI();
    }

    @Override
    protected void installDefaults(JPanel panel) {
        super.installDefaults(panel);
        LookAndFeel.installProperty(panel, "opaque", false);
    }

    @Override
    public void update(Graphics g, JComponent panel) {
        if (panel.getParent() instanceof JLayeredPane && panel.getRootPane() instanceof JRootPane root
                && root.getContentPane() == panel) {
            WindowGround.paint(g, panel);
        }
        super.update(g, panel);
    }
}
