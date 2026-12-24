package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatSplitPaneUI;

import javax.swing.JComponent;
import javax.swing.LookAndFeel;
import javax.swing.plaf.ComponentUI;

public final class NewEdenSplitPaneUI extends FlatSplitPaneUI {

    public static ComponentUI createUI(JComponent split) {
        return new NewEdenSplitPaneUI();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        LookAndFeel.installProperty(splitPane, "opaque", false);
    }
}
