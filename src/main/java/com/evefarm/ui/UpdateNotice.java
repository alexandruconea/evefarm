package com.evefarm.ui;

import javax.swing.JButton;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.FontMetrics;

final class UpdateNotice extends JButton {

    private String version = "";

    UpdateNotice(Runnable onClick) {
        super(Icons.NEW_VERSION);
        putClientProperty("JButton.buttonType", "toolBarButton");
        setFocusable(false);
        setVisible(false);
        Color accent = UIManager.getColor("Component.accentColor");
        if (accent != null) {
            setForeground(accent);
        }
        addActionListener(e -> onClick.run());
    }

    void announce(String newVersion) {
        version = newVersion;
        setText(text(true));
        setToolTipText(text(true));
        setVisible(true);
    }

    void showWholeText(boolean whole) {
        setText(text(whole));
    }

    int width(boolean whole) {
        if (!isVisible()) {
            return 0;
        }
        FontMetrics metrics = getFontMetrics(getFont());
        return getPreferredSize().width - metrics.stringWidth(getText()) + metrics.stringWidth(text(whole));
    }

    private String text(boolean whole) {
        return whole ? "Update available: " + version : version;
    }
}
