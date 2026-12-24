package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatRoundBorder;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;

public final class NewEdenComboBorder extends FlatRoundBorder {

    @Override
    public void paintBorder(Component combo, Graphics g, int x, int y, int width, int height) {
        Color outline = getOutlineColor(combo);
        Color line = outline != null ? outline : (Color) getBorderColor(combo);
        Color accent = Icons.accent();
        CutOutline.paint(g, x, y, width, height, getFocusWidth(combo), line,
                combo.isEnabled() ? UiColors.blend(accent, line, 0.55) : null, isFocused(combo) ? accent : null);
    }
}
