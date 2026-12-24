package com.evefarm.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.ui.FlatButtonBorder;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Insets;

public final class NewEdenButtonBorder extends FlatButtonBorder {

    static boolean isFramed(Component component) {
        return component instanceof AbstractButton button && button.getBorder() instanceof NewEdenButtonBorder
                && button.getClientProperty(FlatClientProperties.BUTTON_TYPE) == null;
    }

    @Override
    public Insets getBorderInsets(Component button, Insets insets) {
        Insets around = super.getBorderInsets(button, insets);
        if (BarLine.carries(button)) {
            around.bottom += BarLine.ROOM;
        }
        return around;
    }

    @Override
    public void paintBorder(Component button, Graphics g, int x, int y, int width, int height) {
        if (!isFramed(button)) {
            super.paintBorder(button, g, x, y, width, height);
            return;
        }
        Color accent = Icons.accent();
        Color outline = getOutlineColor(button);
        Color line = outline != null ? outline : (Color) getBorderColor(button);
        if (button.isEnabled() && button instanceof AbstractButton shown
                && shown.getUI() instanceof NewEdenButtonUI ui && ui.glowing() > 0) {
            line = UiColors.blend(accent, line, 0.75 * ui.glowing());
        }
        boolean main = button instanceof JButton shown && shown.isDefaultButton();
        Color corner = !button.isEnabled() ? null : main ? line : UiColors.blend(accent, line, 0.45);
        CutOutline.paint(g, x, y, width, height, getFocusWidth(button), line, corner,
                isFocused(button) ? accent : null);
    }
}
