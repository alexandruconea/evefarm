package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatRootPaneUI;
import com.formdev.flatlaf.ui.FlatTitlePane;

import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;

public final class LightRootPaneUI extends FlatRootPaneUI {

    public static ComponentUI createUI(JComponent rootPane) {
        return new LightRootPaneUI();
    }

    @Override
    protected FlatTitlePane createTitlePane() {
        return new FlatTitlePane(rootPane) {
            @Override
            protected void updateIcon() {
                super.updateIcon();
                if (iconLabel.getIcon() != null) {
                    iconLabel.setIcon(AppIcon.onLight(iconSize.width));
                }
            }
        };
    }
}
