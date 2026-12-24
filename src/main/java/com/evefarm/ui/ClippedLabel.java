package com.evefarm.ui;

import javax.swing.JLabel;
import javax.swing.ToolTipManager;
import java.awt.event.MouseEvent;

final class ClippedLabel extends JLabel {

    ClippedLabel() {
        super(" ");
        putClientProperty("html.disable", Boolean.TRUE);
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        return getWidth() < textWidth() ? getText() : super.getToolTipText(event);
    }

    private int textWidth() {
        return getFontMetrics(getFont()).stringWidth(getText()) + getInsets().left + getInsets().right;
    }
}
